package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.poetrybook.data.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/**
 * What the backup writer may and may not do to a backup folder. Nearly all of this is about never losing a poem:
 * a poem leaves the backup only when the user deleted it forever, and nothing is guessed from a file's name.
 */
@RunWith(RobolectricTestRunner::class)
class BackupWriterTest {
    private val storage = FakeBackupStorage()
    private val writer = BackupWriter(storage)
    private val weather = BackupBook("weather", "Weather", color = 7, updatedAt = 3L)
    private val sea = BackupBook("sea", "Sea", color = null, updatedAt = 4L)

    private fun poem(id: String, title: String, body: String = "text of $title", at: Long = 5L, vararg tags: String) =
        BackupPoem(id, title, body, at, null, tags.toList())

    private fun contents(vararg poems: BackupPoem) = BackupContents(listOf(weather, sea), poems.toList())

    private fun backUp(vararg poems: BackupPoem, deletedForever: Set<String> = emptySet(), at: Long = 100L) =
        writer.write(contents(*poems), deletedForever, at)

    private fun manifest(name: String = BackupFormat.manifestName) = BackupFormat.parseManifest(storage.files.getValue(name))!!

    private fun fileOf(id: String) = manifest().poems.single { it.id == id }.file

    private val rain = poem("rain-0001", "Rain", "wet", tags = arrayOf("weather"))
    private val sun = poem("sun-0002", "Sun", "dry", tags = arrayOf("weather", "sea"))

    // --- Writing ---

    @Test
    fun `a collected poem's file is in the Collected folder`() {
        backUp(rain, sun.copy(shelf = Shelf.Collected))

        assertEquals("Rain [rain0001].txt", fileOf("rain-0001"))
        assertEquals("Collected/Sun [sun0002].txt", fileOf("sun-0002"))
        assertEquals("dry", storage.files.getValue("Collected/Sun [sun0002].txt"))
    }

    @Test
    fun `a collected poem's file at the top of the folder is moved into Collected`() {
        backUp(sun)

        backUp(sun.copy(shelf = Shelf.Collected), at = 200L)

        assertFalse("Sun [sun0002].txt" in storage.files)
        assertEquals("dry", storage.files.getValue("Collected/Sun [sun0002].txt"))
    }

    @Test
    fun `the first backup writes a file for each poem and a manifest that lists them`() {
        val written = backUp(rain, sun)

        assertEquals(2, written)
        assertEquals("wet", storage.files.getValue(fileOf("rain-0001")))
        assertEquals("dry", storage.files.getValue(fileOf("sun-0002")))
        assertEquals(listOf("rain-0001", "sun-0002"), manifest().poems.map { it.id })
        assertEquals(listOf("weather", "sea"), manifest().poems.single { it.id == "sun-0002" }.bookIds)
        assertFalse(BackupFormat.previousManifestName in storage.files)
    }

    @Test
    fun `a second backup writes no poem file again but keeps the manifest before it as a second copy`() {
        backUp(rain, sun, at = 100L)
        val first = storage.files.getValue(BackupFormat.manifestName)
        storage.log.clear()

        val written = backUp(rain, sun, at = 200L)

        assertEquals(0, written)
        assertEquals(listOf("write ${BackupFormat.previousManifestName}", "write ${BackupFormat.manifestName}"), storage.log)
        assertEquals(first, storage.files.getValue(BackupFormat.previousManifestName))
    }

    @Test
    fun `only a poem whose text changed is written again`() {
        backUp(rain, sun)
        storage.log.clear()

        val written = backUp(rain.copy(body = "wetter", modifiedAt = 9L), sun)

        assertEquals(1, written)
        assertTrue(storage.log.contains("write ${fileOf("rain-0001")}"))
        assertFalse(storage.log.contains("write ${fileOf("sun-0002")}"))
        assertEquals("wetter", storage.files.getValue(fileOf("rain-0001")))
    }

    @Test
    fun `a poem file that was cut short is written again even though the manifest says it is current`() {
        backUp(rain, sun)
        val file = fileOf("rain-0001")
        storage.files[file] = "w" // what a write killed half way leaves

        val written = backUp(rain, sun)

        assertEquals(1, written)
        assertEquals("wet", storage.files.getValue(file))
    }

    @Test
    fun `when the provider doesn't say how big files are, an unchanged poem is still left alone`() {
        storage.sizesKnown = false
        backUp(rain, sun)

        assertEquals(0, backUp(rain, sun))
    }

