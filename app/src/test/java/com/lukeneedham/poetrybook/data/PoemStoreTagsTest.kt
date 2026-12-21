package com.lukeneedham.poetrybook.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A book is a tag: a poem is in every book that has it as a tag, and has its own page in each. */
class PoemStoreTagsTest : DatabaseTestBase() {

    @Test
    fun `saving a poem with tags puts it in each of those books, at the end`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val first = write(one, "First")
        val poem = Poem(newId(), "Both", "text")

        store.savePoem(poem, setOf(one, two))

        assertEquals(setOf(one, two), store.bookIdsOf(poem.id))
        assertEquals(listOf("First", "Both"), titles(one))
        assertEquals(listOf("Both"), titles(two))
        assertEquals(range(2), pages(one))
        assertEquals(range(1), pages(two))
        assertEquals(first.id, ids(one).first())
    }

    @Test
    fun `a poem can be saved with no tags and is in no book`() = test {
        val one = newBook("One")
        val poem = Poem(newId(), "Loose", "text")

        store.savePoem(poem, emptySet())

        assertEquals(emptySet<String>(), store.bookIdsOf(poem.id))
        assertEquals(poem, store.poem(poem.id))
        assertTrue(titles(one).isEmpty())
        val found = store.searchablePoems().single()
        assertNull(found.bookId)
        assertEquals("", found.bookName)
    }

    @Test
    fun `changing the tags adds and removes books and closes the gap it leaves`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val a = write(one, "A"); val b = write(one, "B"); val c = write(one, "C")

        store.setBooks(b.id, setOf(two))

        assertEquals(listOf("A", "C"), titles(one))
        assertEquals(range(2), pages(one))
        assertEquals(listOf("B"), titles(two))
        assertEquals(setOf(two), store.bookIdsOf(b.id))
        assertEquals(setOf(one), store.bookIdsOf(a.id))
        assertEquals(setOf(one), store.bookIdsOf(c.id))
    }

    @Test
    fun `saving the same text again with other tags writes no new version`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val poem = Poem(newId(), "Rose", "red")
        assertTrue(store.savePoem(poem, setOf(one)))

        assertEquals(false, store.savePoem(poem, setOf(one, two)))

        assertEquals(1, store.observeHistory(poem.id).first().size)
        assertEquals(setOf(one, two), store.bookIdsOf(poem.id))
    }

    @Test
    fun `binning a poem takes it out of every book it is in and restoring puts it back at the end of each`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val shared = Poem(newId(), "Shared", "text")
        write(one, "A")
        store.savePoem(shared, setOf(one, two))
        write(one, "C"); write(two, "D")

        store.binPoem(shared.id)

        assertEquals(listOf("A", "C"), titles(one))
        assertEquals(listOf("D"), titles(two))
        assertEquals(range(2), pages(one))
        assertEquals(range(1), pages(two))
        val binned = store.observeBinPoems().first().single()
        assertEquals(shared.id, binned.id)
        assertEquals(setOf("One", "Two"), binned.bookName.split(", ").toSet())

        store.restorePoem(shared.id)

        assertEquals(listOf("A", "C", "Shared"), titles(one))
        assertEquals(listOf("D", "Shared"), titles(two))
        assertEquals(range(3), pages(one))
        assertEquals(range(2), pages(two))
    }

    @Test
    fun `a poem in several books is saved once and shows its new text in all of them`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val poem = Poem(newId(), "Old", "text")
        store.savePoem(poem, setOf(one, two))

        store.save(one, poem.copy(title = "New"))

        assertEquals(listOf("New"), titles(one))
        assertEquals(listOf("New"), titles(two))
    }

    @Test
    fun `a book that gets a poem is touched so the shelf can sort by it`() = test {
        val one = newBook("One"); val two = newBook("Two")
        clock = 50_000

        store.savePoem(Poem(newId(), "Both", "text"), setOf(one, two))

        val updated = store.observeBooks().first().associate { it.id to it.updatedAt }
        assertEquals(50_000L, updated.getValue(one))
        assertEquals(50_000L, updated.getValue(two))
    }

    @Test
    fun `the search finds a poem once however many books it is in`() = test {
        val one = newBook("Alpha"); val two = newBook("Beta")
        store.savePoem(Poem(newId(), "Shared", "text"), setOf(one, two))

        val found = store.searchablePoems()

        assertEquals(1, found.size)
        assertEquals(one, found.single().bookId)
        assertEquals("Alpha", found.single().bookName)
    }

    @Test
    fun `deleting a poem for good that is still in books closes the gaps`() = test {
        val one = newBook("One")
        val a = write(one, "A"); write(one, "B")

        store.deletePoemForever(a.id)

        assertEquals(listOf("B"), titles(one))
        assertEquals(range(1), pages(one))
    }
}
