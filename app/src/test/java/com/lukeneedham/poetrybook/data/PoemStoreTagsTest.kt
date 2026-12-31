package com.lukeneedham.poetrybook.data

import com.lukeneedham.poetrybook.data.db.OtherBookId
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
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
    fun `a poem saved with no tags is in Other, which shows on the shelf`() = test {
        val one = newBook("One")
        val poem = Poem(newId(), "Loose", "text")

        store.savePoem(poem, emptySet())

        assertEquals(setOf(OtherBookId), store.bookIdsOf(poem.id))
        assertEquals(poem, store.poem(poem.id))
        assertTrue(titles(one).isEmpty())
        assertEquals(listOf("Loose"), titles(OtherBookId))
        // The book One has no poem, so only Other is on the shelf.
        assertEquals(listOf(OtherBookId), store.observeBooks().first().map { it.id })
        assertEquals("Other", store.observeBooks().first().single().name)
    }

    @Test
    fun `Other is not on the shelf while no poem is in it`() = test {
        newBook("One")
        assertTrue(store.observeBooks().first().none { it.id == OtherBookId })

        val poem = Poem(newId(), "Loose", "text")
        store.savePoem(poem, emptySet())
        store.setBooks(poem.id, setOf(newBook("Two")))

        assertTrue(store.observeBooks().first().none { it.id == OtherBookId })
        assertTrue(titles(OtherBookId).isEmpty())
    }

    @Test
    fun `a poem that gets a tag leaves Other and one that loses its last tag goes to Other`() = test {
        val one = newBook("One")
        val a = write(one, "A"); val b = write(one, "B")

        store.setBooks(a.id, emptySet())
        assertEquals(setOf(OtherBookId), store.bookIdsOf(a.id))
        assertEquals(listOf("B"), titles(one))
        assertEquals(range(1), pages(one))

        store.setBooks(a.id, setOf(one))
        assertEquals(setOf(one), store.bookIdsOf(a.id))
        assertTrue(titles(OtherBookId).isEmpty())
        assertEquals(listOf("B", "A"), titles(one))
        assertEquals(setOf(one), store.bookIdsOf(b.id))
    }

    @Test
    fun `asking for Other as a tag changes nothing about the rule`() = test {
        val one = newBook("One")
        val a = write(one, "A")

        store.setBooks(a.id, setOf(one, OtherBookId))

        assertEquals(setOf(one), store.bookIdsOf(a.id))
    }

    @Test
    fun `a poem losing its only real tag goes to Other and the book goes`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val onlyOne = write(one, "Only one")
        val both = Poem(newId(), "Both", "text")
        store.savePoem(both, setOf(one, two))

        store.setBooks(onlyOne.id, emptySet())
        store.setBooks(both.id, setOf(two))

        assertEquals(setOf(OtherBookId), store.bookIdsOf(onlyOne.id))
        assertEquals(setOf(two), store.bookIdsOf(both.id))
        assertEquals(listOf("Only one"), titles(OtherBookId))
        assertEquals(0, db.bookDao().count(one))
        assertEquals(setOf(OtherBookId, two), store.observeBooks().first().map { it.id }.toSet())
    }

    @Test
    fun `a tag written with the poem is made with it`() = test {
        val poem = Poem(newId(), "New", "text")
        val tag = NewTag(newId(), "  Fresh ")

        store.savePoem(poem, setOf(tag.id), listOf(tag))

        assertEquals(setOf(tag.id), store.bookIdsOf(poem.id))
        assertEquals("Fresh", store.observeBooks().first().single().name)
    }

    @Test
    fun `a written tag that the poem does not end up with is never made`() = test {
        val poem = Poem(newId(), "New", "text")
        val tag = NewTag(newId(), "Unused")

        store.savePoem(poem, emptySet(), listOf(tag))

        assertEquals(0, db.bookDao().count(tag.id))
        assertEquals(setOf(OtherBookId), store.bookIdsOf(poem.id))
    }

    @Test
    fun `a tag written for an existing poem is made with the change`() = test {
        val one = newBook("One")
        val a = write(one, "A")
        val tag = NewTag(newId(), "Fresh")

        store.setBooks(a.id, setOf(one, tag.id), listOf(tag))

        assertEquals(setOf(one, tag.id), store.bookIdsOf(a.id))
        assertEquals(setOf("One", "Fresh"), store.observeBooks().first().map { it.name }.toSet())
    }

    @Test
    fun `a tag survives while only a binned poem has it and returns with the poem`() = test {
        val one = newBook("One")
        val a = write(one, "A")
        store.binPoem(a.id)
        assertTrue(store.observeBooks().first().isEmpty())

        store.restorePoem(a.id)

        assertEquals(listOf("One"), store.observeBooks().first().map { it.name })
    }

    @Test
    fun `a binned poem with no other tag comes back to Other`() = test {
        val poem = Poem(newId(), "Loose", "text")
        store.savePoem(poem, emptySet())

        store.binPoem(poem.id)
        assertTrue(store.observeBooks().first().isEmpty())

        store.restorePoem(poem.id)
        assertEquals(listOf("Loose"), titles(OtherBookId))
        assertEquals(range(1), pages(OtherBookId))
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
        assertEquals(listOf("Alpha", "Beta"), found.single().tags.map { it.name })
    }

    @Test
    fun `the book Other is not a tag in the search`() = test {
        store.savePoem(Poem(newId(), "Loose", "text"), emptySet())

        val found = store.searchablePoems().single()

        assertEquals(OtherBookId, found.bookId)
        assertEquals(emptyList<SearchTag>(), found.tags)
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
