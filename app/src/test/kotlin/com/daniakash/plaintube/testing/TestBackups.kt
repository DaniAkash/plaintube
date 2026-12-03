package com.daniakash.plaintube.testing

import com.daniakash.plaintube.modules.channels.channelUrl
import com.daniakash.plaintube.modules.data.Backup
import com.daniakash.plaintube.modules.data.BackupCreator
import com.daniakash.plaintube.modules.data.BackupFolder
import com.daniakash.plaintube.modules.data.BackupPlaylist
import com.daniakash.plaintube.modules.data.BackupProblem
import com.daniakash.plaintube.modules.data.OpenedBackup
import com.daniakash.plaintube.modules.data.readBackup
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase

/** A well-formed channel ID that starts with [name]. */
fun channelId(name: String): String = "UC" + name.padEnd(22, 'x')

/** A well-formed video ID that starts with [name]. */
fun videoId(name: String): String = name.padEnd(11, '0')

fun followedChannel(name: String, hidden: Boolean = false): CreatorEntity =
  channelId(name).let {
    CreatorEntity(it, name, channelUrl(it), "Sky", addedAt = 1, source = "takeout", hidden = hidden)
  }

/** One of the sample files kept for each version of the format. */
fun sampleBackup(name: String): ByteArray =
  checkNotNull(OpenedBackup::class.java.getResourceAsStream("/backups/$name")).use { it.readBytes() }

/** The backup in [bytes], read as the app reads a picked file. */
fun opened(bytes: ByteArray): OpenedBackup = checkNotNull(readBackup { bytes.inputStream() }.opened)

fun opened(text: String): OpenedBackup = opened(text.toByteArray())

fun problemWith(bytes: ByteArray): BackupProblem? = readBackup { bytes.inputStream() }.problem

/** What the user made, in their order, without the IDs and dates that differ from phone to phone. */
suspend fun PlainTubeDatabase.madeByUser(): Backup {
  val members = library().folderCreators()
  val pins = library().folderVideos()
  return Backup(
    exported = "",
    creators =
      creators()
        .all()
        .filter { it.followed }
        .sortedBy { it.id }
        .map { BackupCreator(it.id, it.name, it.url, it.hidden) },
    folders =
      library().folders().map { f ->
        BackupFolder(
          f.name,
          f.color,
          members.filter { it.folderId == f.id }.map { it.creatorId }.sorted(),
          pins.filter { it.folderId == f.id }.map { it.videoId }.sorted(),
        )
      },
    playlists = playlists().all().map { p -> BackupPlaylist(p.name, p.isWatchLater, playlists().videoIds(p.id)) },
  )
}
