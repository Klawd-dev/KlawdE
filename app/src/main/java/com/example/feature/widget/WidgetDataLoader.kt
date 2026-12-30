package com.example.feature.widget

import android.content.Context
import com.example.core.time.DateUtil
import com.example.data.local.KlawdEDatabase
import com.example.data.repository.ScheduleRepository
import java.util.Locale

enum class WidgetLessonState {
    LIVE,
    BREAK,
    UPCOMING,
    DONE,
    NO_ACCOUNT,
}

data class WidgetLessonRow(
    val orderNumber: Int,
    val subject: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val isCurrent: Boolean,
    val isDone: Boolean,
)

data class KlawdEWidgetSnapshot(
    val state: WidgetLessonState,
    val statusPill: String,
    val subject: String,
    val shortSubject: String,
    val room: String,
    val roomAndTime: String,
    val remainingBig: String,
    val remainingCompact: String,
    val remainingUnit: String,
    val progressPercent: Int,
    val nextLessonLine: String,
    val avgGrade: String,
    val balanceText: String,
    val hwCounterText: String,
    val dayHeader: String,
    val lessonCountText: String,
    val rows: List<WidgetLessonRow>,
)

object WidgetDataLoader {

    suspend fun load(context: Context): KlawdEWidgetSnapshot {
        val db = KlawdEDatabase.getInstance(context)
        val dao = db.meshDao()
        val profile = dao.getActiveProfileOnce()
        val profileId = profile?.id ?: ScheduleRepository.PLACEHOLDER_PROFILE_ID
        val todayIso = DateUtil.todayIso()

        val allLessons = dao.getLessonsForDateOnce(profileId, todayIso)
            .filter { it.status != "CANCELLED" }
            .sortedWith(compareBy({ it.startMinutes }, { it.orderNumber }))

        val homeworks = dao.getHomeworksForDateOnce(profileId, todayIso)
        val hwTotal = homeworks.size
        val hwDone = homeworks.count { it.isCompletedLocal }
        val hwCounterText = if (hwTotal > 0) "ДЗ $hwDone/$hwTotal" else "Без ДЗ"

        val avgText = profile?.averageGrade?.takeIf { it > 0f }
            ?.let { String.format(Locale.US, "%.2f", it) }
            ?: "—"

        val billingSynced = dao.getSyncMetaOnce("billing:$profileId") != null
        val balanceRub = profile?.moskvenokBalanceRub ?: 0
        val balanceText = if (billingSynced || balanceRub != 0) "$balanceRub ₽" else "—"

        val weekdayShort = DateUtil.shortWeekday(todayIso)
        val dayDate = DateUtil.shortDateHeader(todayIso)
        val dayHeader = "$weekdayShort, $dayDate"
        val lessonCountText = if (allLessons.isNotEmpty()) "${allLessons.size} ур." else "Выходной"

        if (profile == null || profile.id == ScheduleRepository.PLACEHOLDER_PROFILE_ID) {
            return KlawdEWidgetSnapshot(
                state = WidgetLessonState.NO_ACCOUNT,
                statusPill = "МЭШ",
                subject = "Войдите в аккаунт",
                shortSubject = "Вход в МЭШ",
                room = "",
                roomAndTime = "Откройте KlawdE для входа через school.mos.ru",
                remainingBig = "—",
                remainingCompact = "МЭШ",
                remainingUnit = "офлайн",
                progressPercent = 0,
                nextLessonLine = "Нажмите, чтобы синхронизировать расписание",
                avgGrade = "—",
                balanceText = "—",
                hwCounterText = "KlawdE",
                dayHeader = dayHeader,
                lessonCountText = "Вход",
                rows = emptyList(),
            )
        }

        val nowSec = DateUtil.currentSecondsOfDay()
        val nowMin = nowSec / 60

        val current = allLessons.firstOrNull { nowMin in it.startMinutes until it.endMinutes }
        val next = allLessons.firstOrNull { nowMin < it.startMinutes }
        val prev = allLessons.lastOrNull { nowMin >= it.endMinutes }

        // Build up to 5 visible rows centered around current/next lesson
        val focusIndex = when {
            current != null -> allLessons.indexOf(current)
            next != null -> allLessons.indexOf(next)
            else -> (allLessons.size - 5).coerceAtLeast(0)
        }.coerceAtLeast(0)
        val startIdx = (focusIndex - if (allLessons.size > 5 && focusIndex >= 1) 1 else 0)
            .coerceIn(0, (allLessons.size - 5).coerceAtLeast(0))
        val visibleRows = allLessons
            .drop(startIdx)
            .take(5)
            .map { lesson ->
                WidgetLessonRow(
                    orderNumber = lesson.orderNumber,
                    subject = lesson.shortSubject.ifBlank { lesson.subject },
                    startTime = DateUtil.formatMinutes(lesson.startMinutes),
                    endTime = DateUtil.formatMinutes(lesson.endMinutes),
                    room = lesson.room.ifBlank { "—" },
                    isCurrent = lesson.id == current?.id,
                    isDone = nowMin >= lesson.endMinutes,
                )
            }

        return when {
            current != null -> {
                val totalSec = ((current.endMinutes - current.startMinutes) * 60).coerceAtLeast(60)
                val elapsedSec = (nowSec - current.startMinutes * 60).coerceIn(0, totalSec)
                val remainingMin = ((totalSec - elapsedSec + 59) / 60).coerceAtLeast(1)
                val pct = ((elapsedSec * 100f) / totalSec).toInt().coerceIn(0, 100)
                val nextLine = if (next != null) {
                    val roomBit = if (next.room.isNotBlank()) " • Каб. ${next.room}" else ""
                    "Далее: ${next.shortSubject} в ${DateUtil.formatMinutes(next.startMinutes)}$roomBit"
                } else {
                    "Последний урок сегодня • конец в ${DateUtil.formatMinutes(current.endMinutes)}"
                }
                val roomLabel = if (current.room.isNotBlank()) "Каб. ${current.room}" else "Без кабинета"
                KlawdEWidgetSnapshot(
                    state = WidgetLessonState.LIVE,
                    statusPill = "ИДЁТ СЕЙЧАС",
                    subject = current.subject.ifBlank { current.shortSubject },
                    shortSubject = current.shortSubject.ifBlank { current.subject },
                    room = roomLabel,
                    roomAndTime = "$roomLabel • ${DateUtil.formatMinutes(current.startMinutes)}–${DateUtil.formatMinutes(current.endMinutes)}",
                    remainingBig = "$remainingMin мин",
                    remainingCompact = "${remainingMin}м",
                    remainingUnit = "до конца",
                    progressPercent = pct,
                    nextLessonLine = nextLine,
                    avgGrade = avgText,
                    balanceText = balanceText,
                    hwCounterText = hwCounterText,
                    dayHeader = dayHeader,
                    lessonCountText = lessonCountText,
                    rows = visibleRows,
                )
            }
            prev != null && next != null -> {
                val breakTotalSec = ((next.startMinutes - prev.endMinutes) * 60).coerceAtLeast(60)
                val breakElapsedSec = (nowSec - prev.endMinutes * 60).coerceIn(0, breakTotalSec)
                val remainingMin = ((breakTotalSec - breakElapsedSec + 59) / 60).coerceAtLeast(1)
                val pct = ((breakElapsedSec * 100f) / breakTotalSec).toInt().coerceIn(0, 100)
                val roomLabel = if (next.room.isNotBlank()) "Каб. ${next.room}" else "Без кабинета"
                KlawdEWidgetSnapshot(
                    state = WidgetLessonState.BREAK,
                    statusPill = "ПЕРЕМЕНА",
                    subject = next.subject.ifBlank { next.shortSubject },
                    shortSubject = next.shortSubject.ifBlank { next.subject },
                    room = roomLabel,
                    roomAndTime = "Далее в ${DateUtil.formatMinutes(next.startMinutes)} • $roomLabel",
                    remainingBig = "$remainingMin мин",
                    remainingCompact = "${remainingMin}м",
                    remainingUnit = "до урока",
                    progressPercent = pct,
                    nextLessonLine = "Следующий: ${next.shortSubject} (${DateUtil.formatMinutes(next.startMinutes)}–${DateUtil.formatMinutes(next.endMinutes)})",
                    avgGrade = avgText,
                    balanceText = balanceText,
                    hwCounterText = hwCounterText,
                    dayHeader = dayHeader,
                    lessonCountText = lessonCountText,
                    rows = visibleRows,
                )
            }
            next != null -> {
                val minsUntil = (next.startMinutes - nowMin).coerceAtLeast(1)
                val compact = if (minsUntil >= 60) {
                    "${minsUntil / 60}ч ${minsUntil % 60}м"
                } else {
                    "${minsUntil}м"
                }
                val startStr = DateUtil.formatMinutes(next.startMinutes)
                val roomLabel = if (next.room.isNotBlank()) "Каб. ${next.room}" else "Без кабинета"
                KlawdEWidgetSnapshot(
                    state = WidgetLessonState.UPCOMING,
                    statusPill = "СКОРО УРОК",
                    subject = next.subject.ifBlank { next.shortSubject },
                    shortSubject = next.shortSubject.ifBlank { next.subject },
                    room = roomLabel,
                    roomAndTime = "$roomLabel • $startStr–${DateUtil.formatMinutes(next.endMinutes)}",
                    remainingBig = startStr,
                    remainingCompact = compact,
                    remainingUnit = "начало",
                    progressPercent = 0,
                    nextLessonLine = "Всего сегодня: ${allLessons.size} ур. • $hwCounterText",
                    avgGrade = avgText,
                    balanceText = balanceText,
                    hwCounterText = hwCounterText,
                    dayHeader = dayHeader,
                    lessonCountText = lessonCountText,
                    rows = visibleRows,
                )
            }
            else -> {
                val msg = if (allLessons.isEmpty()) "Сегодня выходной" else "Уроки завершены"
                val sub = if (allLessons.isEmpty()) {
                    "Можно спокойно отдохнуть или закрыть ДЗ"
                } else {
                    "Отличная работа • проверь ДЗ на завтра"
                }
                KlawdEWidgetSnapshot(
                    state = WidgetLessonState.DONE,
                    statusPill = if (allLessons.isEmpty()) "ВЫХОДНОЙ" else "ИТОГ ДНЯ",
                    subject = msg,
                    shortSubject = if (allLessons.isEmpty()) "Выходной" else "Всё!",
                    room = "",
                    roomAndTime = sub,
                    remainingBig = if (allLessons.isEmpty()) "0 ур." else "${allLessons.size} ур.",
                    remainingCompact = "✓",
                    remainingUnit = if (allLessons.isEmpty()) "сегодня" else "пройдено",
                    progressPercent = if (allLessons.isEmpty()) 0 else 100,
                    nextLessonLine = "$hwCounterText • Баланс: $balanceText",
                    avgGrade = avgText,
                    balanceText = balanceText,
                    hwCounterText = hwCounterText,
                    dayHeader = dayHeader,
                    lessonCountText = lessonCountText,
                    rows = visibleRows,
                )
            }
        }
    }
}
