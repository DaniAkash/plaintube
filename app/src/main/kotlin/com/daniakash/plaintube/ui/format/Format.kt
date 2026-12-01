package com.daniakash.plaintube.ui.format

private const val DAY_MS = 86_400_000L
private const val WEEK_DAYS = 7
private const val MONTH_DAYS = 30
private const val YEAR_DAYS = 365

/** "1 creator", "3 creators". */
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
