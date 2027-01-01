package com.lukeneedham.poetrybook.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 -> 2: a poem is no longer in exactly one book; it has tags, and each tag is a book.
 * The book and page of every poem move into the new `poem_books` table, so each poem keeps its
 * one book and its page. Nothing is lost: not a poem, not a version, not a notepad.
 *
 * Books can no longer be in the bin (a book is on the shelf while a live poem has its tag), so
 * `books` loses its `deletedAt` column. A book that was in the bin is an ordinary book again, and so
 * has its poems. The only rows not copied are books that no poem is in, which have no content and
 * would never be shown or deleted; they are exactly the books the app deletes by itself.
 *
 * `books` and `poems` have to be rebuilt to lose columns, and `poems` and `poem_versions` point
 * at them. Dropping a parent table can cascade to its children when foreign keys are on, so the rows
 * of all three tables are copied to plain backup tables first, the tables are dropped child first and
 * rebuilt, and the rows are copied back. That is safe whether foreign keys are on or off during the
 * migration.
 */
val Migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE `backup_books` AS SELECT `id`, `name`, `color`, `updatedAt` FROM `books`")
        db.execSQL("CREATE TABLE `backup_poems` AS SELECT `id`, `bookId`, `position`, `notes`, `deletedAt` FROM `poems`")
        db.execSQL("CREATE TABLE `backup_poem_versions` AS SELECT `poemId`, `createdAt`, `title`, `body` FROM `poem_versions`")

        db.execSQL("DROP TABLE `poem_versions`")
        db.execSQL("DROP TABLE `poems`")
        db.execSQL("DROP TABLE `books`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `books` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `color` INTEGER, " +
                "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )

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

        db.execSQL(
            "INSERT INTO `books` (`id`, `name`, `color`, `updatedAt`) SELECT `id`, `name`, `color`, `updatedAt` " +
                "FROM `backup_books` WHERE `id` IN (SELECT `bookId` FROM `backup_poems`)",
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
        db.execSQL("DROP TABLE `backup_books`")
    }
}

/**
 * Version 2 -> 3: there are two shelves. Every book and poem there is goes on the personal one, and poems get an
 * author, empty. Only columns are added, so nothing is touched.
 */
val Migration2To3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `books` ADD COLUMN `shelf` TEXT NOT NULL DEFAULT 'Personal'")
        db.execSQL("ALTER TABLE `poems` ADD COLUMN `shelf` TEXT NOT NULL DEFAULT 'Personal'")
        db.execSQL("ALTER TABLE `poems` ADD COLUMN `author` TEXT NOT NULL DEFAULT ''")
    }
}
