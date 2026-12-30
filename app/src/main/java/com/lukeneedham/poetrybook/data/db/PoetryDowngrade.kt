package com.lukeneedham.poetrybook.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lukeneedham.common.logger.Logger
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/**
 * For **debug builds only**: opens a database that a newer build (of another branch) wrote. Each table is rebuilt as
 * the current entities describe it, keeping the rows and the columns this build knows; the others are dropped, which is
 * why the files are copied aside first. Change [tables] whenever an entity changes. See docs/database.md.
 */
object PoetryDowngrade {
    /** How many versions above the current one can be migrated down from. */
    private const val versionsAhead = 20

    private const val userVersionOffset = 60

    /** The `CREATE TABLE` of each table as Room expects it now, parents before their children. */
    val tables: List<Pair<String, String>> = listOf(
        "books" to "CREATE TABLE `books` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `color` INTEGER, " +
            "`updatedAt` INTEGER NOT NULL, `shelf` TEXT NOT NULL DEFAULT 'Personal', PRIMARY KEY(`id`))",
        "poems" to "CREATE TABLE `poems` (`id` TEXT NOT NULL, `notes` TEXT NOT NULL, `deletedAt` INTEGER, " +
            "`shelf` TEXT NOT NULL DEFAULT 'Personal', `author` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))",
        "poem_books" to "CREATE TABLE `poem_books` (`poemId` TEXT NOT NULL, `bookId` TEXT NOT NULL, `position` INTEGER, " +
            "PRIMARY KEY(`poemId`, `bookId`), " +
            "FOREIGN KEY(`poemId`) REFERENCES `poems`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
            "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "poem_versions" to "CREATE TABLE `poem_versions` (`poemId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
            "`title` TEXT NOT NULL, `body` TEXT NOT NULL, PRIMARY KEY(`poemId`, `createdAt`), " +
            "FOREIGN KEY(`poemId`) REFERENCES `poems`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    )

    private val indices = listOf(
        "CREATE UNIQUE INDEX `index_poem_books_bookId_position` ON `poem_books` (`bookId`, `position`)",
    )

    fun migrations(): Array<Migration> = (1..versionsAhead).map { ahead ->
        object : Migration(PoetryDatabase.version + ahead, PoetryDatabase.version) {
            override fun migrate(db: SupportSQLiteDatabase) = rebuild(db)
        }
    }.toTypedArray()

    /**
     * Copies every table into a plain copy, drops the tables child first and makes them again, then copies the rows back.
     * That loses no row to a cascade, whether foreign keys are on or off.
     */
    fun rebuild(db: SupportSQLiteDatabase) {
        tables.forEach { (table, _) -> db.execSQL("CREATE TABLE `${table}_old` AS SELECT * FROM `$table`") }
        tables.asReversed().forEach { (table, _) -> db.execSQL("DROP TABLE `$table`") }
        tables.forEach { (table, create) ->
            db.execSQL(create)
            val old = columns(db, "${table}_old").toSet()
            val kept = columns(db, table).filter { it in old }.joinToString { "`$it`" }
            db.execSQL("INSERT INTO `$table` ($kept) SELECT $kept FROM `${table}_old`")
        }
        indices.forEach { db.execSQL(it) }
        tables.forEach { (table, _) -> db.execSQL("DROP TABLE `${table}_old`") }
    }

    private fun columns(db: SupportSQLiteDatabase, table: String): List<String> =
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            buildList { while (cursor.moveToNext()) add(cursor.getString(name)) }
        }

    /**
     * If [database] is of a newer version than this build's, copies it and its `-wal` and `-shm` files aside, before
     * Room opens it. Never throws: a copy that fails is logged.
     */
    fun copyAsideIfNewer(database: File) {
        try {
            val version = userVersion(database) ?: return
            if (version <= PoetryDatabase.version) return
            listOf("", "-wal", "-shm").forEach { suffix ->
                val file = File(database.path + suffix)
                if (file.exists()) file.copyTo(File(database.path + "-v$version.bak$suffix"), overwrite = true)
            }
            Logger.w("The database is version $version, newer than this build: copied aside before migrating down")
        } catch (e: IOException) {
            Logger.w("The newer database could not be copied aside: ${e.message}")
        }
    }

    /** The version in the header of the database file, or null if there is no database. */
    private fun userVersion(database: File): Int? {
        if (!database.isFile || database.length() < userVersionOffset + Int.SIZE_BYTES) return null
        val bytes = ByteArray(Int.SIZE_BYTES)
        database.inputStream().use { stream ->
            stream.skip(userVersionOffset.toLong())
            if (stream.read(bytes) != bytes.size) return null
        }
        return ByteBuffer.wrap(bytes).int
    }
}
