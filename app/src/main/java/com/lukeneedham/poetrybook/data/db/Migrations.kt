package com.lukeneedham.poetrybook.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 -> 2: a poem is no longer in exactly one book; it has tags, and each tag is a book.
 * The book and page of every poem move into the new `poem_books` table, so each poem keeps its
 * one book and its page. Nothing is lost: not a poem, not a version, not a notepad.
 *
 * `poems` has to be rebuilt to lose its `bookId` and `position` columns, and `poem_versions` points
 * at it. Dropping a parent table can cascade to its children when foreign keys are on, so the rows
 * of both tables are copied to plain backup tables first, the two are rebuilt, and the rows are
 * copied back. That is safe whether foreign keys are on or off during the migration.
 */
val Migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE `backup_poems` AS SELECT `id`, `bookId`, `position`, `notes`, `deletedAt` FROM `poems`")
        db.execSQL("CREATE TABLE `backup_poem_versions` AS SELECT `poemId`, `createdAt`, `title`, `body` FROM `poem_versions`")

        db.execSQL("DROP TABLE `poem_versions`")
        db.execSQL("DROP TABLE `poems`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `poems` (`id` TEXT NOT NULL, `notes` TEXT NOT NULL, `deletedAt` INTEGER, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `poem_versions` (`poemId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, `body` TEXT NOT NULL, PRIMARY KEY(`poemId`, `createdAt`), " +
                "FOREIGN KEY(`poemId`) REFERENCES `poems`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `poem_books` (`poemId` TEXT NOT NULL, `bookId` TEXT NOT NULL, " +
                "`position` INTEGER, PRIMARY KEY(`poemId`, `bookId`), " +
                "FOREIGN KEY(`poemId`) REFERENCES `poems`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_poem_books_bookId_position` ON `poem_books` (`bookId`, `position`)",
        )

        db.execSQL("INSERT INTO `poems` (`id`, `notes`, `deletedAt`) SELECT `id`, `notes`, `deletedAt` FROM `backup_poems`")
        db.execSQL(
            "INSERT INTO `poem_books` (`poemId`, `bookId`, `position`) SELECT `id`, `bookId`, `position` FROM `backup_poems`",
        )
        db.execSQL(
            "INSERT INTO `poem_versions` (`poemId`, `createdAt`, `title`, `body`) " +
                "SELECT `poemId`, `createdAt`, `title`, `body` FROM `backup_poem_versions`",
        )

        db.execSQL("DROP TABLE `backup_poem_versions`")
        db.execSQL("DROP TABLE `backup_poems`")
    }
}
