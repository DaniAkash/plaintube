package com.daniakash.plaintube.modules.takeout

import com.daniakash.plaintube.testing.historyHtml
import com.daniakash.plaintube.testing.historyHtmlCell
import com.daniakash.plaintube.testing.historyJsonEntry
import com.daniakash.plaintube.testing.syntheticChannelIds
import com.daniakash.plaintube.testing.syntheticSubscriptionsCsv
import com.daniakash.plaintube.testing.syntheticTitle
import com.daniakash.plaintube.testing.zipOf
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TakeoutReaderTest {
  private val root = "Takeout/YouTube and YouTube Music"
  private val ids = syntheticChannelIds(60)

  private fun picked(name: String, text: String) = PickedFile(name) { text.byteInputStream() }

  private fun pickedZip(files: Map<String, String>) = PickedFile("takeout-20261201.zip") { zipOf(files).inputStream() }

  @Test
  fun readsEveryQuirkOfASubscriptionsFile() {
    val summary = readPicked(listOf(picked("subscriptions.csv", syntheticSubscriptionsCsv(60))))
    val byId = summary.creators.associateBy { it.id }

    assertEquals(60, summary.creators.size)
    assertEquals(ids, summary.creators.map { it.id })
    assertEquals("Bread, Butter and Beyond", byId.getValue(ids[3]).name)
    assertEquals("The \"Quiet\" Workshop", byId.getValue(ids[5]).name)
    assertEquals("the channel ID stands in for an empty title", ids[8], byId.getValue(ids[8]).name)
    (10 until 20).forEach { assertEquals(syntheticTitle(it).trim(), byId.getValue(ids[it]).name) }
    assertEquals("Night Sky 🌙 Diaries", byId.getValue(ids[20]).name)
    assertEquals("http://www.youtube.com/channel/${ids[0]}", byId.getValue(ids[0]).url)
    assertEquals(TakeoutKind.Subscriptions, summary.files.single().kind)
    assertEquals(60, summary.files.single().rows)
  }

  @Test
  fun parsesAThousandRowExportQuickly() {
    val csv = syntheticSubscriptionsCsv(1000)
    val started = System.nanoTime()
    val summary = readPicked(listOf(picked("subscriptions.csv", csv)))
    val millis = (System.nanoTime() - started) / 1_000_000

    assertEquals(1000, summary.creators.size)
    assertEquals(1000, summary.creators.map { it.id }.toSet().size)
    assertTrue("parsed in $millis ms", millis < 2_000)
  }

  @Test
  fun csvRulesHandleBomCrlfAndBlankRows() {
    val rows = parseCsv(Char(0xFEFF) + "a,\"b,c\"\r\n\r\n\"say \"\"hi\"\"\",x\r\n,\n")
    assertEquals(listOf(listOf("a", "b,c"), listOf("say \"hi\"", "x")), rows)
  }

  @Test
  fun historyJsonKeepsFollowedChannelsAndCountsTheRest() {
    val json =
      listOf(
          historyJsonEntry("aaaaaaaaaa1", "Rockets", ids[0], time = "2026-11-07T21:00:00.000Z"),
          historyJsonEntry("aaaaaaaaaa2", "A sponsored clip", null, ad = true),
          historyJsonEntry(null, "a video that has been removed", null),
          historyJsonEntry("shortshort1", "a Short", ids[0]),
          historyJsonEntry("bbbbbbbbbb1", "Someone else", "UCsomeoneElseNotFollowed0000"),
        )
        .joinToString(",", "[", "]")
    val summary =
      readPicked(
        listOf(picked("subscriptions.csv", syntheticSubscriptionsCsv(60)), picked("watch-history.json", json)),
        knownShorts = setOf("shortshort1"),
      )

    val kept = summary.history.single()
    assertEquals("aaaaaaaaaa1", kept.videoId)
    assertEquals("Rockets", kept.title)
    assertEquals(Instant.parse("2026-11-07T21:00:00Z").toEpochMilli(), kept.watchedAt)
    assertEquals(LeftOut(ads = 1, removed = 1, outside = 1, shorts = 1), summary.leftOut)
    assertEquals(5, summary.files.single { it.kind == TakeoutKind.History }.rows)
  }

  @Test
  fun historyHtmlReadsCellsDatesAndAds() {
    val html =
      historyHtml(
        listOf(
          historyHtmlCell("aaaaaaaaaa1", "Rockets", ids[0], "Nov 7, 2026, 9:00:00 PM GMT"),
          historyHtmlCell("aaaaaaaaaa2", "Sponsored", ids[0], "Nov 6, 2026, 9:00:00 PM GMT", ad = true),
          historyHtmlCell(null, "", null, "Nov 5, 2026, 9:00:00 PM GMT"),
          historyHtmlCell("aaaaaaaaaa3", "Odd date", ids[1], "7 de nov. de 2026"),
        ),
      )
    val summary =
      readPicked(listOf(picked("subscriptions.csv", syntheticSubscriptionsCsv(60)), picked("watch-history.html", html)))

    assertEquals(listOf("aaaaaaaaaa1", "aaaaaaaaaa3"), summary.history.map { it.videoId })
    assertEquals(Instant.parse("2026-11-07T21:00:00Z").toEpochMilli(), summary.history[0].watchedAt)
    assertNull("unknown locales keep the entry without a date", summary.history[1].watchedAt)
    assertEquals(LeftOut(ads = 1, removed = 1), summary.leftOut)
    assertEquals("html", summary.files.single { it.kind == TakeoutKind.History }.format)
  }

  @Test
  fun zipWithMixedFilesIsClassifiedByContent() {
    val index =
      "Playlist ID,Add new videos to top,Playlist Title (Original),Playlist Title (Original) Language\n" +
        "PLsynthetic0000000000000001,False,Things to cook,en\n"
    val cook = "Video ID,Playlist Video Creation Timestamp\nccccccccc01,2026-10-01T10:00:00+00:00\nccccccccc02,x\n"
    val later = "Video ID,Playlist Video Creation Timestamp\nwwwwwwwww01,2026-10-01T10:00:00+00:00\n"
    val empty = "Video ID,Playlist Video Creation Timestamp\n"
    val summary =
      readPicked(
        listOf(
          pickedZip(
            mapOf(
              "$root/abonnements/abonnements.csv" to syntheticSubscriptionsCsv(60),
              "$root/playlists/playlists.csv" to index,
              "$root/playlists/Things to cook-videos.csv" to cook,
              "$root/playlists/Watch later-videos.csv" to later,
              "$root/playlists/Nothing yet-videos.csv" to empty,
              "$root/history/watch-history.json" to "[${historyJsonEntry("aaaaaaaaaa1", "Rockets", ids[0])}]",
              "$root/history/search-history.json" to "[{\"header\":\"YouTube\",\"products\":[\"YouTube\"]}]",
              "$root/channels/channel.csv" to "Channel ID,Title\nnot-a-channel,Me\n",
              "$root/broken.json" to "{not json",
              "$root/photo.jpg" to "binary",
            ),
          ),
        ),
      )

    assertEquals(60, summary.creators.size)
    assertEquals(
      listOf(
        TakeoutPlaylist("PLsynthetic0000000000000001", "Things to cook", false, listOf("ccccccccc01", "ccccccccc02")),
        TakeoutPlaylist("WL", "Watch later", true, listOf("wwwwwwwww01")),
      ),
      summary.playlists,
    )
    assertEquals(1, summary.history.size)
    assertEquals(
      listOf(
        TakeoutKind.Subscriptions,
        TakeoutKind.PlaylistIndex,
        TakeoutKind.PlaylistVideos,
        TakeoutKind.PlaylistVideos,
        TakeoutKind.PlaylistVideos,
        TakeoutKind.History,
      ),
      summary.files.map { it.kind },
    )
  }

  @Test
  fun withoutASubscriptionsFileCreatorsComeFromHistory() {
    val json =
      listOf(
          historyJsonEntry("aaaaaaaaaa1", "Rockets", ids[0], channelName = "Orbit Lab"),
          historyJsonEntry("aaaaaaaaaa2", "Ad", ids[1], ad = true),
        )
        .joinToString(",", "[", "]")
    val summary = readPicked(listOf(picked("watch-history.json", json)))

    assertEquals(
      listOf(TakeoutCreator(ids[0], "https://www.youtube.com/channel/${ids[0]}", "Orbit Lab")),
      summary.creators,
    )
    assertEquals(listOf(NO_SUBSCRIPTIONS_WARNING), summary.warnings)
  }

  @Test
  fun explainsWhatCannotBeRead() {
    val tgz = assertThrows(TakeoutReadError::class.java) { readPicked(listOf(picked("takeout.tgz", "x"))) }
    assertTrue(tgz.message!!.contains("reads .zip, not .tgz"))
    val nothing = assertThrows(TakeoutReadError::class.java) { readPicked(listOf(picked("notes.txt", "x"))) }
    assertTrue(nothing.message!!.contains("nothing to read"))
    val noYouTube = assertThrows(TakeoutReadError::class.java) { readPicked(listOf(picked("other.csv", "a,b\n1,2\n"))) }
    assertTrue(noYouTube.message!!.contains("could not find YouTube data"))
    val badZip = assertThrows(TakeoutReadError::class.java) { readPicked(listOf(picked("takeout.zip", "not a zip"))) }
    assertTrue(badZip.message!!.isNotEmpty())
  }
}
