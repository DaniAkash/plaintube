package com.daniakash.plaintube.testing

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.Uri
import coil3.compose.setSingletonImageLoaderFactory
import coil3.fetch.Fetcher
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.AppShell
import com.daniakash.plaintube.app.LocalAppGraph
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.app.RouteContent
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.SavedQueue
import com.daniakash.plaintube.modules.playback.readQueue
import com.daniakash.plaintube.modules.playback.savedQueue
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import java.io.File
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf

/** An in-memory library and a settings file in [dir], as the activity would provide them. */
fun testGraph(dir: File): AppGraph {
  val context = ApplicationProvider.getApplicationContext<Context>()
  val db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
  val store =
    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
      File(dir, "settings.preferences_pb")
    }
  return AppGraph(library = db, settings = store, queue = loadedQueue(db))
}

/** A test may end and close its library while the last change is still being written; nothing reads it any more. */
private val ClosedAfterTest = CoroutineExceptionHandler { _, e ->
  if (e !is IllegalStateException || "closed" !in e.message.orEmpty()) throw e
}

/** The queue saved in [library], read as a newly started app does, so that the first tap of a test finds it ready. */
fun loadedQueue(library: PlainTubeDatabase): SavedQueue {
  val saved = savedQueue(MainScope() + ClosedAfterTest, library)
  var loaded = false
  saved.whenLoaded { loaded = true }
  while (!loaded) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1))
  return saved
}

fun AppGraph.currentSettings(): AppSettings = runBlocking { settings.appSettings().first() }

private val Offline =
  Fetcher.Factory<Uri> { _, _, _ -> Fetcher { throw IOException("Tests never load images from the network") } }

/** The real shell and screens, starting at [start]. Thumbnails stay blank instead of reaching YouTube. */
@Composable
fun TestApp(graph: AppGraph, start: Route, player: Lazy<EmbedPlayer>? = null, onPlay: (PlayRequest) -> Unit = {}) {
  setSingletonImageLoaderFactory { context -> ImageLoader.Builder(context).components { add(Offline) }.build() }
  PlainTubeTheme(darkTheme = false, useWallpaperColors = false) {
    CompositionLocalProvider(
      LocalAppGraph provides graph,
      LocalPlayQueue provides onPlay,
      LocalEmbedPlayer provides player,
    ) {
      AppShell(start = start, dark = false, onToggleTheme = {}) { RouteContent(it) }
    }
  }
}

fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

fun isHeading(text: String) = hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

/** Waits for a node, five seconds by default, for screens that read from the settings store or the database. */
fun ComposeTestRule.awaitNode(matcher: SemanticsMatcher, timeoutMillis: Long = 5_000) =
  waitUntil(timeoutMillis) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

/** Adds followed creators named [names], with IDs `UC<index>`. */
fun AppGraph.seedCreators(vararg names: String) = runBlocking {
  library
    .creators()
    .upsert(
      names.mapIndexed { i, name ->
        com.daniakash.plaintube.modules.db.CreatorEntity(
          id = "UCtest$i",
          name = name,
          url = "https://www.youtube.com/channel/UCtest$i",
          color = "Sky",
          addedAt = i.toLong(),
          source = "takeout",
        )
      },
    )
}

fun AppGraph.folderNames(): List<String> = runBlocking {
  library.folders().observeSummaries().first().map { it.folder.name }
}

/** Adds folders by name and returns their IDs in order. */
fun AppGraph.seedFolders(vararg names: String): List<Long> = runBlocking {
  names.map { library.createFolder(it, now = 1) }
}

/** Which creators each folder holds, by folder name. */
fun AppGraph.membership(): Map<String, List<String>> = runBlocking {
  library.folders().observeSummaries().first().associate { s ->
    s.folder.name to library.folders().observeCreators(s.folder.id).first().map { it.name }
  }
}

/** Adds a video by [creatorId], published at [at] with [seconds] of length. */
fun AppGraph.seedVideo(id: String, title: String, creatorId: String, at: Long?, seconds: Int?) = runBlocking {
  library
    .videos()
    .upsert(
      listOf(
        com.daniakash.plaintube.modules.db.VideoEntity(
          id,
          title,
          publishedAt = at,
          durationSec = seconds,
          creatorId = creatorId,
          fetchedAt = 1,
        ),
      ),
    )
}

/** Files creators (by index into [seedCreators]) into a folder. */
fun AppGraph.file(folderId: Long, vararg creatorIndexes: Int) = runBlocking {
  library
    .folders()
    .addCreators(creatorIndexes.map { com.daniakash.plaintube.modules.db.FolderCreatorEntity(folderId, "UCtest$it") })
}

/** A Pixel-sized screen, for screens whose controls sit below the fold of Robolectric's default window. */
const val PHONE = "w411dp-h891dp-420dpi"

/** Docks the watch view a play request opened, so the screen under it can be used again. */
fun ComposeTestRule.dockPlayer() {
  awaitNode(hasContentDescription("Dock the player"))
  onNode(hasContentDescription("Dock the player")).performClick()
  waitUntil(timeoutMillis = 5_000) {
    onAllNodes(hasContentDescription("Dock the player")).fetchSemanticsNodes().isEmpty()
  }
}

/** Waits until the queue in the library, as the next start of the app would find it, is what [expected] accepts. */
fun ComposeTestRule.awaitSavedQueue(graph: AppGraph, expected: (PlayQueue?) -> Boolean) =
  waitUntil(timeoutMillis = 5_000) {
    waitForIdle()
    expected(runBlocking { graph.library.readQueue() })
  }

/** Ends the app before its library closes, so that no list on screen is still reading it. */
fun endApp(scenario: ActivityScenario<*>, graph: AppGraph) {
  scenario.close()
  graph.library.close()
}
