package com.lukeneedham.poetrybook.data.db

import android.database.Cursor
import com.lukeneedham.poetrybook.data.DatabaseTestBase
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The rules the database itself enforces, whatever the app code does: keys, foreign keys, the
 * unique page index, NOT NULL, cascading deletes, and that any text survives a round trip.
 * These go straight to the DAOs, bypassing [com.lukeneedham.poetrybook.data.PoemStore].
 */
class SchemaConstraintsTest : DatabaseTestBase() {
    private val books get() = db.bookDao()
    private val poems get() = db.poemDao()

    private fun <T> Cursor.use(block: (Cursor) -> T): T = try { block(this) } finally { close() }

    private fun query(sql: String): List<Map<String, String?>> =
        db.openHelper.writableDatabase.query(sql).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(c.columnNames.associateWith { name -> c.getString(c.getColumnIndexOrThrow(name)) })
                }
            }
        }

    /** How many rows `books` has, with or without poems: the shelf shows only those with a live poem. */
    private fun bookRows(): Int = query("SELECT COUNT(*) AS n FROM books").single().getValue("n")!!.toInt()

    /** Deletes the row of a book whatever poems have it, as the database allows (the app never does). */
    private fun deleteBookRow(id: String) = db.openHelper.writableDatabase.execSQL("DELETE FROM books WHERE id = ?", arrayOf(id))

    private fun book(id: String = newId(), name: String = "Book") =
        BookEntity(id = id, name = name, color = null, updatedAt = 1)

    /** Inserts a poem and puts it in the book on the page, straight into the tables. */
    private suspend fun addPoem(id: String, bookId: String, position: Int?, deletedAt: Long? = null) {
        poems.insert(PoemEntity(id, deletedAt = deletedAt))
        poems.insert(PoemBookEntity(id, bookId, position))
    }

    private suspend fun expectRefused(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            return
        }
        fail("the database should have refused: $what")
    }

    // --- Pragmas and structure ---

    @Test
    fun `foreign keys are switched on`() {
        assertEquals("1", query("PRAGMA foreign_keys").single().values.single())
    }

    @Test
    fun `there are exactly the four app tables`() {
        val tables = query("SELECT name FROM sqlite_master WHERE type = 'table'")
            .map { it.getValue("name")!! }
            .filterNot { it.startsWith("sqlite_") || it == "android_metadata" || it == "room_master_table" }
        assertEquals(listOf("books", "poem_books", "poem_versions", "poems"), tables.sorted())
    }

    @Test
    fun `books has the documented columns`() {
        val columns = query("PRAGMA table_info(books)").associate { it["name"]!! to it }
        assertEquals(setOf("id", "name", "color", "updatedAt", "shelf"), columns.keys)
        assertEquals("1", columns.getValue("shelf")["notnull"])
        assertEquals("1", columns.getValue("id")["pk"])
        assertEquals("1", columns.getValue("name")["notnull"])
        assertEquals("0", columns.getValue("color")["notnull"])
        assertEquals("1", columns.getValue("updatedAt")["notnull"])
        assertEquals("TEXT", columns.getValue("id")["type"])
        assertEquals("INTEGER", columns.getValue("color")["type"])
    }

    @Test
    fun `poems has the documented columns`() {
        val columns = query("PRAGMA table_info(poems)").associate { it["name"]!! to it }
        assertEquals(setOf("id", "notes", "deletedAt", "shelf", "author"), columns.keys)
        assertEquals("1", columns.getValue("shelf")["notnull"])
        assertEquals("1", columns.getValue("author")["notnull"])
        assertEquals("1", columns.getValue("id")["pk"])
        assertEquals("1", columns.getValue("notes")["notnull"])
        assertEquals("0", columns.getValue("deletedAt")["notnull"])
    }

    @Test
    fun `poem_versions has the documented columns and a two column key`() {
        val columns = query("PRAGMA table_info(poem_versions)").associate { it["name"]!! to it }
        assertEquals(setOf("poemId", "createdAt", "title", "body"), columns.keys)
        assertEquals("1", columns.getValue("poemId")["pk"])
        assertEquals("2", columns.getValue("createdAt")["pk"])
        assertEquals("0", columns.getValue("title")["pk"])
        listOf("poemId", "createdAt", "title", "body").forEach {
            assertEquals("$it should be NOT NULL", "1", columns.getValue(it)["notnull"])
        }
    }

    @Test
    fun `poem_books has the documented columns and a two column key`() {
        val columns = query("PRAGMA table_info(poem_books)").associate { it["name"]!! to it }
        assertEquals(setOf("poemId", "bookId", "position"), columns.keys)
        assertEquals("1", columns.getValue("poemId")["pk"])
        assertEquals("2", columns.getValue("bookId")["pk"])
        assertEquals("1", columns.getValue("poemId")["notnull"])
        assertEquals("1", columns.getValue("bookId")["notnull"])
        assertEquals("0", columns.getValue("position")["notnull"])
    }

    @Test
    fun `poem_books has a unique index on book and position`() {
        val indexes = query("PRAGMA index_list(poem_books)")
        val index = indexes.single { it["name"] == "index_poem_books_bookId_position" }
        assertEquals("1", index["unique"])
        val columns = query("PRAGMA index_info(index_poem_books_bookId_position)").sortedBy { it["seqno"]!!.toInt() }
        assertEquals(listOf("bookId", "position"), columns.map { it["name"] })
    }

    @Test
    fun `the foreign keys cascade`() {
        assertTrue(query("PRAGMA foreign_key_list(poems)").isEmpty())

        val placementFks = query("PRAGMA foreign_key_list(poem_books)").associateBy { it["from"] }
        assertEquals(setOf("poemId", "bookId"), placementFks.keys)
        assertEquals("poems", placementFks.getValue("poemId")["table"])
        assertEquals("books", placementFks.getValue("bookId")["table"])
        placementFks.values.forEach {
            assertEquals("id", it["to"])
            assertEquals("CASCADE", it["on_delete"])
        }

        val versionsFk = query("PRAGMA foreign_key_list(poem_versions)").single()
        assertEquals("poems", versionsFk["table"])
        assertEquals("poemId", versionsFk["from"])
        assertEquals("id", versionsFk["to"])
        assertEquals("CASCADE", versionsFk["on_delete"])
    }

    @Test
    fun `books has no foreign keys and no extra indexes`() {
        assertTrue(query("PRAGMA foreign_key_list(books)").isEmpty())
        assertTrue(query("PRAGMA index_list(books)").none { it["origin"] == "c" })
    }

    // --- Primary keys ---

    @Test
    fun `a book id cannot be used twice`() = test {
        books.insert(book("b"))
        expectRefused("a second book with the same id") { books.insert(book("b", "Other")) }
    }

    @Test
    fun `a poem id cannot be used twice`() = test {
        books.insert(book("b"))
        addPoem("p", "b", 0)
        expectRefused("a second poem with the same id") { addPoem("p", "b", 1) }
    }

    @Test
    fun `a poem cannot have two versions with the same timestamp`() = test {
        books.insert(book("b"))
        addPoem("p", "b", 0)
        poems.insert(PoemVersionEntity("p", 5, "t", "x"))
        expectRefused("a second version at the same time") { poems.insert(PoemVersionEntity("p", 5, "t2", "y")) }
    }

    @Test
    fun `different poems can have versions at the same timestamp`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", 0)
        addPoem("p2", "b", 1)
        poems.insert(PoemVersionEntity("p1", 5, "a", "x"))
        poems.insert(PoemVersionEntity("p2", 5, "b", "y"))
        assertEquals("a", poems.version("p1", 5)!!.title)
        assertEquals("b", poems.version("p2", 5)!!.title)
    }

    @Test
    fun `book names do not have to be unique`() = test {
        books.insert(book("b1", "Same"))
        books.insert(book("b2", "Same"))
        assertEquals(2, bookRows())
    }

    // --- Foreign keys ---

    @Test
    fun `a tag needs an existing book`() = test {
        expectRefused("a poem in a book that does not exist") { addPoem("p", "ghost", 0) }
        assertTrue(poems.placements("p").isEmpty())
    }

    @Test
    fun `a version needs an existing poem`() = test {
        expectRefused("a version of a poem that does not exist") {
            poems.insert(PoemVersionEntity("ghost", 1, "t", "b"))
        }
    }

    @Test
    fun `saving into a missing book fails and stores nothing`() = test {
        try {
            store.save("ghost", com.lukeneedham.poetrybook.data.Poem("p", "Rose", "red"))
            fail("saving into a missing book should fail")
        } catch (_: Exception) {
            // expected
        }
        assertNull(poems.poem("p"))
        assertNull(poems.latestVersion("p"))
    }

    // --- Cascades ---

    @Test
    fun `a book is on the shelf only while a live poem is in it`() = test {
        books.insert(book("b"))
        assertTrue(books.observeShelf().first().isEmpty())

        addPoem("p", "b", 0)
        assertEquals(listOf("b"), books.observeShelf().first().map { it.id })

        poems.setPosition("p", "b", null) // the poem is in the bin
        assertTrue(books.observeShelf().first().isEmpty())
    }

    @Test
    fun `deleteIfUnused deletes a book no poem has, and only that`() = test {
        books.insert(book("empty"))
        books.insert(book("used"))
        books.insert(book("binnedOnly"))
        addPoem("p1", "used", 0)
        addPoem("p2", "binnedOnly", null, deletedAt = 2)

        books.deleteIfUnused("empty")
        books.deleteIfUnused("used")
        books.deleteIfUnused("binnedOnly")

        assertEquals(setOf("used", "binnedOnly"), query("SELECT id FROM books").map { it.getValue("id") }.toSet())
    }

    @Test
    fun `deleteIfUnused never deletes Other`() = test {
        books.insert(BookEntity(OtherBookId, OtherBookName, color = null, updatedAt = 1))
        books.deleteIfUnused(OtherBookId)
        assertEquals(1, bookRows())
    }

    @Test
    fun `deleting a book removes its tags but keeps its poems and their versions`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", 0)
        addPoem("p2", "b", null, deletedAt = 3)
        poems.insert(PoemVersionEntity("p1", 1, "a", "x"))
        poems.insert(PoemVersionEntity("p1", 2, "a2", "x"))
        poems.insert(PoemVersionEntity("p2", 1, "b", "y"))

        deleteBookRow("b")

        assertNotNull(poems.poem("p1"))
        assertNotNull(poems.poem("p2"))
        assertEquals("poem_versions should be kept", "3", query("SELECT COUNT(*) AS n FROM poem_versions").single()["n"])
        assertEquals("poem_books should be empty", "0", query("SELECT COUNT(*) AS n FROM poem_books").single()["n"])
    }

    @Test
    fun `deleting a book leaves other books alone`() = test {
        books.insert(book("b1"))
        books.insert(book("b2"))
        addPoem("p1", "b1", 0)
        addPoem("p2", "b2", 0)
        poems.insert(PoemVersionEntity("p1", 1, "a", "x"))
        poems.insert(PoemVersionEntity("p2", 1, "b", "y"))

        deleteBookRow("b1")

        assertEquals(listOf("p2"), poems.liveIds("b2"))
        assertNotNull(poems.poem("p2"))
        assertNotNull(poems.version("p2", 1))
    }

    @Test
    fun `a poem can be in several books, and each book has its own page for it`() = test {
        books.insert(book("b1"))
        books.insert(book("b2"))
        addPoem("p", "b1", 0)
        poems.insert(PoemBookEntity("p", "b2", 3))
        assertEquals(0, pageOf("p", "b1"))
        assertEquals(3, pageOf("p", "b2"))
        expectRefused("the same poem twice in one book") { poems.insert(PoemBookEntity("p", "b1", 1)) }
    }

    @Test
    fun `deleting a poem removes it from every book it was in`() = test {
        books.insert(book("b1"))
        books.insert(book("b2"))
        addPoem("p", "b1", 0)
        poems.insert(PoemBookEntity("p", "b2", 0))

        poems.delete("p")

        assertEquals("poem_books should be empty", "0", query("SELECT COUNT(*) AS n FROM poem_books").single()["n"])
        assertEquals(2, bookRows())
    }

    @Test
    fun `deleting a poem removes its versions but not its book or siblings`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", 0)
        addPoem("p2", "b", 1)
        poems.insert(PoemVersionEntity("p1", 1, "a", "x"))
        poems.insert(PoemVersionEntity("p1", 2, "a2", "x"))
        poems.insert(PoemVersionEntity("p2", 1, "b", "y"))

        poems.delete("p1")

        assertNull(poems.poem("p1"))
        assertNull(poems.version("p1", 1))
        assertNull(poems.version("p1", 2))
        assertNotNull(poems.poem("p2"))
        assertNotNull(poems.version("p2", 1))
        assertEquals(1, bookRows())
        assertEquals(1, books.observeShelf().first().size)
    }

    @Test
    fun `deleting something that is not there changes nothing`() = test {
        books.insert(book("b"))
        deleteBookRow("ghost")
        books.deleteIfUnused("ghost")
        poems.delete("ghost")
        assertEquals(1, bookRows())
    }

    // --- The unique page index ---

    @Test
    fun `two live poems cannot share a page`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", 0)
        expectRefused("a second live poem on page 0") { addPoem("p2", "b", 0) }
    }

    @Test
    fun `moving a poem onto a taken page is refused`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", 0)
        addPoem("p2", "b", 1)
        expectRefused("moving p2 onto page 0") { poems.setPosition("p2", "b", 0) }
        assertEquals(1, pageOf("p2"))
    }

    @Test
    fun `binned poems have no page so any number can coexist`() = test {
        books.insert(book("b"))
        repeat(25) { addPoem("bin$it", "b", position = null, deletedAt = it.toLong() + 1) }
        addPoem("live", "b", 0)
        assertEquals(1, poems.count("b"))
    }

    @Test
    fun `different books may each use page 0`() = test {
        books.insert(book("b1"))
        books.insert(book("b2"))
        addPoem("p1", "b1", 0)
        addPoem("p2", "b2", 0)
    }

    @Test
    fun `negative pages are allowed so poems can be parked`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", -1)
        addPoem("p2", "b", -2)
    }

    @Test
    fun `a page freed by binning can be reused`() = test {
        books.insert(book("b"))
        addPoem("p1", "b", 0)
        poems.bin("p1", at = 10)
        poems.setPosition("p1", "b", null)
        addPoem("p2", "b", 0)
        assertEquals(listOf("p2"), poems.liveIds("b"))
    }

    // --- Defaults and nullability ---

    @Test
    fun `notes default to empty text`() = test {
        books.insert(book("b"))
        addPoem("p", "b", 0)
        assertEquals("", poems.notes("p"))
    }

    @Test
    fun `notes of a poem that does not exist are null`() = test {
        assertNull(poems.notes("ghost"))
    }

    @Test
    fun `colour may be null and is read back as null`() = test {
        books.insert(BookEntity("b", "Book", color = null, updatedAt = 1))
        addPoem("p", "b", 0)
        assertNull(books.observeShelf().first().single().color)
    }

    @Test
    fun `colour is stored as the full ARGB integer`() = test {
        listOf(0, 1, -1, 0xFF112233.toInt(), Int.MIN_VALUE, Int.MAX_VALUE).forEach { color ->
            val id = newId()
            books.insert(BookEntity(id, "c$color", color = color, updatedAt = 1))
            addPoem(newId(), id, 0)
            assertEquals(color, books.observeShelf().first().single { it.id == id }.color)
        }
    }

    @Test
    fun `timestamps keep their full 64 bit range`() = test {
        books.insert(BookEntity("b", "Book", color = null, updatedAt = Long.MAX_VALUE))
        addPoem("p", "b", 0)
        poems.insert(PoemVersionEntity("p", Long.MIN_VALUE, "t", "x"))
        poems.insert(PoemVersionEntity("p", Long.MAX_VALUE, "t2", "y"))
        assertEquals(Long.MAX_VALUE, books.observeShelf().first().single().updatedAt)
        assertEquals("t2", poems.latestVersion("p")!!.title)
        assertEquals("t", poems.version("p", Long.MIN_VALUE)!!.title)
    }

    // --- Any text survives ---

    private val awkwardTexts = listOf(
        "",
        " ",
        "\n",
        "\r\n",
        "line one\nline two\n\nline four",
        "windows\r\nline endings\r\n",
        "tabs\tand non-breaking spaces",
        "trailing space ",
        "Ünïcödé — “quotes” ‘single’ … ½ ©",
        "日本語の詩\n春の海",
        "العربية: قصيدة",
        "עברית",
        "emoji 🌹🔥 and ZWJ 👩‍👩‍👧‍👦 and flags 🇬🇧",
        "combining é vs precomposed é",
        "'; DROP TABLE poems; --",
        "\" OR 1=1 --",
        "100% sure_ish [brackets] {braces} \\ backslash",
        "%s %d \$name \${x}",
        "NULL",
        "<html>&amp;</html>",
        "a".repeat(10_000),
        "line\n".repeat(5_000),
    )

    @Test
    fun `titles and bodies of every awkward kind survive unchanged`() = test {
        val book = newBook()
        awkwardTexts.forEachIndexed { index, text ->
            val poem = com.lukeneedham.poetrybook.data.Poem(newId(), title = text, body = text)
            store.save(book, poem)
            val back = store.poems(book)[index]
            assertEquals("title #$index", text, back.title)
            assertEquals("body #$index", text, back.body)
        }
    }

    @Test
    fun `book names and notes of every awkward kind survive`() = test {
        awkwardTexts.forEach { text ->
            val id = store.createBook(text, color = 0).id
            write(id, "poem")
            val expected = text.trim()
            assertEquals(expected, store.observeBooks().first().single { it.id == id }.name)
        }
        val book = newBook()
        val poem = write(book, "P")
        awkwardTexts.forEach { text ->
            store.setNotes(poem.id, text)
            assertEquals(text, store.notes(poem.id))
        }
    }

    @Test
    fun `a very large poem is stored and read back`() = test {
        val book = newBook()
        val big = "Roses are red\n".repeat(100_000) // about 1.4 MB
        store.save(book, com.lukeneedham.poetrybook.data.Poem("big", "Big", big))
        assertEquals(big, store.poems(book).single().body)
    }

    @Test
    fun `a title that looks like another titles prefix is not confused with it`() = test {
        val book = newBook()
        write(book, "Rose")
        write(book, "Rose ")
        write(book, "rose")
        write(book, "Rose\n")
        assertEquals(listOf("Rose", "Rose ", "rose", "Rose\n"), titles(book))
    }

    // --- Raw bin statements ---

    @Test
    fun `bin and restore statements set and clear the deletion time and page`() = test {
        books.insert(book("b"))
        addPoem("p", "b", 0)
        poems.bin("p", at = 77)
        poems.setPosition("p", "b", null)
        assertNull(pageOf("p"))
        assertEquals(77L, poems.poem("p")!!.deletedAt)
        poems.restore("p")
        poems.setPosition("p", "b", 4)
        assertEquals(4, pageOf("p"))
        assertNull(poems.poem("p")!!.deletedAt)
    }

    @Test
    fun `the park and settle statements close a gap without clashing`() = test {
        books.insert(book("b"))
        listOf("a", "b2", "c", "d", "e").forEachIndexed { i, id -> addPoem(id, "b", i) }
        poems.bin("b2", at = 1)
        poems.setPosition("b2", "b", null) // page 1 is now free

        poems.parkAfter("b", after = 1)
        assertEquals("c,d,e should be parked on negative pages", listOf(-2, -3, -4), listOf("c", "d", "e").map { pageOf(it) })
        poems.settleParkedDown("b")

        assertEquals(listOf("a", "c", "d", "e"), poems.liveIds("b"))
        assertEquals(listOf(0, 1, 2, 3), listOf("a", "c", "d", "e").map { pageOf(it) })
    }

    @Test
    fun `parking all positions then placing them again works for any order`() = test {
        books.insert(book("b"))
        listOf("a", "b2", "c").forEachIndexed { i, id -> addPoem(id, "b", i) }
        poems.parkPositions("b")
        assertEquals(listOf(-1, -2, -3), listOf("a", "b2", "c").map { pageOf(it) })
        listOf("c", "a", "b2").forEachIndexed { i, id -> poems.setPosition(id, "b", i) }
        assertEquals(listOf("c", "a", "b2"), poems.liveIds("b"))
    }

    @Test
    fun `parking leaves other books and binned poems alone`() = test {
        books.insert(book("b1"))
        books.insert(book("b2"))
        addPoem("x", "b1", 0)
        addPoem("y", "b2", 0)
        addPoem("z", "b1", null, deletedAt = 5)

        poems.parkPositions("b1")

        assertEquals(-1, pageOf("x"))
        assertEquals(0, pageOf("y"))
        assertNull(pageOf("z"))
    }

    @Test
    fun `settling with nothing parked changes nothing`() = test {
        books.insert(book("b"))
        addPoem("a", "b", 0)
        addPoem("c", "b", 1)
        poems.settleParkedDown("b")
        assertEquals(listOf("a", "c"), poems.liveIds("b"))
        assertEquals(listOf(0, 1), listOf("a", "c").map { pageOf(it) })
    }

    @Test
    fun `live ids come back in page order whatever order they were inserted in`() = test {
        books.insert(book("b"))
        addPoem("third", "b", 2)
        addPoem("first", "b", 0)
        addPoem("second", "b", 1)
        assertEquals(listOf("first", "second", "third"), poems.liveIds("b"))
    }

    @Test
    fun `live ids leave out binned poems and other books`() = test {
        books.insert(book("b1"))
        books.insert(book("b2"))
        addPoem("a", "b1", 0)
        addPoem("gone", "b1", null, deletedAt = 1)
        addPoem("other", "b2", 0)
        assertEquals(listOf("a"), poems.liveIds("b1"))
        assertFalse(poems.liveIds("b1").contains("gone"))
    }
}
