package com.daniakash.plaintube.modules.updates

import java.time.DateTimeException
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val SCHEMA = 1
private const val MAX_NOTES = 5
private const val MAX_NOTE_LENGTH = 140

/** Digits are spelled out because Android's `\d` also takes digits of other scripts. */
private val VersionName = Regex("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")

/** Characters that have no place in one line of plain text, such as line breaks and direction overrides. */
private val Unprintable = Regex("[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}]+")

/** What a release says about itself, in the `update.json` published with it. */
@Serializable
data class UpdateManifest(
  val schema: Int,
  val versionCode: Long,
  val versionName: String,
  val minSdk: Int,
  val published: String,
  val important: Boolean = false,
  val notes: List<String> = emptyList(),
  val apk: UpdateApk,
)

@Serializable data class UpdateApk(val size: Long)

private val ManifestJson = Json { ignoreUnknownKeys = true }

fun encodeManifest(manifest: UpdateManifest): String =
  ManifestJson.encodeToString(UpdateManifest.serializer(), manifest)

/** Reads a manifest, with its notes cut to plain lines of text; null for anything PlainTube cannot rely on. */
fun parseManifest(text: String): UpdateManifest? =
  try {
    ManifestJson.decodeFromString(UpdateManifest.serializer(), text)
      .takeIf { it.schema == SCHEMA && it.isSound() }
      ?.let { it.copy(notes = plainNotes(it.notes)) }
  } catch (_: SerializationException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

private fun UpdateManifest.isSound(): Boolean =
  versionCode > 0 && VersionName.matches(versionName) && minSdk > 0 && apk.size > 0 && isDay(published)

private fun isDay(text: String): Boolean =
  try {
    LocalDate.parse(text)
    true
  } catch (_: DateTimeException) {
    false
  }

private fun plainNotes(notes: List<String>): List<String> =
  notes.map { it.take(MAX_NOTE_LENGTH).replace(Unprintable, " ").trim() }.filter { it.isNotEmpty() }.take(MAX_NOTES)
