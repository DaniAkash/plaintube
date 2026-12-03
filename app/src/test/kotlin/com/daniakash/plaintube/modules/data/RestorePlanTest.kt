package com.daniakash.plaintube.modules.data

import com.daniakash.plaintube.testing.channelId
import com.daniakash.plaintube.testing.videoId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestorePlanTest {
  private val alpha = channelId("alpha")
  private val beta = channelId("beta")

  private fun folder(name: String, vararg channels: String) = BackupFolder(name, "Sky", channels.toList())

  private fun list(name: String, vararg videos: String) = BackupPlaylist(name, videos = videos.map(::videoId))

  private fun backup(folders: List<BackupFolder> = emptyList(), playlists: List<BackupPlaylist> = emptyList()) =
    Backup(
      exported = "x",
      creators = listOf(BackupCreator(alpha, "Alpha", "")),
      folders = folders,
      playlists = playlists,
    )

  private fun folderHere(id: Long, name: String, vararg channels: String) =
    FolderHere(id, name, channels.toSet(), emptySet())

  private fun listHere(id: String, name: String, vararg videos: String, watchLater: Boolean = false) =
    PlaylistHere(id, name, watchLater, videos.map(::videoId).toSet())

  private fun library(folders: List<FolderHere> = emptyList(), playlists: List<PlaylistHere> = emptyList()) =
    LibraryShape(setOf(beta), folders, playlists)

  @Test
  fun inAnEmptyLibraryEverythingIsNewUnderItsOwnName() {
    val backup = backup(listOf(folder("Code", alpha), folder("Code")), listOf(list("Mix", "a"), list("mix")))
    SameNames.entries.forEach { choice ->
      val plan = planRestore(backup, LibraryShape(emptySet(), emptyList(), emptyList()), choice)
      assertEquals(listOf("Code", "Code"), plan.folders.map { it.name })
      assertEquals(listOf("Mix", "mix"), plan.playlists.map { it.name })
      assertTrue((plan.folders.map { it.into } + plan.playlists.map { it.into }).all { it == null })
      assertEquals(0, plan.namesHere)
      assertFalse(plan.changesNothing)
    }
  }

  @Test
  fun combiningPairsTheSameNamesOneToOneInOrder() {
    val here =
      library(
        listOf(folderHere(7, "code", alpha), folderHere(8, "Code")),
        listOf(listHere("L1", "MIX", "a"), listHere("L2", "Other")),
      )
    val backup =
      backup(
        listOf(folder("Code", alpha, beta), folder("Code", beta), folder("Code")),
        listOf(list("Mix", "b", "a"), list("Mix", "c")),
      )
    val plan = planRestore(backup, here, SameNames.Combine)
    assertEquals(listOf(7L, 8L, null), plan.folders.map { it.into })
    assertEquals(listOf(listOf(beta), listOf(beta), emptyList()), plan.folders.map { it.newChannels })
    assertEquals(listOf("L1", null), plan.playlists.map { it.into })
    assertEquals(listOf(listOf(videoId("b")), listOf(videoId("c"))), plan.playlists.map { it.newVideos })
    assertEquals(2, plan.namesHere)
  }

  @Test
  fun keepingBothTakesTheFirstNumberNobodyUses() {
    val here = library(listOf(folderHere(7, "Code", alpha)), listOf(listHere("L1", "Mix"), listHere("L2", "mix (2)")))
    val backup = backup(listOf(folder("Code", alpha)), listOf(list("Mix"), list("Mix"), list("Mix (4)"), list("New")))
    val plan = planRestore(backup, here, SameNames.KeepBoth)
    assertEquals(listOf("Code (2)"), plan.folders.map { it.name })
    assertEquals(listOf(listOf(alpha)), plan.folders.map { it.newChannels })
    assertEquals(listOf("Mix (3)", "Mix (5)", "Mix (4)", "New"), plan.playlists.map { it.name })
    assertEquals(2, plan.namesHere)
  }

  @Test
  fun watchLaterAlwaysCombinesAndIsNoChoiceToMake() {
    val backup = backup(playlists = listOf(BackupPlaylist("Watch later", true, listOf(videoId("a"), videoId("b")))))
    val here = library(playlists = listOf(listHere("WL", "Watch later", "a", watchLater = true)))
    SameNames.entries.forEach { choice ->
      val plan = planRestore(backup, here, choice)
      assertEquals("WL", plan.playlists.single().into)
      assertEquals(listOf(videoId("b")), plan.playlists.single().newVideos)
      assertEquals(0, plan.namesHere)
    }
  }

  @Test
  fun aPlaylistOfTheUsersOwnCalledWatchLaterStaysApart() {
    val here = library(playlists = listOf(listHere("WL", "Watch later", watchLater = true)))
    val plan = planRestore(backup(playlists = listOf(list("Watch later", "a"))), here, SameNames.Combine)
    assertEquals(null, plan.playlists.single().into)
  }
}
