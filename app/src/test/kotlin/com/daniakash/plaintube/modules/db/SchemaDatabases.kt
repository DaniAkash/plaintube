package com.daniakash.plaintube.modules.db

import android.database.sqlite.SQLiteDatabase
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Builds a database exactly as the exported schema of [version] describes it, with Room's identity row. */
internal fun createFromSchema(file: File, version: Int, fill: SQLiteDatabase.() -> Unit) {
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
