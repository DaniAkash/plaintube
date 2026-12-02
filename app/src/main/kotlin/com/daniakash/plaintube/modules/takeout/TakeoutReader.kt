package com.daniakash.plaintube.modules.takeout

import java.io.BufferedInputStream
import java.io.InputStream
import kotlinx.serialization.SerializationException

private const val HEAD_CHARS = 900
private const val HEAD_BYTES = HEAD_CHARS * 4
internal val ChannelId = Regex("""^UC[\w-]{20,}$""")
internal val PlaylistId = Regex("""^(PL|LL|WL|OL|FL)[\w-]*$""")
internal val VideoId = Regex("""^[\w-]{11}$""")
internal val VideosSuffix = Regex("""[-\s]videos?$""", RegexOption.IGNORE_CASE)
internal val WatchLater = Regex("""watch.?later""", RegexOption.IGNORE_CASE)
internal val TitleColumn = Regex("""title.*original""", RegexOption.IGNORE_CASE)
internal val Readable = setOf("csv", "json", "html")

const val NO_SUBSCRIPTIONS_WARNING =
  "No subscriptions file in this export, which Google does now and then. These creators come from your watch " +
    "history instead. Remove any you do not want."

internal fun extension(path: String) = path.substringAfterLast('.', "").lowercase()

internal fun baseName(path: String) = path.substringAfterLast('/')

/** A CSV that has been told apart by its rows. */
internal sealed interface CsvContent {
  data class Subscriptions(val rows: List<List<String>>) : CsvContent

  data class PlaylistIndex(val header: List<String>, val rows: List<List<String>>) : CsvContent

  data class PlaylistVideos(val title: String, val rows: List<List<String>>) : CsvContent

  data object Other : CsvContent
}

internal fun first(row: List<String>) = row.firstOrNull()?.trim().orEmpty()

internal fun classifyCsv(path: String, text: String): CsvContent {
  val rows = parseCsv(text)
  val title = baseName(path).removeSuffix(".csv").removeSuffix(".CSV").replace(VideosSuffix, "")
  val subs = rows.filter { ChannelId.matches(first(it)) }
  val lists = rows.filter { PlaylistId.matches(first(it)) && it.size >= 3 }
  val videos = rows.filter { VideoId.matches(first(it)) }
  return when {
    subs.isNotEmpty() -> CsvContent.Subscriptions(subs)
    lists.isNotEmpty() -> CsvContent.PlaylistIndex(rows.first(), lists)
    videos.isNotEmpty() -> CsvContent.PlaylistVideos(title, videos)
    rows.firstOrNull()?.joinToString(",")?.contains("video id", ignoreCase = true) == true ->
      CsvContent.PlaylistVideos(title, emptyList())
    else -> CsvContent.Other
  }
}

/** Collects what each file adds, then settles the summary once every file is read. */
private class TakeoutAccumulator(private val knownShorts: Set<String>) {
  val files = mutableListOf<TakeoutFile>()
  val creators = LinkedHashMap<String, TakeoutCreator>()
  val playlistIds = mutableMapOf<String, String>()
  val playlistVideos = mutableListOf<CsvContent.PlaylistVideos>()
  val history = mutableListOf<TakeoutWatch>()

  fun add(path: String, input: InputStream) {
    val buffered = BufferedInputStream(input)
    val head = peekHead(buffered)
    when (extension(path)) {
      "csv" -> addCsv(path, buffered.readBytes().toString(Charsets.UTF_8), head)
      "json" -> addJson(path, buffered, head)
      "html" -> addHtml(path, buffered, head)
    }
  }

