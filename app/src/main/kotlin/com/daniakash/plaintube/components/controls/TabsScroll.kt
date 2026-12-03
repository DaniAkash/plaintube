package com.daniakash.plaintube.components.controls

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState

/** Centres the item at [index] unless all of it is already in view; an item out of sight is jumped to. */
suspend fun LazyListState.bringIntoView(index: Int) {
  fun item() = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
  val known = item()
  if (
    known != null &&
      known.offset >= layoutInfo.viewportStartOffset &&
      known.offset + known.size <= layoutInfo.viewportEndOffset
  )
    return
  if (known == null) scrollToItem(index)
  val shown = item() ?: return
  val offCentre = shown.offset + shown.size / 2f - (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
  if (known == null) scrollBy(offCentre) else animateScrollBy(offCentre)
}
