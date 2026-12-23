package com.lukeneedham.poetrybook.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lukeneedham.common.logger.Logger
import com.lukeneedham.poetrybook.data.backup.BackupFolder
import com.lukeneedham.poetrybook.data.backup.BackupFolderCheck
import com.lukeneedham.poetrybook.data.backup.BackupReader
import com.lukeneedham.poetrybook.data.backup.FolderState
import com.lukeneedham.poetrybook.data.backup.BackupWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** How the backup stands, for the settings page. */
data class BackupState(
    /** The name of the folder backups go to, or null if none was chosen or it can't be read. */
    val folderName: String? = null,
    val hasFolder: Boolean = false,
    /** When the last backup finished (epoch millis), or 0 if there has been none. */
    val lastBackupAt: Long = 0L,
    val running: Boolean = false,
    /** The last backup did not work: the folder is gone, can't be written to, or something else went wrong. */
    val failed: Boolean = false,
)

/** What the backup folder is like when the app opens. */
enum class FolderStatus { NotChosen, Lost, Usable }

/** What came of the user picking a backup folder. */
sealed interface FolderChoice {
    /** It is now the backup folder. */
    data object Ready : FolderChoice

    /** The app can't write to it. */
    data object Unusable : FolderChoice

    /** It holds something that a backup could overwrite or mix up with, so it can't be the backup folder. */
    data object NotEmpty : FolderChoice
}

/** What came of putting the poems of a backup folder back. */
sealed interface RestoreOutcome {
    /** [poems] poems were put back (new ones, and newer text of ones the app had), and the folder is now the backup folder. */
    data class Done(val poems: Int) : RestoreOutcome

    /** The folder has no backup of this app. */
    data object NoBackup : RestoreOutcome

    /** The app can't read or write the folder. */
    data object Unusable : RestoreOutcome

    /** The poems were put back, but the folder holds other things too, so it can't be the backup folder. */
    data object NotEmpty : RestoreOutcome

    /** Something went wrong. */
    data object Failed : RestoreOutcome
}

/**
 * Keeps a copy of every poem in a folder the user chose, outside the app's own storage, so the poems
 * survive the app being uninstalled or its database being lost. See [BackupWriter] for what it writes.
 *
 * A backup is made a few seconds after the last change to the books or poems, once when the app
 * starts, and when the user asks. Edits only happen while the app runs, so nothing runs in between.
 *
 * Choosing a folder and restoring from one are separate: [choose] never reads poems out of the folder,
 * and refuses any folder that writing a backup over could hurt (see [BackupFolderCheck]); [restoreFrom]
 * is the one explicit way to put poems back.
 */
class BackupRepository(private val context: Context, private val poetry: PoetryRepository) {
    private val settings = poetry.settings
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private val mutableState = MutableStateFlow(BackupState())
    private var pendingUri: Uri? = null
    private var backedUpWrites = -1

    val state: StateFlow<BackupState> = mutableState

