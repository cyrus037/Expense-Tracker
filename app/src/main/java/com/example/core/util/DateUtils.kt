package com.example.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Represents a calendar month ("YYYY-MM") using Calendar for full minSdk 24 compatibility.
 */
data class YearMonthKey(val year: Int, val month: Int) : Comparable<YearMonthKey> {
    init {
        require(month in 1..12) { "Month must be 1..12, got $month" }
    }

    val storageKey: String
        get() = String.format(Locale.US, "%04d-%02d", year, month)

    fun plusMonths(delta: Int): YearMonthKey {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatFull(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatShortMonth(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)
    }

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    override fun compareTo(other: YearMonthKey): Int {
        return compareValuesBy(this, other, { it.year }, { it.month })
    }

    companion object {
        fun current(): YearMonthKey {
            val cal = Calendar.getInstance()
            return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }

        fun fromMillis(millis: Long): YearMonthKey {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }

        fun lastSixMonthsEndingAt(endMonth: YearMonthKey): List<YearMonthKey> {
            return (-5..0).map { offset -> endMonth.plusMonths(offset) }
        }
    }
}

object DateUtils {
    /**
     * Normalizes epoch millis to local noon on the same calendar day to prevent timezone boundary shifts.
     */
    fun normalizeToLocalNoon(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Normalizes a Material 3 DatePicker UTC midnight selection into local noon on that same Y-M-D date.
     */
    fun utcPickerMillisToLocalNoon(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    /**
     * Returns a stable sortable day key ("YYYY-MM-DD") for grouping expenses by calendar date.
     */
    fun dayKey(millis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    /**
     * Returns a friendly section header ("Today", "Yesterday", or "Tue, 18 Nov").
     */
    fun formatSectionHeader(millis: Long): String {
        val todayKey = dayKey(System.currentTimeMillis())
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = dayKey(yesterdayCal.timeInMillis)
        val targetKey = dayKey(millis)
        return when (targetKey) {
            todayKey -> "Today"
            yesterdayKey -> "Yesterday"
            else -> SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatPickerDate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun monthStartMillis(month: YearMonthKey): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, month.year)
            set(Calendar.MONTH, month.month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun monthEndMillis(month: YearMonthKey): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, month.year)
            set(Calendar.MONTH, month.month - 1)
            set(Calendar.DAY_OF_MONTH, month.daysInMonth())
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun monthsAgoStartMillis(monthsBack: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.MONTH, -monthsBack)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatDateRange(startMillis: Long, endMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return "${fmt.format(Date(startMillis))} – ${fmt.format(Date(endMillis))}"
    }

    fun formatFileDate(millis: Long): String {
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(millis))
    }
}
