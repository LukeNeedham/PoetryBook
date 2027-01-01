package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.poetrybook.data.Shelf
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** One poem of a backup folder's manifest: which file holds its text, and a hash of that text. */
data class ManifestPoem(
    val id: String,
    val title: String,
    val file: String,
    val sha256: String,
    val modifiedAt: Long,
    val deletedAt: Long?,
    val bookIds: List<String>,
    val shelf: Shelf = Shelf.Personal,
    val author: String = "",
)

/** What a backup folder's manifest says: every book and every poem, but not the poems' text, which is in their files. */
data class Manifest(val books: List<BackupBook>, val poems: List<ManifestPoem>)

/**
 * What a backup folder holds: one `.txt` file per poem with the poem's text, and one manifest,
 * [manifestName], that says which poem each file is and carries everything else (titles, tags,
 * books). The poem's id, not its title, identifies it: titles may repeat and change. The text files
 * are named `Title [id].txt` so the folder can be read by hand; only the manifest is trusted. Those of
 * collected poems are in the subfolder [collectedFolder], so they are not mistaken for the user's own.
 */
object BackupFormat {
    const val manifestName = "poetrybook-backup.json"

    /** The manifest as it was before the last backup: a second copy, so one cut short can't leave no readable manifest. */
    const val previousManifestName = "poetrybook-backup.previous.json"

    /** The subfolder of the collected poems' files. The only one the backup makes. */
    const val collectedFolder = "Collected"

    private const val formatVersion = 2
    private const val maxTitleLength = 60
    private const val shortIdLength = 8
    private const val untitled = "Untitled"
    private val unsafeCharacters = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

    /** A file name written by this format: anything ending in ` [id].txt`. Nothing else in the folder is ever deleted. */
    private val poemFileName = Regex(""".+ \[[A-Za-z0-9-]+]\.txt""")

    fun isPoemFile(name: String): Boolean = poemFileName.matches(name)

    /**
     * The file name of each poem, by poem id: its title made safe for a file name, then its short
     * id. If two poems still end up with one name, those get their whole id. A collected poem's name
     * starts with its folder, `Collected/`.
     */
    fun fileNames(poems: List<BackupPoem>): Map<String, String> {
        val short = poems.associate { it.id to fileName(it, it.id.filter(Char::isLetterOrDigit).take(shortIdLength)) }
        val taken = short.values.groupingBy { it }.eachCount()
        return poems.associate { poem ->
            val name = short.getValue(poem.id)
            poem.id to if (taken.getValue(name) > 1) fileName(poem, poem.id) else name
        }
    }

    private fun fileName(poem: BackupPoem, idPart: String): String {
        val folder = if (poem.shelf == Shelf.Collected) "$collectedFolder/" else ""
        return "$folder${safeTitle(poem.title)} [$idPart].txt"
    }

    private fun safeTitle(title: String): String {
        val safe = title.replace(unsafeCharacters, "_").trim { it == ' ' || it == '.' }.take(maxTitleLength).trim()
        return safe.ifEmpty { untitled }
    }

    fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** The manifest entry of [poem], whose text is in [file]. */
    fun entryOf(poem: BackupPoem, file: String) =
        ManifestPoem(
            poem.id, poem.title, file, sha256(poem.body), poem.modifiedAt, poem.deletedAt, poem.bookIds, poem.shelf, poem.author,
        )

    /** The manifest of these [books] and [poems], saved at [savedAt]. */
    fun manifest(books: List<BackupBook>, poems: List<ManifestPoem>, savedAt: Long): String {
        val bookArray = JSONArray()
        books.forEach {
            bookArray.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("color", it.color ?: JSONObject.NULL)
                    .put("updatedAt", it.updatedAt)
                    .put("shelf", it.shelf.name),
            )
        }
        val poemArray = JSONArray()
        poems.forEach {
            poemArray.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("file", it.file)
                    .put("sha256", it.sha256)
                    .put("modifiedAt", it.modifiedAt)
                    .put("deletedAt", it.deletedAt ?: JSONObject.NULL)
                    .put("tags", JSONArray(it.bookIds))
                    .put("shelf", it.shelf.name)
                    .put("author", it.author),
            )
        }
        return JSONObject()
            .put("format", formatVersion)
            .put("savedAt", savedAt)
            .put("books", bookArray)
            .put("poems", poemArray)
            .toString(2)
    }

    /** The manifest [json] holds, or null if it isn't one written by [manifest]. */
    fun parseManifest(json: String): Manifest? = try {
        val root = JSONObject(json)
        val books = root.getJSONArray("books")
        val poems = root.getJSONArray("poems")
        Manifest(
            books = List(books.length()) {
                val book = books.getJSONObject(it)
                BackupBook(
                    id = book.getString("id"),
                    name = book.getString("name"),
                    color = if (book.isNull("color")) null else book.getInt("color"),
                    updatedAt = book.getLong("updatedAt"),
                    // A backup made before there were two shelves has none: everything in it is personal.
                    shelf = Shelf.fromName(book.optString("shelf")),
                )
            },
            poems = List(poems.length()) {
                val poem = poems.getJSONObject(it)
                val tags = poem.getJSONArray("tags")
                ManifestPoem(
                    id = poem.getString("id"),
                    title = poem.getString("title"),
                    file = poem.getString("file"),
                    sha256 = poem.getString("sha256"),
                    modifiedAt = poem.getLong("modifiedAt"),
                    deletedAt = if (poem.isNull("deletedAt")) null else poem.getLong("deletedAt"),
                    bookIds = List(tags.length()) { index -> tags.getString(index) },
                    shelf = Shelf.fromName(poem.optString("shelf")),
                    author = poem.optString("author"),
                )
            },
        )
    } catch (_: Exception) {
        null
    }
}
