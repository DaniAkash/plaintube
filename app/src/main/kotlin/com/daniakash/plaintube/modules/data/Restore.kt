package com.daniakash.plaintube.modules.data

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.PlaylistVideoEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.ensureWatchLater
import com.daniakash.plaintube.modules.takeout.coinColor
import com.daniakash.plaintube.ui.theme.FolderColor

/** What [applyRestore] would do now. Writes nothing. */
suspend fun PlainTubeDatabase.previewRestore(backup: Backup, sameNames: SameNames): RestorePlan =
  planRestore(backup, withTransaction { libraryShape() }, sameNames)

/**
 * Adds a backup to the library in one transaction and returns what it added. It is planned again in there, so it fits
 * the library as it is at that moment.
 */
suspend fun PlainTubeDatabase.applyRestore(backup: Backup, sameNames: SameNames, now: Long): RestorePlan =
  withTransaction {
    val plan = planRestore(backup, libraryShape(), sameNames)
    follow(plan.newChannels, now)
    val videoIds = plan.folders.flatMap { it.newVideos } + plan.playlists.flatMap { it.newVideos }
    videos().insertIfAbsent(videoIds.distinct().map { VideoEntity(it, title = "", fetchedAt = now) })
    plan.folders.forEach { restoreFolder(it, now) }
    plan.playlists.forEach { restorePlaylist(it, now) }
    plan
  }

private suspend fun PlainTubeDatabase.libraryShape(): LibraryShape {
  val members = library().folderCreators().groupBy({ it.folderId }, { it.creatorId })
  val pins = library().folderVideos().groupBy({ it.folderId }, { it.videoId })
  val lists = library().playlistVideos().groupBy({ it.playlistId }, { it.videoId })
  return LibraryShape(
    followed = creators().all().filter { it.followed }.map { it.id }.toSet(),
    folders =
      library().folders().map { f ->
        FolderHere(f.id, f.name, members[f.id].orEmpty().toSet(), pins[f.id].orEmpty().toSet())
      },
    playlists =
      playlists()
        .all()
        .filter { it.isShown(lists) }
        .map { p -> PlaylistHere(p.id, p.name, p.isWatchLater, lists[p.id].orEmpty().toSet()) },
  )
}

private suspend fun PlainTubeDatabase.follow(channels: List<BackupCreator>, now: Long) {
  val known = creators().all().associateBy { it.id }
  creators()
    .upsert(
      channels.map { c ->
        known[c.id]?.copy(followed = true, hidden = c.hidden)
          ?: CreatorEntity(c.id, c.name, c.url, coinColor(c.id).name, now, source = "backup", hidden = c.hidden)
      },
    )
}

private suspend fun PlainTubeDatabase.restoreFolder(folder: FolderRestore, now: Long) {
  val id =
    folder.into ?: createFolder(folder.name, FolderColor.entries.firstOrNull { it.name == folder.backup.color }, now)
  folders().addCreators(folder.newChannels.map { FolderCreatorEntity(id, it) })
  pins().pinAll(folder.newVideos.map { FolderVideoEntity(id, it) })
}

private suspend fun PlainTubeDatabase.restorePlaylist(list: PlaylistRestore, now: Long) {
  val into = list.into ?: if (list.backup.watchLater) ensureWatchLater().id else null
  if (into == null) {
    createPlaylist(list.name, now, videoIds = list.newVideos)
  } else {
    val end = playlists().videoIds(into).size
    playlists().insertLinks(list.newVideos.mapIndexed { i, id -> PlaylistVideoEntity(into, id, end + i) })
  }
}
