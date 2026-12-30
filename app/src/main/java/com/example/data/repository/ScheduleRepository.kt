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
) {
    private val bootstrapMutex = Mutex()

    fun observeActiveProfile(): Flow<ProfileEntity?> = dao.observeActiveProfile()

    suspend fun getActiveProfileIdOrDefault(): String =
        dao.getActiveProfileOnce()?.id ?: PLACEHOLDER_PROFILE_ID

    fun observeProfiles(): Flow<List<ProfileEntity>> = dao.observeProfiles()

    suspend fun switchProfile(profileId: String, anchorDateIso: String = DateUtil.todayIso()) {
        dao.switchActiveProfile(profileId)
        refreshDay(profileId, anchorDateIso, force = true)
    }

    suspend fun getLocalHomeworkOverrides(profileId: String) = dao.getLocalHomeworkOverrides(profileId)

    fun observeBellSlots(): Flow<List<BellSlotEntity>> = dao.observeBellSlots()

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
        // Clean up any legacy unscoped lessons that could cause identical days
        dao.purgeUnscopedLegacyLessons()
        if (currentPrefs.hasAuthToken) {
            val active = dao.getActiveProfileOnce()
            if (active == null || active.id == PLACEHOLDER_PROFILE_ID || active.id.startsWith("student_")) {
                syncRealAccountBootstrap(anchorDateIso)
            } else {
                recalculateAndSaveAverage(active.id)
            }
        }
    }

    suspend fun prepareRealAccountSession() {
        dao.clearAllLocalData()
        dao.upsertBellSlots(BellScheduleDefaults.standardSlots())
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
     * Loads real profile(s), current week schedule, homeworks, grades, and Moskvenok balance from school.mos.ru.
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

                        val weekDates = DateUtil.weekDatesAround(anchorDateIso)
                        val fromIso = weekDates.first()
                        val toIso = weekDates.last()
                        val now = System.currentTimeMillis()

                        // Fetch grades for the past 90 days so Grades Analytics is immediately populated
                        val gradesFromIso = DateUtil.addDays(anchorDateIso, -90)
                        val hwResult = remote.fetchHomeworks(activeId, fromIso, toIso)
                        val gradesResult = remote.fetchGrades(activeId, gradesFromIso, toIso)

                        val hwList = (hwResult as? RemoteResult.Success)?.data.orEmpty()
                        val gradesList = (gradesResult as? RemoteResult.Success)?.data.orEmpty()
                        val hwByDate = hwList.groupBy { it.lessonDateIso }
                        val gradesByDate = gradesList.groupBy { it.dateIso }

                        if (gradesList.isNotEmpty()) {
                            dao.upsertGrades(gradesList)
                        }

                        var anyScheduleSuccess = false
                        var lastFailure: String? = null
                        weekDates.forEach { dayIso ->
                            when (val schedRes = remote.fetchDaySchedule(activeId, dayIso)) {
                                is RemoteResult.Success -> {
                                    anyScheduleSuccess = true
                                    val mergedHw = (schedRes.data.inlineHomeworks + hwByDate[dayIso].orEmpty())
                                        .distinctBy { it.id }
                                    val mergedGrades = (schedRes.data.inlineGrades + gradesByDate[dayIso].orEmpty())
                                        .distinctBy { it.id }
                                    dao.applyDayDiff(
                                        profileId = activeId,
                                        dateIso = dayIso,
                                        incomingLessons = schedRes.data.lessons,
                                        incomingHomeworks = mergedHw,
                                        incomingGrades = mergedGrades,
                                        syncedAtEpochMs = now,
                                        source = "REMOTE",
                                    )
                                }
                                is RemoteResult.Failure -> lastFailure = schedRes.message
                                RemoteResult.Unauthorized -> lastFailure = "Сессия истекла — войдите снова"
                                RemoteResult.NotConfigured -> lastFailure = "API не настроен"
                            }
                        }

                        recalculateAndSaveAverage(activeId)

                        // Also fetch Moskvenok balance & update profile immediately
                        val billing = remote.fetchBilling(
                            profileId = activeId,
                            fromIso = DateUtil.addDays(anchorDateIso, -30),
                            toIso = anchorDateIso,
                        )
                        if (billing is RemoteResult.Success && billing.data.balanceRub != null) {
                            dao.updateProfileBalance(activeId, billing.data.balanceRub)
                        }

                        if (anyScheduleSuccess || hwList.isNotEmpty() || gradesList.isNotEmpty()) {
                            SyncOutcome.Updated("REMOTE")
                        } else {
                            SyncOutcome.OfflineFallback(lastFailure ?: "Данные за неделю пока не получены")
                        }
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
     * Loads real Moskvenok balance & transactions, canteen menu, visits, and notifications.
     */
    suspend fun fetchCampusData(
        profileId: String,
        anchorDateIso: String = DateUtil.todayIso(),
    ): CampusSnapshot {
        if (profileId.isBlank() || profileId == PLACEHOLDER_PROFILE_ID) {
            return CampusSnapshot(statusNote = "Сначала дождитесь загрузки профиля МЭШ")
        }
        val snapshot = remote.fetchCampusSnapshot(profileId, anchorDateIso)
        if (snapshot.balanceRub != null) {
            dao.updateProfileBalance(profileId, snapshot.balanceRub)
        }
        return snapshot
    }

    suspend fun clearAllLocalData() {
        dao.clearAllLocalData()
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
        private const val STALE_WINDOW_MS = 5 * 60 * 1000L
    }
}
