package com.daniakash.plaintube.modules.takeout

import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

private val Tarball = Regex("""\.(tgz|tar\.gz|tar)$""", RegexOption.IGNORE_CASE)

/** The CSV, JSON and HTML entries of a zip, streamed; closing an entry's stream leaves the zip open. */
fun zipEntries(input: InputStream): Sequence<Pair<String, InputStream>> = sequence {
  val zip = ZipInputStream(input)
  val entry =
    object : FilterInputStream(zip) {
      override fun close() = Unit
    }
  while (true) {
    val next = zip.nextEntry ?: break
    if (!next.isDirectory && extension(next.name) in Readable) yield(next.name to entry)
  }
}

private fun unreadableReason(files: List<PickedFile>): String =
  if (files.any { Tarball.containsMatchIn(it.name) }) {
    "PlainTube reads .zip, not .tgz. In Takeout, choose the .zip file type and export again."
  } else {
    "That file has nothing to read. Pick your Takeout .zip, or a .csv, .json or .html file from inside it."
  }

private fun entriesOf(file: PickedFile): Sequence<Pair<String, InputStream>> =
  if (extension(file.name) == "zip") {
    sequence { file.open().use { yieldAll(zipEntries(it)) } }
  } else {
    sequence { file.open().use { yield(file.name to it) } }
  }

private fun summarizeFiles(files: List<PickedFile>, knownShorts: Set<String>): TakeoutSummary =
  try {
    summarizeTakeout(files.asSequence().flatMap(::entriesOf), knownShorts)
  } catch (_: ZipException) {
    throw TakeoutReadError("That zip could not be opened. Download it from Takeout again and retry.")
  }

/** Reads what the user picked: a Takeout zip, or loose files from inside one. */
fun readPicked(files: List<PickedFile>, knownShorts: Set<String> = emptySet()): TakeoutSummary {
  val readable = files.filter { extension(it.name) == "zip" || extension(it.name) in Readable }
  if (readable.isEmpty()) throw TakeoutReadError(unreadableReason(files))
  val summary = summarizeFiles(readable, knownShorts)
  if (summary.isEmpty) {
    throw TakeoutReadError(
      "We could not find YouTube data in that file. Check that YouTube and YouTube Music was ticked in Takeout.",
    )
  }
  return summary
}
