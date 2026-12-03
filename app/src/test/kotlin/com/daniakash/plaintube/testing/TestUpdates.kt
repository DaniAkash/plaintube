package com.daniakash.plaintube.testing

import com.daniakash.plaintube.modules.updates.InstalledApp
import com.daniakash.plaintube.modules.updates.UpdateApk
import com.daniakash.plaintube.modules.updates.UpdateManifest

/** The phone and the PlainTube that tests run on. */
val TestInstalled = InstalledApp(versionCode = 1, versionName = "0.1.0", sdk = 36)

/** A release newer than [TestInstalled], as its `update.json` describes it. */
fun testUpdate(versionCode: Long = 2, versionName: String = "0.2.0", minSdk: Int = 26, important: Boolean = false) =
  UpdateManifest(
    schema = 1,
    versionCode = versionCode,
    versionName = versionName,
    minSdk = minSdk,
    published = "2027-01-12",
    important = important,
    notes = listOf("Folders can be shared as a file", "Faster start on older phones"),
    apk = UpdateApk(4_300_000),
  )