    @Test
    fun `a renamed poem gets a file under its new name and then loses the file under the old one`() {
        backUp(rain, sun)
        val old = fileOf("rain-0001")
        storage.log.clear()

        backUp(rain.copy(title = "Downpour"), sun)

        val new = fileOf("rain-0001")
        assertTrue(new.startsWith("Downpour"))
        assertEquals("wet", storage.files.getValue(new))
        assertFalse(old in storage.files)
        // The new file was written before the old one was removed.
        assertTrue(storage.log.indexOf("write $new") < storage.log.indexOf("delete $old"))
    }

    @Test
    fun `poems with the same title do not share a file`() {
        backUp(poem("a-0001", "Rain", "one"), poem("b-0002", "Rain", "two"))

        assertEquals("one", storage.files.getValue(fileOf("a-0001")))
        assertEquals("two", storage.files.getValue(fileOf("b-0002")))
    }

    @Test
    fun `if the provider gives a new file another name, the manifest says the name it has`() {
        // Only the poem files: a provider finds the manifest by its name, which it never changes
        storage.renameNewFile = { if (it == BackupFormat.manifestName) it else "renamed $it" }

        backUp(rain)

        assertTrue(fileOf("rain-0001").startsWith("renamed "))
        assertEquals("wet", storage.files.getValue(fileOf("rain-0001")))
    }

    // --- Never losing a poem ---

    @Test
    fun `a poem the app lost stays in the backup, with its file and its books`() {
        backUp(rain, sun)

        backUp(rain) // the app no longer has the sun poem, and nobody deleted it

        assertEquals(listOf("rain-0001", "sun-0002"), manifest().poems.map { it.id }.sorted())
        assertEquals("dry", storage.files.getValue(fileOf("sun-0002")))
        assertEquals(setOf("weather", "sea"), manifest().books.map { it.id }.toSet())
        assertTrue(storage.log.none { it.startsWith("delete") })
    }

    @Test
    fun `an app that lost every poem leaves the whole backup as it was`() {
        backUp(rain, sun)
        val before = storage.files.filterKeys { it != BackupFormat.manifestName && it != BackupFormat.previousManifestName }.toMap()

        backUp()

        assertEquals(listOf("rain-0001", "sun-0002"), manifest().poems.map { it.id }.sorted())
        assertEquals(before, storage.files.filterKeys { it != BackupFormat.manifestName && it != BackupFormat.previousManifestName })
        assertTrue(storage.log.none { it.startsWith("delete") })
    }

    @Test
    fun `a poem the user deleted forever leaves the backup, with its file`() {
        backUp(rain, sun)
        val gone = fileOf("sun-0002")

        backUp(rain, deletedForever = setOf("sun-0002"))

        assertEquals(listOf("rain-0001"), manifest().poems.map { it.id })
        assertFalse(gone in storage.files)
        assertEquals("wet", storage.files.getValue(fileOf("rain-0001")))
    }

    @Test
    fun `deleting forever drops only that poem even if the app lost others`() {
        backUp(rain, sun)

        backUp(deletedForever = setOf("sun-0002")) // the app lost the rain poem, and the sun poem was deleted

        assertEquals(listOf("rain-0001"), manifest().poems.map { it.id })
        assertEquals("wet", storage.files.getValue(fileOf("rain-0001")))
    }

    @Test
    fun `a poem that is in the app is not dropped even if it was once marked deleted`() {
        backUp(rain)

        backUp(rain, deletedForever = setOf("rain-0001")) // restored since

        assertEquals(listOf("rain-0001"), manifest().poems.map { it.id })
        assertEquals("wet", storage.files.getValue(fileOf("rain-0001")))
    }

    @Test
    fun `a file that is not one of the backup's own poems is never touched`() {
        backUp(rain)
        storage.files["notes.txt"] = "mine"
        storage.files["Holiday [abc123].txt"] = "not from this app's manifest"

        backUp(rain.copy(title = "Downpour"), deletedForever = setOf("anything"))

        assertEquals("mine", storage.files["notes.txt"])
        assertEquals("not from this app's manifest", storage.files["Holiday [abc123].txt"])
    }

    // --- Being cut short, and a damaged manifest ---

