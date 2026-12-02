package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
  @Insert suspend fun insert(folder: FolderEntity): Long

  @Query("SELECT COUNT(*) FROM folder") suspend fun count(): Int

  @Query("UPDATE folder SET name = :name, color = :color WHERE id = :id")
  suspend fun update(id: Long, name: String, color: String)

  @Query("DELETE FROM folder WHERE id = :id") suspend fun delete(id: Long)

  @Query(
    "SELECT folder.*, " +
      "(SELECT COUNT(*) FROM folder_creator fc JOIN creator c ON c.id = fc.creatorId " +
      "WHERE fc.folderId = folder.id AND c.hidden = 0) AS creatorCount, " +
      // Videos by the folder's shown creators, plus pinned videos by anyone else not hidden; two indexed counts.
      "(SELECT COUNT(*) FROM folder_creator fc2 JOIN creator c2 ON c2.id = fc2.creatorId " +
      "JOIN video v ON v.creatorId = fc2.creatorId " +
      "WHERE fc2.folderId = folder.id AND c2.hidden = 0 AND v.isShort = 0) + " +
      "(SELECT COUNT(*) FROM folder_video fv JOIN video v ON v.id = fv.videoId " +
      "WHERE fv.folderId = folder.id AND v.isShort = 0 AND (v.creatorId IS NULL OR (v.creatorId NOT IN " +
      "(SELECT creatorId FROM folder_creator fc3 WHERE fc3.folderId = folder.id) AND v.creatorId NOT IN " +
      "(SELECT id FROM creator WHERE hidden = 1)))) AS videoCount " +
      "FROM folder ORDER BY position, id",
  )
  fun observeSummaries(): Flow<List<FolderSummary>>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addCreators(links: List<FolderCreatorEntity>)

  @Query("DELETE FROM folder_creator WHERE folderId = :folderId AND creatorId = :creatorId")
  suspend fun removeCreator(folderId: Long, creatorId: String)

  /** The folder's channels, without hidden ones, which stay members and are back once shown again. */
  @Query(
    "SELECT creator.* FROM creator JOIN folder_creator fc ON fc.creatorId = creator.id " +
      "WHERE fc.folderId = :folderId AND creator.hidden = 0 ORDER BY creator.name COLLATE NOCASE",
  )
  fun observeCreators(folderId: Long): Flow<List<CreatorEntity>>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun pinVideo(link: FolderVideoEntity)

  @Query(
    "SELECT * FROM video WHERE isShort = 0 AND (creatorId IN " +
      "(SELECT creatorId FROM folder_creator WHERE folderId = :folderId) " +
      "OR id IN (SELECT videoId FROM folder_video WHERE folderId = :folderId)) AND " +
      NOT_HIDDEN_CREATOR +
      " ORDER BY publishedAt IS NULL, publishedAt DESC",
  )
  fun observeVideos(folderId: Long): Flow<List<VideoEntity>>

  @Query("SELECT * FROM folder WHERE name LIKE '%' || :text || '%' ORDER BY position")
  suspend fun findByName(text: String): List<FolderEntity>
}

/** The order folders show in, on the Folders tab and as Home's tabs. */
@Dao
interface FolderOrderDao {
  @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM folder") suspend fun nextPosition(): Int

  @Query("SELECT id FROM folder ORDER BY position, id") suspend fun orderedIds(): List<Long>

  @Query("UPDATE folder SET position = :position WHERE id = :id") suspend fun setPosition(id: Long, position: Int)
}
