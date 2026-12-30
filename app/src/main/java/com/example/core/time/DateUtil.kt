package com.example.core.time

import java.util.Calendar
import java.util.Locale

/**
 * Pure API 24+ date/time utility using ISO strings ("yyyy-MM-dd") and minutes-of-day (0..1439).
 * All formatting happens in the ViewModel/mapper layer so @Composable stays allocation-free.
 */
object DateUtil {

    private val shortWeekdays = arrayOf("Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб")
    private val fullWeekdays = arrayOf(
        "Воскресенье",
        "Понедельник",
        "Вторник",
        "Среда",
        "Четверг",
        "Пятница",
        "Суббота",
    )
    private val monthsGenitive = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun currentSecondsOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)
    }

    fun formatIso(year: Int, month1Based: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)
    }

    private fun parseIsoToCalendar(iso: String): Calendar {
        val parts = iso.split("-")
        val cal = Calendar.getInstance()
        cal.clear()
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
        cal.set(year, month, day, 12, 0, 0)
        return cal
    }

    fun addDays(iso: String, days: Int): String {
        val cal = parseIsoToCalendar(iso)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    /** Returns Monday..Sunday ISO dates for the week containing [anchorIso]. */
    fun weekDatesAround(anchorIso: String): List<String> {
        val cal = parseIsoToCalendar(anchorIso)
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
        val offsetFromMonday = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
        cal.add(Calendar.DAY_OF_MONTH, offsetFromMonday)
        return List(7) { idx ->
            if (idx > 0) cal.add(Calendar.DAY_OF_MONTH, 1)
            formatIso(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }
    }

    /** Returns 1..7 (Monday..Sunday). */
    fun dayOfWeekIndex(iso: String): Int {
        val dow = parseIsoToCalendar(iso).get(Calendar.DAY_OF_WEEK)
        return if (dow == Calendar.SUNDAY) 7 else dow - 1
    }

    fun dayNumber(iso: String): String {
        return iso.substringAfterLast("-").trimStart('0').ifEmpty { "0" }
    }

    fun shortWeekday(iso: String): String {
        val dow = parseIsoToCalendar(iso).get(Calendar.DAY_OF_WEEK) - 1
        return shortWeekdays.getOrElse(dow) { "Пн" }
    }

    fun fullWeekdayAndDate(iso: String): String {
        val cal = parseIsoToCalendar(iso)
        val dow = cal.get(Calendar.DAY_OF_WEEK) - 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH)
        return "${fullWeekdays[dow]}, $day ${monthsGenitive[month]}"
    }

    fun shortDateHeader(iso: String): String {
        val cal = parseIsoToCalendar(iso)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH)
        return "$day ${monthsGenitive[month]}"
    }

    fun formatMinutes(minutesOfDay: Int): String {
        val safe = minutesOfDay.coerceIn(0, 23 * 60 + 59)
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatCountdown(remainingSeconds: Int): String {
        val s = remainingSeconds.coerceAtLeast(0)
        val mins = s / 60
        val secs = s % 60
        return if (mins >= 60) {
            val h = mins / 60
            val m = mins % 60
            String.format(Locale.US, "%d ч %02d м", h, m)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatClockFromEpoch(epochMillis: Long): String {
        if (epochMillis <= 0L) return "—"
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
        )
    }
}
