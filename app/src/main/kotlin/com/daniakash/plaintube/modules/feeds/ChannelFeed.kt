package com.daniakash.plaintube.modules.feeds

import com.daniakash.plaintube.modules.playback.isVideoId
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/** Reads the uploads out of a channel's Atom feed. Entries without a video ID or a date are skipped. */
fun parseChannelFeed(xml: String, channelId: String): List<FeedVideo> =
  Jsoup.parse(xml, "", Parser.xmlParser()).select("entry").mapNotNull { it.toFeedVideo(channelId) }

/** The channel's name, which its feed gives as the feed's own title. */
fun parseChannelName(xml: String): String? =
  Jsoup.parse(xml, "", Parser.xmlParser()).selectFirst("feed > title")?.text()?.trim()?.takeIf { it.isNotEmpty() }

private fun Element.toFeedVideo(channelId: String): FeedVideo? {
  val id = selectFirst("yt|videoId")?.text()?.trim()?.takeIf(::isVideoId)
  val published = selectFirst("published")?.text()?.let(::epochMillis)
  if (id == null || published == null) return null
  val link = select("link[rel=alternate]").attr("href")
  return FeedVideo(
    id = id,
    title = selectFirst("title")?.text().orEmpty(),
    channelId = channelId,
    publishedAt = published,
    isShort = "/shorts/" in link,
  )
}

private fun epochMillis(text: String): Long? =
  try {
    OffsetDateTime.parse(text.trim()).toInstant().toEpochMilli()
  } catch (_: DateTimeParseException) {
    null
  }