    /** Starts backing up after every change. Call once, when the app starts. */
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch { refreshState() }
        scope.launch {
            // The first value is the one at start-up, so the app also backs up when it opens.
            poetry.writes.debounce(quietMillis).collect { backUp() }
        }
    }

    /**
     * Makes [treeUri] the backup folder if that is safe: it can be written to, and it is either empty or
     * holds only a backup of this app that the app is not behind. Access to it is kept across restarts and
     * a backup is made into it now. Nothing is read out of it into the app.
     */
    suspend fun choose(treeUri: Uri): FolderChoice {
        takeAccess(treeUri)
        val verdict = withContext(Dispatchers.IO) {
            val folder = BackupFolder(context, treeUri)
            if (folder.state() != FolderState.Usable) return@withContext null
            try {
                verdictOf(folder)
            } catch (e: IOException) {
                Logger.w("The backup folder can't be read: ${e.message}")
                null
            }
        } ?: return FolderChoice.Unusable
        if (verdict == BackupFolderCheck.Verdict.NotEmpty) return FolderChoice.NotEmpty
        pendingUri = null
        return if (use(treeUri)) FolderChoice.Ready else FolderChoice.Unusable
    }

    /**
     * Puts the poems of the backup in [treeUri] back, and then makes it the backup folder. Poems the app
     * doesn't have come back with their tags and books; a poem the app has gets the backup's text as a
     * new version if that is newer; nothing else of the app is changed or deleted.
     */
    suspend fun restoreFrom(treeUri: Uri): RestoreOutcome {
        takeAccess(treeUri)
        val outcome = withContext(Dispatchers.IO) {
            val folder = BackupFolder(context, treeUri)
            if (folder.state() != FolderState.Usable) return@withContext RestoreOutcome.Unusable
            try {
                val reader = BackupReader(folder)
                val manifest = reader.manifest() ?: return@withContext RestoreOutcome.NoBackup
                val restored = poetry.restoreBackup(manifest.books, reader.poems(manifest) { true })
                    ?: return@withContext RestoreOutcome.Failed
                Logger.i("Restored $restored poems from the backup")
                if (verdictOf(folder) == BackupFolderCheck.Verdict.NotEmpty) RestoreOutcome.NotEmpty else RestoreOutcome.Done(restored)
            } catch (e: Exception) {
                Logger.e("Restore failed: ${e.message}")
                RestoreOutcome.Failed
            }
        }
        if (outcome !is RestoreOutcome.Done) return outcome
        pendingUri = null
        return if (use(treeUri)) outcome else RestoreOutcome.Failed
    }

    /**
     * Whether the library is empty but the backup folder holds poems: the app lost its data, and the
     * backup is how to get it back. Returns how many poems the backup has, or 0. It also makes that
     * folder the one [restorePending] restores from.
     */
    suspend fun restorableAtLaunch(): Int {
        val uri = settings.backupFolderUri?.let(Uri::parse) ?: return 0
        if (poetry.poemIds().isNotEmpty()) return 0
        val count = withContext(Dispatchers.IO) {
            val folder = BackupFolder(context, uri)
            if (folder.state() != FolderState.Usable) 0 else countMissing(folder)
        }
        if (count > 0) pendingUri = uri
        return count
    }

    /** Puts back the poems of the folder [restorableAtLaunch] found. */
    suspend fun restorePending(): RestoreOutcome {
        val uri = pendingUri ?: return RestoreOutcome.Failed
        return restoreFrom(uri)
    }

    private fun takeAccess(treeUri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.onFailure { Logger.w("Could not keep access to the backup folder: ${it.message}") }
    }

    private suspend fun verdictOf(folder: BackupFolder): BackupFolderCheck.Verdict =
        BackupFolderCheck.verdict(folder.list().map { it.name }, BackupReader(folder).manifest(), poetry.backupContents().poems)

    /** How many poems the backup in [folder] has that the app doesn't. */
    private suspend fun countMissing(folder: BackupFolder): Int = try {
        val manifest = BackupReader(folder).manifest()
        if (manifest == null) 0 else {
            val have = poetry.poemIds()
            manifest.poems.count { it.id !in have }
        }
    } catch (e: Exception) {
        Logger.w("The backup folder can't be read: ${e.message}")
        0
    }

    /** Makes [treeUri] the backup folder and backs up into it. If that fails the folder it was before is kept. */
    private suspend fun use(treeUri: Uri): Boolean {
        val previous = settings.backupFolderUri
        settings.backupFolderUri = treeUri.toString()
        if (backUp()) return true
        settings.backupFolderUri = previous
        refreshState()
        return false
    }

    /**
     * Whether the backup folder is set and can still be used. The folder is [FolderStatus.Lost] only
     * when it is certainly gone: access to it was taken away, or it no longer exists. A folder that
     * just doesn't answer right now is [FolderStatus.Usable], so a slow cloud folder never locks the user out.
     */
    suspend fun folderStatus(): FolderStatus {
        val uri = settings.backupFolderUri?.let(Uri::parse) ?: return FolderStatus.NotChosen
        val hasAccess = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        if (!hasAccess) return FolderStatus.Lost
        val state = withContext(Dispatchers.IO) { BackupFolder(context, uri).state() }
        return if (state == FolderState.Missing) FolderStatus.Lost else FolderStatus.Usable
    }

    /** Backs up now. Returns whether it worked; false too if there is no folder. */
    suspend fun backUp(): Boolean = lock.withLock {
        val uri = settings.backupFolderUri?.let(Uri::parse)
        if (uri == null) {
            refreshState()
            return@withLock false
        }
        mutableState.update { it.copy(running = true) }
        // Read before the poems are, so a change made while the backup runs makes another one.
        val seen = poetry.writes.value
        val deletedForever = settings.deletedForever
        val worked = withContext(Dispatchers.IO) {
            try {
                val folder = BackupFolder(context, uri)
                if (folder.state() == FolderState.Missing) throw IOException("The backup folder is gone or can't be written to")
                val written = BackupWriter(folder).write(poetry.backupContents(), deletedForever, System.currentTimeMillis())
                Logger.i("Backed up: $written poem files written")
                true
            } catch (e: Exception) {
                Logger.e("Backup failed: ${e.message}")
                false
            }
        }
        if (worked) {
            settings.lastBackupAt = System.currentTimeMillis()
            settings.removeDeletedForever(deletedForever)
            backedUpWrites = seen
        }
        refreshState(running = false, failed = !worked)
        worked
    }

    /**
     * Backs up if anything changed since the last backup that worked. Called when the app leaves the screen, so
     * that a change made in the last few seconds is not left waiting for a backup the system may never let run.
     */
    suspend fun backUpIfChanged(): Boolean = if (poetry.writes.value == backedUpWrites) true else backUp()

    private suspend fun refreshState(running: Boolean = false, failed: Boolean = false) {
        val uri = settings.backupFolderUri?.let(Uri::parse)
        val name = if (uri == null) null else withContext(Dispatchers.IO) { BackupFolder(context, uri).displayName() }
        mutableState.value = BackupState(
            folderName = name,
            hasFolder = uri != null,
            lastBackupAt = settings.lastBackupAt,
            running = running,
            failed = failed,
        )
    }

    private companion object {
        const val quietMillis = 3_000L
    }
}
