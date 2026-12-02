package com.daniakash.plaintube.modules.takeout

/** What a file inside a Takeout export turned out to be, judged by its content because names are translated. */
enum class TakeoutKind {
  Subscriptions,
  PlaylistIndex,
  PlaylistVideos,
  History,
  Other,
  Unreadable,
}

/** A recognised file: where it was, what it held and how many rows; [head] is its first characters. */
data class TakeoutFile(val path: String, val kind: TakeoutKind, val rows: Int, val format: String?, val head: String)

data class TakeoutCreator(val id: String, val url: String, val name: String)

data class TakeoutPlaylist(val id: String, val title: String, val watchLater: Boolean, val videoIds: List<String>)

/** One watch history entry. [videoId] is null when YouTube removed the video; [watchedAt] is epoch millis. */
data class TakeoutWatch(
  val videoId: String?,
  val title: String,
  val channelId: String?,
  val channelName: String,
  val watchedAt: Long?,
  val ad: Boolean,
)

/** History entries dropped on purpose, by reason. */
data class LeftOut(val ads: Int = 0, val removed: Int = 0, val outside: Int = 0, val shorts: Int = 0)

/** Everything read from one export, before the user picks what to keep. */
data class TakeoutSummary(
  val files: List<TakeoutFile>,
  val creators: List<TakeoutCreator>,
  val playlists: List<TakeoutPlaylist>,
  val history: List<TakeoutWatch>,
  val leftOut: LeftOut,
  val warnings: List<String>,
) {
  val isEmpty: Boolean
    get() = creators.isEmpty() && playlists.isEmpty() && history.isEmpty()
}

/** A file the user picked; [open] is called once. */
data class PickedFile(val name: String, val open: () -> java.io.InputStream)

/** Why an export could not be read, worded for the user. */
class TakeoutReadError(message: String) : Exception(message)
