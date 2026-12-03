package com.daniakash.plaintube.modules.updates

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Kept apart from AppSettings, whose every field is written again with each change of a setting. */
private object UpdateKeys {
  val autoCheck = booleanPreferencesKey("update_auto_check")
  val triedAt = longPreferencesKey("update_tried_at")
  val answeredAt = longPreferencesKey("update_answered_at")
  val checkedAt = longPreferencesKey("update_checked_at")
  val noRelease = booleanPreferencesKey("update_no_release")
  val latest = stringPreferencesKey("update_latest")
  val laterAt = longPreferencesKey("update_later_at")
  val skipped = longPreferencesKey("update_skipped")
}

private fun Preferences.toUpdateState(): UpdateState =
  UpdateState(
    autoCheck = this[UpdateKeys.autoCheck] ?: UpdateState().autoCheck,
    triedAt = this[UpdateKeys.triedAt],
    answeredAt = this[UpdateKeys.answeredAt],
    checkedAt = this[UpdateKeys.checkedAt],
    noRelease = this[UpdateKeys.noRelease] ?: UpdateState().noRelease,
    latest = this[UpdateKeys.latest]?.let(::parseManifest),
    laterAt = this[UpdateKeys.laterAt],
    skipped = this[UpdateKeys.skipped],
  )

private fun <T> MutablePreferences.put(key: Preferences.Key<T>, value: T?) {
  if (value == null) remove(key) else this[key] = value
}

fun DataStore<Preferences>.updateState(): Flow<UpdateState> = data.map { it.toUpdateState() }.distinctUntilChanged()

/** Writes the state [transform] returns in one edit. */
suspend fun DataStore<Preferences>.changeUpdateState(transform: (UpdateState) -> UpdateState) {
  edit { prefs ->
    val next = transform(prefs.toUpdateState())
    prefs[UpdateKeys.autoCheck] = next.autoCheck
    prefs.put(UpdateKeys.triedAt, next.triedAt)
    prefs.put(UpdateKeys.answeredAt, next.answeredAt)
    prefs.put(UpdateKeys.checkedAt, next.checkedAt)
    prefs[UpdateKeys.noRelease] = next.noRelease
    prefs.put(UpdateKeys.latest, next.latest?.let(::encodeManifest))
    prefs.put(UpdateKeys.laterAt, next.laterAt)
    prefs.put(UpdateKeys.skipped, next.skipped)
  }
}