    @Test
    fun `a manifest that is cut short is replaced using the copy of the one before it, and nothing is lost`() {
        backUp(rain, sun)
        backUp(rain, sun) // now the second copy exists
        storage.files[BackupFormat.manifestName] = "{ \"format\": 1, \"poems\": [" // cut short

        backUp(rain) // the app has lost the sun poem as well

        assertEquals(listOf("rain-0001", "sun-0002"), manifest().poems.map { it.id }.sorted())
        assertEquals("dry", storage.files.getValue(fileOf("sun-0002")))
    }

    @Test
    fun `a damaged manifest is not copied over the good second copy`() {
        backUp(rain, sun)
        backUp(rain, sun)
        val good = storage.files.getValue(BackupFormat.manifestName)
        storage.files[BackupFormat.manifestName] = "garbage"
        storage.files[BackupFormat.previousManifestName] = good

        backUp(rain, sun)

        assertNotNull(BackupFormat.parseManifest(storage.files.getValue(BackupFormat.previousManifestName)))
    }

    @Test
    fun `with no readable manifest it refuses to write over poem files the app does not have`() {
        backUp(rain, sun)
        storage.files[BackupFormat.manifestName] = "garbage"
        storage.files.remove(BackupFormat.previousManifestName)
        storage.log.clear()

        try {
            backUp() // an app that lost everything, next to a backup it can't read
            fail("should have refused")
        } catch (_: IOException) {
        }

        assertTrue(storage.log.isEmpty())
        assertEquals(setOf("wet", "dry"), storage.files.filterKeys { BackupFormat.isPoemFile(it) }.values.toSet())
    }

    @Test
    fun `with no manifest at all but the app has every poem in the folder, it simply writes one`() {
        backUp(rain, sun)
        storage.files.remove(BackupFormat.manifestName)
        storage.files.remove(BackupFormat.previousManifestName)

        backUp(rain, sun)

        assertEquals(listOf("rain-0001", "sun-0002"), manifest().poems.map { it.id }.sorted())
    }

    @Test
    fun `a poem file cut short leaves the manifest as it was, so the backup before it is whole`() {
        backUp(rain)
        val manifestBefore = storage.files.getValue(BackupFormat.manifestName)
        storage.cutShort += fileOf("rain-0001")

        try {
            backUp(rain.copy(body = "much wetter", modifiedAt = 9L))
            fail("should have failed")
        } catch (_: IOException) {
        }

        assertEquals(manifestBefore, storage.files.getValue(BackupFormat.manifestName))
        assertNull(storage.files[BackupFormat.previousManifestName])
    }

    @Test
    fun `a write that arrives short without an error fails the backup instead of being trusted`() {
        storage.arriveShort += BackupFormat.fileNames(listOf(rain)).getValue("rain-0001")

        try {
            backUp(rain)
            fail("should have failed")
        } catch (_: IOException) {
        }

        assertFalse(BackupFormat.manifestName in storage.files)
    }

    @Test
    fun `text that is newer in the backup than in the app is not written over by the older one`() {
        backUp(rain.copy(body = "newer", modifiedAt = 50L))
        storage.log.clear()

        backUp(rain.copy(body = "older, from a rolled back database", modifiedAt = 10L))

        assertEquals("newer", storage.files.getValue(fileOf("rain-0001")))
        assertEquals(50L, manifest().poems.single().modifiedAt)
        assertTrue(storage.log.none { it == "write ${fileOf("rain-0001")}" })
    }

    @Test
    fun `an edit made after a rollback is written over the backup as usual`() {
        backUp(rain.copy(body = "newer", modifiedAt = 50L))

        backUp(rain.copy(body = "edited again", modifiedAt = 60L))

        assertEquals("edited again", storage.files.getValue(fileOf("rain-0001")))
    }

    // --- Reading it back ---

    @Test
    fun `the reader falls back on the second copy when the manifest can't be read`() {
        backUp(rain, sun)
        backUp(rain, sun)
        storage.files[BackupFormat.manifestName] = "garbage"

        val read = BackupReader(storage).manifest()

        assertEquals(listOf("rain-0001", "sun-0002"), read!!.poems.map { it.id }.sorted())
    }

    @Test
    fun `the reader gives the text of the poems it is asked for and leaves out one whose file is gone`() {
        backUp(rain, sun)
        val reader = BackupReader(storage)
        val manifest = reader.manifest()!!
        storage.files.remove(fileOf("sun-0002"))

        val poems = BackupReader(storage).poems(manifest) { true }

        assertEquals(listOf("rain-0001"), poems.map { it.id })
        assertEquals("wet", poems.single().body)
        assertEquals(listOf("weather"), poems.single().bookIds)
    }
}
