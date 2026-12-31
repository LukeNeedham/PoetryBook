package com.lukeneedham.poetrybook.data.backup

/**
 * Decides whether a folder may become the backup folder: only if writing the backup over it can't lose
 * anything. Choosing a folder never imports from it; putting poems back is its own, explicit action.
 */
object BackupFolderCheck {
    enum class Verdict {
        /** Nothing in it that matters (hidden entries such as `.nomedia` don't count). */
        Empty,

        /** It holds only a backup of this app, and nothing in it is newer than what the app has. */
        Safe,

        /** It holds something that writing a backup would lose or mix up with. */
        NotEmpty,
    }

    /**
     * [fileNames] are the names of what is in the folder, as [BackupStorage.list] gives them, [manifest] is its backup manifest if it
     * has a readable one, and [app] is every poem in the app. A folder is [Verdict.Safe] when everything in
     * it is the manifest or a poem file the manifest lists, and every such poem is in the app with the same
     * text or newer text: then the new backup only replaces files with the same or newer ones.
     */
    fun verdict(fileNames: List<String>, manifest: Manifest?, app: List<BackupPoem>): Verdict {
        // The collected poems' subfolder matters only for what is in it, which is listed too.
        val visible = fileNames.filter { !it.substringAfterLast('/').startsWith(".") && it != BackupFormat.collectedFolder }
        if (visible.isEmpty()) return Verdict.Empty
        if (manifest == null) return Verdict.NotEmpty

        val ownFiles = manifest.poems.map { it.file }.toSet() + BackupFormat.manifestName + BackupFormat.previousManifestName
        if (visible.any { it !in ownFiles }) return Verdict.NotEmpty

        val inApp = app.associateBy { it.id }
        val onlyOurs = manifest.poems.filter { it.file in visible }.all { saved ->
            val current = inApp[saved.id] ?: return@all false
            current.modifiedAt > saved.modifiedAt ||
                (current.modifiedAt == saved.modifiedAt && BackupFormat.sha256(current.body) == saved.sha256 &&
                    current.author == saved.author)
        }
        return if (onlyOurs) Verdict.Safe else Verdict.NotEmpty
    }
}
