package com.example.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

    /**
     * Converts the device's current local calendar date to a DST-safe integer day key.
     */
    fun todayEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        val local = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = local.get(Calendar.YEAR)
        val month = local.get(Calendar.MONTH)
        val day = local.get(Calendar.DAY_OF_MONTH)
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    private fun epochDayToCalendar(epochDay: Long): Calendar {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
    }

    fun formatHeaderDate(epochDay: Long = todayEpochDay()): String {
        val cal = epochDayToCalendar(epochDay)
        val dayOfWeek = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Понедельник"
            Calendar.TUESDAY -> "Вторник"
            Calendar.WEDNESDAY -> "Среда"
            Calendar.THURSDAY -> "Четверг"
            Calendar.FRIDAY -> "Пятница"
            Calendar.SATURDAY -> "Суббота"
            else -> "Воскресенье"
        }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = fullMonthGenitive(cal.get(Calendar.MONTH))
        return "$dayOfWeek, $day $month"
    }

    fun formatDayMonth(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = shortMonth(cal.get(Calendar.MONTH))
        return "$day $month"
    }

    fun formatDayMonthFull(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = fullMonthGenitive(cal.get(Calendar.MONTH))
        return "$day $month"
    }

    fun formatShortWeekday(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Пн"
            Calendar.TUESDAY -> "Вт"
            Calendar.WEDNESDAY -> "Ср"
            Calendar.THURSDAY -> "Чт"
            Calendar.FRIDAY -> "Пт"
            Calendar.SATURDAY -> "Сб"
            else -> "Вс"
        }
    }

    fun formatDayNumber(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        return cal.get(Calendar.DAY_OF_MONTH).toString()
    }

    fun formatRelativeOrShort(epochDay: Long, today: Long = todayEpochDay()): String {
        return when (epochDay) {
            today -> "Сегодня"
            today - 1 -> "Вчера"
            else -> String.format(
                Locale.getDefault(),
                "%s, %s",
                formatShortWeekday(epochDay),
                formatDayMonth(epochDay)
            )
        }
    }

    private fun shortMonth(monthZeroBased: Int): String = when (monthZeroBased) {
        Calendar.JANUARY -> "янв"
        Calendar.FEBRUARY -> "фев"
        Calendar.MARCH -> "мар"
        Calendar.APRIL -> "апр"
        Calendar.MAY -> "мая"
        Calendar.JUNE -> "июн"
        Calendar.JULY -> "июл"
        Calendar.AUGUST -> "авг"
        Calendar.SEPTEMBER -> "сен"
        Calendar.OCTOBER -> "окт"
        Calendar.NOVEMBER -> "ноя"
        else -> "дек"
    }

    private fun fullMonthGenitive(monthZeroBased: Int): String = when (monthZeroBased) {
        Calendar.JANUARY -> "января"
        Calendar.FEBRUARY -> "февраля"
        Calendar.MARCH -> "марта"
        Calendar.APRIL -> "апреля"
        Calendar.MAY -> "мая"
        Calendar.JUNE -> "июня"
        Calendar.JULY -> "июля"
        Calendar.AUGUST -> "августа"
        Calendar.SEPTEMBER -> "сентября"
        Calendar.OCTOBER -> "октября"
        Calendar.NOVEMBER -> "ноября"
        else -> "декабря"
    }
}
