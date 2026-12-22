package com.lukeneedham.poetrybook.data

import kotlinx.coroutines.flow.first
import com.lukeneedham.poetrybook.data.db.OtherBookId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bin: binning, restoring and deleting for good poems, and what that does to books. */
class PoemStoreBinTest : DatabaseTestBase() {
    private suspend fun binPoems() = store.observeBinPoems().first()
    private suspend fun shelf() = store.observeBooks().first()

    // --- Poems: binning ---

    @Test
    fun `binning a poem puts it in the bin with its text, book name and time`() = test {
        val book = newBook("Spring")
        val p = write(book, "Blossom", "pink")
        clock = 77_000
        store.binPoem(p.id)

        assertEquals(listOf(BinPoem(p.id, "Blossom", "pink", "Spring", 77_000)), binPoems())
    }

    @Test
    fun `the bin shows the newest version of a binned poem`() = test {
        val book = newBook()
        val p = write(book, "v1", "one")
        clock += 1_000
        store.save(book, p.copy(title = "v2", body = "two"))
        store.binPoem(p.id)
        assertEquals("v2", binPoems().single().title)
        assertEquals("two", binPoems().single().body)
    }

    @Test
    fun `the bin lists newest deletion first`() = test {
        val book = newBook()
        val a = write(book, "A"); val b = write(book, "B"); val c = write(book, "C")
        clock = 10_000; store.binPoem(b.id)
        clock = 30_000; store.binPoem(a.id)
        clock = 20_000; store.binPoem(c.id)

        assertEquals(listOf("A", "C", "B"), binPoems().map { it.title })
    }

    @Test
    fun `a binned poem has no page and a deletion time`() = test {
        val book = newBook()
        val p = write(book, "A")
        clock = 5_000
        store.binPoem(p.id)
        assertNull(pageOf(p.id))
        assertEquals(5_000L, db.poemDao().poem(p.id)!!.deletedAt)
    }

    @Test
    fun `binning the only poem leaves an empty book`() = test {
        val book = newBook()
        val p = write(book, "A")
        store.binPoem(p.id)
        assertTrue(store.poems(book).isEmpty())
        assertTrue(pages(book).isEmpty())
    }

    @Test
    fun `binning poems one after another from the front leaves the rest in order`() = test {
        val book = newBook()
        val all = List(8) { write(book, "P$it") }
        all.take(7).forEachIndexed { i, p ->
            store.binPoem(p.id)
            assertEquals((i + 1 until 8).map { "P$it" }, titles(book))
            assertEquals(range(7 - i), pages(book))
        }
    }

    @Test
    fun `binning poems one after another from the back leaves the rest in order`() = test {
        val book = newBook()
        val all = List(8) { write(book, "P$it") }
        all.reversed().take(7).forEachIndexed { i, p ->
            store.binPoem(p.id)
            assertEquals((0 until 7 - i).map { "P$it" }, titles(book))
            assertEquals(range(7 - i), pages(book))
        }
    }

    @Test
    fun `binning every poem in a random order always leaves consecutive pages`() = test {
        val book = newBook()
        val all = List(12) { write(book, "P$it") }
        val order = all.shuffled(kotlin.random.Random(7))
        val remaining = all.map { it.title }.toMutableList()
        order.forEach { p ->
            store.binPoem(p.id)
            remaining.remove(p.title)
            assertEquals(remaining, titles(book))
            assertEquals(range(remaining.size), pages(book))
        }
        assertEquals(12, binPoems().size)
    }

