package com.lukeneedham.poetrybook.data.db

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The migration from version 1 (a poem is in one book) to version 2 (a poem has tags, each a book).
 * It builds a real version 1 database from the exported schema, fills it, migrates it, and checks that
 * every poem, version, note and page is still there. See docs/database.md, "Migrations: never destructive".
 */
@RunWith(RobolectricTestRunner::class)
class Migration1To2Test {
    private lateinit var helper: SupportSQLiteOpenHelper
    private lateinit var db: SupportSQLiteDatabase

    private val schemaDir: File = listOf(
        File("schemas/com.lukeneedham.poetrybook.data.db.PoetryDatabase"),
        File("app/schemas/com.lukeneedham.poetrybook.data.db.PoetryDatabase"),
    ).firstOrNull { it.isDirectory } ?: error("schema directory not found from ${File(".").absolutePath}")

    /** The statements that create the version 1 database, from its exported schema. */
    private fun version1Statements(): List<String> {
        val entities = JSONObject(File(schemaDir, "1.json").readText()).getJSONObject("database").getJSONArray("entities")
        return buildList {
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                add(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    add(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
        }
    }

    @Before
    fun openVersion1() {
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                version1Statements().forEach { db.execSQL(it) }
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
        // The worst case for the migration: foreign keys on, as they are once the app has opened the database.
        db.execSQL("PRAGMA foreign_keys = ON")
    }

    @After
    fun close() {
        helper.close()
    }

    private fun <T> Cursor.use(block: (Cursor) -> T): T = try { block(this) } finally { close() }

    private fun <T> query(sql: String, read: (Cursor) -> T): List<T> =
        db.query(sql).use { c -> buildList { while (c.moveToNext()) add(read(c)) } }

    private fun fillVersion1() {
        db.execSQL("INSERT INTO books (id, name, color, updatedAt, deletedAt) VALUES ('b1', 'One', 5, 10, NULL)")
        db.execSQL("INSERT INTO books (id, name, color, updatedAt, deletedAt) VALUES ('b2', 'Two', NULL, 20, 30)")
        db.execSQL("INSERT INTO books (id, name, color, updatedAt, deletedAt) VALUES ('b3', 'Empty', NULL, 40, NULL)")
        db.execSQL("INSERT INTO poems (id, bookId, position, notes, deletedAt) VALUES ('p1', 'b1', 0, 'n1', NULL)")
        db.execSQL("INSERT INTO poems (id, bookId, position, notes, deletedAt) VALUES ('p2', 'b1', 1, '', NULL)")
        db.execSQL("INSERT INTO poems (id, bookId, position, notes, deletedAt) VALUES ('p3', 'b2', 0, 'n3', NULL)")
        db.execSQL("INSERT INTO poems (id, bookId, position, notes, deletedAt) VALUES ('p4', 'b1', NULL, 'n4', 99)")
        db.execSQL("INSERT INTO poem_versions (poemId, createdAt, title, body) VALUES ('p1', 1, 'A', 'x')")
        db.execSQL("INSERT INTO poem_versions (poemId, createdAt, title, body) VALUES ('p1', 2, 'A2', 'x2')")
        db.execSQL("INSERT INTO poem_versions (poemId, createdAt, title, body) VALUES ('p2', 1, 'B', 'y')")
        db.execSQL("INSERT INTO poem_versions (poemId, createdAt, title, body) VALUES ('p3', 1, 'C', 'z')")
        db.execSQL("INSERT INTO poem_versions (poemId, createdAt, title, body) VALUES ('p4', 1, 'D', 'w')")
    }

    @Test
    fun `every poem, version, note and page survives, and each poem keeps its one book`() {
        fillVersion1()

        Migration1To2.migrate(db)

        assertEquals(
            listOf("p1|n1|null", "p2||null", "p3|n3|null", "p4|n4|99"),
            query("SELECT id, notes, deletedAt FROM poems ORDER BY id") { "${it.getString(0)}|${it.getString(1)}|${it.getString(2)}" },
        )
        assertEquals(
            listOf("p1|b1|0", "p2|b1|1", "p3|b2|0", "p4|b1|null"),
            query("SELECT poemId, bookId, position FROM poem_books ORDER BY poemId") {
                "${it.getString(0)}|${it.getString(1)}|${it.getString(2)}"
            },
        )
        assertEquals(
            listOf("p1|1|A|x", "p1|2|A2|x2", "p2|1|B|y", "p3|1|C|z", "p4|1|D|w"),
            query("SELECT poemId, createdAt, title, body FROM poem_versions ORDER BY poemId, createdAt") {
                "${it.getString(0)}|${it.getString(1)}|${it.getString(2)}|${it.getString(3)}"
            },
        )
        assertEquals(
            // Book b2 was in the bin and is a normal book again. The empty book b3 is gone: a book exists only while a poem has it.
            listOf("b1|One|5|10", "b2|Two|null|20"),
            query("SELECT id, name, color, updatedAt FROM books ORDER BY id") {
                "${it.getString(0)}|${it.getString(1)}|${it.getString(2)}|${it.getString(3)}"
            },
        )
    }

    @Test
    fun `an empty database migrates`() {
        Migration1To2.migrate(db)
        assertEquals(listOf(0), query("SELECT COUNT(*) FROM poem_books") { it.getInt(0) })
    }

    @Test
    fun `the helper tables are gone and the new tables work`() {
        fillVersion1()
        Migration1To2.migrate(db)

        val tables = query("SELECT name FROM sqlite_master WHERE type = 'table'") { it.getString(0) }
        assertTrue(tables.none { it.startsWith("backup_") })

        // A poem can now be in a second book, and the foreign keys still cascade.
        db.execSQL("INSERT INTO poem_books (poemId, bookId, position) VALUES ('p1', 'b2', 1)")
        db.execSQL("DELETE FROM books WHERE id = 'b2'")
        assertEquals(listOf(4), query("SELECT COUNT(*) FROM poems") { it.getInt(0) })
        assertEquals(listOf(3), query("SELECT COUNT(*) FROM poem_books") { it.getInt(0) })
        db.execSQL("DELETE FROM poems WHERE id = 'p1'")
        assertEquals(listOf(3), query("SELECT COUNT(*) FROM poem_versions") { it.getInt(0) })
    }
}
