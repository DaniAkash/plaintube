package com.daniakash.plaintube.modules.updates

private const val HOUR_MS = 60L * 60 * 1000
private const val DAY_MS = 24 * HOUR_MS
private const val LATER_DAYS = 7

/** The PlainTube on this phone, and the phone's Android version. */
data class InstalledApp(val versionCode: Long, val versionName: String, val sdk: Int)

/**
 * What PlainTube remembers about updates: whether it checks by itself, when it last asked ([triedAt]), last got any
 * answer ([answeredAt]) and last read a release ([checkedAt]), whether GitHub said there is no release yet, the newest
 * release it heard of, when the user chose Later, and the version code they skipped.
 */
data class UpdateState(
  val autoCheck: Boolean = true,
  val triedAt: Long? = null,
  val answeredAt: Long? = null,
  val checkedAt: Long? = null,
  val noRelease: Boolean = false,
  val latest: UpdateManifest? = null,
  val laterAt: Long? = null,
  val skipped: Long? = null,
)

/** A release newer than the installed one. [fits] says whether this phone's Android is new enough for it. */
data class UpdateOffer(val update: UpdateManifest, val fits: Boolean, val skipped: Boolean) {
  /** Whether PlainTube points it out, rather than only listing it in About. */
  val announced: Boolean
    get() = fits && !skipped
}

/** Whether [now] is less than [span] after [at]. A time in the future means the clock was set back, so it is not. */
private fun within(span: Long, at: Long?, now: Long): Boolean = at != null && at <= now && now - at < span

/** Once GitHub answered, errors included, not for a day; without an answer, not for an hour. */
fun isCheckDue(state: UpdateState, now: Long): Boolean =
  state.autoCheck && !within(DAY_MS, state.answeredAt, now) && !within(HOUR_MS, state.triedAt, now)

fun offerFor(state: UpdateState, installed: InstalledApp): UpdateOffer? =
  state.latest
    ?.takeIf { it.versionCode > installed.versionCode }
    ?.let { UpdateOffer(it, fits = it.minSdk <= installed.sdk, skipped = it.versionCode == state.skipped) }

/** When a card put off at [laterAt] comes back: after a week, or a day when the update is [important]. */
fun remindAt(laterAt: Long, important: Boolean): Long = laterAt + (if (important) 1 else LATER_DAYS) * DAY_MS

/** The update Home's card shows at [now], if any. */
fun cardFor(state: UpdateState, installed: InstalledApp, now: Long): UpdateManifest? =
  offerFor(state, installed)
    ?.takeIf { it.announced }
    ?.update
    ?.takeUnless { update -> state.laterAt?.let { within(remindAt(it, update.important) - it, it, now) } ?: false }

/** Drops the saved release, and what the user chose about it, once the installed version reached it. */
fun UpdateState.withoutInstalled(installed: InstalledApp): UpdateState =
  if (latest != null && latest.versionCode <= installed.versionCode) copy(latest = null, laterAt = null, skipped = null)
  else this
