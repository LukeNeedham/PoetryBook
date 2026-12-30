package com.lukeneedham.poetrybook.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.lukeneedham.poetrybook.BuildConfig

/**
 * The app's database: books (the tags), the poems with them, and every saved version of each poem.
 * See docs/database.md for the schema and the reasons behind it.
 *
 * Room turns foreign key enforcement on, which the cascading deletes rely on.
 *
 * **Migrations must never be destructive.** This database is the only copy of the user's poems and
 * their whole history. Never add `fallbackToDestructiveMigration()` (or any variant of it), never
 * bump [Database.version] without a tested `Migration`, and never "fix" a migration problem by
 * deleting the database or clearing data. The rules and the procedure are in
 * docs/database.md under "Migrations: never destructive". The schema of every version is exported
 * to `app/schemas/`; keep them all, so migrations can be tested.
 */
@Database(
    entities = [BookEntity::class, PoemEntity::class, PoemBookEntity::class, PoemVersionEntity::class],
    version = PoetryDatabase.version,
    exportSchema = true,
)
abstract class PoetryDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun poemDao(): PoemDao

    companion object {
        const val version = 3
        const val fileName = "poetrybook.db"

        @Volatile
        private var instance: PoetryDatabase? = null

        fun get(context: Context): PoetryDatabase = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(context: Context): PoetryDatabase {
            // Debug builds of several branches are installed over each other, so one can meet a newer database.
            if (BuildConfig.DEBUG) PoetryDowngrade.copyAsideIfNewer(context.getDatabasePath(fileName))
            val builder = Room.databaseBuilder(context, PoetryDatabase::class.java, fileName)
                .addMigrations(Migration1To2, Migration2To3)
            if (BuildConfig.DEBUG) builder.addMigrations(*PoetryDowngrade.migrations())
            return builder.build()
        }
    }
}
