package com.daniakash.plaintube.modules.data

/** What to do with a folder or playlist whose name is already in the library. */
enum class SameNames {
  Combine,
  KeepBoth,
}

/** A folder in the library, as far as a restore has to know it. */
data class FolderHere(val id: Long, val name: String, val channels: Set<String>, val videos: Set<String>)

/** A playlist in the library, as far as a restore has to know it. */
data class PlaylistHere(val id: String, val name: String, val watchLater: Boolean, val videos: Set<String>)

/** What a restore compares a backup with. */
data class LibraryShape(val followed: Set<String>, val folders: List<FolderHere>, val playlists: List<PlaylistHere>)

/** What happens to one folder of a backup: it is added as [name], or [into] a folder already here gets what is new. */
data class FolderRestore(
  val backup: BackupFolder,
  val into: Long?,
  val name: String,
  val newChannels: List<String>,
  val newVideos: List<String>,
) {
  val changes: Boolean
    get() = into == null || newChannels.isNotEmpty() || newVideos.isNotEmpty()
}

/** What happens to one playlist of a backup; see [FolderRestore]. New videos go at the end. */
data class PlaylistRestore(
  val backup: BackupPlaylist,
  val into: String?,
  val name: String,
  val newVideos: List<String>,
) {
  val changes: Boolean
    get() = into == null || newVideos.isNotEmpty()
}

/**
 * Everything a restore writes, and nothing else. [namesHere] counts the names in the backup that the library has too,
 * whatever is done about them; Watch later is not one, since there is only one.
 */
data class RestorePlan(
  val newChannels: List<BackupCreator>,
  val folders: List<FolderRestore>,
  val playlists: List<PlaylistRestore>,
  val namesHere: Int,
) {
  val changesNothing: Boolean
    get() = newChannels.isEmpty() && folders.none { it.changes } && playlists.none { it.changes }
}

private fun nameKey(name: String): String = name.trim().lowercase()

/** Where something from a backup goes: [into] what is here already, or added as [name]. */
private data class Place<T>(val into: T?, val name: String)

/**
 * A place for each of [names]. Combined ones pair up one to one in order, so two of the same name stay two. Kept ones
 * get the first number that neither the library nor the backup uses.
 */
private fun <T : Any> placesFor(
  names: List<String>,
  here: List<Pair<String, T>>,
  sameNames: SameNames,
): List<Place<T>> {
  val unpaired = here.groupBy({ nameKey(it.first) }, { it.second }).mapValues { ArrayDeque(it.value) }
  val taken = (unpaired.keys + names.map(::nameKey)).toMutableSet()
  return names.map { name ->
    val same = unpaired[nameKey(name)]
    when {
      same == null -> Place(null, name)
      sameNames == SameNames.Combine -> Place(same.removeFirstOrNull(), name)
      else -> Place(null, generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { taken.add(nameKey(it)) })
    }
  }
}

private fun namesIn(names: List<String>, here: List<String>): Int =
  names.map(::nameKey).toSet().intersect(here.map(::nameKey).toSet()).size

/** Works out what restoring [backup] adds to [here]. Nothing that is here is changed, moved or removed. */
fun planRestore(backup: Backup, here: LibraryShape, sameNames: SameNames): RestorePlan {
  val (watchLater, lists) = backup.playlists.partition { it.watchLater }
  val listsHere = here.playlists.filterNot { it.watchLater }
  val watchLaterHere = here.playlists.firstOrNull { it.watchLater }
  val folderPlaces = placesFor(backup.folders.map { it.name }, here.folders.map { it.name to it }, sameNames)
  val listPlaces = placesFor(lists.map { it.name }, listsHere.map { it.name to it }, sameNames)
  return RestorePlan(
    newChannels = backup.creators.filter { it.id !in here.followed },
    folders =
      backup.folders.zip(folderPlaces) { folder, (into, name) ->
        FolderRestore(
          folder,
          into?.id,
          name,
          newChannels = folder.creators - into?.channels.orEmpty(),
          newVideos = folder.pinned - into?.videos.orEmpty(),
        )
      },
    playlists =
      watchLater.map {
        PlaylistRestore(it, watchLaterHere?.id, it.name, it.videos - watchLaterHere?.videos.orEmpty())
      } +
        lists.zip(listPlaces) { list, (into, name) ->
          PlaylistRestore(list, into?.id, name, newVideos = list.videos - into?.videos.orEmpty())
        },
    namesHere =
      namesIn(backup.folders.map { it.name }, here.folders.map { it.name }) +
        namesIn(lists.map { it.name }, listsHere.map { it.name }),
  )
}
