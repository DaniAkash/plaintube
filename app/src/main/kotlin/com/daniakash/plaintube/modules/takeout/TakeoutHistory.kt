package com.daniakash.plaintube.modules.takeout

import java.io.InputStream
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeToSequence
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

private val VideoIdPattern = Regex("""[?&]v=([\w-]{11})""")
private val ChannelIdPattern = Regex("""/channel/(UC[\w-]+)""")
private val AdsPattern = Regex("ads", RegexOption.IGNORE_CASE)
private val OddSpaces = Regex("[\\u00A0\\u202F\\u2009]")

fun videoIdIn(url: String?): String? = url?.let { VideoIdPattern.find(it)?.groupValues?.get(1) }

fun channelIdIn(url: String?): String? = url?.let { ChannelIdPattern.find(it)?.groupValues?.get(1) }

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun parseIso(time: String?): Long? = time?.let {
  try {
    Instant.parse(it).toEpochMilli()
  } catch (_: DateTimeParseException) {
    null
  }
}

/** One entry of `watch-history.json`, or null when it is not a watch entry. */
fun watchFromJson(item: JsonObject): TakeoutWatch? {
  val title = item.text("title")
  val time = item.text("time")
  if (title == null || time == null) return null
  val channel = (item["subtitles"] as? JsonArray)?.firstOrNull() as? JsonObject
  val details = (item["details"] as? JsonArray).orEmpty()
  return TakeoutWatch(
    videoId = videoIdIn(item.text("titleUrl")),
    title = title.removePrefix("Watched ").trim(),
    channelId = channelIdIn(channel?.text("url")),
    channelName = channel?.text("name").orEmpty(),
    watchedAt = parseIso(time),
    ad = details.any { d -> (d as? JsonObject)?.get("name")?.jsonPrimitive?.content?.contains(AdsPattern) == true },
  )
}

private val Lenient = Json { ignoreUnknownKeys = true }

/**
 * Streams a history JSON array item by item, so a large export never sits in memory whole. Returns null when the file
 * holds no watch entries, and throws [SerializationException] when it is not JSON.
 */
@OptIn(ExperimentalSerializationApi::class)
fun historyFromJson(input: InputStream): List<TakeoutWatch>? {
  val out = mutableListOf<TakeoutWatch>()
  Lenient.decodeToSequence(input, JsonElement.serializer(), DecodeSequenceMode.ARRAY_WRAPPED).forEach { element ->
    (element as? JsonObject)?.let(::watchFromJson)?.let(out::add)
  }
  return out.takeIf { it.isNotEmpty() }
}

private val HtmlDates =
  listOf("MMM d, yyyy, h:mm:ss a z", "d MMM yyyy, HH:mm:ss z", "MMM d, yyyy, HH:mm:ss z").map {
    DateTimeFormatter.ofPattern(it, Locale.ENGLISH)
  }

/** Takeout's HTML dates are written in the account's locale; English ones are read, others stay unknown. */
fun parseHtmlDate(text: String): Long? {
  val clean = text.replace(OddSpaces, " ").trim()
  return HtmlDates.firstNotNullOfOrNull { format ->
    try {
      ZonedDateTime.parse(clean, format).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
      null
    }
  }
}

private fun watchFromCell(cell: Element): TakeoutWatch {
  val video = cell.selectFirst("a[href*=watch?v=]")
  val channel = cell.selectFirst("a[href*=/channel/]")
  val lastText = cell.childNodes().filterIsInstance<TextNode>().lastOrNull { it.text().isNotBlank() }?.text()
  return TakeoutWatch(
    videoId = videoIdIn(video?.attr("href")),
    title = video?.text().orEmpty(),
    channelId = channelIdIn(channel?.attr("href")),
    channelName = channel?.text().orEmpty(),
    watchedAt = lastText?.let(::parseHtmlDate),
    ad = cell.parent()?.text()?.contains("Google Ads", ignoreCase = true) == true,
  )
}

/** Reads `watch-history.html`, one entry per content cell. */
fun historyFromHtml(input: InputStream): List<TakeoutWatch> =
  Jsoup.parse(input, Charsets.UTF_8.name(), "")
    .select(".content-cell")
    .filter { it.selectFirst("a[href*=watch?v=]") != null || it.ownText().contains("Watched") }
    .map(::watchFromCell)
