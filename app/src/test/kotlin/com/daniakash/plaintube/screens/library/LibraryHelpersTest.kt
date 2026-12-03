package com.daniakash.plaintube.screens.library

import com.daniakash.plaintube.modules.db.CreatorFolder
import com.daniakash.plaintube.ui.format.shortDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryHelpersTest {
  @Test
  fun lastImportDatesAreShort() {
    assertEquals("Dec 1", shortDate(1_764_590_400_000, ZoneOffset.UTC, Locale.US))
  }

  @Test
  fun foldersAreGroupedByCreatorInFolderOrder() {
    val links = listOf(CreatorFolder("a", "Code"), CreatorFolder("b", "Code"), CreatorFolder("a", "Kitchen"))
    assertEquals(mapOf("a" to listOf("Code", "Kitchen"), "b" to listOf("Code")), foldersByCreator(links))
  }
}
