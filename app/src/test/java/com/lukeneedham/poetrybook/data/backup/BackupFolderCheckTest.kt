package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.poetrybook.data.backup.BackupFolderCheck.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which folders may become the backup folder: only ones that writing a backup over can't hurt. */
class BackupFolderCheckTest {
    private fun app(id: String, body: String, modifiedAt: Long) = BackupPoem(id, "T", body, modifiedAt, null, emptyList())

    private fun saved(id: String, body: String, modifiedAt: Long, file: String = "T [$id].txt") =
        ManifestPoem(id, "T", file, BackupFormat.sha256(body), modifiedAt, null, emptyList())

    private fun manifest(vararg poems: ManifestPoem) = Manifest(emptyList(), poems.toList())

    @Test
    fun `an empty folder is fine, and so is one with only hidden entries`() {
        assertEquals(Verdict.Empty, BackupFolderCheck.verdict(emptyList(), null, emptyList()))
        assertEquals(Verdict.Empty, BackupFolderCheck.verdict(listOf(".nomedia", ".thumbnails"), null, emptyList()))
    }

    @Test
    fun `a folder with other files is not fine`() {
        assertEquals(Verdict.NotEmpty, BackupFolderCheck.verdict(listOf("notes.txt"), null, emptyList()))
    }

    @Test
    fun `a folder whose manifest can't be read is not fine, even if it holds poem files`() {
        assertEquals(
            Verdict.NotEmpty,
            BackupFolderCheck.verdict(listOf(BackupFormat.manifestName, "T [a].txt"), null, listOf(app("a", "x", 1))),
        )
    }

    @Test
    fun `this app's own backup is fine`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, "T [a].txt"),
            manifest(saved("a", "x", 5)),
            listOf(app("a", "x", 5)),
        )
        assertEquals(Verdict.Safe, verdict)
    }

    @Test
    fun `a backup the app is ahead of is fine`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, "T [a].txt"),
            manifest(saved("a", "old", 5)),
            listOf(app("a", "new", 9)),
        )
        assertEquals(Verdict.Safe, verdict)
    }

    @Test
    fun `a backup with a newer poem than the app is not fine`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, "T [a].txt"),
            manifest(saved("a", "newer", 9)),
            listOf(app("a", "older", 5)),
        )
        assertEquals(Verdict.NotEmpty, verdict)
    }

    @Test
    fun `a backup with a poem the app doesn't have is not fine`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, "T [a].txt"),
            manifest(saved("a", "x", 5)),
            emptyList(),
        )
        assertEquals(Verdict.NotEmpty, verdict)
    }

    @Test
    fun `a poem with the same time but other text is not fine`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, "T [a].txt"),
            manifest(saved("a", "x", 5)),
            listOf(app("a", "y", 5)),
        )
        assertEquals(Verdict.NotEmpty, verdict)
    }

    @Test
    fun `a poem the manifest lists but whose file is gone has nothing to lose`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName),
            manifest(saved("a", "x", 5)),
            emptyList(),
        )
        assertEquals(Verdict.Safe, verdict)
    }

    @Test
    fun `the second copy of the manifest is part of this app's backup`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, BackupFormat.previousManifestName, "T [a].txt"),
            manifest(saved("a", "x", 5)),
            listOf(app("a", "x", 5)),
        )
        assertEquals(Verdict.Safe, verdict)
    }

    @Test
    fun `an unrelated file next to a backup is not fine`() {
        val verdict = BackupFolderCheck.verdict(
            listOf(BackupFormat.manifestName, "T [a].txt", "holiday.jpg"),
            manifest(saved("a", "x", 5)),
            listOf(app("a", "x", 5)),
        )
        assertEquals(Verdict.NotEmpty, verdict)
    }

    @Test
    fun `the Collected folder is part of the backup, and anything else in it is not`() {
        val manifest = Manifest(
            emptyList(),
            listOf(ManifestPoem("p", "T", "Collected/T.txt", BackupFormat.sha256("x"), 5L, null, emptyList())),
        )
        val poems = listOf(app("p", "x", 5L))
        val ours = listOf(BackupFormat.manifestName, "Collected", "Collected/T.txt", "Collected/.nomedia")

        assertEquals(BackupFolderCheck.Verdict.Safe, BackupFolderCheck.verdict(ours, manifest, poems))
        assertEquals(BackupFolderCheck.Verdict.NotEmpty, BackupFolderCheck.verdict(ours + "Collected/diary.txt", manifest, poems))
    }

}
