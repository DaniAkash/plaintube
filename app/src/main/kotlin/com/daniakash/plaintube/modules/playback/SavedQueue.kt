package com.daniakash.plaintube.modules.playback

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * The process's one queue. [queue] answers at once; every [set] is also written to the library, in order and each in
 * one transaction, so a killed app leaves the last whole queue behind. [whenLoaded] runs its action once the saved
 * queue has been read, so that nothing can replace a queue that was not seen yet. Use it from the main thread.
 */
data class SavedQueue(
  val queue: State<PlayQueue?>,
  val set: (PlayQueue?) -> Unit,
  val whenLoaded: (() -> Unit) -> Unit,
)

/**
 * Keeps the queue in [library]; [scope] outlives every screen. Reading starts with the first [SavedQueue.whenLoaded].
 */
fun savedQueue(scope: CoroutineScope, library: PlainTubeDatabase): SavedQueue {
  val queue = mutableStateOf<PlayQueue?>(null)
  val changes = Channel<PlayQueue?>(Channel.CONFLATED)
  val loaded = CompletableDeferred<Unit>()
  val keeper =
    scope.launch(start = CoroutineStart.LAZY) {
      var written = library.readQueue()
      queue.value = written
      loaded.complete(Unit)
      for (change in changes) {
        val next = change?.takeIf { it.isQueue }
        if (next == written) continue
        library.writeQueue(next, written)
        written = next
      }
    }
  return SavedQueue(
    queue,
    set = {
      queue.value = it
      changes.trySend(it)
    },
    whenLoaded = { action ->
      keeper.start()
      if (loaded.isCompleted) action()
      else
        scope.launch {
          loaded.await()
          action()
        }
    },
  )
}