  private fun addCsv(path: String, text: String, head: String) {
    when (val csv = classifyCsv(path, text)) {
      is CsvContent.Subscriptions -> {
        csv.rows.forEach { row ->
          val id = first(row)
          if (id !in creators) {
            val name = row.getOrNull(2)?.trim().orEmpty().ifEmpty { id }
            creators[id] = TakeoutCreator(id, row.getOrNull(1)?.trim().orEmpty(), name)
          }
        }
        files += TakeoutFile(path, TakeoutKind.Subscriptions, csv.rows.size, "csv", head)
      }
      is CsvContent.PlaylistIndex -> {
        val column = csv.header.indexOfFirst { TitleColumn.containsMatchIn(it) }.takeIf { it >= 0 } ?: 2
        csv.rows.forEach { row -> playlistIds[row.getOrNull(column)?.trim().orEmpty().lowercase()] = first(row) }
        files += TakeoutFile(path, TakeoutKind.PlaylistIndex, csv.rows.size, "csv", head)
      }
      is CsvContent.PlaylistVideos -> {
        playlistVideos += csv
        files += TakeoutFile(path, TakeoutKind.PlaylistVideos, csv.rows.size, "csv", head)
      }
      CsvContent.Other -> Unit
    }
  }

  private fun addJson(path: String, input: InputStream, head: String) {
    val items =
      try {
        historyFromJson(input)
      } catch (_: SerializationException) {
        null
      } catch (_: IllegalArgumentException) {
        null
      } ?: return
    history += items
    files += TakeoutFile(path, TakeoutKind.History, items.size, "json", head)
  }

  private fun addHtml(path: String, input: InputStream, head: String) {
    val items = historyFromHtml(input)
    if (items.isEmpty()) return
    history += items
    files += TakeoutFile(path, TakeoutKind.History, items.size, "html", head)
  }

  fun summary(): TakeoutSummary {
    val warnings = mutableListOf<String>()
    if (creators.isEmpty() && history.isNotEmpty()) {
      history
        .filter { !it.ad && it.channelId != null }
        .forEach { w ->
          val id = checkNotNull(w.channelId)
          creators.getOrPut(id) {
            TakeoutCreator(id, "https://www.youtube.com/channel/$id", w.channelName.ifBlank { id })
          }
        }
      if (creators.isNotEmpty()) warnings += NO_SUBSCRIPTIONS_WARNING
    }
    val (kept, leftOut) = filterHistory(history, creators.keys, knownShorts)
    val playlists =
      playlistVideos
        .filter { it.rows.isNotEmpty() }
        .map { list ->
          val watchLater = WatchLater.containsMatchIn(list.title)
          val id = playlistIds[list.title.lowercase()] ?: if (watchLater) "WL" else "TO-${list.title.lowercase()}"
          TakeoutPlaylist(id, list.title, watchLater, list.rows.map(::first).distinct())
        }
    return TakeoutSummary(files, creators.values.toList(), playlists, kept, leftOut, warnings)
  }
}

internal fun peekHead(input: BufferedInputStream): String {
  input.mark(HEAD_BYTES)
  val bytes = ByteArray(HEAD_BYTES)
  var read = 0
  while (read < bytes.size) {
    val n = input.read(bytes, read, bytes.size - read)
    if (n < 0) break
    read += n
  }
  input.reset()
  return String(bytes, 0, read, Charsets.UTF_8).take(HEAD_CHARS)
}

/** Drops ads, removed videos, known Shorts and channels the user does not follow, counting each. */
fun filterHistory(
  history: List<TakeoutWatch>,
  followed: Set<String>,
  knownShorts: Set<String>,
): Pair<List<TakeoutWatch>, LeftOut> {
  var left = LeftOut()
  val kept = history.filter { w ->
    when {
      w.ad -> false.also { left = left.copy(ads = left.ads + 1) }
      w.videoId == null -> false.also { left = left.copy(removed = left.removed + 1) }
      w.videoId in knownShorts -> false.also { left = left.copy(shorts = left.shorts + 1) }
      w.channelId == null || w.channelId !in followed -> false.also { left = left.copy(outside = left.outside + 1) }
      else -> true
    }
  }
  return kept to left
}

/** Reads every entry in order; each stream is valid only while its entry is being read. */
fun summarizeTakeout(
  entries: Sequence<Pair<String, InputStream>>,
  knownShorts: Set<String> = emptySet(),
): TakeoutSummary {
  val acc = TakeoutAccumulator(knownShorts)
  entries.forEach { (path, input) -> acc.add(path, input) }
  return acc.summary()
}
