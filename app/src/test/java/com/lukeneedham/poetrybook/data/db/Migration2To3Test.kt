package com.lukeneedham.poetrybook.data.db

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The migration from version 2 to 3 (two shelves): everything there is stays, on the personal shelf. Also the debug
 * builds' downgrade, which must keep every row. See docs/database.md.
 */
@RunWith(RobolectricTestRunner::class)
class Migration2To3Test {
    private lateinit var helper: SupportSQLiteOpenHelper
    private lateinit var db: SupportSQLiteDatabase

    private val schemaDir: File = listOf(
        File("schemas/com.lukeneedham.poetrybook.data.db.PoetryDatabase"),
        File("app/schemas/com.lukeneedham.poetrybook.data.db.PoetryDatabase"),
    ).firstOrNull { it.isDirectory } ?: error("schema directory not found from ${File(".").absolutePath}")

    private fun entities(version: Int) =
        JSONObject(File(schemaDir, "$version.json").readText()).getJSONObject("database").getJSONArray("entities").let { array ->
            List(array.length()) { array.getJSONObject(it) }
        }

    @Before
    fun openVersion2() {
        val callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                entities(2).forEach { entity ->
                    val table = entity.getString("tableName")
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                    val indices = entity.optJSONArray("indices") ?: return@forEach
                    for (i in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}", table))
                    }
                }
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
                .name(null) // in memory
                .callback(callback)
                .build(),
        )
        db = helper.writableDatabase
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO books (id, name, color, updatedAt) VALUES ('b1', 'One', 5, 10)")
        db.execSQL("INSERT INTO poems (id, notes, deletedAt) VALUES ('p1', 'n1', NULL)")
        db.execSQL("INSERT INTO poem_books (poemId, bookId, position) VALUES ('p1', 'b1', 0)")
        db.execSQL("INSERT INTO poem_versions (poemId, createdAt, title, body) VALUES ('p1', 1, 'A', 'x')")
    }

    @After
    fun close() {
        helper.close()
    }

    private fun query(sql: String): List<String> {
        val cursor: Cursor = db.query(sql)
        return try {
            buildList { while (cursor.moveToNext()) add((0 until cursor.columnCount).joinToString("|") { "${cursor.getString(it)}" }) }
        } finally {
            cursor.close()
        }
    }

    private fun assertEverythingThere() {
        assertEquals(listOf("b1|One|5|10"), query("SELECT id, name, color, updatedAt FROM books"))
        assertEquals(listOf("p1|n1|null"), query("SELECT id, notes, deletedAt FROM poems"))
        assertEquals(listOf("p1|b1|0"), query("SELECT poemId, bookId, position FROM poem_books"))
        assertEquals(listOf("p1|1|A|x"), query("SELECT poemId, createdAt, title, body FROM poem_versions"))
    }

    @Test
    fun `everything survives and is on the personal shelf`() {
        Migration2To3.migrate(db)

        assertEverythingThere()
        assertEquals(listOf("Personal"), query("SELECT shelf FROM books"))
        assertEquals(listOf("Personal|"), query("SELECT shelf, author FROM poems"))
    }

    @Test
    fun `the downgrade keeps every row`() {
        Migration2To3.migrate(db)

        PoetryDowngrade.rebuild(db)

        assertEverythingThere()
    }

    @Test
    fun `the downgrade makes the tables the current entities describe`() {
        val exported = entities(PoetryDatabase.version).associate {
            it.getString("tableName") to it.getString("createSql").replace("IF NOT EXISTS ", "").replace("\${TABLE_NAME}", it.getString("tableName"))
        }

        assertEquals(exported, PoetryDowngrade.tables.toMap())
    }
}
