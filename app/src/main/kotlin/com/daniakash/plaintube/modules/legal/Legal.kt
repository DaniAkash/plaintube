package com.daniakash.plaintube.modules.legal

import android.content.Context

/** The policy version the user must have agreed to; raise it whenever PRIVACY.md or TERMS.md changes. */
const val CONSENT_VERSION = 5

const val YOUTUBE_TERMS_URL = "https://www.youtube.com/t/terms"

const val GOOGLE_PRIVACY_URL = "http://www.google.com/policies/privacy"

/** PlainTube's own legal texts, bundled so consent works offline. */
enum class LegalDoc(val asset: String) {
  Privacy("legal/PRIVACY.md"),
  Terms("legal/TERMS.md"),
}

/** One block of a legal text, as the app draws it. */
sealed interface LegalBlock {
  data class Heading(val level: Int, val text: String) : LegalBlock

  data class Paragraph(val text: String) : LegalBlock

  data class Bullet(val text: String) : LegalBlock
}

/** A `[text](url)` link inside a line, by character range in the line with the markup removed. */
data class InlineLink(val start: Int, val end: Int, val url: String)

/** A line of text with its links pulled out. */
data class LinkedText(val text: String, val links: List<InlineLink>)

private val LinkPattern = Regex("""\[([^\]]+)]\(([^)\s]+)\)""")

/** Reads the small Markdown subset the legal texts use: headings, paragraphs and `-` bullets. */
fun parseLegal(markdown: String): List<LegalBlock> {
  val blocks = mutableListOf<LegalBlock>()
  val paragraph = mutableListOf<String>()
  fun flush() {
    if (paragraph.isNotEmpty()) blocks += LegalBlock.Paragraph(paragraph.joinToString(" "))
    paragraph.clear()
  }
  markdown.lineSequence().map(String::trim).forEach { line ->
    when {
      line.isEmpty() -> flush()
      line.startsWith("#") -> {
        flush()
        val level = line.takeWhile { it == '#' }.length
        blocks += LegalBlock.Heading(level, line.drop(level).trim())
      }
      line.startsWith("- ") -> {
        flush()
        blocks += LegalBlock.Bullet(line.removePrefix("- ").trim())
      }
      else -> paragraph += line
    }
  }
  flush()
  return blocks
}

/** Splits `[text](url)` links out of [line]. */
fun linkedText(line: String): LinkedText {
  val out = StringBuilder()
  val links = mutableListOf<InlineLink>()
  var from = 0
  LinkPattern.findAll(line).forEach { match ->
    out.append(line, from, match.range.first)
    val label = match.groupValues[1]
    links += InlineLink(out.length, out.length + label.length, match.groupValues[2])
    out.append(label)
    from = match.range.last + 1
  }
  out.append(line, from, line.length)
  return LinkedText(out.toString(), links)
}

fun readLegal(context: Context, doc: LegalDoc): String =
  context.assets.open(doc.asset).bufferedReader().use { it.readText() }
