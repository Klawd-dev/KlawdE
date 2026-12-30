package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MeshDao {

    // --- Profiles ---
    @Query("SELECT * FROM profiles ORDER BY isActive DESC, fullName ASC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveProfileOnce(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(profiles: List<ProfileEntity>)

    @Query("UPDATE profiles SET isActive = 0")
    suspend fun clearActiveProfiles()

    @Query("UPDATE profiles SET isActive = 1 WHERE id = :profileId")
    suspend fun markProfileActive(profileId: String)

    @Transaction
    suspend fun switchActiveProfile(profileId: String) {
        clearActiveProfiles()
        markProfileActive(profileId)
    }

    @Query("UPDATE profiles SET moskvenokBalanceRub = :balanceRub WHERE id = :profileId")
    suspend fun updateProfileBalance(profileId: String, balanceRub: Int)

    @Query("UPDATE profiles SET averageGrade = :averageGrade WHERE id = :profileId")
    suspend fun updateProfileAverage(profileId: String, averageGrade: Float)

    @Query("SELECT * FROM grades WHERE profileId = :profileId")
    suspend fun getAllGradesOnce(profileId: String): List<GradeEntity>

    @Query("DELETE FROM lessons WHERE id NOT LIKE dateIso || '_%'")
    suspend fun purgeUnscopedLegacyLessons()

    @Query("SELECT * FROM homeworks WHERE profileId = :profileId AND (isCompletedLocal = 1 OR personalNote != '')")
    suspend fun getLocalHomeworkOverrides(profileId: String): List<HomeworkEntity>

    @Query("DELETE FROM profiles")
    suspend fun clearProfiles()

    @Query("DELETE FROM lessons")
    suspend fun clearLessons()

    @Query("DELETE FROM homeworks")
    suspend fun clearHomeworks()

    @Query("DELETE FROM grades")
    suspend fun clearGrades()

    @Query("DELETE FROM sync_meta")
    suspend fun clearSyncMeta()

    @Transaction
    suspend fun clearAllLocalData() {
        clearLessons()
        clearHomeworks()
        clearGrades()
        clearSyncMeta()
        clearProfiles()
    }

    // --- Lessons ---
    @Query(
        "SELECT * FROM lessons WHERE profileId = :profileId AND dateIso = :dateIso " +
            "ORDER BY orderNumber ASC, startMinutes ASC",
    )
    fun observeLessonsForDate(profileId: String, dateIso: String): Flow<List<LessonEntity>>

    @Query(
        "SELECT * FROM lessons WHERE profileId = :profileId AND dateIso BETWEEN :fromIso AND :toIso " +
            "ORDER BY dateIso ASC, orderNumber ASC",
    )
    fun observeLessonsInRange(
        profileId: String,
        fromIso: String,
        toIso: String,
    ): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE profileId = :profileId AND dateIso = :dateIso")
    suspend fun getLessonsForDateOnce(profileId: String, dateIso: String): List<LessonEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessons(lessons: List<LessonEntity>)

    @Query("DELETE FROM lessons WHERE id IN (:ids)")
    suspend fun deleteLessonsByIds(ids: List<String>)

    @Query("SELECT COUNT(*) FROM lessons")
    suspend fun countAllLessons(): Int

    // --- Homeworks ---
    @Query("SELECT * FROM homeworks WHERE profileId = :profileId AND lessonDateIso = :dateIso")
    fun observeHomeworksForDate(profileId: String, dateIso: String): Flow<List<HomeworkEntity>>

    @Query(
        "SELECT * FROM homeworks WHERE profileId = :profileId " +
            "ORDER BY lessonDateIso ASC, subject ASC",
    )
    fun observeAllHomeworks(profileId: String): Flow<List<HomeworkEntity>>

    @Query("SELECT * FROM homeworks WHERE profileId = :profileId AND lessonDateIso = :dateIso")
    suspend fun getHomeworksForDateOnce(profileId: String, dateIso: String): List<HomeworkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHomeworks(items: List<HomeworkEntity>)

    @Query("DELETE FROM homeworks WHERE id IN (:ids)")
    suspend fun deleteHomeworksByIds(ids: List<String>)

    @Query("UPDATE homeworks SET isCompletedLocal = :done WHERE id = :homeworkId")
    suspend fun setHomeworkCompleted(homeworkId: String, done: Boolean)

    @Query("UPDATE homeworks SET personalNote = :note WHERE id = :homeworkId")
    suspend fun updateHomeworkNote(homeworkId: String, note: String)

    // --- Grades ---
    @Query("SELECT * FROM grades WHERE profileId = :profileId AND dateIso = :dateIso")
    fun observeGradesForDate(profileId: String, dateIso: String): Flow<List<GradeEntity>>

    @Query(
        "SELECT * FROM grades WHERE profileId = :profileId " +
            "ORDER BY dateIso ASC, id ASC",
    )
    fun observeAllGrades(profileId: String): Flow<List<GradeEntity>>

    @Query(
        "SELECT * FROM grades WHERE profileId = :profileId AND periodId = :periodId " +
            "ORDER BY dateIso ASC, id ASC",
    )
    fun observeGradesForPeriod(profileId: String, periodId: String): Flow<List<GradeEntity>>

    @Query("SELECT COUNT(*) FROM grades WHERE profileId = :profileId AND periodId = :periodId")
    suspend fun countGradesInPeriod(profileId: String, periodId: String): Int

    @Query("SELECT * FROM grades WHERE profileId = :profileId AND dateIso = :dateIso")
    suspend fun getGradesForDateOnce(profileId: String, dateIso: String): List<GradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrades(items: List<GradeEntity>)

    @Query("DELETE FROM grades WHERE id IN (:ids)")
    suspend fun deleteGradesByIds(ids: List<String>)

    // --- Bell schedule ---
    @Query("SELECT * FROM bell_slots ORDER BY orderNumber ASC")
    fun observeBellSlots(): Flow<List<BellSlotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBellSlots(slots: List<BellSlotEntity>)

    // --- Sync metadata ---
    @Query("SELECT * FROM sync_meta WHERE `key` = :key LIMIT 1")
    fun observeSyncMeta(key: String): Flow<SyncMetaEntity?>

    @Query("SELECT * FROM sync_meta WHERE `key` = :key LIMIT 1")
    suspend fun getSyncMetaOnce(key: String): SyncMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncMeta(meta: SyncMetaEntity)

    /**
     * Diff-only sync transaction for a single day:
     * updates only changed entities (by contentHash), deletes removed ones,
     * and preserves user-local homework completion flags and personal notes.
     */
    @Transaction
    suspend fun applyDayDiff(
        profileId: String,
        dateIso: String,
        incomingLessons: List<LessonEntity>,
        incomingHomeworks: List<HomeworkEntity>,
        incomingGrades: List<GradeEntity>,
        syncedAtEpochMs: Long,
        source: String,
    ) {
        val existingLessons = getLessonsForDateOnce(profileId, dateIso).associateBy { it.id }
        val incomingLessonIds = incomingLessons.mapTo(HashSet()) { it.id }
        val lessonsToUpsert = incomingLessons.filter { existingLessons[it.id]?.contentHash != it.contentHash }
        val lessonIdsToDelete = existingLessons.keys.filter { it !in incomingLessonIds }
        if (lessonsToUpsert.isNotEmpty()) upsertLessons(lessonsToUpsert)
        if (lessonIdsToDelete.isNotEmpty()) deleteLessonsByIds(lessonIdsToDelete)

        val existingHw = getHomeworksForDateOnce(profileId, dateIso).associateBy { it.id }
        val incomingHwIds = incomingHomeworks.mapTo(HashSet()) { it.id }
        val hwToUpsert = incomingHomeworks.mapNotNull { remote ->
            val local = existingHw[remote.id]
            if (local != null && local.contentHash == remote.contentHash) {
                null
            } else {
                remote.copy(
                    isCompletedLocal = local?.isCompletedLocal ?: remote.isCompletedLocal,
                    personalNote = local?.personalNote ?: remote.personalNote,
                )
            }
        }
        val hwIdsToDelete = existingHw.keys.filter { it !in incomingHwIds }
        if (hwToUpsert.isNotEmpty()) upsertHomeworks(hwToUpsert)
        if (hwIdsToDelete.isNotEmpty()) deleteHomeworksByIds(hwIdsToDelete)

        val existingGrades = getGradesForDateOnce(profileId, dateIso).associateBy { it.id }
        val incomingGradeIds = incomingGrades.mapTo(HashSet()) { it.id }
        val gradesToUpsert = incomingGrades.filter { existingGrades[it.id]?.contentHash != it.contentHash }
        val gradeIdsToDelete = existingGrades.keys.filter { it !in incomingGradeIds }
        if (gradesToUpsert.isNotEmpty()) upsertGrades(gradesToUpsert)
        if (gradeIdsToDelete.isNotEmpty()) deleteGradesByIds(gradeIdsToDelete)

        upsertSyncMeta(
            SyncMetaEntity(
                key = "schedule:$profileId:$dateIso",
                lastSyncedEpochMs = syncedAtEpochMs,
                source = source,
            ),
        )
    }
}
