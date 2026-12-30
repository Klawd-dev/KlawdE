package com.example.feature.schedule

import androidx.compose.runtime.Immutable

@Immutable
data class DayChipUi(
    val dateIso: String,
    val weekdayShort: String,
    val dayNumber: String,
    val isSelected: Boolean,
    val isToday: Boolean,
    val isWeekend: Boolean,
)

@Immutable
data class GradeBadgeUi(
    val id: String,
    val value: Int,
    val weight: Int,
    val workType: String,
    val teacherComment: String?,
)

@Immutable
data class HomeworkPreviewUi(
    val id: String,
    val description: String,
    val isCompleted: Boolean,
    val attachmentsCount: Int,
    val hasMeshLink: Boolean,
    val isTestPrep: Boolean,
)

enum class LessonStatusUi {
    NORMAL,
    SUBSTITUTED,
    CANCELLED,
}

enum class LessonTimingState {
    PAST,
    LIVE,
    UPCOMING,
}

@Immutable
data class LessonItemUi(
    val id: String,
    val orderNumber: Int,
    val subject: String,
    val shortSubject: String,
    val teacher: String,
    val room: String,
    val building: String,
    val topic: String,
    val startTimeFormatted: String,
    val endTimeFormatted: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val status: LessonStatusUi,
    val statusNote: String?,
    val timingState: LessonTimingState,
    val isControlWork: Boolean,
    val hasMeshLibraryMaterial: Boolean,
    val homework: HomeworkPreviewUi?,
    val grades: List<GradeBadgeUi>,
    val isExpanded: Boolean,
)

@Immutable
data class LiveLessonHeroUi(
    val lessonId: String,
    val badgeLabel: String, // "ИДЁТ СЕЙЧАС" | "СЛЕДУЮЩИЙ"
    val subject: String,
    val room: String,
    val building: String,
    val topic: String,
    val timeRangeFormatted: String,
    val countdownFormatted: String, // e.g. "25:14"
    val countdownCaption: String,   // "до звонка" | "до начала"
    val progress: Float,            // 0f..1f
    val isLiveNow: Boolean,
    val nextLessonHint: String? = null,
)

@Immutable
data class BellSlotUi(
    val orderNumber: Int,
    val timeRangeFormatted: String,
    val breakCaption: String,
)

@Immutable
data class ScheduleUiState(
    val selectedDateIso: String,
    val headerTitle: String,
    val headerSubtitle: String,
    val profileShortName: String = "МЭШ",
    val classLabel: String = "Аккаунт",
    val averageGradeFormatted: String = "—",
    val isSyncing: Boolean = false,
    val offlineBannerMessage: String? = null,
    val lastSyncTimeFormatted: String = "—",
    val isTodaySelected: Boolean = true,
    val campusBalanceRub: Int = 0,
    val campusBalanceLoaded: Boolean = false,
    val campusMenuCount: Int = 0,
    val campusMenuDaysCount: Int = 0,
    val weekDays: List<DayChipUi> = emptyList(),
    val liveHero: LiveLessonHeroUi? = null,
    val lessons: List<LessonItemUi> = emptyList(),
    val dayHomeworkDone: Int = 0,
    val dayHomeworkTotal: Int = 0,
    val dayTimeSpanLabel: String = "—",
    val bellSlots: List<BellSlotUi> = emptyList(),
    val showBellSheet: Boolean = false,
)

sealed interface ScheduleUiIntent {
    data class SelectDate(val dateIso: String) : ScheduleUiIntent
    data object JumpToToday : ScheduleUiIntent
    data class ShiftWeek(val deltaWeeks: Int) : ScheduleUiIntent
    data class ToggleLessonExpanded(val lessonId: String) : ScheduleUiIntent
    data class ToggleHomeworkDone(val homeworkId: String, val done: Boolean) : ScheduleUiIntent
    data class CopyHomeworkText(val text: String) : ScheduleUiIntent
    data object Refresh : ScheduleUiIntent
    data class SetBellSheetVisible(val visible: Boolean) : ScheduleUiIntent
}

sealed interface ScheduleEffect {
    data class ShowMessage(val message: String) : ScheduleEffect
    data class CopyToClipboard(val text: String) : ScheduleEffect
}
