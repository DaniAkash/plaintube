package com.daniakash.plaintube.modules.db

import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

private const val HOUR_MS = 60L * 60 * 1000
private const val DAY_MS = 24 * HOUR_MS

/** A creator whose newest upload is younger than this is checked every [ACTIVE_CHECK_MS]. */
const val ACTIVE_UPLOAD_MS = 2 * DAY_MS
const val ACTIVE_CHECK_MS = 6 * HOUR_MS

/** Newest upload younger than this: checked every [REGULAR_CHECK_MS]. */
const val REGULAR_UPLOAD_MS = 14 * DAY_MS
const val REGULAR_CHECK_MS = 24 * HOUR_MS

/** Newest upload younger than this: checked every [OCCASIONAL_CHECK_MS]. Older or none: [QUIET_CHECK_MS]. */
const val OCCASIONAL_UPLOAD_MS = 90 * DAY_MS
const val OCCASIONAL_CHECK_MS = 3 * DAY_MS
const val QUIET_CHECK_MS = 7 * DAY_MS

/** A pull to refresh checks again only channels not checked within this long, the time YouTube caches a feed. */
const val PULL_RECHECK_MS = HOUR_MS / 4

/** The same for quiet channels, whose newest upload is at least [REGULAR_UPLOAD_MS] old or unknown. */
const val QUIET_PULL_RECHECK_MS = DAY_MS

/**
 * One check row for every creator whose feed was read before, from the videos it gave: last read at the newest fetch
 * time, next due one interval later by how recently the creator uploaded.
 */
private const val SEED_CHANNEL_CHECKS =
  "INSERT OR IGNORE INTO channel_check " +
    "(creatorId, lastCheckedAt, lastSuccessAt, newestVideoAt, failures, notFoundRun, nextDueAt, lastStatus) " +
    "SELECT v.creatorId, MAX(v.fetchedAt), MAX(v.fetchedAt), MAX(v.publishedAt), 0, 0, MAX(v.fetchedAt) + " +
    "CASE WHEN MAX(v.fetchedAt) - MAX(v.publishedAt) < $ACTIVE_UPLOAD_MS THEN $ACTIVE_CHECK_MS " +
    "WHEN MAX(v.fetchedAt) - MAX(v.publishedAt) < $REGULAR_UPLOAD_MS THEN $REGULAR_CHECK_MS " +
    "WHEN MAX(v.fetchedAt) - MAX(v.publishedAt) < $OCCASIONAL_UPLOAD_MS THEN $OCCASIONAL_CHECK_MS " +
    "ELSE $QUIET_CHECK_MS END, 'Ok' " +
    "FROM video v JOIN creator c ON c.id = v.creatorId WHERE v.publishedAt IS NOT NULL GROUP BY v.creatorId"

/** Version 1 to 2 adds the channel_check table; this fills it from what the library already holds. */
class SeedChannelChecks : AutoMigrationSpec {
  override fun onPostMigrate(db: SupportSQLiteDatabase) = db.execSQL(SEED_CHANNEL_CHECKS)
}
