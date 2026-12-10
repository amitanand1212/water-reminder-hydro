package com.wateralarms.waterreminder.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Local-calendar date keys in `yyyy-MM-dd`, the same format the Expo build stored. */
object Dates {
    private fun keyFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun key(date: Date): String = keyFormat().format(date)

    fun todayKey(): String = key(Date())

    fun yesterdayKey(): String = key(daysFromToday(-1).time)

    fun daysFromToday(offset: Int, reference: Calendar = Calendar.getInstance()): Calendar =
        (reference.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }

    fun parse(key: String): Date = keyFormat().parse(key) ?: Date()

    fun formatDisplayDate(key: String): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(parse(key))

    fun formatShortDay(key: String): String =
        SimpleDateFormat("EEE", Locale.US).format(parse(key))

    /** Monday-to-Sunday of the current week. */
    fun weekDateKeys(): List<String> {
        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1 … Sat=7
        val sinceMonday = (dow + 5) % 7
        cal.add(Calendar.DAY_OF_YEAR, -sinceMonday)
        return (0 until 7).map {
            val d = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, it) }
            key(d.time)
        }
    }

    /** The last [n] calendar days ending today, oldest first. */
    fun lastNDateKeys(n: Int): List<String> =
        (0 until n).map { key(daysFromToday(-(n - 1 - it)).time) }

    fun isToday(key: String): Boolean = key == todayKey()

    fun isTodayOrPast(key: String): Boolean = key <= todayKey()

    fun daysBetween(fromKey: String, toKey: String): Int {
        val utc = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val from = utc.parse(fromKey)?.time ?: return 0
        val to = utc.parse(toKey)?.time ?: return 0
        return ((to - from) / 86_400_000L).toInt()
    }

    /** "8:05 AM" in local time for an ISO-8601 UTC timestamp. */
    fun formatTime(iso: String): String {
        val utc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val date = try { utc.parse(iso) } catch (_: Exception) { null } ?: return ""
        return SimpleDateFormat("h:mm a", Locale.US).format(date)
    }

    fun isoNow(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())
}
