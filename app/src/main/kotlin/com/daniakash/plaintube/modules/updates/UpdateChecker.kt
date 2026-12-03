package com.daniakash.plaintube.modules.updates

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How a check is going. Only one the user asked for ends in [Failed]; the others fail silently. */
enum class UpdateProgress {
  Idle,
  Checking,
  Failed,
}

/** What the app shows about updates. */
data class UpdateStatus(
  val installed: InstalledApp,
  val state: UpdateState = UpdateState(),
  val progress: UpdateProgress = UpdateProgress.Idle,
) {
  val offer: UpdateOffer?
    get() = offerFor(state, installed)

  fun card(now: Long): UpdateManifest? = cardFor(state, installed, now)
}

/**
 * Looks for new versions of PlainTube and remembers what the user chose about them. [status] is null until the saved
 * state is read. [checkIfDue] asks at most once a day and not while the switch is off; [checkNow] always asks. [stop]
 * ends a check when the app leaves the screen. Nothing is ever downloaded or installed.
 */
data class UpdateChecker(
  val status: StateFlow<UpdateStatus?>,
  val checkIfDue: () -> Unit = {},
  val checkNow: () -> Unit = {},
  val stop: () -> Unit = {},
  val later: () -> Unit = {},
  val skip: () -> Unit = {},
  val setAutoCheck: (Boolean) -> Unit = {},
)

/** A checker that never asks and has nothing to offer. */
val NoUpdateChecks =
  UpdateChecker(MutableStateFlow(UpdateStatus(InstalledApp(versionCode = 0, versionName = "", sdk = 0))))

fun installedApp(context: Context): InstalledApp {
  val info = context.packageManager.getPackageInfo(context.packageName, 0)
  return InstalledApp(PackageInfoCompat.getLongVersionCode(info), info.versionName.orEmpty(), Build.VERSION.SDK_INT)
}

/** Asks [source] about updates in [scope] and keeps the answers in [settings]. */
fun updateChecker(
  scope: CoroutineScope,
  settings: DataStore<Preferences>,
  source: UpdateSource,
  installed: InstalledApp,
  now: () -> Long = System::currentTimeMillis,
): UpdateChecker {
  val progress = MutableStateFlow(UpdateProgress.Idle)
  var job: Job? = null

  fun change(transform: (UpdateState) -> UpdateState) {
    scope.launch { settings.changeUpdateState(transform) }
  }

  suspend fun ask(): UpdateFetch {
    progress.value = UpdateProgress.Checking
    // Saved before the request, so leaving the app halfway counts as a try too.
    settings.changeUpdateState { it.copy(triedAt = now()) }
    return source.latest().also { fetch ->
      if (fetch is UpdateFetch.Latest) {
        settings.changeUpdateState { it.copy(checkedAt = now(), latest = fetch.update).withoutInstalled(installed) }
      }
    }
  }

  fun start(asked: Boolean) {
    if (job?.isActive == true) return
    job = scope.launch {
      settings.changeUpdateState { it.withoutInstalled(installed) }
      val fetch = if (asked || isCheckDue(settings.updateState().first(), now())) ask() else null
      progress.value = if (asked && fetch is UpdateFetch.Failed) UpdateProgress.Failed else UpdateProgress.Idle
    }
  }

  fun stop() {
    job?.cancel()
    job = null
    progress.value = UpdateProgress.Idle
  }

  return UpdateChecker(
    status =
      combine(settings.updateState(), progress) { state, step -> UpdateStatus(installed, state, step) }
        .stateIn(scope, SharingStarted.Eagerly, null),
    checkIfDue = { start(asked = false) },
    checkNow = { start(asked = true) },
    stop = ::stop,
    later = { change { it.copy(laterAt = now(), skipped = null) } },
    skip = { change { it.copy(skipped = it.latest?.versionCode) } },
    setAutoCheck = { on ->
      if (!on) stop()
      change { it.copy(autoCheck = on) }
    },
  )
}
