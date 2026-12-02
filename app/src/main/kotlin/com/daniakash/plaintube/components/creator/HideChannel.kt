package com.daniakash.plaintube.components.creator

import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Hides the channel [id] from Home, folders, search and refresh, with Undo on the snackbar. */
fun hideChannel(scope: CoroutineScope, library: PlainTubeDatabase, snackbars: Snackbars, id: String, name: String) {
  scope.launch {
    library.library().setHidden(id, true)
    snackbars.show("$name hidden") { scope.launch { library.library().setHidden(id, false) } }
  }
}

/** Brings the hidden channel [id] back everywhere. */
fun showChannel(scope: CoroutineScope, library: PlainTubeDatabase, snackbars: Snackbars, id: String, name: String) {
  scope.launch {
    library.library().setHidden(id, false)
    snackbars.show("$name is back", null)
  }
}
