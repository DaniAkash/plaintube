package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.daniakash.plaintube.modules.feeds.FeedRefresher

/** Refreshes stale feeds when the app comes on screen and stops refreshing when it leaves; never in the background. */
@Composable
fun FeedSchedule(feeds: FeedRefresher, onboarded: Boolean) {
  LifecycleEventEffect(Lifecycle.Event.ON_START) { if (onboarded) feeds.refreshIfStale() }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { feeds.pause() }
}
