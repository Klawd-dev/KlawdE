package com.example.data.remote

import kotlinx.serialization.Serializable

/**
 * Isolated network DTOs for MESH responses.
 * TODO: Сопоставить @SerialName полей с реальной схемой JSON при подключении живых эндпоинтов.
 */
@Serializable
data class DayScheduleDto(
    val profileId: String,
    val dateIso: String,
    val lessons: List<LessonDto> = emptyList(),
    val homeworks: List<HomeworkDto> = emptyList(),
    val grades: List<GradeDto> = emptyList(),
)

@Serializable
data class LessonDto(
    val id: String,
    val orderNumber: Int,
    val subject: String,
    val shortSubject: String = subject,
    val teacher: String = "",
    val room: String = "",
    val building: String = "Основной корпус",
    val topic: String = "",
    val startMinutes: Int,
    val endMinutes: Int,
    val status: String = "NORMAL",
    val statusNote: String? = null,
    val isControlWork: Boolean = false,
    val hasMeshLibraryMaterial: Boolean = false,
)

@Serializable
data class HomeworkDto(
    val id: String,
    val lessonId: String,
    val subject: String,
    val description: String,
    val attachmentsCount: Int = 0,
    val hasMeshLink: Boolean = false,
    val isTestPrep: Boolean = false,
)

@Serializable
data class GradeDto(
    val id: String,
    val lessonId: String,
    val subject: String,
    val value: Int,
    val weight: Int = 1,
    val workType: String = "Ответ на уроке",
    val teacherComment: String? = null,
)
