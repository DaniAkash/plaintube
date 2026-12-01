package com.daniakash.plaintube.modules.takeout

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.modules.db.PlaylistVideoEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.WatchHistoryEntity
import com.daniakash.plaintube.ui.theme.FolderColor

const val WATCH_LATER_ID = "WL"

/** An import between reading the file and applying it: the summary and what the user switched on. */
data class ImportDraft(val summary: TakeoutSummary, val picked: Set<String>, val keepHistory: Boolean = true)

fun draftOf(summary: TakeoutSummary) = ImportDraft(summary, summary.creators.map { it.id }.toSet())

/** What an import added. */
data class ImportCounts(val creators: Int, val playlists: Int, val watched: Int)

/** A creator's coin colour, the same for an ID everywhere. */
fun coinColor(id: String): FolderColor = FolderColor.entries[id.sumOf { it.code } % FolderColor.entries.size]

/**
 * Writes an import in one transaction: switched-on creators (followed again if they were only known from history),
 * their history, Takeout playlists merged by name, and a Watch later playlist if there is none.
 */
suspend fun PlainTubeDatabase.applyImport(draft: ImportDraft, now: Long): ImportCounts = withTransaction {
  val existing = creators().all().associateBy { it.id }
  val added =
    draft.summary.creators
      .filter { it.id in draft.picked && existing[it.id]?.followed != true }
      .map { c ->
        existing[c.id]?.copy(followed = true)
          ?: CreatorEntity(c.id, c.name, c.url, coinColor(c.id).name, addedAt = now, source = "takeout")
      }
  creators().upsert(added)

  val history = draft.summary.history.filter { it.channelId in draft.picked }
  videos()
    .insertIfAbsent(
      history
        .distinctBy { it.videoId }
        .map { VideoEntity(checkNotNull(it.videoId), it.title, creatorId = it.channelId, fetchedAt = now) },
    )
  val marks =
    if (draft.keepHistory) {
      history
        .groupBy { checkNotNull(it.videoId) }
        .map { (id, entries) -> WatchHistoryEntity(id, entries.maxOf { it.watchedAt ?: now }) }
    } else {
      emptyList()
    }
  history().record(marks)

  val playlists = mergePlaylists(draft.summary.playlists, now)
  ImportCounts(creators = added.size, playlists = playlists, watched = marks.size)
}

private suspend fun PlainTubeDatabase.mergePlaylists(lists: List<TakeoutPlaylist>, now: Long): Int {
  val known = playlists().all().toMutableList()
  if (known.none { it.isWatchLater }) {
    val watchLater = PlaylistEntity(WATCH_LATER_ID, "Watch later", source = "local", isWatchLater = true, position = 0)
    playlists().upsert(watchLater)
    known += watchLater
  }
  lists.forEach { list ->
    videos().insertIfAbsent(list.videoIds.map { VideoEntity(it, title = "", fetchedAt = now) })
    val match = known.firstOrNull {
      (list.watchLater && it.isWatchLater) || it.name.equals(list.title, ignoreCase = true)
    }
    val target =
      match
        ?: PlaylistEntity(list.id, list.title, source = "takeout", position = known.size).also {
          playlists().upsert(it)
          known += it
        }
    val ids = playlists().videoIds(target.id)
    val fresh = list.videoIds.filter { it !in ids }
    playlists().insertLinks(fresh.mapIndexed { i, id -> PlaylistVideoEntity(target.id, id, ids.size + i) })
  }
  return lists.size
}
