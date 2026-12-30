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
) {

    @Volatile
    private var cachedAccountProfileId: String? = null

    @Volatile
    private var cachedAccountRole: String = "student"

    private val contingentGuidByStudentId = ConcurrentHashMap<String, String>()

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
                val ctx = MeshJsonParser.extractAccountContext(result.data)
                cachedAccountProfileId = ctx.accountProfileId
                cachedAccountRole = ctx.role
                contingentGuidByStudentId.putAll(ctx.contingentGuidByStudentId)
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
        val rangeQuery = mapOf(
            "student_id" to profileId,
            "from" to fromIso,
            "to" to toIso,
        )
        val idOnlyQuery = mapOf("student_id" to profileId)

        var bestBalance: Int? = null
        val txAccum = ArrayList<MoskvenokTxUi>()
        var anySuccess = false
        var lastErr: String? = null

        val daysRes = executeWithFallback(
            listOf(
                Triple(MeshApiConfig.PATH_DAYS_BALANCE_INFO, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery),
                Triple(MeshApiConfig.PATH_DAYS_BALANCE_INFO_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, rangeQuery),
                Triple(MeshApiConfig.PATH_MEAL_ORDERS, MeshApiConfig.SUBSYSTEM_WEB, mapOf("student_id" to profileId, "date" to toIso)),
            ),
        )
        if (daysRes is RemoteResult.Success) {
            anySuccess = true
            val parsed = MeshJsonParser.parseBilling(daysRes.data, assumeKopecks = true)
            if (parsed.balanceRub != null) bestBalance = parsed.balanceRub
            txAccum += parsed.transactions
        } else if (daysRes is RemoteResult.Failure) {
            lastErr = daysRes.message
        }

        if (bestBalance == null) {
            val balRes = executeWithFallback(
                listOf(
                    Triple(MeshApiConfig.PATH_BILLING_BALANCE, MeshApiConfig.SUBSYSTEM_WEB, idOnlyQuery),
                    Triple(MeshApiConfig.PATH_BILLING_BALANCE_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, idOnlyQuery),
                ),
            )
            if (balRes is RemoteResult.Success) {
                anySuccess = true
                val parsed = MeshJsonParser.parseBilling(balRes.data, assumeKopecks = true)
                if (parsed.balanceRub != null) bestBalance = parsed.balanceRub
                txAccum += parsed.transactions
            } else if (balRes is RemoteResult.Failure) {
                lastErr = balRes.message
            }
        }

        if (txAccum.isEmpty()) {
            val opsRes = executeWithFallback(
                listOf(
                    Triple(MeshApiConfig.PATH_BILLING_OPERATIONS, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery),
                    Triple(MeshApiConfig.PATH_BILLING_OPERATIONS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, rangeQuery),
                    Triple(MeshApiConfig.PATH_BILLING_TRANSACTIONS, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery),
                ),
            )
            if (opsRes is RemoteResult.Success) {
                anySuccess = true
                val parsed = MeshJsonParser.parseBilling(opsRes.data, assumeKopecks = true)
                if (bestBalance == null && parsed.balanceRub != null) bestBalance = parsed.balanceRub
                txAccum += parsed.transactions
            } else if (opsRes is RemoteResult.Failure) {
                lastErr = opsRes.message
            }
        }

        return if (anySuccess) {
            RemoteResult.Success(MeshJsonParser.ParsedBilling(bestBalance, txAccum.distinctBy { it.id }))
        } else {
            RemoteResult.Failure(lastErr ?: "Данные Москвёнка недоступны")
        }
    }

    suspend fun fetchMeals(
        profileId: String,
        dateIso: String,
    ): RemoteResult<List<MealItemUi>> {
        val dateQuery = mapOf("student_id" to profileId, "date" to dateIso)
        val rangeQuery = mapOf("student_id" to profileId, "from" to dateIso, "to" to dateIso)
        val candidates = listOf(
            Triple(MeshApiConfig.PATH_MEALS_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, dateQuery),
            Triple(MeshApiConfig.PATH_MEALS_WEB, MeshApiConfig.SUBSYSTEM_WEB, dateQuery),
            Triple(MeshApiConfig.PATH_MENU_MOBILE, MeshApiConfig.SUBSYSTEM_MOBILE, dateQuery),
            Triple(MeshApiConfig.PATH_MENU_WEB, MeshApiConfig.SUBSYSTEM_WEB, dateQuery),
            Triple(MeshApiConfig.PATH_MEALS_WEB, MeshApiConfig.SUBSYSTEM_WEB, rangeQuery),
        )
        var anyOk = false
        var lastErr: String? = null
        for ((path, sub, q) in candidates) {
            when (val res = executeGet(path, sub, q)) {
                is RemoteResult.Success -> {
                    anyOk = true
                    val parsed = MeshJsonParser.parseMeals(res.data)
                    if (parsed.isNotEmpty()) return RemoteResult.Success(parsed)
                }
                is RemoteResult.Failure -> lastErr = res.message
                else -> Unit
            }
        }
        return if (anyOk) {
            RemoteResult.Success(emptyList())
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

        val visitsDef = async { fetchVisits(profileId, visitsFrom, anchorDateIso) }
        val billingDef = async { fetchBilling(profileId, billingFrom, anchorDateIso) }
        val mealsDef = async { fetchMeals(profileId, anchorDateIso) }
        val eventsDef = async { fetchNotifications(profileId, anchorDateIso) }

        val visitsRes = visitsDef.await()
        val billingRes = billingDef.await()
        val mealsRes = mealsDef.await()
        val eventsRes = eventsDef.await()

        val errors = listOfNotNull(
            (visitsRes as? RemoteResult.Failure)?.let { "Посещаемость: ${it.message}" },
            (billingRes as? RemoteResult.Failure)?.let { "Москвёнок: ${it.message}" },
            (mealsRes as? RemoteResult.Failure)?.let { "Меню: ${it.message}" },
            (eventsRes as? RemoteResult.Failure)?.let { "События: ${it.message}" },
        )

        CampusSnapshot(
            balanceRub = (billingRes as? RemoteResult.Success)?.data?.balanceRub,
            attendance = (visitsRes as? RemoteResult.Success)?.data.orEmpty(),
            transactions = (billingRes as? RemoteResult.Success)?.data?.transactions.orEmpty(),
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
        subsystem: String,
        queryParams: Map<String, String>,
    ): RemoteResult<String> {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
        val cookies = cookieProvider()?.takeIf { it.isNotBlank() }
        if (token == null && cookies == null) {
            return RemoteResult.Unauthorized
        }

        val builder = (MeshApiConfig.BASE_URL + path).toHttpUrlOrNull()?.newBuilder()
            ?: return RemoteResult.Failure("Некорректный URL: $path")
        queryParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }

        val requestBuilder = Request.Builder()
            .url(builder.build())
            .header(MeshApiConfig.HEADER_ACCEPT, "application/json")
            .header(MeshApiConfig.HEADER_MES_SUBSYSTEM, subsystem)
            .header("X-Mes-Role", cachedAccountRole)
            .get()

        if (token != null) {
            requestBuilder.header(MeshApiConfig.HEADER_AUTH_TOKEN, token)
            requestBuilder.header(MeshApiConfig.HEADER_AUTHORIZATION, "Bearer $token")
        }
        cachedAccountProfileId?.let { pid ->
            requestBuilder.header(MeshApiConfig.HEADER_PROFILE_ID, pid)
        }
        if (cookies != null) {
            requestBuilder.header(MeshApiConfig.HEADER_COOKIE, cookies)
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
