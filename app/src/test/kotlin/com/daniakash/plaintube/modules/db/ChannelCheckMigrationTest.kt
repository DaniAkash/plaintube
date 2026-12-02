package com.daniakash.plaintube.modules.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Builds a database exactly as the exported schema of [version] describes it, with Room's identity row. */
private fun createFromSchema(file: File, version: Int, fill: SQLiteDatabase.() -> Unit) {
  val schema = Json.parseToJsonElement(File(SCHEMAS, "$version.json").readText()).jsonObject["database"]!!.jsonObject
  check(schema["version"]!!.jsonPrimitive.int == version)
  file.parentFile?.mkdirs()
  SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
    schema["entities"]!!.jsonArray.map { it.jsonObject }.forEach { entity -> db.createEntity(entity) }
    schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
    db.version = version
    db.fill()
  }
}

private fun SQLiteDatabase.createEntity(entity: JsonObject) {
  val table = entity["tableName"]!!.jsonPrimitive.content
  execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
  entity["indices"]?.jsonArray?.forEach { index ->
    execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
  }
  entity["contentSyncTriggers"]?.jsonArray?.forEach { execSQL(it.jsonPrimitive.content) }
}

private const val SCHEMAS = "schemas/com.daniakash.plaintube.modules.db.PlainTubeDatabase"

@RunWith(AndroidJUnit4::class)
class ChannelCheckMigrationTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val name = "migration-test.db"
  private val hour = 60L * 60 * 1000
  private val day = 24 * hour
  private val fetched = 1_000 * day

  private fun SQLiteDatabase.creator(id: String) =
    insertOrThrow(
      "creator",
      null,
      ContentValues().apply {
        put("id", id)
        put("name", id)
        put("url", "https://www.youtube.com/channel/$id")
        put("color", "Sky")
        put("addedAt", 1)
        put("source", "takeout")
        put("followed", 1)
      },
    )

  private fun SQLiteDatabase.video(id: String, creatorId: String, publishedAt: Long?, fetchedAt: Long) =
    insertOrThrow(
      "video",
      null,
      ContentValues().apply {
        put("id", id)
        put("title", "Title $id")
        put("publishedAt", publishedAt)
        put("creatorId", creatorId)
        put("isShort", 0)
        put("fetchedAt", fetchedAt)
      },
    )

  @Test
  fun upgradingKeepsTheLibraryAndSeedsOneCheckPerCreatorWithFeedVideos() = runTest {
    createFromSchema(context.getDatabasePath(name), version = 1) {
      listOf("UCbusy", "UCweekly", "UCquiet", "UCnever").forEach { creator(it) }
      video("busy0000001", "UCbusy", publishedAt = fetched - hour, fetchedAt = fetched)
      video("busy0000002", "UCbusy", publishedAt = fetched - 3 * day, fetchedAt = fetched - day)
      video("week0000001", "UCweekly", publishedAt = fetched - 5 * day, fetchedAt = fetched)
      video("quiet000001", "UCquiet", publishedAt = fetched - 400 * day, fetchedAt = fetched)
      // Known only from watch history: no upload date, so it says nothing about the feed.
      video("hist0000001", "UCnever", publishedAt = null, fetchedAt = fetched)
    }

    // Opening runs the migration and checks every table against the version 2 schema Room generated.
    val db = Room.databaseBuilder(context, PlainTubeDatabase::class.java, name).allowMainThreadQueries().build()
    try {
      assertEquals(4, db.creators().all().size)
      assertEquals(listOf("Title busy0000001"), db.videos().getAll(listOf("busy0000001")).map { it.title })
      val busy = db.channelChecks().get("UCbusy")!!
      assertEquals(fetched, busy.lastSuccessAt)
      assertEquals(fetched - hour, busy.newestVideoAt)
      assertEquals(fetched + ACTIVE_CHECK_MS, busy.nextDueAt)
      assertEquals(CheckStatus.Ok, busy.lastStatus)
      assertEquals(fetched + REGULAR_CHECK_MS, db.channelChecks().get("UCweekly")!!.nextDueAt)
      assertEquals(fetched + QUIET_CHECK_MS, db.channelChecks().get("UCquiet")!!.nextDueAt)
      assertNull(db.channelChecks().get("UCnever"))

      assertEquals(listOf("UCnever"), db.channelChecks().due(now = fetched + hour, limit = 10))
      assertEquals(listOf("UCnever", "UCbusy"), db.channelChecks().due(now = fetched + 7 * hour, limit = 10))
      assertEquals(4, db.channelChecks().dueCount(now = fetched + 8 * day))

      db.creators().delete("UCbusy")
      assertNull(db.channelChecks().get("UCbusy"))
    } finally {
      db.close()
    }
  }
}
