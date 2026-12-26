package com.example.data.local

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * API-24-safe local calendar day utilities free from DST 23h/25h drift.
 */
object LocalDayClock {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun todayEpochDay(nowMillis: Long = System.currentTimeMillis()): Long {
        val localCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
        }
        val year = localCal.get(Calendar.YEAR)
        val month = localCal.get(Calendar.MONTH)
        val day = localCal.get(Calendar.DAY_OF_MONTH)
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis / MILLIS_PER_DAY
    }

    fun formatShort(epochDay: Long): String {
        val cal = epochDayToDisplayCalendar(epochDay)
        return SimpleDateFormat("dd MMM", Locale.getDefault()).format(cal.time)
    }

    fun formatFull(epochDay: Long): String {
        val cal = epochDayToDisplayCalendar(epochDay)
        return SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatCurrencyInr(amount: Int): String {
        val formatter = java.text.NumberFormat.getIntegerInstance(Locale("en", "IN"))
        return "₹${formatter.format(amount)}"
    }

    private fun epochDayToDisplayCalendar(epochDay: Long): Calendar {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return Calendar.getInstance().apply {
            clear()
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                12, 0, 0
            )
        }
    }
}
