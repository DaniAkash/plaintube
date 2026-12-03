package com.daniakash.plaintube.modules.data

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.addToPlaylist
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.ensureWatchLater
import com.daniakash.plaintube.modules.playback.isVideoId
import com.daniakash.plaintube.modules.takeout.coinColor
import com.daniakash.plaintube.ui.theme.FolderColor
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The name PlainTube gives an export file. */
const val BACKUP_FILE_NAME = "plaintube-export.json"

private const val BACKUP_APP = "plaintube"
private const val BACKUP_VERSION = 1

/** A plain JSON copy of what the user made: the creators they follow, their folders and their playlists. */
@Serializable
data class Backup(
  val app: String = BACKUP_APP,
  val version: Int = BACKUP_VERSION,
  val exported: String,
  val creators: List<BackupCreator>,
  val folders: List<BackupFolder>,
  val playlists: List<BackupPlaylist>,
)

@Serializable data class BackupCreator(val id: String, val name: String, val url: String)

@Serializable
data class BackupFolder(
  val name: String,
  val color: String,
  val creators: List<String>,
  @SerialName("videos") val pinned: List<String> = emptyList(),
)

@Serializable data class BackupPlaylist(val name: String, val watchLater: Boolean = false, val videos: List<String>)

/** What importing a backup added. */
data class BackupCounts(val creators: Int, val folders: Int, val playlists: Int)

private val BackupJson = Json {
  prettyPrint = true
  ignoreUnknownKeys = true
  encodeDefaults = true
}

fun encodeBackup(backup: Backup): String = BackupJson.encodeToString(Backup.serializer(), backup)

/** A backup file can be edited by hand, so what cannot be a video is left out. */
private fun Backup.onlyVideos(): Backup =
  copy(
    folders = folders.map { it.copy(pinned = it.pinned.filter(::isVideoId)) },
    playlists = playlists.map { it.copy(videos = it.videos.filter(::isVideoId)) },
  )

/** Reads a PlainTube export; null for anything else. */
fun decodeBackup(text: String): Backup? =
  try {
    BackupJson.decodeFromString(Backup.serializer(), text).takeIf { it.app == BACKUP_APP }?.onlyVideos()
  } catch (_: SerializationException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

/** Copies the user's own choices out of the library. Video details from YouTube stay out; only IDs travel. */
suspend fun PlainTubeDatabase.exportBackup(now: Long): Backup = withTransaction {
  val followed = creators().all().filter { it.followed }.sortedBy { it.name.lowercase() }
  val members = library().folderCreators().groupBy({ it.folderId }, { it.creatorId })
  val pins = library().folderVideos().groupBy({ it.folderId }, { it.videoId })
  val lists = library().playlistVideos().groupBy({ it.playlistId }, { it.videoId })
  Backup(
    exported = Instant.ofEpochMilli(now).toString(),
    creators = followed.map { BackupCreator(it.id, it.name, it.url) },
    folders =
      library().folders().map { f -> BackupFolder(f.name, f.color, members[f.id].orEmpty(), pins[f.id].orEmpty()) },
    playlists = playlists().all().map { p -> BackupPlaylist(p.name, p.isWatchLater, lists[p.id].orEmpty()) },
  )
}

/**
 * Adds a backup to the library: its creators are followed, folders and playlists merge into ones with the same name,
 * and Watch later merges into Watch later. Nothing already here is removed.
 */
suspend fun PlainTubeDatabase.applyBackup(backup: Backup, now: Long): BackupCounts = withTransaction {
  val known = creators().all().associateBy { it.id }
  val added =
    backup.creators
      .filter { known[it.id]?.followed != true }
      .map { c ->
        known[c.id]?.copy(followed = true)
          ?: CreatorEntity(c.id, c.name, c.url, coinColor(c.id).name, addedAt = now, source = "backup")
      }
  creators().upsert(added)
  val creatorIds = known.keys + added.map { it.id }
  val videoIds = (backup.folders.flatMap { it.pinned } + backup.playlists.flatMap { it.videos }).distinct()
  videos().insertIfAbsent(videoIds.map { VideoEntity(it, title = "", fetchedAt = now) })

  val folders = library().folders()
  backup.folders.forEach { f ->
    val id =
      folders.firstOrNull { it.name.equals(f.name, ignoreCase = true) }?.id
        ?: createFolder(f.name, FolderColor.entries.firstOrNull { it.name == f.color }, now)
    folders().addCreators(f.creators.filter { it in creatorIds }.map { FolderCreatorEntity(id, it) })
    f.pinned.forEach { folders().pinVideo(FolderVideoEntity(id, it)) }
  }
  backup.playlists.forEach { p ->
    val target =
      if (p.watchLater) {
        ensureWatchLater().id
      } else {
        playlists().all().firstOrNull { !it.isWatchLater && it.name.equals(p.name, ignoreCase = true) }?.id
          ?: createPlaylist(p.name, now)
      }
    p.videos.forEach { addToPlaylist(target, it) }
  }
  BackupCounts(added.size, backup.folders.size, backup.playlists.size)
}
