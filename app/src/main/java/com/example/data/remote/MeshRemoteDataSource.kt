package com.example.data.remote

import com.example.core.time.DateUtil
import com.example.data.local.AttendanceEventUi
import com.example.data.local.CampusSnapshot
import com.example.data.local.GradeEntity
import com.example.data.local.HomeworkEntity
import com.example.data.local.MealItemUi
import com.example.data.local.MoskvenokTxUi
import com.example.data.local.ProfileEntity
import com.example.data.local.SchoolEventUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface RemoteResult<out T> {
    data class Success<T>(val data: T) : RemoteResult<T>
    data object NotConfigured : RemoteResult<Nothing>
    data object Unauthorized : RemoteResult<Nothing>
    data class Failure(val message: String, val cause: Throwable? = null) : RemoteResult<Nothing>
}

/**
 * Production OkHttp HTTP/2 client for real school.mos.ru endpoints.
 * Properly sends singular `date=YYYY-MM-DD`, validates that returned date matches requested date,
 * and supports the modern /api/eventcalendar/v1/api/events endpoint via contingent_guid.
 */
class MeshRemoteDataSource(
    private val tokenProvider: suspend () -> String?,
    private val cookieProvider: suspend () -> String? = { null },
    private val webBalanceFallback: (
        suspend (
            targetIds: Set<String>,
            profileId: String,
            contingentGuid: String?,
            token: String?,
            cookies: String?,
        ) -> MoskvenokWebResolver.WebResolveOutcome?
    )? = null,
) {

    @Volatile
    private var cachedAccountProfileId: String? = null

    @Volatile
    private var cachedAccountRole: String = "student"

    @Volatile
    private var cachedRawProfileJson: String? = null

    private val contingentGuidByStudentId = ConcurrentHashMap<String, String>()
    private val contractIdByStudentId = ConcurrentHashMap<String, String>()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectTimeout(MeshApiConfig.CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
        .readTimeout(MeshApiConfig.READ_TIMEOUT_SEC, TimeUnit.SECONDS)
        .writeTimeout(MeshApiConfig.WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun fetchProfiles(): RemoteResult<List<ProfileEntity>> {
        val result = executeWithFallback(
            listOf(
                Triple(MeshApiConfig.PATH_PROFILE, MeshApiConfig.SUBSYSTEM_WEB, emptyMap()),
                Triple(MeshApiConfig.PATH_PROFILE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, emptyMap()),
            ),
        )
        return when (result) {
            is RemoteResult.Success -> {
                cachedRawProfileJson = result.data
                val ctx = MeshJsonParser.extractAccountContext(result.data)
                cachedAccountProfileId = ctx.accountProfileId
                cachedAccountRole = ctx.role
                contingentGuidByStudentId.putAll(ctx.contingentGuidByStudentId)
                contractIdByStudentId.putAll(ctx.contractIdByStudentId)
                val profiles = MeshJsonParser.parseProfiles(result.data)
                if (profiles.isEmpty()) {
                    RemoteResult.Failure("Профиль получен, но список учеников пуст")
                } else {
                    RemoteResult.Success(profiles)
                }
            }
            is RemoteResult.Unauthorized -> RemoteResult.Unauthorized
            RemoteResult.NotConfigured -> RemoteResult.NotConfigured
            is RemoteResult.Failure -> result
        }
    }

    private suspend fun ensureAccountContext() {
        if (cachedAccountProfileId != null && contingentGuidByStudentId.isNotEmpty()) return
        runCatching { fetchProfiles() }
    }

    /**
     * Fetches a full week of real lessons in one call via eventcalendar/v1/api/events (preferred)
     * when contingent_guid is available. Returns empty map if endpoint isn't available for this account.
     */
    suspend fun fetchWeekScheduleViaEventCalendar(
        profileId: String,
        weekDates: List<String>,
    ): Map<String, MeshJsonParser.ParsedDaySchedule> {
        if (weekDates.isEmpty()) return emptyMap()
        ensureAccountContext()
        val personId = contingentGuidByStudentId[profileId] ?: return emptyMap()
        val query = mapOf(
            "person_ids" to personId,
            "begin_date" to weekDates.first(),
            "end_date" to weekDates.last(),
            "expand" to "marks,absence_reason_id,health_status,homework",
        )
        val res = executeWithFallback(
            listOf(
                Triple(MeshApiConfig.PATH_EVENT_CALENDAR, MeshApiConfig.SUBSYSTEM_WEB, query),
                Triple(MeshApiConfig.PATH_EVENT_CALENDAR, MeshApiConfig.SUBSYSTEM_MOBILE, query),
            ),
        )
        if (res !is RemoteResult.Success) return emptyMap()
        val parsed = MeshJsonParser.parseScheduleForDates(res.data, profileId, weekDates)
        return if (parsed.values.any { it.lessons.isNotEmpty() }) parsed else emptyMap()
    }

    suspend fun fetchDaySchedule(
        profileId: String,
        dateIso: String,
    ): RemoteResult<MeshJsonParser.ParsedDaySchedule> {
        ensureAccountContext()

        // CRITICAL: school.mos.ru/api/family/web/v1/schedule expects singular `date=YYYY-MM-DD`!
        val singularDateQuery = mapOf("student_id" to profileId, "date" to dateIso)
        val pluralDatesQuery = mapOf("student_id" to profileId, "dates" to dateIso)
        val beginEndQuery = mapOf("student_id" to profileId, "begin_date" to dateIso, "end_date" to dateIso)
        val fromToQuery = mapOf("student_id" to profileId, "from" to dateIso, "to" to dateIso)

        val candidates = ArrayList<Triple<String, String, Map<String, String>>>()

        // 1) Modern eventcalendar API if we have contingent_guid (returns exact day with marks & homework!)
        contingentGuidByStudentId[profileId]?.let { guid ->
            val calQuery = mapOf(
                "person_ids" to guid,
                "begin_date" to dateIso,
                "end_date" to dateIso,
                "expand" to "marks,absence_reason_id,health_status,homework",
            )
            candidates += Triple(MeshApiConfig.PATH_EVENT_CALENDAR, MeshApiConfig.SUBSYSTEM_WEB, calQuery)
        }

        // 2) Standard familyweb/familymp endpoints with singular `date` FIRST
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE, MeshApiConfig.SUBSYSTEM_WEB, singularDateQuery)
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, singularDateQuery)
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE_SHORT, MeshApiConfig.SUBSYSTEM_WEB, pluralDatesQuery)
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE, MeshApiConfig.SUBSYSTEM_WEB, pluralDatesQuery)
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, pluralDatesQuery)
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE, MeshApiConfig.SUBSYSTEM_WEB, beginEndQuery)
        candidates += Triple(MeshApiConfig.PATH_SCHEDULE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, fromToQuery)

        var firstMatchedEmpty: MeshJsonParser.ParsedDaySchedule? = null
        var lastError: RemoteResult<String>? = null

        for ((path, sub, q) in candidates) {
            when (val res = executeGet(path, sub, q)) {
                is RemoteResult.Success -> {
                    val parsed = MeshJsonParser.parseScheduleDay(res.data, profileId, dateIso)
                    if (parsed.hadDateMismatch) {
                        // Server ignored our date parameter and returned another day — keep trying!
                        lastError = RemoteResult.Failure("Сервер вернул дату ${parsed.responseDateIso} вместо $dateIso")
                        continue
                    }
                    if (parsed.lessons.isNotEmpty()) {
                        return RemoteResult.Success(parsed)
                    }
                    if (firstMatchedEmpty == null) {
                        firstMatchedEmpty = parsed
                    }
                }
                is RemoteResult.Unauthorized -> {
                    if (lastError == null) lastError = res
                }
                else -> lastError = res
            }
        }

        if (firstMatchedEmpty != null) {
            return RemoteResult.Success(firstMatchedEmpty)
        }
        return when (val finalRes = lastError ?: RemoteResult.Failure("Нет ответа от расписания")) {
            is RemoteResult.Success -> RemoteResult.Success(MeshJsonParser.parseScheduleDay(finalRes.data, profileId, dateIso))
            RemoteResult.Unauthorized -> RemoteResult.Unauthorized
            RemoteResult.NotConfigured -> RemoteResult.NotConfigured
            is RemoteResult.Failure -> finalRes
        }
    }

    suspend fun fetchHomeworks(
        profileId: String,
        fromIso: String,
        toIso: String,
    ): RemoteResult<List<HomeworkEntity>> {
        val query = mapOf(
            "student_id" to profileId,
            "from" to fromIso,
            "to" to toIso,
        )
        val finalResult = executeWithFallback(
            listOf(
                Triple(MeshApiConfig.PATH_HOMEWORKS, MeshApiConfig.SUBSYSTEM_WEB, query),
                Triple(MeshApiConfig.PATH_HOMEWORKS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, query),
            ),
        )
        return when (finalResult) {
            is RemoteResult.Success -> RemoteResult.Success(MeshJsonParser.parseHomeworks(finalResult.data, profileId))
            is RemoteResult.Unauthorized -> RemoteResult.Unauthorized
            RemoteResult.NotConfigured -> RemoteResult.NotConfigured
            is RemoteResult.Failure -> finalResult
        }
    }

    suspend fun fetchGrades(
        profileId: String,
        fromIso: String,
        toIso: String,
    ): RemoteResult<List<GradeEntity>> {
        val query = mapOf(
            "student_id" to profileId,
            "from" to fromIso,
            "to" to toIso,
        )
        val finalResult = executeWithFallback(
            listOf(
                Triple(MeshApiConfig.PATH_GRADES, MeshApiConfig.SUBSYSTEM_WEB, query),
                Triple(MeshApiConfig.PATH_GRADES_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, query),
            ),
        )
        return when (finalResult) {
            is RemoteResult.Success -> RemoteResult.Success(MeshJsonParser.parseGrades(finalResult.data, profileId))
            is RemoteResult.Unauthorized -> RemoteResult.Unauthorized
            RemoteResult.NotConfigured -> RemoteResult.NotConfigured
            is RemoteResult.Failure -> finalResult
        }
    }

    suspend fun fetchVisits(
        profileId: String,
        fromIso: String,
        toIso: String,
    ): RemoteResult<List<AttendanceEventUi>> {
        val query = mapOf(
            "student_id" to profileId,
            "from" to fromIso,
            "to" to toIso,
        )
        val res = executeWithFallback(
            listOf(
                Triple(MeshApiConfig.PATH_VISITS, MeshApiConfig.SUBSYSTEM_WEB, query),
                Triple(MeshApiConfig.PATH_VISITS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, query),
            ),
        )
        return when (res) {
            is RemoteResult.Success -> RemoteResult.Success(MeshJsonParser.parseVisits(res.data))
            RemoteResult.Unauthorized -> RemoteResult.Unauthorized
            RemoteResult.NotConfigured -> RemoteResult.NotConfigured
            is RemoteResult.Failure -> res
        }
    }

    suspend fun fetchBilling(
        profileId: String,
        fromIso: String,
        toIso: String,
    ): RemoteResult<MeshJsonParser.ParsedBilling> {
        ensureAccountContext()
        val guid = contingentGuidByStudentId[profileId]
        val realContractId = contractIdByStudentId[profileId]
        val targetIds = setOfNotNull(profileId, guid, realContractId, cachedAccountProfileId)

        var bestBalance: Int? = null
        val txAccum = ArrayList<MoskvenokTxUi>()
        val discoveredClientIds = LinkedHashSet<String>()
        val discoveredContractIds = LinkedHashSet<String>()
        realContractId?.let { discoveredContractIds += it }
        var anySuccess = false
        val trace = ArrayList<String>()

        fun absorbBalanceResponse(raw: String, label: String): Boolean {
            anySuccess = true
            val parsed = MeshJsonParser.parseBilling(raw, assumeKopecks = true, targetIds = targetIds)
            val candidate = parsed.balanceRub
            if (candidate != null) {
                if (bestBalance == null || (bestBalance == 0 && candidate != 0)) {
                    bestBalance = candidate
                }
            } else {
                trace += "$label:${MeshJsonParser.summarizeJsonStructure(raw)}"
            }
            txAccum += parsed.transactions
            discoveredClientIds += parsed.discoveredClientIds
            parsed.discoveredContractIds.forEach { cid ->
                if (cid != guid) {
                    discoveredContractIds += cid
                    contractIdByStudentId.putIfAbsent(profileId, cid)
                }
            }
            return candidate != null
        }

        data class BillingProbe(
            val label: String,
            val baseUrl: String,
            val path: String,
            val subsystem: String?,
            val query: Map<String, String>,
        )

        suspend fun runProbe(probe: BillingProbe) {
            when (val res = executeGet(probe.path, probe.subsystem, probe.query, probe.baseUrl)) {
                is RemoteResult.Success -> {
                    synchronized(trace) {
                        absorbBalanceResponse(res.data, probe.label)
                    }
                }
                RemoteResult.Unauthorized -> {
                    synchronized(trace) {
                        trace += "${probe.label}:401/403"
                    }
                }
                is RemoteResult.Failure -> {
                    val codeTag = res.message.substringBefore(" (").removePrefix("HTTP ")
                    synchronized(trace) {
                        trace += "${probe.label}:$codeTag"
                    }
                }
                RemoteResult.NotConfigured -> Unit
            }
        }

        suspend fun runProbesBatched(probes: List<BillingProbe>, stopOnAnyBalance: Boolean = true) {
            for (batch in probes.chunked(6)) {
                coroutineScope {
                    batch.map { probe -> async { runProbe(probe) } }.awaitAll()
                }
                if (stopOnAnyBalance && bestBalance != null && bestBalance != 0) break
            }
        }

        // Phase 0: Check cached /profile response first (zero network cost)
        cachedRawProfileJson?.let { raw ->
            absorbBalanceResponse(raw, "profile")
        }

        // Phase 1: If no real contract_id or balance yet, inspect mobile profile, person_details & contracts
        if (bestBalance == null || discoveredContractIds.isEmpty()) {
            val discoveryProbes = buildList {
                add(BillingProbe("m_profile", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_PROFILE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, emptyMap()))
                add(BillingProbe("acl_info", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_PROFILE_INFO, MeshApiConfig.SUBSYSTEM_WEB, emptyMap()))
                if (!guid.isNullOrBlank()) {
                    val pdQuery = buildMap {
                        put("contingent_guid", guid)
                        cachedAccountProfileId?.let { put("profile_id", it) }
                    }
                    add(BillingProbe("person_web", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_PERSON_DETAILS_WEB, MeshApiConfig.SUBSYSTEM_WEB, pdQuery))
                    add(BillingProbe("person_mob", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_PERSON_DETAILS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, pdQuery))
                }
                add(BillingProbe("contracts_w", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_CONTRACTS_WEB, MeshApiConfig.SUBSYSTEM_WEB, mapOf("student_id" to profileId)))
                add(BillingProbe("contracts_m", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_CONTRACTS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, mapOf("student_id" to profileId)))
            }
            runProbesBatched(discoveryProbes)
        }

        val currentContract = discoveredContractIds.firstOrNull() ?: contractIdByStudentId[profileId]

        // Phase 2: Primary meals & Moskvenok balance endpoints (strictly clean query params, NEVER bogus contract_id=guid!)
        if (bestBalance == null || bestBalance == 0) {
            val primaryBalanceProbes = ArrayList<BillingProbe>().apply {
                val clientQueries = buildList {
                    if (!guid.isNullOrBlank()) add("guid" to mapOf("person_id" to guid))
                    if (!currentContract.isNullOrBlank()) add("cid" to mapOf("contract_id" to currentContract))
                    add("sid" to mapOf("student_id" to profileId))
                    add("all" to emptyMap())
                }
                for ((qTag, q) in clientQueries) {
                    add(BillingProbe("meals1_w_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V1, MeshApiConfig.SUBSYSTEM_WEB, q))
                    add(BillingProbe("meals1_m_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V1, MeshApiConfig.SUBSYSTEM_MOBILE, q))
                    add(BillingProbe("meals1_n_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V1, null, q))
                    add(BillingProbe("meals1_d_$qTag", MeshApiConfig.DNEVNIK_BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V1, MeshApiConfig.SUBSYSTEM_DNEVNIK, q))
                    add(BillingProbe("meals1_dm_$qTag", MeshApiConfig.DNEVNIK_BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V1, MeshApiConfig.SUBSYSTEM_MOBILE, q))
                    add(BillingProbe("meals1_dn_$qTag", MeshApiConfig.DNEVNIK_BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V1, null, q))
                    add(BillingProbe("meals2_m_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V2, MeshApiConfig.SUBSYSTEM_MOBILE, q))
                    add(BillingProbe("meals2_w_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V2, MeshApiConfig.SUBSYSTEM_WEB, q))
                    add(BillingProbe("meals2_d_$qTag", MeshApiConfig.DNEVNIK_BASE_URL, MeshApiConfig.PATH_MEALS_CLIENTS_V2, MeshApiConfig.SUBSYSTEM_MOBILE, q))
                }
                if (!guid.isNullOrBlank()) {
                    add(BillingProbe("meals1_path", MeshApiConfig.BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$guid", MeshApiConfig.SUBSYSTEM_WEB, emptyMap()))
                    add(BillingProbe("meals1_dpath", MeshApiConfig.DNEVNIK_BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$guid", null, emptyMap()))
                    add(BillingProbe("meals2_path", MeshApiConfig.BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V2}/$guid", MeshApiConfig.SUBSYSTEM_MOBILE, emptyMap()))
                }

                val statusQueries = buildList {
                    if (!currentContract.isNullOrBlank()) {
                        add(
                            "cid" to buildMap {
                                put("contract_id", currentContract)
                                cachedAccountProfileId?.let { put("profile_id", it) }
                            },
                        )
                    }
                    add(
                        "sid" to buildMap {
                            cachedAccountProfileId?.let { put("profile_id", it) }
                            put("student_id", profileId)
                        },
                    )
                    cachedAccountProfileId?.let { add("pid" to mapOf("profile_id" to it)) }
                }
                for ((qTag, sq) in statusQueries) {
                    add(BillingProbe("status_w_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_FAMILY_STATUS_WEB, MeshApiConfig.SUBSYSTEM_WEB, sq))
                    add(BillingProbe("status_m_$qTag", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_FAMILY_STATUS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, sq))
                }

                val rangeBase = buildMap {
                    put("from", fromIso)
                    put("to", toIso)
                    put("student_id", profileId)
                    if (!guid.isNullOrBlank()) put("person_id", guid)
                    if (!currentContract.isNullOrBlank()) put("contract_id", currentContract)
                }
                add(BillingProbe("days_w", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_DAYS_BALANCE_INFO, MeshApiConfig.SUBSYSTEM_WEB, rangeBase))
                add(BillingProbe("days_m", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_DAYS_BALANCE_INFO_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, rangeBase))

                val singleDay = buildMap {
                    put("date", toIso)
                    put("student_id", profileId)
                    if (!guid.isNullOrBlank()) put("person_id", guid)
                    if (!currentContract.isNullOrBlank()) put("contract_id", currentContract)
                }
                add(BillingProbe("day_w", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_DAY_BALANCE_INFO_WEB, MeshApiConfig.SUBSYSTEM_WEB, singleDay))
                add(BillingProbe("day_m", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_DAY_BALANCE_INFO_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, singleDay))

                val simpleIdQuery = buildMap {
                    put("student_id", profileId)
                    if (!currentContract.isNullOrBlank()) put("contract_id", currentContract)
                }
                add(BillingProbe("bill_w", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_BILLING_BALANCE, MeshApiConfig.SUBSYSTEM_WEB, simpleIdQuery))
                add(BillingProbe("bill_m", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_BILLING_BALANCE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, simpleIdQuery))
                add(BillingProbe("fmeal_m", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, mapOf("student_id" to profileId, "date" to toIso)))
                add(BillingProbe("fmeal_w", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_WEB, MeshApiConfig.SUBSYSTEM_WEB, mapOf("student_id" to profileId, "date" to toIso)))
            }

            runProbesBatched(primaryBalanceProbes)
        }

        // Phase 3: Follow up using newly discovered client_id or real contract_id
        val resolvedClientId = discoveredClientIds.firstOrNull()
        val resolvedContractId = discoveredContractIds.firstOrNull() ?: currentContract

        if (bestBalance == null && (resolvedClientId != null || resolvedContractId != null)) {
            val followUps = buildList {
                if (resolvedClientId != null) {
                    add(BillingProbe("c_det_w", MeshApiConfig.BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$resolvedClientId", MeshApiConfig.SUBSYSTEM_WEB, emptyMap()))
                    add(BillingProbe("c_det_d", MeshApiConfig.DNEVNIK_BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$resolvedClientId", MeshApiConfig.SUBSYSTEM_DNEVNIK, emptyMap()))
                    add(BillingProbe("c_bal_w", MeshApiConfig.BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$resolvedClientId/balance", MeshApiConfig.SUBSYSTEM_WEB, emptyMap()))
                    add(BillingProbe("c_bal_d", MeshApiConfig.DNEVNIK_BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$resolvedClientId/balance", MeshApiConfig.SUBSYSTEM_DNEVNIK, emptyMap()))
                }
                if (resolvedContractId != null) {
                    val sq = buildMap {
                        put("contract_id", resolvedContractId)
                        cachedAccountProfileId?.let { put("profile_id", it) }
                    }
                    add(BillingProbe("st_cid_w", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_FAMILY_STATUS_WEB, MeshApiConfig.SUBSYSTEM_WEB, sq))
                    add(BillingProbe("st_cid_m", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_FAMILY_STATUS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, sq))
                }
            }
            runProbesBatched(followUps)
        }

        // Phase 4: Probe transaction history if still empty
        if (txAccum.isEmpty()) {
            val rangeQuery = buildMap {
                put("student_id", profileId)
                if (resolvedContractId != null) put("contract_id", resolvedContractId)
                if (resolvedClientId != null) put("client_id", resolvedClientId)
                if (!guid.isNullOrBlank()) put("person_id", guid)
                put("from", fromIso)
                put("to", toIso)
            }
            val txProbes = ArrayList<BillingProbe>().apply {
                if (resolvedClientId != null) {
                    add(BillingProbe("tx_cw", MeshApiConfig.BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$resolvedClientId/transactions", MeshApiConfig.SUBSYSTEM_WEB, mapOf("from" to fromIso, "to" to toIso)))
                    add(BillingProbe("tx_cd", MeshApiConfig.DNEVNIK_BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$resolvedClientId/transactions", MeshApiConfig.SUBSYSTEM_DNEVNIK, mapOf("from" to fromIso, "to" to toIso)))
                }
                add(BillingProbe("tx_m1", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_TRANSACTIONS_V1, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery))
                add(BillingProbe("tx_op1", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_OPERATIONS_V1, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery))
                add(BillingProbe("tx_bw", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_BILLING_OPERATIONS, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery))
                add(BillingProbe("tx_bm", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_BILLING_OPERATIONS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, rangeQuery))
                add(BillingProbe("tx_bt", MeshApiConfig.BASE_URL, MeshApiConfig.PATH_BILLING_TRANSACTIONS, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery))
            }
            runProbesBatched(txProbes, stopOnAnyBalance = false)
        }

        // Phase 5: Live WebView browser fallback on school.mos.ru if REST endpoints still yielded null balance
        var webDiag: String? = null
        val fallback = webBalanceFallback
        if (bestBalance == null && fallback != null) {
            val webOutcome = runCatching {
                fallback(
                    targetIds,
                    profileId,
                    guid,
                    tokenProvider(),
                    cookieProvider(),
                )
            }.getOrNull()
            if (webOutcome != null) {
                if (webOutcome.canteenMenu.isNotEmpty()) {
                    cachedWebMenusByProfileId[profileId] = webOutcome.canteenMenu
                }
                webOutcome.billing?.let { wb ->
                    if (wb.balanceRub != null) {
                        bestBalance = wb.balanceRub
                        anySuccess = true
                    }
                    txAccum += wb.transactions
                    discoveredClientIds += wb.discoveredClientIds
                    discoveredContractIds += wb.discoveredContractIds
                    wb.discoveredContractIds.forEach { cid ->
                        if (cid != guid) contractIdByStudentId.putIfAbsent(profileId, cid)
                    }
                    wb.discoveredClientIds.firstOrNull()?.let { clId ->
                        discoveredClientIdByStudentId.putIfAbsent(profileId, clId)
                    }
                }
                webDiag = webOutcome.diagnostic
            }
        }

        resolvedClientId?.let { discoveredClientIdByStudentId.putIfAbsent(profileId, it) }
        discoveredClientIds.firstOrNull()?.let { discoveredClientIdByStudentId.putIfAbsent(profileId, it) }

        val diag = if (bestBalance == null) {
            val topTrace = synchronized(trace) { trace.distinct().take(3).joinToString(", ") }
            listOfNotNull(
                webDiag,
                topTrace.takeIf { it.isNotBlank() }?.let { "REST: $it" },
            ).joinToString(" • ").ifBlank { "Баланс Москвёнка недоступен" }
        } else {
            null
        }

        return if (anySuccess || bestBalance != null) {
            RemoteResult.Success(
                MeshJsonParser.ParsedBilling(
                    balanceRub = bestBalance,
                    transactions = txAccum.distinctBy { it.id },
                    discoveredClientIds = discoveredClientIds.toList(),
                    discoveredContractIds = discoveredContractIds.toList(),
                    diagnosticNote = diag,
                ),
            )
        } else {
            RemoteResult.Failure(diag ?: "Данные Москвёнка недоступны")
        }
    }

    private val discoveredClientIdByStudentId = ConcurrentHashMap<String, String>()
    private val cachedWebMenusByProfileId = ConcurrentHashMap<String, List<MealItemUi>>()

    suspend fun fetchMeals(
        profileId: String,
        dateIso: String,
    ): RemoteResult<List<MealItemUi>> = fetchMealsWeek(profileId, listOf(dateIso))

    suspend fun fetchMealsWeek(
        profileId: String,
        weekDates: List<String>,
    ): RemoteResult<List<MealItemUi>> {
        ensureAccountContext()
        val dates = weekDates.ifEmpty { listOf(DateUtil.todayIso()) }
        val fromIso = dates.first()
        val toIso = dates.last()
        val guid = contingentGuidByStudentId[profileId]
        val realContractId = contractIdByStudentId[profileId]?.takeIf { it.isNotBlank() && it != guid }
        val realClientId = discoveredClientIdByStudentId[profileId]?.takeIf { it.isNotBlank() }

        data class MealProbe(
            val baseUrl: String,
            val path: String,
            val subsystem: String?,
            val query: Map<String, String>,
            val fallbackDateIso: String,
        )

        val rangeQuery = buildMap {
            put("student_id", profileId)
            if (!guid.isNullOrBlank()) put("person_id", guid)
            if (!realContractId.isNullOrBlank()) put("contract_id", realContractId)
            if (!realClientId.isNullOrBlank()) put("client_id", realClientId)
            put("from", fromIso)
            put("to", toIso)
        }
        val datesListQuery = buildMap {
            put("student_id", profileId)
            if (!guid.isNullOrBlank()) put("person_id", guid)
            if (!realContractId.isNullOrBlank()) put("contract_id", realContractId)
            put("dates", dates.joinToString(","))
        }

        val rangeProbes = buildList {
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_WEB, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, rangeQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_WEB, MeshApiConfig.SUBSYSTEM_WEB, datesListQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, datesListQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MENU_WEB, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MENU_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, rangeQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MENU_V1, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery, fromIso))
            add(MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MENU_V2, MeshApiConfig.SUBSYSTEM_MOBILE, rangeQuery, fromIso))
            add(MealProbe(MeshApiConfig.DNEVNIK_BASE_URL, MeshApiConfig.PATH_MEALS_MENU_V1, MeshApiConfig.SUBSYSTEM_DNEVNIK, rangeQuery, fromIso))
            if (!realClientId.isNullOrBlank()) {
                val clientRange = mapOf("from" to fromIso, "to" to toIso)
                add(MealProbe(MeshApiConfig.BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$realClientId/menu", MeshApiConfig.SUBSYSTEM_WEB, clientRange, fromIso))
                add(MealProbe(MeshApiConfig.DNEVNIK_BASE_URL, "${MeshApiConfig.PATH_MEALS_CLIENTS_V1}/$realClientId/menu", MeshApiConfig.SUBSYSTEM_DNEVNIK, clientRange, fromIso))
            }
        }

        val collected = ArrayList<MealItemUi>()
        var anyOk = false
        var lastErr: String? = null

        suspend fun runMealBatch(probes: List<MealProbe>) {
            for (batch in probes.chunked(5)) {
                val results = coroutineScope {
                    batch.map { probe ->
                        async { probe to executeGet(probe.path, probe.subsystem, probe.query, probe.baseUrl) }
                    }.awaitAll()
                }
                results.forEach { (probe, res) ->
                    when (res) {
                        is RemoteResult.Success -> {
                            anyOk = true
                            val parsed = MeshJsonParser.parseMeals(res.data, fallbackDateIso = probe.fallbackDateIso)
                            if (parsed.isNotEmpty()) {
                                collected += parsed
                            }
                        }
                        is RemoteResult.Failure -> lastErr = res.message
                        else -> Unit
                    }
                }
            }
        }

        runMealBatch(rangeProbes)

        // If week-range endpoints didn't populate per-day items across days, query each school day (Mon..Sat)
        val distinctDaysCount = collected.mapNotNull { it.dateIso.takeIf(String::isNotBlank) }.distinct().size
        if (distinctDaysCount < 2) {
            val schoolDays = dates.take(6)
            val perDayProbes = schoolDays.flatMap { dayIso ->
                val dayQuery = buildMap {
                    put("student_id", profileId)
                    if (!guid.isNullOrBlank()) put("person_id", guid)
                    if (!realContractId.isNullOrBlank()) put("contract_id", realContractId)
                    if (!realClientId.isNullOrBlank()) put("client_id", realClientId)
                    put("date", dayIso)
                }
                listOf(
                    MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_WEB, MeshApiConfig.SUBSYSTEM_WEB, dayQuery, dayIso),
                    MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, dayQuery, dayIso),
                    MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MEALS_MENU_V1, MeshApiConfig.SUBSYSTEM_WEB, dayQuery, dayIso),
                    MealProbe(MeshApiConfig.BASE_URL, MeshApiConfig.PATH_MENU_WEB, MeshApiConfig.SUBSYSTEM_WEB, dayQuery, dayIso),
                )
            }
            runMealBatch(perDayProbes)
        }

        if (collected.isEmpty()) {
            cachedWebMenusByProfileId[profileId]?.takeIf { it.isNotEmpty() }?.let { webMeals ->
                collected += webMeals
                anyOk = true
            }
        }

        val finalList = collected.distinctBy { "${it.dateIso}|${it.category}|${it.title}|${it.priceRub}" }
        return if (anyOk || finalList.isNotEmpty()) {
            RemoteResult.Success(finalList)
        } else {
            RemoteResult.Failure(lastErr ?: "Меню питания недоступно")
        }
    }

    suspend fun fetchNotifications(
        profileId: String,
        dateIso: String,
    ): RemoteResult<List<SchoolEventUi>> {
        val idQuery = mapOf("student_id" to profileId)
        val personId = contingentGuidByStudentId[profileId] ?: profileId
        val calQuery = mapOf(
            "person_ids" to personId,
            "begin_date" to DateUtil.addDays(dateIso, -7),
            "end_date" to DateUtil.addDays(dateIso, 7),
        )
        val candidates = listOf(
            Triple(MeshApiConfig.PATH_NOTIFICATIONS_WEB, MeshApiConfig.SUBSYSTEM_WEB, idQuery),
            Triple(MeshApiConfig.PATH_NOTIFICATIONS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, idQuery),
            Triple(MeshApiConfig.PATH_EVENT_CALENDAR, MeshApiConfig.SUBSYSTEM_WEB, calQuery),
        )
        var anyOk = false
        var lastErr: String? = null
        for ((path, sub, q) in candidates) {
            when (val res = executeGet(path, sub, q)) {
                is RemoteResult.Success -> {
                    anyOk = true
                    val parsed = MeshJsonParser.parseNotifications(res.data)
                    if (parsed.isNotEmpty()) return RemoteResult.Success(parsed)
                }
                is RemoteResult.Failure -> lastErr = res.message
                else -> Unit
            }
        }
        return if (anyOk) {
            RemoteResult.Success(emptyList())
        } else {
            RemoteResult.Failure(lastErr ?: "События недоступны")
        }
    }

    suspend fun fetchCampusSnapshot(
        profileId: String,
        anchorDateIso: String,
    ): CampusSnapshot = coroutineScope {
        ensureAccountContext()
        val visitsFrom = DateUtil.addDays(anchorDateIso, -14)
        val billingFrom = DateUtil.addDays(anchorDateIso, -30)
        val weekDates = DateUtil.weekDatesAround(anchorDateIso)

        val visitsDef = async { fetchVisits(profileId, visitsFrom, anchorDateIso) }
        val billingDef = async { fetchBilling(profileId, billingFrom, anchorDateIso) }
        val eventsDef = async { fetchNotifications(profileId, anchorDateIso) }

        val visitsRes = visitsDef.await()
        val billingRes = billingDef.await()
        // Run meals after billing finishes so any discovered contractId/clientId/webMenu is available
        val mealsRes = fetchMealsWeek(profileId, weekDates)
        val eventsRes = eventsDef.await()

        val billingSuccess = billingRes as? RemoteResult.Success
        val errors = listOfNotNull(
            (visitsRes as? RemoteResult.Failure)?.let { "Посещаемость: ${it.message}" },
            when {
                billingRes is RemoteResult.Failure -> "Москвёнок: ${billingRes.message}"
                billingSuccess?.data?.balanceRub == null && billingSuccess?.data?.diagnosticNote != null ->
                    "Москвёнок: ${billingSuccess.data.diagnosticNote}"
                else -> null
            },
            (mealsRes as? RemoteResult.Failure)?.let { "Меню: ${it.message}" },
            (eventsRes as? RemoteResult.Failure)?.let { "События: ${it.message}" },
        )

        CampusSnapshot(
            balanceRub = billingSuccess?.data?.balanceRub,
            attendance = (visitsRes as? RemoteResult.Success)?.data.orEmpty(),
            transactions = billingSuccess?.data?.transactions.orEmpty(),
            canteenMenu = (mealsRes as? RemoteResult.Success)?.data.orEmpty(),
            events = (eventsRes as? RemoteResult.Success)?.data.orEmpty(),
            statusNote = errors.takeIf { it.isNotEmpty() }?.joinToString(" • "),
        )
    }

    private suspend fun executeWithFallback(
        attempts: List<Triple<String, String, Map<String, String>>>,
    ): RemoteResult<String> {
        var lastResult: RemoteResult<String>? = null
        for ((path, subsystem, query) in attempts) {
            when (val res = executeGet(path, subsystem, query)) {
                is RemoteResult.Success -> return res
                is RemoteResult.Unauthorized -> if (lastResult == null) lastResult = res
                else -> lastResult = res
            }
        }
        return lastResult ?: RemoteResult.Failure("Запрос не выполнен")
    }

    private suspend fun executeGet(
        path: String,
        subsystem: String?,
        queryParams: Map<String, String>,
        baseUrl: String = MeshApiConfig.BASE_URL,
    ): RemoteResult<String> {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
        val cookies = cookieProvider()?.takeIf { it.isNotBlank() }
        if (token == null && cookies == null) {
            return RemoteResult.Unauthorized
        }

        val builder = (baseUrl + path).toHttpUrlOrNull()?.newBuilder()
            ?: return RemoteResult.Failure("Некорректный URL: $path")
        queryParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }

        val requestBuilder = Request.Builder()
            .url(builder.build())
            .header(MeshApiConfig.HEADER_ACCEPT, "application/json")
            .header("X-Mes-Role", cachedAccountRole)
            .header("Origin", baseUrl)
            .header("Referer", "$baseUrl/")
            .get()

        if (!subsystem.isNullOrBlank()) {
            requestBuilder.header(MeshApiConfig.HEADER_MES_SUBSYSTEM, subsystem)
            if (subsystem == MeshApiConfig.SUBSYSTEM_MOBILE) {
                requestBuilder.header("client-type", "diary-mobile")
            }
        }

        if (token != null) {
            requestBuilder.header(MeshApiConfig.HEADER_AUTH_TOKEN, token)
            requestBuilder.header(MeshApiConfig.HEADER_AUTHORIZATION, "Bearer $token")
        }
        cachedAccountProfileId?.let { pid ->
            requestBuilder.header(MeshApiConfig.HEADER_PROFILE_ID, pid)
        }
        if (baseUrl == MeshApiConfig.BASE_URL) {
            if (cookies != null) {
                requestBuilder.header(MeshApiConfig.HEADER_COOKIE, cookies)
            } else if (token != null) {
                requestBuilder.header(MeshApiConfig.HEADER_COOKIE, "aupd_token=$token")
            }
        } else if (token != null) {
            requestBuilder.header(MeshApiConfig.HEADER_COOKIE, "aupd_token=$token")
        }

        return executeWithBackoff(requestBuilder.build())
    }

    private suspend fun executeWithBackoff(request: Request): RemoteResult<String> {
        var backoffMs = MeshApiConfig.INITIAL_BACKOFF_MS
        var lastError: Throwable? = null

        repeat(MeshApiConfig.MAX_RETRY_ATTEMPTS) { attempt ->
            try {
                val (code, body) = client.newCall(request).awaitString()
                return when {
                    code in 200..299 -> RemoteResult.Success(body)
                    code == 401 || code == 403 -> RemoteResult.Unauthorized
                    code in 500..599 && attempt < MeshApiConfig.MAX_RETRY_ATTEMPTS - 1 -> {
                        delay(backoffMs)
                        backoffMs *= 2
                        return@repeat
                    }
                    else -> RemoteResult.Failure("HTTP $code (${request.url.encodedPath})")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                lastError = io
                if (attempt < MeshApiConfig.MAX_RETRY_ATTEMPTS - 1) {
                    delay(backoffMs)
                    backoffMs *= 2
                }
            } catch (e: Exception) {
                return RemoteResult.Failure("Ошибка: ${e.message}", e)
            }
        }
        return RemoteResult.Failure("Нет связи с school.mos.ru: ${lastError?.message ?: "сеть"}", lastError)
    }

    private suspend fun Call.awaitString(): Pair<Int, String> =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { cancel() }
            enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isCancelled) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val text = res.body?.string().orEmpty()
                        if (!cont.isCancelled) cont.resume(res.code to text)
                    }
                }
            })
        }
}
