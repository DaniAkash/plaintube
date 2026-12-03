package com.daniakash.plaintube.modules.data

import com.daniakash.plaintube.modules.channels.channelUrl
import com.daniakash.plaintube.modules.channels.isChannelId
import com.daniakash.plaintube.modules.playback.isVideoId
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.serialization.Serializable

/** A library of 1,000 channels and 15,000 saved videos makes a file of about half a megabyte. */
private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

/** The database cannot read a row of more than 2 MB back, so a damaged file's names are cut. */
private const val NAME_MAX = 200

private const val BYTE_ORDER_MARK = "\uFEFF"

/** Why a picked file cannot be restored. */
enum class BackupProblem {
  NotABackup,
  NewerApp,
  TooLarge,
  Unreadable,
}

/** A backup whose every entry can be restored, and how many entries were [leftOut] because they cannot. */
data class OpenedBackup(val backup: Backup, val leftOut: Int)

/** What became of a picked file: either [opened], or the [problem] with it. */
data class BackupReading(val opened: OpenedBackup? = null, val problem: BackupProblem? = null)

/** Read on its own first, so a newer file with another shape is still known for what it is. */
@Serializable private data class BackupHeader(val app: String? = null, val version: Int = 1)

/** Reads the file [open] gives, up to a size no backup comes near. Nothing is written anywhere. */
fun readBackup(open: () -> InputStream?): BackupReading =
  try {
    open()?.use { input ->
      input.readUpTo(MAX_BACKUP_BYTES)?.let { parseBackup(it.decodeToString()) }
        ?: BackupReading(problem = BackupProblem.TooLarge)
    } ?: BackupReading(problem = BackupProblem.Unreadable)
  } catch (_: IOException) {
    BackupReading(problem = BackupProblem.Unreadable)
  } catch (_: SecurityException) {
    BackupReading(problem = BackupProblem.Unreadable)
  }

private fun InputStream.readUpTo(max: Int): ByteArray? {
  val out = ByteArrayOutputStream()
  val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
  var count = read(buffer)
  while (count >= 0 && out.size() + count <= max) {
    out.write(buffer, 0, count)
    count = read(buffer)
  }
  return if (count < 0) out.toByteArray() else null
}

private fun parseBackup(text: String): BackupReading =
  try {
    val json = text.removePrefix(BYTE_ORDER_MARK)
    val header = BackupJson.decodeFromString(BackupHeader.serializer(), json)
    when {
      header.app != BACKUP_APP || header.version < 1 -> BackupReading(problem = BackupProblem.NotABackup)
      header.version > BACKUP_VERSION -> BackupReading(problem = BackupProblem.NewerApp)
      else -> BackupReading(opened = BackupJson.decodeFromString(Backup.serializer(), json).usable())
    }
  } catch (_: IllegalArgumentException) {
    BackupReading(problem = BackupProblem.NotABackup)
  }

private fun String.nameOr(fallback: String): String = trim().take(NAME_MAX).ifEmpty { fallback }

/** A backup file can be edited by hand, so only what can be a channel or a video is kept, and each once per list. */
private fun Backup.usable(): OpenedBackup {
  val channels = creators.filter { isChannelId(it.id) }.distinctBy { it.id }
  val channelIds = channels.map { it.id }.toSet()
  val (watchLater, lists) = playlists.partition { it.watchLater }
  val oneWatchLater =
    if (watchLater.isEmpty()) emptyList()
    else listOf(BackupPlaylist("Watch later", watchLater = true, watchLater.flatMap { it.videos }))
  val unusable =
    (creators.map { it.id } + folders.flatMap { it.creators }).filterNot { it in channelIds }.toSet().size +
      (folders.flatMap { it.pinned } + playlists.flatMap { it.videos }).filterNot(::isVideoId).toSet().size
  return OpenedBackup(
    copy(
      creators = channels.map { it.copy(name = it.name.nameOr(it.id), url = channelUrl(it.id)) },
      folders =
        folders.map { f ->
          f.copy(
            name = f.name.nameOr("Untitled folder"),
            creators = f.creators.filter { it in channelIds }.distinct(),
            pinned = f.pinned.filter(::isVideoId).distinct(),
          )
        },
      playlists =
        (oneWatchLater + lists).map { p ->
          p.copy(name = p.name.nameOr("Untitled playlist"), videos = p.videos.filter(::isVideoId).distinct())
        },
    ),
    unusable,
  )
}
