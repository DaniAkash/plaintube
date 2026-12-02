package com.daniakash.plaintube.modules.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities =
    [
      CreatorEntity::class,
      VideoEntity::class,
      VideoFtsEntity::class,
      FolderEntity::class,
      FolderCreatorEntity::class,
      FolderVideoEntity::class,
      PlaylistEntity::class,
      PlaylistVideoEntity::class,
      WatchHistoryEntity::class,
      PlaybackProgressEntity::class,
      ChannelCheckEntity::class,
      QueueEntity::class,
      QueueVideoEntity::class,
    ],
  version = 5,
  exportSchema = true,
  autoMigrations =
    [
      AutoMigration(from = 1, to = 2, spec = SeedChannelChecks::class),
      AutoMigration(from = 3, to = 4),
      AutoMigration(from = 4, to = 5),
    ],
)
abstract class PlainTubeDatabase : RoomDatabase() {
  abstract fun creators(): CreatorDao

  abstract fun videos(): VideoDao

  abstract fun folders(): FolderDao

  abstract fun folderOrder(): FolderOrderDao

  abstract fun playlists(): PlaylistDao

  abstract val saved: SavedPlaylistDao

  abstract fun history(): HistoryDao

  abstract fun feed(): FeedDao

  abstract fun homeFeed(): HomeFeedDao

  abstract fun pins(): PinDao

  abstract fun library(): LibraryDao

  abstract fun channelChecks(): ChannelCheckDao

  abstract val queue: QueueDao
}

private val openLock = Any()

@Volatile private var shared: PlainTubeDatabase? = null

/** The process's one library database. */
fun libraryDatabase(context: Context): PlainTubeDatabase =
  shared ?: synchronized(openLock) { shared ?: openDatabase(context.applicationContext).also { shared = it } }

/** Opens the on-device library. */
fun openDatabase(context: Context): PlainTubeDatabase =
  Room.databaseBuilder(context, PlainTubeDatabase::class.java, "plaintube.db").addMigrations(*LibraryMigrations).build()

/** Turns what the user typed into an FTS4 prefix query: every word must match the start of a title word. */
fun ftsMatch(text: String): String =
  text.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }.joinToString(" ") { "${it.lowercase()}*" }
