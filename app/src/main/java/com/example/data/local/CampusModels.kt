package com.example.data.local

import androidx.compose.runtime.Immutable

@Immutable
data class AttendanceEventUi(
    val id: String,
    val dateLabel: String,
    val timeIn: String,
    val timeOut: String?,
    val checkpoint: String,
    val isInsideNow: Boolean,
)

@Immutable
data class MoskvenokTxUi(
    val id: String,
    val title: String,
    val dateLabel: String,
    val timeLabel: String,
    val amountRub: Int,
)

@Immutable
data class MealItemUi(
    val id: String,
    val category: String,
    val title: String,
    val caloriesKcal: Int,
    val priceRub: Int,
    val dateIso: String = "",
    val dateLabel: String = "",
    val weightLabel: String = "",
)

enum class EventKind { GRADE, SCHEDULE, HOMEWORK, ATTENDANCE }

@Immutable
data class SchoolEventUi(
    val id: String,
    val kind: EventKind,
    val title: String,
    val subtitle: String,
    val timeAgo: String,
    val isUnread: Boolean,
)

data class CampusSnapshot(
    val balanceRub: Int? = null,
    val attendance: List<AttendanceEventUi> = emptyList(),
    val transactions: List<MoskvenokTxUi> = emptyList(),
    val canteenMenu: List<MealItemUi> = emptyList(),
    val events: List<SchoolEventUi> = emptyList(),
    val statusNote: String? = null,
)

/** Standard Moscow school bell schedule fallback used only in the Bells sheet. */
object BellScheduleDefaults {
    fun standardSlots(): List<BellSlotEntity> = listOf(
        BellSlotEntity(1, 8 * 60 + 30, 9 * 60 + 15, 10),
        BellSlotEntity(2, 9 * 60 + 25, 10 * 60 + 10, 20),
        BellSlotEntity(3, 10 * 60 + 30, 11 * 60 + 15, 20),
        BellSlotEntity(4, 11 * 60 + 35, 12 * 60 + 20, 15),
        BellSlotEntity(5, 12 * 60 + 35, 13 * 60 + 20, 15),
        BellSlotEntity(6, 13 * 60 + 35, 14 * 60 + 20, 10),
        BellSlotEntity(7, 14 * 60 + 30, 15 * 60 + 15, 0),
    )
}
