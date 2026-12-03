package com.daniakash.plaintube.modules.updates

import com.daniakash.plaintube.testing.testUpdate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Reads the sample that `scripts/tests/run.sh` compares with what the release workflow's script writes. */
class ReleaseManifestTest {
  @Test
  fun readsWhatTheReleaseScriptWrites() {
    val sample = checkNotNull(javaClass.getResource("/release/update.json")).readText()
    assertEquals(
      testUpdate(important = true)
        .copy(
          notes =
            listOf(
              "Folders can be shared as a \"file\" & read back \\ restored",
              "Faster start on older phones: 30 % less, even on Android 8 😀",
            ),
        ),
      parseManifest(sample),
    )
  }
}
