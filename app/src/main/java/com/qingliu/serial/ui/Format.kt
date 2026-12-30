package com.qingliu.serial.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Fmt {
    private fun fmt(pattern: String, ts: Long): String = SimpleDateFormat(pattern, Locale.US).format(Date(ts))

    fun clock(ts: Long): String = fmt("HH:mm:ss.SSS", ts)
    fun clockShort(ts: Long): String = fmt("HH:mm:ss", ts)
    fun dateTime(ts: Long): String = fmt("yyyy-MM-dd HH:mm", ts)
    fun timeOnly(ts: Long): String = fmt("HH:mm", ts)

    fun relative(ts: Long): String {
        if (ts <= 0) return "未连接"
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = ts }
        val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        return when {
            sameDay -> "今天 " + timeOnly(ts)
            sameYear -> fmt("MM-dd HH:mm", ts)
            else -> fmt("yyyy-MM-dd", ts)
        }
    }

    fun duration(ms: Long): String {
        val total = (ms / 1000L).coerceAtLeast(0L)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun sessionRange(startedAt: Long, endedAt: Long): String {
        val end = if (endedAt > 0) timeOnly(endedAt) else "进行中"
        return dateTime(startedAt) + " – " + end
    }
}
