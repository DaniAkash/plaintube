package com.daniakash.plaintube.modules.data

import com.daniakash.plaintube.testing.channelId
import com.daniakash.plaintube.testing.opened
import com.daniakash.plaintube.testing.problemWith
import com.daniakash.plaintube.testing.sampleBackup
import com.daniakash.plaintube.testing.videoId
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private fun backupText(creators: String = "", folders: String = "", playlists: String = "", version: String = "2") =
  """{"app":"plaintube","version":$version,"exported":"x","creators":[$creators],"folders":[$folders],
    "playlists":[$playlists]}"""

class BackupFileTest {
  @get:Rule val folder = TemporaryFolder()

  private fun problemWith(text: String) = problemWith(text.toByteArray())

  @Test
  fun bothVersionsAreReadInFull() {
    val v1 = opened(sampleBackup("v1.json"))
    assertEquals(0, v1.leftOut)
    assertEquals(listOf(false, false, false), v1.backup.creators.map { it.hidden })
    assertEquals(listOf("Kitchen", "Code"), v1.backup.folders.map { it.name })
    assertEquals(listOf(2, 3, 1), v1.backup.playlists.map { it.videos.size })

    val v2 = opened(sampleBackup("v2.json"))
    assertEquals(0, v2.leftOut)
    assertEquals(listOf("Quiet Workshop"), v2.backup.creators.filter { it.hidden }.map { it.name })
    assertEquals(listOf("Kitchen", "Code", "Code"), v2.backup.folders.map { it.name })
  }

  @Test
  fun aNewerFormatIsRefusedEvenInAnotherShape() {
    assertEquals(BackupProblem.NewerApp, problemWith(backupText(version = "3")))
    assertEquals(BackupProblem.NewerApp, problemWith("""{"app":"plaintube","version":3,"library":{"made":[1]}}"""))
  }

  @Test
  fun whatIsNotAWholeBackupIsRefused() {
    val whole = sampleBackup("v2.json")
    val others =
      listOf(
        "",
        "not json",
        "[]",
        "null",
        """{"app":"something-else","exported":"x","creators":[],"folders":[],"playlists":[]}""",
        """{"creators":[],"folders":[],"playlists":[]}""",
        """{"app":"plaintube"}""",
        backupText(version = "0"),
        """{"app":""" + "[".repeat(100_000),
      )
    others.forEach { assertEquals(it.take(40), BackupProblem.NotABackup, problemWith(it)) }
    assertEquals(BackupProblem.NotABackup, problemWith(whole.copyOf(whole.size / 2)))
    assertEquals(BackupProblem.NotABackup, problemWith(ByteArray(4_096) { (it * 31).toByte() }))
  }

  @Test
  fun aDeepUnknownPartIsSkipped() {
    val deep = "[".repeat(50_000) + "]".repeat(50_000)
    assertNull(problemWith(backupText().replaceFirst("{", """{"later":$deep,""")))
  }

  @Test
  fun aFileIsReadOnlyUpToTheLimit() {
    val large = File(folder.root, "large.json")
    val twentyMegabytes = 20 * 1024 * 1024
    large.outputStream().buffered().use { out ->
      val text = backupText()
      out.write(text.toByteArray())
      repeat(twentyMegabytes - text.length) { out.write(' '.code) }
    }
    assertNull(readBackup { large.inputStream() }.problem)
    large.appendText(" ")
    assertEquals(BackupProblem.TooLarge, readBackup { large.inputStream() }.problem)

    var given = 0L
    val endless =
      object : InputStream() {
        override fun read(): Int = ' '.code.also { given++ }
      }
    assertEquals(BackupProblem.TooLarge, readBackup { endless }.problem)
    assertEquals(true, given < 2L * twentyMegabytes)
  }

  @Test
  fun aFileThatCannotBeOpenedOrReadSaysSo() {
    val unreadable = BackupReading(problem = BackupProblem.Unreadable)
    assertEquals(unreadable, readBackup { null })
    assertEquals(unreadable, readBackup { throw FileNotFoundException("gone") })
    assertEquals(unreadable, readBackup { throw SecurityException("no longer allowed") })
    val breaking =
      object : InputStream() {
        override fun read(): Int = throw IOException("unplugged")
      }
    assertEquals(unreadable, readBackup { breaking })
  }

  @Test
  fun aByteOrderMarkDoesNotMatter() {
    assertEquals(opened(sampleBackup("v2.json")), opened("﻿" + sampleBackup("v2.json").decodeToString()))
  }

  @Test
  fun whatCannotBeAChannelOrAVideoIsLeftOutAndCounted() {
    val good = channelId("good")
    val opened =
      opened(
        backupText(
          creators =
            """{"id":"$good","name":"Good","url":"https://example.com/"},{"id":"$good","name":"Again","url":""},
              {"id":"UCshort","name":"Short","url":""}""",
          folders =
            """{"name":"Code","color":"Sky","creators":["$good","$good","UCshort","${channelId("unlisted")}"],
              "videos":["${videoId("a")}","a&list=PL12"]}""",
          playlists = """{"name":"Mix","videos":["b1bbbbbbbbb&x=1","${videoId("b")}","","${videoId("b")}"]}""",
        ),
      )
    assertEquals(
      listOf(BackupCreator(good, "Good", "https://www.youtube.com/channel/$good")),
      opened.backup.creators,
    )
    assertEquals(listOf(BackupFolder("Code", "Sky", listOf(good), listOf(videoId("a")))), opened.backup.folders)
    assertEquals(listOf(BackupPlaylist("Mix", videos = listOf(videoId("b")))), opened.backup.playlists)
    assertEquals(5, opened.leftOut)
  }

  @Test
  fun missingNamesGetOneAndEndlessNamesAreCut() {
    val id = channelId("noname")
    val backup =
      opened(
          backupText(
            creators = """{"id":"$id","name":" ","url":""}""",
            folders =
              """{"name":"","color":"Sky","creators":[]},{"name":"${"a".repeat(5_000)}","color":"","creators":[]}""",
            playlists = """{"name":"  ","videos":[]}""",
          ),
        )
        .backup
    assertEquals(id, backup.creators.single().name)
    assertEquals(listOf("Untitled folder", "a".repeat(200)), backup.folders.map { it.name })
    assertEquals("Untitled playlist", backup.playlists.single().name)
  }

  @Test
  fun thereIsOneWatchLater() {
    val lists =
      opened(
          backupText(
            playlists =
              """{"name":"Mix","videos":[]},{"name":"WL","watchLater":true,"videos":["${videoId("a")}"]},
                {"name":"","watchLater":true,"videos":["${videoId("a")}","${videoId("b")}"]}""",
          ),
        )
        .backup
        .playlists
    assertEquals(
      listOf(
        BackupPlaylist("Watch later", watchLater = true, listOf(videoId("a"), videoId("b"))),
        BackupPlaylist("Mix", videos = emptyList()),
      ),
      lists,
    )
  }

  @Test
  fun theFileNameHasTheDate() {
    assertEquals("plaintube-backup-2026-12-03.json", backupFileName(LocalDate.of(2026, 12, 3)))
  }
}
