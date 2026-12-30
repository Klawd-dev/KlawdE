package com.example.data.repository

import com.example.core.time.DateUtil
import com.example.data.local.AppPreferences
import com.example.data.local.BellScheduleDefaults
import com.example.data.local.BellSlotEntity
import com.example.data.local.CampusSnapshot
import com.example.data.local.MeshDao
import com.example.data.local.ProfileEntity
import com.example.data.local.SyncMetaEntity
import com.example.data.remote.MeshRemoteDataSource
import com.example.data.remote.RemoteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DayScheduleSnapshot(
    val profile: ProfileEntity?,
    val dateIso: String,
    val lessons: List<com.example.data.local.LessonEntity>,
    val homeworks: List<com.example.data.local.HomeworkEntity>,
    val grades: List<com.example.data.local.GradeEntity>,
    val syncMeta: SyncMetaEntity?,
)

sealed interface SyncOutcome {
    data class Updated(val source: String) : SyncOutcome
    data class OfflineFallback(val reason: String) : SyncOutcome
    data object SkippedFresh : SyncOutcome
}

class ScheduleRepository(
    private val dao: MeshDao,
    private val remote: MeshRemoteDataSource,
    private val prefs: AppPreferences,
    private val onDataChanged: suspend () -> Unit = {},
) {
    private val bootstrapMutex = Mutex()
    private val campusCache = kotlinx.coroutines.flow.MutableStateFlow<Map<String, CampusSnapshot>>(emptyMap())

    fun observeActiveProfile(): Flow<ProfileEntity?> = dao.observeActiveProfile()

    suspend fun getActiveProfileIdOrDefault(): String =
        dao.getActiveProfileOnce()?.id ?: PLACEHOLDER_PROFILE_ID

    fun observeProfiles(): Flow<List<ProfileEntity>> = dao.observeProfiles()

    suspend fun switchProfile(profileId: String, anchorDateIso: String = DateUtil.todayIso()) {
        dao.switchActiveProfile(profileId)
        refreshWeek(profileId, anchorDateIso, force = true)
    }

    suspend fun getLocalHomeworkOverrides(profileId: String) = dao.getLocalHomeworkOverrides(profileId)

    fun observeBellSlots(): Flow<List<BellSlotEntity>> = dao.observeBellSlots()

    fun observeBillingSynced(profileId: String): Flow<Boolean> =
        dao.observeSyncMeta("billing:$profileId").map { it != null }

    fun observeCampusSnapshot(profileId: String): Flow<CampusSnapshot> =
        campusCache.map { it[profileId] ?: CampusSnapshot() }

    suspend fun getAuthCredentials(): Pair<String?, String?> =
        prefs.getDecryptedToken() to prefs.getDecryptedCookies()

    fun observeDaySchedule(profileId: String, dateIso: String): Flow<DayScheduleSnapshot> {
        return combine(
            dao.observeActiveProfile(),
            dao.observeLessonsForDate(profileId, dateIso),
            dao.observeHomeworksForDate(profileId, dateIso),
            dao.observeGradesForDate(profileId, dateIso),
            dao.observeSyncMeta("schedule:$profileId:$dateIso"),
        ) { profile, lessons, homeworks, grades, syncMeta ->
            DayScheduleSnapshot(
                profile = profile,
                dateIso = dateIso,
                lessons = lessons,
                homeworks = homeworks,
                grades = grades,
                syncMeta = syncMeta,
            )
        }
    }

    suspend fun ensureSeededForColdStart(anchorDateIso: String = DateUtil.todayIso()) {
        val currentPrefs = prefs.preferences.first()
        dao.upsertBellSlots(BellScheduleDefaults.standardSlots())
        dao.purgeUnscopedLegacyLessons()

        if (!currentPrefs.hasAuthToken) return

        val active = dao.getActiveProfileOnce()
        if (active == null || active.id == PLACEHOLDER_PROFILE_ID || active.id.startsWith("student_")) {
            syncRealAccountBootstrap(anchorDateIso)
            return
        }

        // One-time auto-refresh after upgrading schedule parser to v3 (fixes old cached duplicate days)
        val migrationMarker = dao.getSyncMetaOnce(SCHEDULE_SCHEMA_KEY)
        if (migrationMarker == null) {
            dao.clearLessons()
            dao.upsertSyncMeta(
                SyncMetaEntity(
                    key = SCHEDULE_SCHEMA_KEY,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    source = "SCHEMA_V3",
                ),
            )
            refreshWeek(active.id, anchorDateIso, force = true)
        } else {
            recalculateAndSaveAverage(active.id)
        }
    }

    suspend fun prepareRealAccountSession() {
        dao.clearAllLocalData()
        dao.upsertBellSlots(BellScheduleDefaults.standardSlots())
        dao.upsertSyncMeta(
            SyncMetaEntity(
                key = SCHEDULE_SCHEMA_KEY,
                lastSyncedEpochMs = System.currentTimeMillis(),
                source = "SCHEMA_V3",
            ),
        )
        dao.upsertProfiles(
            listOf(
                ProfileEntity(
                    id = PLACEHOLDER_PROFILE_ID,
                    fullName = "Загрузка профиля…",
                    shortName = "МЭШ",
                    className = "Синхронизация",
                    schoolName = "school.mos.ru",
                    role = "STUDENT",
                    isActive = true,
                    moskvenokBalanceRub = 0,
                    averageGrade = 0f,
                ),
            ),
        )
        syncRealAccountBootstrap()
    }

    /**
     * Loads real profile(s), current week schedule (via eventcalendar or singular `date=` per day),
     * homeworks, grades, and Moskvenok balance from school.mos.ru.
     */
    suspend fun syncRealAccountBootstrap(anchorDateIso: String = DateUtil.todayIso()): SyncOutcome {
        return bootstrapMutex.withLock {
            try {
                dao.purgeUnscopedLegacyLessons()
                when (val profileRes = remote.fetchProfiles()) {
                    is RemoteResult.Success -> {
                        val realProfiles = profileRes.data
                        dao.clearProfiles()
                        dao.upsertProfiles(realProfiles)
                        val activeId = realProfiles.firstOrNull { it.isActive }?.id ?: realProfiles.first().id

                        val outcome = refreshWeek(activeId, anchorDateIso, force = true)

                        // Fetch Moskvenok balance immediately
                        val billing = remote.fetchBilling(
                            profileId = activeId,
                            fromIso = DateUtil.addDays(anchorDateIso, -30),
                            toIso = anchorDateIso,
                        )
                        if (billing is RemoteResult.Success && billing.data.balanceRub != null) {
                            markBillingSynced(activeId, billing.data.balanceRub)
                        }
                        runCatching { onDataChanged() }

                        outcome
                    }
                    RemoteResult.Unauthorized -> SyncOutcome.OfflineFallback("Сессия МЭШ недействительна (401/403) — войдите заново")
                    RemoteResult.NotConfigured -> SyncOutcome.OfflineFallback("Маршруты МЭШ не заданы")
                    is RemoteResult.Failure -> SyncOutcome.OfflineFallback("Ошибка профиля: ${profileRes.message}")
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    /**
     * Refreshes an entire 7-day week around [anchorDateIso], preferring a single eventcalendar week query
     * and falling back cleanly to per-day singular `date=YYYY-MM-DD` requests with strict date validation.
     */
    suspend fun refreshWeek(
        profileId: String,
        anchorDateIso: String,
        force: Boolean = true,
    ): SyncOutcome {
        val active = dao.getActiveProfileOnce()
        if (active == null || active.id == PLACEHOLDER_PROFILE_ID || active.id.startsWith("student_")) {
            return syncRealAccountBootstrap(anchorDateIso)
        }
        val realId = active.id
        val weekDates = DateUtil.weekDatesAround(anchorDateIso)
        val fromIso = weekDates.first()
        val toIso = weekDates.last()
        val now = System.currentTimeMillis()

        return try {
            val gradesFromIso = DateUtil.addDays(anchorDateIso, -90)
            val hwResult = remote.fetchHomeworks(realId, fromIso, toIso)
            val gradesResult = remote.fetchGrades(realId, gradesFromIso, toIso)

            val hwList = (hwResult as? RemoteResult.Success)?.data.orEmpty()
            val gradesList = (gradesResult as? RemoteResult.Success)?.data.orEmpty()
            val hwByDate = hwList.groupBy { it.lessonDateIso }
            val gradesByDate = gradesList.groupBy { it.dateIso }

            if (gradesList.isNotEmpty()) {
                dao.upsertGrades(gradesList)
            }

            // Try fast single-request week timetable via eventcalendar/v1/api/events
            val eventCalWeek = remote.fetchWeekScheduleViaEventCalendar(realId, weekDates)

            var anyScheduleSuccess = false
            var lastFailure: String? = null

            weekDates.forEach { dayIso ->
                val daySchedRes = if (eventCalWeek.isNotEmpty()) {
                    RemoteResult.Success(
                        eventCalWeek[dayIso] ?: com.example.data.remote.MeshJsonParser.ParsedDaySchedule(
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            dayIso,
                        ),
                    )
                } else {
                    remote.fetchDaySchedule(realId, dayIso)
                }

                when (daySchedRes) {
                    is RemoteResult.Success -> {
                        anyScheduleSuccess = true
                        val mergedHw = (daySchedRes.data.inlineHomeworks + hwByDate[dayIso].orEmpty())
                            .distinctBy { it.id }
                        val mergedGrades = (daySchedRes.data.inlineGrades + gradesByDate[dayIso].orEmpty())
                            .distinctBy { it.id }
                        dao.applyDayDiff(
                            profileId = realId,
                            dateIso = dayIso,
                            incomingLessons = daySchedRes.data.lessons,
                            incomingHomeworks = mergedHw,
                            incomingGrades = mergedGrades,
                            syncedAtEpochMs = now,
                            source = if (eventCalWeek.isNotEmpty()) "EVENT_CALENDAR" else "REMOTE",
                        )
                    }
                    is RemoteResult.Failure -> lastFailure = daySchedRes.message
                    RemoteResult.Unauthorized -> lastFailure = "Сессия истекла — войдите снова"
                    RemoteResult.NotConfigured -> lastFailure = "API не настроен"
                }
            }

            recalculateAndSaveAverage(realId)

            val billingRes = remote.fetchBilling(
                profileId = realId,
                fromIso = DateUtil.addDays(anchorDateIso, -30),
                toIso = anchorDateIso,
            )
            if (billingRes is RemoteResult.Success && billingRes.data.balanceRub != null) {
                markBillingSynced(realId, billingRes.data.balanceRub)
            }

            if (anyScheduleSuccess || hwList.isNotEmpty() || gradesList.isNotEmpty()) {
                runCatching { onDataChanged() }
                SyncOutcome.Updated(if (eventCalWeek.isNotEmpty()) "EVENT_CALENDAR" else "REMOTE")
            } else {
                SyncOutcome.OfflineFallback(lastFailure ?: "Данные за неделю не получены")
            }
        } catch (ce: CancellationException) {
            throw ce
        }
    }

    suspend fun fetchCampusData(
        profileId: String,
        anchorDateIso: String = DateUtil.todayIso(),
    ): CampusSnapshot {
        if (profileId.isBlank() || profileId == PLACEHOLDER_PROFILE_ID) {
            return CampusSnapshot(statusNote = "Сначала дождитесь загрузки профиля МЭШ")
        }
        val prev = campusCache.value[profileId] ?: CampusSnapshot()
        val fetched = remote.fetchCampusSnapshot(profileId, anchorDateIso)
        val merged = CampusSnapshot(
            balanceRub = fetched.balanceRub ?: prev.balanceRub,
            attendance = fetched.attendance.ifEmpty { prev.attendance },
            transactions = fetched.transactions.ifEmpty { prev.transactions },
            canteenMenu = fetched.canteenMenu.ifEmpty { prev.canteenMenu },
            events = fetched.events.ifEmpty { prev.events },
            statusNote = fetched.statusNote,
        )
        campusCache.value = campusCache.value + (profileId to merged)
        if (merged.balanceRub != null) {
            markBillingSynced(profileId, merged.balanceRub)
            runCatching { onDataChanged() }
        }
        return merged
    }

    suspend fun applyLiveWebCapture(
        profileId: String,
        balanceRub: Int?,
        transactions: List<com.example.data.local.MoskvenokTxUi>,
        canteenMenu: List<com.example.data.local.MealItemUi>,
    ) {
        if (profileId.isBlank() || profileId == PLACEHOLDER_PROFILE_ID) return
        val prev = campusCache.value[profileId] ?: CampusSnapshot()
        val merged = prev.copy(
            balanceRub = balanceRub ?: prev.balanceRub,
            transactions = if (transactions.isNotEmpty()) transactions else prev.transactions,
            canteenMenu = if (canteenMenu.isNotEmpty()) canteenMenu else prev.canteenMenu,
            statusNote = if (balanceRub != null && canteenMenu.isNotEmpty()) null else prev.statusNote,
        )
        campusCache.value = campusCache.value + (profileId to merged)
        if (balanceRub != null) {
            markBillingSynced(profileId, balanceRub)
            runCatching { onDataChanged() }
        }
    }

    private suspend fun markBillingSynced(profileId: String, balanceRub: Int) {
        dao.updateProfileBalance(profileId, balanceRub)
        dao.upsertSyncMeta(
            SyncMetaEntity(
                key = "billing:$profileId",
                lastSyncedEpochMs = System.currentTimeMillis(),
                source = "REMOTE",
            ),
        )
    }

    suspend fun clearAllLocalData() {
        campusCache.value = emptyMap()
        dao.clearAllLocalData()
        runCatching { onDataChanged() }
    }

    suspend fun refreshDay(
        profileId: String,
        dateIso: String,
        force: Boolean = false,
    ): SyncOutcome {
        val active = dao.getActiveProfileOnce()
        if (active == null || active.id == PLACEHOLDER_PROFILE_ID || active.id.startsWith("student_")) {
            return syncRealAccountBootstrap(dateIso)
        }

        val realId = active.id
        val meta = dao.getSyncMetaOnce("schedule:$realId:$dateIso")
        val now = System.currentTimeMillis()
        if (!force && meta != null && (now - meta.lastSyncedEpochMs) < STALE_WINDOW_MS) {
            return SyncOutcome.SkippedFresh
        }

        return try {
            val schedRes = remote.fetchDaySchedule(realId, dateIso)
            val hwRes = remote.fetchHomeworks(realId, dateIso, dateIso)
            val grRes = remote.fetchGrades(realId, dateIso, dateIso)

            when (schedRes) {
                is RemoteResult.Success -> {
                    val mergedHw = (schedRes.data.inlineHomeworks + (hwRes as? RemoteResult.Success)?.data.orEmpty())
                        .distinctBy { it.id }
                    val mergedGrades = (schedRes.data.inlineGrades + (grRes as? RemoteResult.Success)?.data.orEmpty())
                        .distinctBy { it.id }
                    dao.applyDayDiff(
                        profileId = realId,
                        dateIso = dateIso,
                        incomingLessons = schedRes.data.lessons,
                        incomingHomeworks = mergedHw,
                        incomingGrades = mergedGrades,
                        syncedAtEpochMs = now,
                        source = "REMOTE",
                    )
                    recalculateAndSaveAverage(realId)
                    runCatching { onDataChanged() }
                    SyncOutcome.Updated("REMOTE")
                }
                RemoteResult.NotConfigured ->
                    SyncOutcome.OfflineFallback("Маршруты МЭШ не заданы — показан кэш")
                RemoteResult.Unauthorized ->
                    SyncOutcome.OfflineFallback("Сессия МЭШ истекла — войдите заново в Профиле")
                is RemoteResult.Failure ->
                    SyncOutcome.OfflineFallback("Не удалось загрузить расписание: ${schedRes.message}")
            }
        } catch (ce: CancellationException) {
            throw ce
        }
    }

    suspend fun toggleHomeworkCompleted(homeworkId: String, done: Boolean) {
        dao.setHomeworkCompleted(homeworkId, done)
        runCatching { onDataChanged() }
    }

    private suspend fun recalculateAndSaveAverage(profileId: String) {
        val allGrades = dao.getAllGradesOnce(profileId)
        if (allGrades.isEmpty()) return
        var sumWeighted = 0f
        var sumWeights = 0f
        allGrades.forEach { g ->
            val w = g.weight.coerceAtLeast(1).toFloat()
            sumWeighted += g.value * w
            sumWeights += w
        }
        if (sumWeights > 0f) {
            dao.updateProfileAverage(profileId, sumWeighted / sumWeights)
        }
    }

    companion object {
        const val PLACEHOLDER_PROFILE_ID = "mesh_real_user"
        private const val SCHEDULE_SCHEMA_KEY = "schema_schedule_v3"
        private const val STALE_WINDOW_MS = 5 * 60 * 1000L
    }
}
