package com.roman.arbiwatch

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun fmtPrice(p: Double): String = when {
    p >= 1000 -> String.format(Locale.US, "%,.2f", p)
    p >= 1 -> String.format(Locale.US, "%.4f", p)
    else -> String.format(Locale.US, "%.6f", p)
}

fun fmtPct(p: Double, digits: Int = 3): String =
    String.format(Locale.US, "%+." + digits + "f%%", p)

fun fmtPlain(p: Double, digits: Int = 3): String =
    String.format(Locale.US, "%." + digits + "f%%", p)

fun fmtSigned(v: Double, digits: Int = 2): String =
    String.format(Locale.US, "%+." + digits + "f", v)

fun fmtK(v: Double): String = when {
    v >= 1_000_000 -> String.format(Locale.US, "%.1fM", v / 1_000_000)
    v >= 1_000 -> String.format(Locale.US, "%.1fk", v / 1_000)
    else -> String.format(Locale.US, "%.0f", v)
}

fun fmtNum(d: Double): String =
    if (d == Math.floor(d) && Math.abs(d) < 1e9) d.toLong().toString() else d.toString()

fun fmtTime(ts: Long, pattern: String): String =
    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ts))

fun startOfToday(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}
