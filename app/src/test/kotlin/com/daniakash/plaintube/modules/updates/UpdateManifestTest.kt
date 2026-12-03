package com.daniakash.plaintube.modules.updates

import com.daniakash.plaintube.testing.testUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateManifestTest {
  private val published =
    """
    {
      "schema": 1,
      "versionCode": 2,
      "versionName": "0.2.0",
      "minSdk": 26,
      "published": "2027-01-12",
      "important": false,
      "notes": ["Folders can be shared as a file", "Faster start on older phones"],
      "apk": { "size": 4300000, "sha256": "00ff" },
      "addedLater": { "ignored": true }
    }
    """

  @Test
  fun readsWhatAReleasePublishes() {
    assertEquals(testUpdate(), parseManifest(published))
  }

  @Test
  fun aSavedManifestReadsBackTheSame() {
    val update = testUpdate(important = true)
    assertEquals(update, parseManifest(encodeManifest(update)))
  }

  @Test
  fun anythingElseIsIgnored() {
    listOf(
        "",
        "not json",
        "[]",
        "{}",
        published.dropLast(40),
        published.replace("\"schema\": 1", "\"schema\": 2"),
        published.replace("\"schema\": 1,", ""),
        published.replace("\"versionCode\": 2", "\"versionCode\": 0"),
        published.replace("\"versionCode\": 2", "\"versionCode\": \"two\""),
        published.replace("\"minSdk\": 26", "\"minSdk\": 0"),
        published.replace("4300000", "0"),
        published.replace("2027-01-12", "2027-02-31"),
        published.replace("2027-01-12", "soon"),
      )
      .forEach { assertNull(it, parseManifest(it)) }
  }

  @Test
  fun onlyThreePlainNumbersAreAVersion() {
    listOf("0.2", "v0.2.0", "0.2.0-beta", "0.2.0/../../other", "0.2.0\\n", " 0.2.0", "0.2.x", "٠.٢.٠", "").forEach {
      name ->
      assertNull(name, parseManifest(published.replace("0.2.0", name)))
    }
  }

  @Test
  fun notesAreAtMostFiveShortPlainLines() {
    val long = "x".repeat(200)
    val notes = listOf("One\\nline\\u2028and\\u2029more", " ", "\\u202Eturned", long, "<b>four</b>", "five", "six")
    val text = published.replace(Regex("\"notes\": \\[.*]")) { "\"notes\": [${notes.joinToString { "\"$it\"" }}]" }
    assertEquals(
      listOf("One line and more", "turned", "x".repeat(140), "<b>four</b>", "five"),
      parseManifest(text)?.notes,
    )
  }
}
