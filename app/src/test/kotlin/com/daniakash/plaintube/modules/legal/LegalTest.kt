package com.daniakash.plaintube.modules.legal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalTest {
  private fun published(name: String) = File("../$name").readText()

  private fun bundled(name: String) = File("src/main/assets/legal/$name").readText()

  @Test
  fun bundledCopiesMatchThePublishedTexts() {
    assertEquals(published("PRIVACY.md"), bundled("PRIVACY.md"))
    assertEquals(published("TERMS.md"), bundled("TERMS.md"))
  }

  @Test
  fun privacyPolicyCoversWhatYouTubeRequires() {
    val text = published("PRIVACY.md")
    listOf(
        "uses YouTube API Services",
        "http://www.google.com/policies/privacy",
        "cookies",
        "advertisements",
        "30 days",
        "Delete all PlainTube data",
        "does not affect anything stored by YouTube",
        "public channel feed",
        "No tracking",
        "Every video is treated as made for kids",
        "cookies are always off in the player",
        "PlainTube can check for a newer version",
        "Backup files you saved are not removed",
      )
      .forEach { assertTrue("privacy policy mentions $it", text.contains(it)) }
  }

  @Test
  fun termsBindUsersToYouTubeTerms() {
    val text = published("TERMS.md")
    assertTrue(
      text.contains("you agree to be bound by the [YouTube Terms of Service](https://www.youtube.com/t/terms)"),
    )
    assertTrue(text.contains("not affiliated with or endorsed by YouTube"))
  }

  @Test
  fun parsesHeadingsParagraphsAndBullets() {
    val blocks = parseLegal("# Title\n\nOne line\nwraps here.\n\n## Part\n\n- first\n- second\n")
    assertEquals(
      listOf(
        LegalBlock.Heading(1, "Title"),
        LegalBlock.Paragraph("One line wraps here."),
        LegalBlock.Heading(2, "Part"),
        LegalBlock.Bullet("first"),
        LegalBlock.Bullet("second"),
      ),
      blocks,
    )
  }

  @Test
  fun pullsLinksOutOfALine() {
    val line = linkedText("See the [Google Privacy Policy](http://g.example/p) and [this](https://x.example).")
    assertEquals("See the Google Privacy Policy and this.", line.text)
    assertEquals(
      listOf(InlineLink(8, 29, "http://g.example/p"), InlineLink(34, 38, "https://x.example")),
      line.links,
    )
  }
}
