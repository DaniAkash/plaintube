package com.daniakash.plaintube.testing

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

private const val ID_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-"
private val Words =
  listOf("Orbit", "Kitchen", "Bench", "Signal", "Pixel", "Harbor", "Lantern", "Quiet", "Copper", "Field", "Atlas")
private val NonAscii =
  listOf("Café Lumière", "Ünter Wald", "東京の台所", "Ñandú Studio", "Øresund Notes", "Łódź Builds", "Κύμα", "Дом", "שלום")

/** The channel IDs [syntheticSubscriptionsCsv] writes, in order. */
fun syntheticChannelIds(count: Int, seed: Long = 7): List<String> {
  val random = Random(seed)
  val ids = LinkedHashSet<String>()
  while (ids.size < count) ids += "UC" + (1..22).map { ID_CHARS[random.nextInt(ID_CHARS.length)] }.joinToString("")
  return ids.toList()
}

/** The title written for row [i], before CSV quoting. Quirks sit at fixed rows so tests can find them. */
fun syntheticTitle(i: Int): String =
  when {
    i == 3 -> "Bread, Butter and Beyond"
    i == 5 -> "The \"Quiet\" Workshop"
    i == 8 -> ""
    i in 10 until 20 -> if (i % 2 == 0) "  ${Words[i % Words.size]} Talks" else "${Words[i % Words.size]} Lab  "
    i == 20 -> "Night Sky 🌙 Diaries"
    i in 21 until 47 -> "${NonAscii[i % NonAscii.size]} $i"
    i == 47 -> "A Very Long Channel Name That Goes On For Fifty Five Ch"
    else -> "${Words[i % Words.size]} ${Words[(i / Words.size) % Words.size]} $i"
  }

private fun csvCell(s: String) =
  if (s.any { it == ',' || it == '"' || it == '\n' }) "\"${s.replace("\"", "\"\"")}\"" else s

/**
 * A subscriptions.csv shaped like a real Takeout export: LF endings, no BOM, `http://` URLs, a quoted comma, a doubled
 * quote, an empty title, ten padded titles, 27 non-ASCII titles (one outside the BMP) and five trailing blank lines.
 * Every ID and title is invented.
 */
fun syntheticSubscriptionsCsv(count: Int = 1000, seed: Long = 7): String {
  require(count >= 48) { "the quirks need at least 48 rows" }
  val rows =
    syntheticChannelIds(count, seed).mapIndexed { i, id ->
      "$id,http://www.youtube.com/channel/$id,${csvCell(syntheticTitle(i))}"
    }
  return (listOf("Channel Id,Channel Url,Channel Title") + rows).joinToString("\n") + "\n\n\n\n\n"
}

/** A watch-history.json entry. */
fun historyJsonEntry(
  videoId: String?,
  title: String,
  channelId: String?,
  channelName: String = "Channel",
  time: String = "2026-11-07T21:00:00.000Z",
  ad: Boolean = false,
): String {
  val url = videoId?.let { ",\"titleUrl\":\"https://www.youtube.com/watch?v=$it\"" }.orEmpty()
  val channel =
    channelId
      ?.let { ",\"subtitles\":[{\"name\":\"$channelName\",\"url\":\"https://www.youtube.com/channel/$it\"}]" }
      .orEmpty()
  val details = if (ad) ",\"details\":[{\"name\":\"From Google Ads\"}]" else ""
  return "{\"header\":\"YouTube\",\"title\":\"Watched $title\"$url$channel,\"time\":\"$time\"," +
    "\"products\":[\"YouTube\"]$details}"
}

/** A watch-history.html cell, laid out as Takeout does. */
fun historyHtmlCell(videoId: String?, title: String, channelId: String?, date: String, ad: Boolean = false): String {
  val video =
    videoId?.let { "Watched <a href=\"https://www.youtube.com/watch?v=$it\">$title</a><br>" }
      ?: "Watched a video that has been removed<br>"
  val channel = channelId?.let { "<a href=\"https://www.youtube.com/channel/$it\">Channel</a><br>" }.orEmpty()
  val caption =
    if (ad) "<div class=\"content-cell mdl-typography--caption\"><b>Details:</b><br> From Google Ads<br></div>" else ""
  return "<div class=\"outer-cell\"><div class=\"mdl-grid\"><div class=\"header-cell\"><p>YouTube<br></p></div>" +
    "<div class=\"content-cell mdl-typography--body-1\">$video$channel$date<br></div>$caption</div></div>"
}

fun historyHtml(cells: List<String>): String =
  "<html><head><style>.content-cell{}</style></head><body><div class=\"mdl-grid\">${cells.joinToString("")}" +
    "</div></body></html>"

/** Zips [files] (path to text) the way Takeout does. */
fun zipOf(files: Map<String, String>): ByteArray {
  val out = ByteArrayOutputStream()
  ZipOutputStream(out).use { zip ->
    files.forEach { (path, text) ->
      zip.putNextEntry(ZipEntry(path))
      zip.write(text.toByteArray())
      zip.closeEntry()
    }
  }
  return out.toByteArray()
}
