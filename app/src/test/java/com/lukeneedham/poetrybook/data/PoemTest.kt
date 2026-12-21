package com.lukeneedham.poetrybook.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoemTest {
    private fun poem(id: String, title: String = "", body: String = "") = Poem(id, title, body)

    @Test
    fun `a poem is blank until a title or text is written`() {
        assertTrue(poem("a").isBlank)
        assertTrue(poem("a", title = "  ", body = "\n").isBlank)
        assertFalse(poem("a", title = "Rose").isBlank)
        assertFalse(poem("a", body = "Roses are red").isBlank)
    }

    @Test
    fun `saving the same title and text is not a new version`() {
        val latest = PoemVersion(createdAt = 1, title = "Rose", body = "Roses are red")
        assertFalse(isNewVersion(latest, "Rose", "Roses are red"))
    }

    @Test
    fun `a changed title or text is a new version`() {
        val latest = PoemVersion(createdAt = 1, title = "Rose", body = "Roses are red")
        assertTrue(isNewVersion(latest, "Roses", "Roses are red"))
        assertTrue(isNewVersion(latest, "Rose", "Roses are red,"))
    }

    @Test
    fun `a poem with no versions yet always gets its first`() {
        assertTrue(isNewVersion(null, "Rose", "Roses are red"))
    }

    @Test
    fun `a title with only whitespace and a body with only newlines is still blank`() {
        assertTrue(poem("a", title = " \t ", body = "\n\r\n \n").isBlank)
        assertFalse(poem("a", title = ".", body = "").isBlank)
    }

    @Test
    fun `isNewVersion treats null as always new and compares both fields`() {
        val v = PoemVersion(1, "t", "b")
        assertTrue(isNewVersion(null, "", ""))
        assertFalse(isNewVersion(v, "t", "b"))
        assertTrue(isNewVersion(v, "T", "b"))
        assertTrue(isNewVersion(v, "t", "B"))
        assertTrue(isNewVersion(v, "t ", "b"))
        assertTrue(isNewVersion(v, "", ""))
    }

    @Test
    fun `isNewVersion ignores the timestamp of the latest version`() {
        assertFalse(isNewVersion(PoemVersion(1, "t", "b"), "t", "b"))
        assertFalse(isNewVersion(PoemVersion(Long.MAX_VALUE, "t", "b"), "t", "b"))
    }

    @Test
    fun `poems are equal when all their fields are`() {
        assertEquals(Poem("a", "t", "b"), Poem("a", "t", "b"))
        assertFalse(Poem("a", "t", "b") == Poem("a", "t", "c"))
        assertFalse(Poem("a", "t", "b") == Poem("z", "t", "b"))
    }
}
