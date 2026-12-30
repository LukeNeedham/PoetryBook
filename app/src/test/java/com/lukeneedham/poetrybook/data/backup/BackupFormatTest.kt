package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.poetrybook.data.Shelf
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The names of the backup's files and the manifest that says which poem each one is. */
@RunWith(RobolectricTestRunner::class)
class BackupFormatTest {
    private fun poem(id: String, title: String, body: String = "text", tags: List<String> = emptyList(), deletedAt: Long? = null) =
        BackupPoem(id, title, body, modifiedAt = 5L, deletedAt = deletedAt, bookIds = tags)

    @Test
    fun `a file is named by title and short id`() {
        val names = BackupFormat.fileNames(listOf(poem("0f3a9c1e-7777-4000-8000-000000000000", "Sonnet 18")))
        assertEquals("Sonnet 18 [0f3a9c1e].txt", names.getValue("0f3a9c1e-7777-4000-8000-000000000000"))
    }

    @Test
    fun `characters a file name can't hold are replaced and a blank title is Untitled`() {
        val names = BackupFormat.fileNames(
            listOf(poem("aaaaaaaa-1", "a/b:c?d"), poem("bbbbbbbb-2", ""), poem("cccccccc-3", "  ..  ")),
        )
        assertEquals("a_b_c_d [aaaaaaaa].txt", names.getValue("aaaaaaaa-1"))
        assertEquals("Untitled [bbbbbbbb].txt", names.getValue("bbbbbbbb-2"))
        assertEquals("Untitled [cccccccc].txt", names.getValue("cccccccc-3"))
    }

    @Test
    fun `a long title is cut`() {
        val name = BackupFormat.fileNames(listOf(poem("dddddddd-4", "x".repeat(500)))).getValue("dddddddd-4")
        assertEquals("${"x".repeat(60)} [dddddddd].txt", name)
    }

    @Test
    fun `poems with the same title have different file names`() {
        val names = BackupFormat.fileNames(listOf(poem("eeeeeeee-1", "Rain"), poem("eeeeeeee-2", "Rain")))
        assertEquals(2, names.values.toSet().size)
        assertTrue(names.values.all(BackupFormat::isPoemFile))
    }

    @Test
    fun `only files this format wrote count as poem files`() {
        assertTrue(BackupFormat.isPoemFile("Rain [0f3a9c1e].txt"))
        assertFalse(BackupFormat.isPoemFile("notes.txt"))
        assertFalse(BackupFormat.isPoemFile(BackupFormat.manifestName))
    }

    @Test
    fun `the manifest keeps titles, tags and books and parses back`() {
        val poems = listOf(poem("p1-aaaa", "Rain", body = "wet", tags = listOf("b1")), poem("p2-bbbb", "Gone", deletedAt = 9L))
        val contents = BackupContents(listOf(BackupBook("b1", "Weather", color = null, updatedAt = 3L)), poems)
        val names = BackupFormat.fileNames(poems)

        val json = BackupFormat.manifest(contents.books, poems.map { BackupFormat.entryOf(it, names.getValue(it.id)) }, savedAt = 77L)

        val root = JSONObject(json)
        assertEquals(77L, root.getLong("savedAt"))
        assertTrue(root.getJSONArray("books").getJSONObject(0).isNull("color"))
        val first = root.getJSONArray("poems").getJSONObject(0)
        assertEquals("Rain", first.getString("title"))
        assertEquals("b1", first.getJSONArray("tags").getString(0))
        assertTrue(first.isNull("deletedAt"))

        val parsed = BackupFormat.parseManifest(json)!!
        assertEquals(contents.books, parsed.books)
        assertEquals(listOf("p1-aaaa", "p2-bbbb"), parsed.poems.map { it.id })
        assertEquals(names.getValue("p1-aaaa"), parsed.poems[0].file)
        assertEquals(BackupFormat.sha256("wet"), parsed.poems[0].sha256)
        assertEquals("Rain", parsed.poems[0].title)
        assertEquals(listOf("b1"), parsed.poems[0].bookIds)
        assertNull(parsed.poems[0].deletedAt)
        assertEquals(9L, parsed.poems[1].deletedAt)
    }

    @Test
    fun `the manifest keeps shelf and author`() {
        val poem = BackupPoem("p", "Hope", "feathers", 5L, null, listOf("b"), Shelf.Collected, "Emily")
        val book = BackupBook("b", "Love", null, 3L, Shelf.Collected)

        val parsed = BackupFormat.parseManifest(BackupFormat.manifest(listOf(book), listOf(BackupFormat.entryOf(poem, "f")), 1L))!!

        assertEquals(listOf(book), parsed.books)
        assertEquals(Shelf.Collected, parsed.poems.single().shelf)
        assertEquals("Emily", parsed.poems.single().author)
    }

    @Test
    fun `a manifest made before there were shelves is all personal`() {
        val old = """{"format":1,"savedAt":1,"books":[{"id":"b","name":"Love","color":null,"updatedAt":3}],
            "poems":[{"id":"p","title":"Rain","file":"f","sha256":"x","modifiedAt":5,"deletedAt":null,"tags":["b"]}]}"""

        val parsed = BackupFormat.parseManifest(old)!!

        assertEquals(Shelf.Personal, parsed.books.single().shelf)
        assertEquals(Shelf.Personal, parsed.poems.single().shelf)
        assertEquals("", parsed.poems.single().author)
    }

    @Test
    fun `something that is not a manifest parses to null`() {
        assertNull(BackupFormat.parseManifest("not json"))
        assertNull(BackupFormat.parseManifest("{}"))
    }
}
