package com.daniakash.plaintube.modules.data

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.PlaylistEntity
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val BACKUP_APP = "plaintube"

/** Goes up whenever the file gains something the user made. Keys are only ever added, each with a default. */
internal const val BACKUP_VERSION = 2

/** The name PlainTube gives a backup file made on [day]. */
fun backupFileName(day: LocalDate): String = "plaintube-backup-$day.json"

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

@Serializable data class BackupCreator(val id: String, val name: String, val url: String, val hidden: Boolean = false)

@Serializable
data class BackupFolder(
  val name: String,
  val color: String,
  val creators: List<String>,
  @SerialName("videos") val pinned: List<String> = emptyList(),
)

@Serializable data class BackupPlaylist(val name: String, val watchLater: Boolean = false, val videos: List<String>)

internal val BackupJson = Json {
  prettyPrint = true
  ignoreUnknownKeys = true
  encodeDefaults = true
}

fun encodeBackup(backup: Backup): String = BackupJson.encodeToString(Backup.serializer(), backup)

/** Playlists leaves out a new one that was never named or filled, so a backup does too. */
internal fun PlaylistEntity.isShown(videos: Map<String, List<String>>): Boolean = isWatchLater || named || id in videos

/** Copies the user's own choices out of the library. Video details from YouTube stay out; only IDs travel. */
suspend fun PlainTubeDatabase.exportBackup(now: Long): Backup = withTransaction {
  val followed = creators().all().filter { it.followed }.sortedBy { it.name.lowercase() }
  val members = library().folderCreators().groupBy({ it.folderId }, { it.creatorId })
  val pins = library().folderVideos().groupBy({ it.folderId }, { it.videoId })
  val lists = library().playlistVideos().groupBy({ it.playlistId }, { it.videoId })
  Backup(
    exported = Instant.ofEpochMilli(now).toString(),
    creators = followed.map { BackupCreator(it.id, it.name, it.url, it.hidden) },
    folders =
      library().folders().map { f -> BackupFolder(f.name, f.color, members[f.id].orEmpty(), pins[f.id].orEmpty()) },
    playlists =
      playlists()
        .all()
        .filter { it.isShown(lists) }
        .map { p -> BackupPlaylist(p.name, p.isWatchLater, lists[p.id].orEmpty()) },
  )
}
