package com.daniakash.plaintube.modules.updates

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val TIME_LIMIT = 20.seconds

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

/** Everything one check needs. */
private data class CheckContext(
  val settings: DataStore<Preferences>,
  val source: UpdateSource,
  val installed: InstalledApp,
  val now: () -> Long,
  val progress: MutableStateFlow<UpdateProgress>,
)

private suspend fun CheckContext.ask(): UpdateFetch {
  progress.value = UpdateProgress.Checking
  // Saved before the request, so leaving the app halfway counts as a try too.
  settings.changeUpdateState { it.copy(triedAt = now()) }
  // Looking up the address can outlast the client's own time limit on a bad connection.
  val fetch = withTimeoutOrNull(TIME_LIMIT) { source.latest() } ?: UpdateFetch.NoAnswer("Timed out")
  // Leaving the app must not lose an answer, or GitHub would be asked again within the day.
  if (fetch is UpdateFetch.Answer) {
    withContext(NonCancellable) { settings.changeUpdateState { it.after(fetch, now(), installed) } }
  }
  return fetch
}

/** What is remembered once GitHub answered: only a release that could be read replaces the one already known. */
private fun UpdateState.after(answer: UpdateFetch.Answer, now: Long, installed: InstalledApp): UpdateState {
  val answered = copy(answeredAt = now)
  return when (answer) {
    is UpdateFetch.Latest ->
      answered.copy(checkedAt = now, noRelease = false, latest = answer.update).withoutInstalled(installed)
    UpdateFetch.NoRelease -> answered.copy(noRelease = true)
    is UpdateFetch.Unusable -> answered
  }
}

/** Drops an update that was installed, then asks for a newer one when the user did or when that is due. */
private suspend fun CheckContext.check(asked: Boolean) {
  settings.changeUpdateState { it.withoutInstalled(installed) }
  val fetch = if (asked || isCheckDue(settings.updateState().first(), now())) ask() else null
  val failed = fetch is UpdateFetch.Unusable || fetch is UpdateFetch.NoAnswer
  progress.value = if (asked && failed) UpdateProgress.Failed else UpdateProgress.Idle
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
  val context = CheckContext(settings, source, installed, now, progress)
  var job: Job? = null

  fun start(asked: Boolean) {
    val running = job?.takeIf { it.isActive }
    if (running != null && (!asked || progress.value == UpdateProgress.Checking)) return
    job = scope.launch {
      // An automatic check still finding out whether it is due must not swallow one the user asked for.
      running?.cancelAndJoin()
      context.check(asked)
    }
  }

  fun stop() {
    job?.cancel()
    job = null
    progress.value = UpdateProgress.Idle
  }

  fun change(transform: (UpdateState) -> UpdateState) {
    scope.launch { settings.changeUpdateState(transform) }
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
