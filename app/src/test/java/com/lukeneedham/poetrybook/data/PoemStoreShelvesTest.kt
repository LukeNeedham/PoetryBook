package com.lukeneedham.poetrybook.data

import com.lukeneedham.poetrybook.data.backup.BackupBook
import com.lukeneedham.poetrybook.data.backup.BackupPoem
import com.lukeneedham.poetrybook.data.db.OtherBookId
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two shelves: their books are kept apart, and a collected poem has an author and no history. */
class PoemStoreShelvesTest : DatabaseTestBase() {
    private val collectedOther = Shelf.Collected.otherBookId

    private fun collected(title: String = "Hope", body: String = "feathers", author: String = "") =
        Poem(newId(), title, body, Shelf.Collected, author)

    private suspend fun books() = store.observeBooks().first()

    private suspend fun history(id: String) = store.observeHistory(id).first()

    @Test
    fun `a collected poem with no tag goes in the collected Other, even with no author`() = test {
        val poem = collected()

        store.savePoem(poem, emptySet())

        assertEquals(setOf(collectedOther), store.bookIdsOf(poem.id))
        assertEquals(Shelf.Collected, books().single().shelf)
        assertEquals(Shelf.Collected, store.poem(poem.id)!!.shelf)
    }

    @Test
    fun `each shelf has its own Other`() = test {
        store.savePoem(Poem(newId(), "Mine", "text"), emptySet())
        store.savePoem(collected(), emptySet())

        assertEquals(setOf(OtherBookId, collectedOther), books().map { it.id }.toSet())
        assertEquals(listOf("Mine"), titles(OtherBookId))
        assertEquals(listOf("Hope"), titles(collectedOther))
    }

    @Test
    fun `tags of the same name are two books, one on each shelf`() = test {
        val mine = NewTag(newId(), "Love")
        val theirs = NewTag(newId(), "Love")

        store.savePoem(Poem(newId(), "Mine", "text"), setOf(mine.id), listOf(mine))
        store.savePoem(collected(), setOf(theirs.id), listOf(theirs))

        assertEquals(mapOf(mine.id to Shelf.Personal, theirs.id to Shelf.Collected), books().associate { it.id to it.shelf })
    }

    @Test
    fun `a poem never takes a tag of the other shelf`() = test {
        val personal = newBook("Winter")
        val poem = collected()

        store.savePoem(poem, setOf(personal))
        store.setBooks(poem.id, setOf(personal))
        store.save(personal, poem.copy(body = "changed"))

        assertEquals(setOf(collectedOther), store.bookIdsOf(poem.id))
    }

    @Test
    fun `editing a collected poem overwrites it instead of adding a version`() = test {
        val poem = collected(author = "Emily")
        store.savePoem(poem, emptySet())
        clock += 1_000

        store.savePoem(poem.copy(body = "feathers,\nperches", author = "Emily Dickinson"), emptySet())

        assertEquals(listOf("feathers,\nperches"), history(poem.id).map { it.body })
        assertEquals("Emily Dickinson", store.poem(poem.id)!!.author)
    }

    @Test
    fun `a change of only the author is saved, with a new time`() = test {
        val poem = collected()
        store.savePoem(poem, emptySet())
        val before = history(poem.id).single().createdAt

        assertTrue(store.savePoem(poem.copy(author = "Keats"), emptySet()))

        assertTrue(history(poem.id).single().createdAt > before)
        assertEquals("Keats", store.poem(poem.id)!!.author)
    }

    @Test
    fun `a personal poem keeps history and has no author`() = test {
        val poem = Poem(newId(), "Mine", "one", author = "someone")
        store.savePoem(poem, emptySet())
        store.savePoem(poem.copy(body = "two"), emptySet())

        assertEquals(2, history(poem.id).size)
        assertEquals("", store.poem(poem.id)!!.author)
    }

    @Test
    fun `search finds only the poems of its shelf`() = test {
        store.savePoem(Poem(newId(), "Mine", "text"), emptySet())
        store.savePoem(collected(), emptySet())

        assertEquals(listOf("Mine"), store.searchablePoems(Shelf.Personal).map { it.title })
        assertEquals(listOf("Hope"), store.searchablePoems(Shelf.Collected).map { it.title })
    }

    @Test
    fun `a binned poem keeps its shelf and author through restore`() = test {
        val poem = collected(author = "Keats")
        store.savePoem(poem, emptySet())

        store.binPoem(poem.id)
        val binned = store.observeBinPoems().first().single()
        store.restorePoem(poem.id)

        assertEquals(Shelf.Collected, binned.shelf)
        assertEquals("Keats", binned.author)
        assertEquals(listOf("Hope"), titles(collectedOther))
    }

    @Test
    fun `a restore from backup keeps shelf, author and tags`() = test {
        val tag = BackupBook("love", "Love", null, 5, Shelf.Collected)
        val saved = BackupPoem("p", "Hope", "feathers", 10, null, listOf("love"), Shelf.Collected, "Emily")

        store.restoreFromBackup(listOf(tag), listOf(saved))

        assertEquals(Poem("p", "Hope", "feathers", Shelf.Collected, "Emily"), store.poem("p"))
        assertEquals(Shelf.Collected, books().single().shelf)
    }

    @Test
    fun `a newer backup overwrites a collected poem`() = test {
        val poem = collected(author = "Emily")
        store.savePoem(poem, emptySet())

        store.restoreFromBackup(
            emptyList(),
            listOf(BackupPoem(poem.id, "Hope", "newer", clock + 5_000, null, emptyList(), Shelf.Collected, "Dickinson")),
        )

        assertEquals(listOf("newer"), history(poem.id).map { it.body })
        assertEquals("Dickinson", store.poem(poem.id)!!.author)
    }
}
