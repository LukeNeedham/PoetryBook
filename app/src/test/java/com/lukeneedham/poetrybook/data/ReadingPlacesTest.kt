package com.lukeneedham.poetrybook.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingPlacesTest {
    private val places = ReadingPlaces()

    @Test
    fun `a book never read has no place`() {
        assertNull(places.poemId("a"))
    }

    @Test
    fun `each book keeps its own place`() {
        places.remember("a", "1")
        places.remember("b", "2")

        assertEquals("1", places.poemId("a"))
        assertEquals("2", places.poemId("b"))
    }

    @Test
    fun `going back to the contents page forgets the place`() {
        places.remember("a", "1")
        places.remember("a", null)

        assertNull(places.poemId("a"))
    }
}
