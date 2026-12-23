package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.poetrybook.data.DatabaseTestBase
import com.lukeneedham.poetrybook.data.db.OtherBookId
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the store hands the backup, and what it does with a backup it is handed back. */
class BackupContentsTest : DatabaseTestBase() {
    @Test
    fun `an empty library has nothing to back up`() = test {
        val contents = store.backupContents()
        assertTrue(contents.books.isEmpty())
        assertTrue(contents.poems.isEmpty())
    }

    @Test
    fun `poems come with their current title, text and tags`() = test {
        val book = newBook("Weather")
        val poem = write(book, "Rain", "wet")
        store.save(book, poem.copy(title = "Rain II", body = "wetter"))

        val contents = store.backupContents()

        val backed = contents.poems.single()
        assertEquals(poem.id, backed.id)
        assertEquals("Rain II", backed.title)
        assertEquals("wetter", backed.body)
        assertEquals(listOf(book), backed.bookIds)
        assertEquals("Weather", contents.books.single { it.id == book }.name)
    }

    @Test
    fun `a binned poem is still backed up, with when it was binned`() = test {
        val book = newBook()
        val poem = write(book, "Gone")
        store.binPoem(poem.id)

        val backed = store.backupContents().poems.single()

        assertEquals(poem.id, backed.id)
        assertNotNull(backed.deletedAt)
    }

    @Test
    fun `a poem deleted for good is no longer there`() = test {
        val book = newBook()
        val poem = write(book, "Gone")
        store.binPoem(poem.id)
        store.deletePoemForever(poem.id)

        assertTrue(store.backupContents().poems.isEmpty())
    }

    @Test
    fun `a backup restores into an empty library as it was`() = test {
        val weather = newBook("Weather", color = 7)
        val rain = write(weather, "Rain", "wet")
        val sun = write(weather, "Sun", "dry")
        val gone = write(weather, "Gone", "bye")
        store.binPoem(gone.id)
        val backup = store.backupContents()
        db.clearAllTables()

        val restored = store.restoreFromBackup(backup.books, backup.poems)

        assertEquals(3, restored)
        val book = store.observeBooks().first().single()
        assertEquals("Weather", book.name)
        assertEquals(7, book.color)
        assertEquals(listOf(rain.id, sun.id), store.poems(weather).map { it.id })
        assertEquals("wet", store.poem(rain.id)!!.body)
        assertEquals(1, store.observeBinPoems().first().size)
        assertEquals(backup.poems.map { it.id }.toSet(), store.poemIds())
    }

    @Test
    fun `restoring leaves a poem that is already there alone`() = test {
        val book = newBook("Weather")
        val poem = write(book, "Rain", "wet")
        val backup = store.backupContents()
        store.save(book, poem.copy(body = "changed since"))

        val restored = store.restoreFromBackup(backup.books, backup.poems)

        assertEquals(0, restored)
        assertEquals("changed since", store.poem(poem.id)!!.body)
    }

    @Test
    fun `a restored poem with no tag but Other is in Other, and a tag the backup doesn't know is left off`() = test {
        val poem = BackupPoem("p1", "Lost", "text", modifiedAt = 4L, deletedAt = null, bookIds = listOf("unknown-book"))

        store.restoreFromBackup(emptyList(), listOf(poem))

        assertEquals(setOf(OtherBookId), store.bookIdsOf("p1"))
        assertEquals("Lost", store.poem("p1")!!.title)
    }

    @Test
    fun `restoring newer text of a poem the app has adds it as the newest version and keeps the history`() = test {
        val book = newBook("Weather")
        val poem = write(book, "Rain", "wet")
        val older = store.backupContents().poems.single()
        val newer = older.copy(title = "Rain II", body = "wetter", modifiedAt = older.modifiedAt + 5_000)

        val restored = store.restoreFromBackup(emptyList(), listOf(newer))

        assertEquals(1, restored)
        assertEquals("wetter", store.poem(poem.id)!!.body)
        assertEquals(listOf("Rain II", "Rain"), store.observeHistory(poem.id).first().map { it.title })
        assertEquals(setOf(book), store.bookIdsOf(poem.id))
    }

    @Test
    fun `restoring older text of a poem the app has changes nothing`() = test {
        val book = newBook("Weather")
        val poem = write(book, "Rain", "wet")
        val current = store.backupContents().poems.single()
        val older = current.copy(body = "dry", modifiedAt = current.modifiedAt - 500)

        val restored = store.restoreFromBackup(emptyList(), listOf(older))

        assertEquals(0, restored)
        assertEquals("wet", store.poem(poem.id)!!.body)
        assertEquals(1, store.observeHistory(poem.id).first().size)
    }
}
