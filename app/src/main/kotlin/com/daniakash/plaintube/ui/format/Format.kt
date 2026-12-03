package com.daniakash.plaintube.ui.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DAY_MS = 86_400_000L
private const val WEEK_DAYS = 7
private const val MONTH_DAYS = 30
private const val YEAR_DAYS = 365
private const val MINUTE = 60
private const val HOUR = 3600
private const val BYTES_PER_MB = 1024.0 * 1024

/** "1 channel", "3 channels". */
fun plural(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"

/** How long ago [at] was, in the prototype's words; empty when unknown. */
fun timeAgo(at: Long?, now: Long): String {
  if (at == null) return ""
  val days = ((now - at) / DAY_MS).toInt()
  return when {
    days <= 0 -> "Today"
    days == 1 -> "Yesterday"
    days < WEEK_DAYS -> "$days days ago"
    days < MONTH_DAYS -> plural(days / WEEK_DAYS, "week") + " ago"
    days < YEAR_DAYS -> plural(days / MONTH_DAYS, "month") + " ago"
    else -> plural(days / YEAR_DAYS, "year") + " ago"
  }
}

/** A video length the way players show it: "4:05" or "1:02:03". */
fun duration(seconds: Int): String {
  val s = seconds.coerceAtLeast(0)
  val h = s / HOUR
  val m = s / MINUTE % MINUTE
  val rest = (s % MINUTE).toString().padStart(2, '0')
  return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$rest" else "$m:$rest"
}

/** A total running time: "45 min" or "2 hr 5 min". */
fun totalTime(seconds: Int): String {
  val minutes = (seconds + MINUTE / 2) / MINUTE
  return if (minutes >= MINUTE) "${minutes / MINUTE} hr ${minutes % MINUTE} min" else "$minutes min"
}

/** "4.1 MB", counted the way GitHub's release pages do. */
fun fileSize(bytes: Long, locale: Locale = Locale.getDefault()): String =
  String.format(locale, "%.1f MB", bytes / BYTES_PER_MB)

/** "12 January 2027", in the phone's language. */
fun longDate(day: LocalDate, locale: Locale = Locale.getDefault()): String =
  DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(day)

/** "Dec 1", in the phone's language and time zone. */
fun shortDate(at: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
  DateTimeFormatter.ofPattern("MMM d", locale).format(Instant.ofEpochMilli(at).atZone(zone))
