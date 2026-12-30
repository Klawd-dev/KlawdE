package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val shortName: String,
    val className: String,
    val schoolName: String,
    val role: String, // "STUDENT" | "PARENT"
    val isActive: Boolean,
    val moskvenokBalanceRub: Int,
    val averageGrade: Float,
)

@Entity(
    tableName = "lessons",
    indices = [
        Index(value = ["profileId", "dateIso"]),
        Index(value = ["profileId", "dateIso", "orderNumber"]),
    ],
)
data class LessonEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val dateIso: String,
    val orderNumber: Int,
    val subject: String,
    val shortSubject: String,
    val teacher: String,
    val room: String,
    val building: String,
    val topic: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val status: String, // "NORMAL" | "SUBSTITUTED" | "CANCELLED"
    val statusNote: String?,
    val isControlWork: Boolean,
    val hasMeshLibraryMaterial: Boolean,
    val contentHash: Int,
)

@Entity(
    tableName = "homeworks",
    indices = [
        Index(value = ["profileId", "lessonDateIso"]),
        Index(value = ["lessonId"]),
    ],
)
data class HomeworkEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val lessonId: String,
    val lessonDateIso: String,
    val subject: String,
    val description: String,
    val isCompletedLocal: Boolean,
    val personalNote: String,
    val attachmentsCount: Int,
    val hasMeshLink: Boolean,
    val isTestPrep: Boolean,
    val contentHash: Int,
)

@Entity(
    tableName = "grades",
    indices = [
        Index(value = ["profileId", "lessonId"]),
        Index(value = ["profileId", "dateIso"]),
        Index(value = ["profileId", "periodId"]),
    ],
)
data class GradeEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val lessonId: String,
    val dateIso: String,
    val subject: String,
    val value: Int,
    val weight: Int,
    val workType: String,
    val teacherComment: String?,
    val periodId: String = "T2", // "T1" | "T2" | "T3"
    val contentHash: Int,
)

@Entity(tableName = "bell_slots")
data class BellSlotEntity(
    @PrimaryKey val orderNumber: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val breakMinutesAfter: Int,
)

@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val key: String, // e.g. "schedule:<profileId>:<dateIso>"
    val lastSyncedEpochMs: Long,
    val source: String, // "MOCK" | "REMOTE"
)
