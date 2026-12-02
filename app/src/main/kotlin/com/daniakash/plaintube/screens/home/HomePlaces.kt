package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Immutable
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import java.util.WeakHashMap

/** The content type of the feed's video items, which tells them from the rows above and below. */
internal const val VIDEO_ITEM = "video"

/** The newest [cards] of a tab, from its newest video down. [complete] when there are no older ones. */
@Immutable data class FeedCards(val cards: List<FeedCard>, val complete: Boolean)

/**
 * Where reading got to in a tab: [videoId] with its top [offset] px below the feed's top edge, or the very top (null).
 */
data class FeedPlace(val videoId: String?, val offset: Int)

internal val TopOfFeed = FeedPlace(null, 0)

/**
 * What is remembered of a tab while it is not on screen. Plain values only, so nothing here keeps a screen alive or
 * reads the database.
 */
internal data class TabMemory(
  val feed: FeedCards? = null,
  val pickUp: List<FeedCard> = emptyList(),
  val place: FeedPlace = TopOfFeed,
  val newestSeen: String? = null,
)

internal typealias TabMemories = MutableMap<HomeTab, TabMemory>

private val memoriesByLibrary = WeakHashMap<PlainTubeDatabase, TabMemories>()

/** What Home remembers of each tab of [db], for as long as the process lives. Main thread only. */
internal fun tabMemories(db: PlainTubeDatabase): TabMemories = memoriesByLibrary.getOrPut(db) { mutableMapOf() }

internal fun TabMemories.change(tab: HomeTab, change: TabMemory.() -> TabMemory) {
  this[tab] = (this[tab] ?: TabMemory()).change()
}

/** Forgets every tab's videos and place, once the library they came from was deleted. */
fun forgetHomeTabs(db: PlainTubeDatabase) {
  memoriesByLibrary.remove(db)
}

/**
 * Where reading goes on in [now] after being at [videoId] in [before]: that video, else the next older one still there,
 * else, once [now] is the whole feed, the nearest newer one. Null when there is none.
 */
internal fun placeIn(now: FeedCards, before: List<FeedCard>, videoId: String): Int? {
  val index = HashMap<String, Int>()
  now.cards.forEachIndexed { i, card -> index[card.id] = i }
  val was = before.indexOfFirst { it.id == videoId }
  if (was < 0) return index[videoId]
  val older = before.subList(was, before.size).firstNotNullOfOrNull { index[it.id] }
  return older ?: if (now.complete) before.subList(0, was).asReversed().firstNotNullOfOrNull { index[it.id] } else null
}

/** How many items the feed has above its first video. */
internal fun itemsAboveVideos(tab: HomeTab, pickUp: List<FeedCard>): Int =
  2 + (if (tab == HomeTab.Unsorted) 1 else 0) + (if (pickUp.isEmpty()) 0 else 1)

/** The place this list shows now; null before its first layout, or while no video is in view. */
internal fun LazyListState.place(): FeedPlace? {
  val shown = layoutInfo.visibleItemsInfo
  return when {
    shown.isEmpty() -> null
    firstVisibleItemIndex == 0 -> TopOfFeed
    else ->
      shown
        .firstOrNull { it.contentType == VIDEO_ITEM && it.offset + it.size > 0 }
        ?.let { FeedPlace(it.key as String, it.offset) }
  }
}
