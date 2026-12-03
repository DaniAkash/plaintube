package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query

/** What saving a list of videos as a playlist asks the library; see [saveAsPlaylist]. */
@Dao
interface SavedPlaylistDao {
  /** The playlists of exactly [count] videos, the newest first; Watch later is not one of them. */
  @Query(
    "SELECT * FROM playlist WHERE isWatchLater = 0 AND " +
      "(SELECT COUNT(*) FROM playlist_video WHERE playlistId = playlist.id) = :count ORDER BY position DESC",
  )
  suspend fun playlistsOf(count: Int): List<PlaylistEntity>

  /** The channels of [ids], with a null among them when a video has none. */
  @Query("SELECT DISTINCT creatorId FROM video WHERE id IN (:ids)")
  suspend fun creatorsOf(ids: List<String>): List<String?>

  /** Every folder's channels, in folder order. */
  @Query("SELECT fc.* FROM folder_creator fc JOIN folder f ON f.id = fc.folderId ORDER BY f.position, f.id")
  suspend fun filed(): List<FolderCreatorEntity>

  @Query("SELECT name FROM folder WHERE id = :id") suspend fun folderName(id: Long): String?
}