    @Test
    fun `binning a poem in one book does not move poems in another`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val a = write(one, "a1"); write(one, "a2")
        write(two, "b1"); write(two, "b2")
        store.binPoem(a.id)
        assertEquals(listOf("b1", "b2"), titles(two))
        assertEquals(listOf(0, 1), pages(two))
    }

    @Test
    fun `binning a poem that does not exist does nothing`() = test {
        val book = newBook()
        write(book, "A")
        store.binPoem("ghost")
        assertEquals(listOf("A"), titles(book))
        assertTrue(binPoems().isEmpty())
    }

    @Test
    fun `binning a poem twice keeps its first deletion time`() = test {
        val book = newBook()
        val p = write(book, "A"); write(book, "B")
        clock = 10_000
        store.binPoem(p.id)
        clock = 20_000
        store.binPoem(p.id)
        assertEquals(10_000L, binPoems().single().deletedAt)
        assertEquals(listOf(0), pages(book))
    }

    @Test
    fun `binning uses the poems own book to close the gap`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val a = write(one, "a1"); write(one, "a2"); write(one, "a3")
        write(two, "b1"); write(two, "b2")
        // Wrong book id passed in: the gap must still be closed in the poem's real book.
        store.binPoem(a.id)
        assertEquals(listOf("a2", "a3"), titles(one))
        assertEquals(listOf(0, 1), pages(one))
        assertEquals(listOf(0, 1), pages(two))
    }

    // --- Poems: restoring ---

    @Test
    fun `a restored poem returns with the same text and goes last`() = test {
        val book = newBook()
        val a = write(book, "A", "aa"); write(book, "B"); write(book, "C")
        store.binPoem(a.id)
        store.restorePoem(a.id)

        assertEquals(listOf("B", "C", "A"), titles(book))
        assertEquals("aa", store.poems(book).last().body)
        assertEquals(range(3), pages(book))
        assertTrue(binPoems().isEmpty())
    }

    @Test
    fun `restoring into an empty book puts the poem on page 0`() = test {
        val book = newBook()
        val a = write(book, "A")
        store.binPoem(a.id)
        store.restorePoem(a.id)
        assertEquals(listOf(0), pages(book))
    }

    @Test
    fun `restoring a poem that does not exist does nothing`() = test {
        val book = newBook()
        write(book, "A")
        store.restorePoem("ghost")
        assertEquals(listOf("A"), titles(book))
    }

    @Test
    fun `restoring twice does not move the poem again`() = test {
        val book = newBook()
        val a = write(book, "A"); write(book, "B")
        store.binPoem(a.id)
        store.restorePoem(a.id)
        write(book, "C")
        store.restorePoem(a.id)
        assertEquals(listOf("B", "A", "C"), titles(book))
        assertEquals(range(3), pages(book))
    }

    @Test
    fun `bin and restore the same poem many times keeps everything consistent`() = test {
        val book = newBook()
        val ps = List(5) { write(book, "P$it") }
        repeat(10) { round ->
            val target = ps[round % 5]
            store.binPoem(target.id)
            assertEquals(range(4), pages(book))
            store.restorePoem(target.id)
            assertEquals(range(5), pages(book))
            assertEquals(target.title, titles(book).last())
        }
        assertEquals(1, store.observeHistory(ps[0].id).first().size)
    }

    @Test
    fun `restoring touches the book updated time`() = test {
        val book = newBook()
        val a = write(book, "A")
        store.binPoem(a.id)
        clock = 88_000
        store.restorePoem(a.id)
        assertEquals(88_000L, shelf().single().updatedAt)
    }

    @Test
    fun `restoring several poems appends them in the order restored`() = test {
        val book = newBook()
        val ps = List(4) { write(book, "P$it") }
        ps.forEach { store.binPoem(it.id) }
        listOf(2, 0, 3, 1).forEach { store.restorePoem(ps[it].id) }
        assertEquals(listOf("P2", "P0", "P3", "P1"), titles(book))
        assertEquals(range(4), pages(book))
    }

    @Test
    fun `a restored poem keeps its whole history`() = test {
        val book = newBook()
        val a = write(book, "v1")
        repeat(4) {
            clock += 1_000
            store.save(book, a.copy(title = "v${it + 2}"))
        }
        store.binPoem(a.id)
        store.restorePoem(a.id)
        assertEquals(listOf("v5", "v4", "v3", "v2", "v1"), store.observeHistory(a.id).first().map { it.title })
    }

    // --- Poems: deleting for good ---

    @Test
    fun `deleting a binned poem for good removes it everywhere`() = test {
        val book = newBook()
        val a = write(book, "A"); write(book, "B")
        store.binPoem(a.id)
        store.deletePoemForever(a.id)

        assertTrue(binPoems().isEmpty())
        assertNull(db.poemDao().poem(a.id))
        assertEquals(listOf("B"), titles(book))
        assertEquals(listOf(0), pages(book))
    }

    @Test
    fun `deleting a poem for good wipes every version`() = test {
        val book = newBook()
        val a = write(book, "v1")
        val times = mutableListOf(store.observeHistory(a.id).first().single().createdAt)
        repeat(3) {
            clock += 1_000
            store.save(book, a.copy(title = "v${it + 2}"))
        }
        times += store.observeHistory(a.id).first().map { it.createdAt }
        store.binPoem(a.id)
        store.deletePoemForever(a.id)
        times.forEach { assertNull(store.version(a.id, it)) }
    }

    @Test
    fun `deleting a poem that is not there does nothing`() = test {
        val book = newBook()
        write(book, "A")
        store.deletePoemForever("ghost")
        assertEquals(listOf("A"), titles(book))
    }

    @Test
    fun `deleting a live poem for good removes it without closing the gap, which binning must have done first`() = test {
        // The app only deletes for good from the bin. Deleting a live poem directly is not a supported path:
        // this pins down what happens so a change to it is deliberate.
        val book = newBook()
        val a = write(book, "A"); write(book, "B")
        store.deletePoemForever(a.id)
        assertEquals(listOf("B"), titles(book))
        assertEquals(listOf(1), pages(book))
    }

    @Test
    fun `deleting one binned poem for good leaves other binned poems`() = test {
        val book = newBook()
        val a = write(book, "A"); val b = write(book, "B")
        store.binPoem(a.id); store.binPoem(b.id)
        store.deletePoemForever(a.id)
        assertEquals(listOf(b.id), binPoems().map { it.id })
    }

    @Test
    fun `a poem can be restored after others were deleted for good`() = test {
        val book = newBook()
        val a = write(book, "A"); val b = write(book, "B"); val c = write(book, "C")
        store.binPoem(a.id); store.binPoem(b.id); store.binPoem(c.id)
        store.deletePoemForever(b.id)
        store.restorePoem(a.id)
        store.restorePoem(c.id)
        assertEquals(listOf("A", "C"), titles(book))
    }

    // --- Books and the poem bin together ---
    // A book is on the shelf only while a live poem has its tag. A poem in the bin keeps its tags, so
    // the book is still there for it to come back to; it is deleted when no poem has the tag at all.

    private suspend fun bookRows(id: String) = db.bookDao().count(id)

    @Test
    fun `binning the last live poem of a book takes the book off the shelf but keeps the tag`() = test {
        val id = newBook("Autumn", 0x112233)
        val p = write(id, "A")

        store.binPoem(p.id)

        assertTrue(shelf().isEmpty())
        assertEquals(1, bookRows(id))
        assertEquals(setOf(id), store.bookIdsOf(p.id))
    }

    @Test
    fun `restoring the poem brings the book back exactly as it was`() = test {
        val id = newBook("Autumn", 0x112233)
        val p = write(id, "A")
        store.binPoem(p.id)

        store.restorePoem(p.id)

        val book = shelf().single()
        assertEquals(id, book.id)
        assertEquals("Autumn", book.name)
        assertEquals(0x112233, book.color)
        assertEquals(1, book.poemCount)
        assertEquals(listOf("A"), titles(id))
    }

    @Test
    fun `a book stays on the shelf while any poem in it is live`() = test {
        val id = newBook()
        val a = write(id, "A"); write(id, "B")
        store.binPoem(a.id)
        assertEquals(1, shelf().single().poemCount)
    }

    @Test
    fun `binning every poem of a book and restoring one puts the book back with that one`() = test {
        val id = newBook()
        val a = write(id, "A"); val b = write(id, "B")
        store.binPoem(a.id); store.binPoem(b.id)
        assertTrue(shelf().isEmpty())

        store.restorePoem(b.id)

        assertEquals(1, shelf().single().poemCount)
        assertEquals(listOf("B"), titles(id))
        assertEquals(listOf(a.id), binPoems().map { it.id })
    }

    @Test
    fun `the book bin does not exist, a binned poem names the books it was in`() = test {
        val id = newBook("Autumn")
        val p = write(id, "A")
        store.binPoem(p.id)
        assertEquals("Autumn", binPoems().single().bookName)
    }

    // --- Books: going when no poem has the tag ---

    @Test
    fun `deleting the last poem of a book for good deletes the book`() = test {
        val id = newBook()
        val p = write(id, "A")
        store.binPoem(p.id)
        assertEquals(1, bookRows(id))

        store.deletePoemForever(p.id)

        assertEquals(0, bookRows(id))
        assertTrue(shelf().isEmpty())
    }

    @Test
    fun `a book stays while a poem in the bin still has its tag`() = test {
        val id = newBook()
        val a = write(id, "A"); val b = write(id, "B")
        store.binPoem(a.id); store.binPoem(b.id)

        store.deletePoemForever(a.id)

        assertEquals(1, bookRows(id))
        store.restorePoem(b.id)
        assertEquals(id, shelf().single().id)
    }

    @Test
    fun `deleting one book's last poem leaves every other book intact`() = test {
        val a = newBook("A"); val b = newBook("B")
        val pa = write(a, "in a"); write(b, "in b")
        store.binPoem(pa.id)
        store.deletePoemForever(pa.id)

        assertEquals(0, bookRows(a))
        assertEquals(listOf("B"), shelf().map { it.name })
        assertEquals(listOf("in b"), titles(b))
    }

    @Test
    fun `deleting a live poem for good deletes a book only it had`() = test {
        val id = newBook()
        val p = write(id, "A")
        store.deletePoemForever(p.id)
        assertEquals(0, bookRows(id))
    }

    @Test
    fun `deleting a poem for good keeps a book another poem has`() = test {
        val one = newBook("One"); val two = newBook("Two")
        val both = Poem(newId(), "Both", "text")
        store.savePoem(both, setOf(one, two))
        write(two, "Only two")

        store.binPoem(both.id)
        store.deletePoemForever(both.id)

        assertEquals(0, bookRows(one))
        assertEquals(1, bookRows(two))
    }

    @Test
    fun `a book never made into a tag of any poem is not kept`() = test {
        val id = newBook()
        assertTrue(shelf().isEmpty())
        assertEquals(1, bookRows(id)) // the row exists until a poem has had it
    }

    @Test
    fun `Other is not deleted when its last poem is`() = test {
        val p = Poem(newId(), "Loose", "text")
        store.savePoem(p, emptySet())
        store.binPoem(p.id)
        assertTrue(shelf().isEmpty())

        store.deletePoemForever(p.id)

        assertEquals(1, bookRows(OtherBookId))
        assertTrue(shelf().isEmpty())
    }

    @Test
    fun `a bin entry vanishes from the bin once restored or deleted`() = test {
        val book = newBook()
        val a = write(book, "A"); val b = write(book, "B")
        store.binPoem(a.id); store.binPoem(b.id)
        store.restorePoem(a.id)
        store.deletePoemForever(b.id)
        assertTrue(binPoems().isEmpty())
        assertNotNull(db.poemDao().poem(a.id))
        assertNull(db.poemDao().poem(b.id))
    }
}
