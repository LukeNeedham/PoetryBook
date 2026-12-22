package com.lukeneedham.poetrybook.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lukeneedham.common.logger.Logger
import com.lukeneedham.poetrybook.data.backup.BackupFolder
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

    /** It holds a backup with [poems] poems the app doesn't have. Nothing was changed; see [BackupRepository.restorePending]. */
    data class HasBackup(val poems: Int) : FolderChoice
}

/**
 * Keeps a copy of every poem in a folder the user chose, outside the app's own storage, so the poems
 * survive the app being uninstalled or its database being lost. See [BackupWriter] for what it writes.
 *
 * A backup is made a few seconds after the last change to the books or poems, once when the app
 * starts, and when the user asks. Edits only happen while the app runs, so nothing runs in between.
 */
class BackupRepository(private val context: Context, private val poetry: PoetryRepository) {
    private val settings = poetry.settings
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private val mutableState = MutableStateFlow(BackupState())
    private var pendingUri: Uri? = null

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
     * Looks at the folder the user picked. If it can't be written to, that is [FolderChoice.Unusable].
     * If it holds a backup with poems the app doesn't have, nothing is changed yet and it is
     * [FolderChoice.HasBackup]: the caller then asks the user, and calls [restorePending]. Otherwise it
     * becomes the backup folder, access to it is kept across restarts, and it is backed up into now.
     *
     * Such a folder must not just be written over: the backup is the only copy of those poems.
     */
    suspend fun choose(treeUri: Uri): FolderChoice {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.onFailure { Logger.w("Could not keep access to the backup folder: ${it.message}") }
        val missing = withContext(Dispatchers.IO) {
            val folder = BackupFolder(context, treeUri)
            if (folder.state() != FolderState.Usable) return@withContext null
            countMissing(folder)
        } ?: return FolderChoice.Unusable
        if (missing > 0) {
            pendingUri = treeUri
            return FolderChoice.HasBackup(missing)
        }
        pendingUri = null
        return if (use(treeUri)) FolderChoice.Ready else FolderChoice.Unusable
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

    /** Puts back the poems of the backup that [choose] or [restorableAtLaunch] found, and makes its folder the backup folder. Returns whether it worked. */
    suspend fun restorePending(): Boolean {
        val uri = pendingUri ?: return false
        val restored = withContext(Dispatchers.IO) {
            try {
                val reader = BackupReader(BackupFolder(context, uri))
                val manifest = reader.manifest() ?: return@withContext null
                val have = poetry.poemIds()
                val poems = reader.poems(manifest) { it.id !in have }
                poetry.restoreBackup(manifest.books, poems)
            } catch (e: Exception) {
                Logger.e("Restore failed: ${e.message}")
                null
            }
        }
        if (restored == null) return false
        Logger.i("Restored $restored poems from the backup")
        pendingUri = null
        return use(uri)
    }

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

    private suspend fun use(treeUri: Uri): Boolean {
        settings.backupFolderUri = treeUri.toString()
        return backUp()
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
        val worked = withContext(Dispatchers.IO) {
            try {
                val folder = BackupFolder(context, uri)
                if (folder.state() == FolderState.Missing) throw IOException("The backup folder is gone or can't be written to")
                val written = BackupWriter(folder).write(poetry.backupContents(), System.currentTimeMillis())
                Logger.i("Backed up: $written poem files written")
                true
            } catch (e: Exception) {
                Logger.e("Backup failed: ${e.message}")
                false
            }
        }
        if (worked) settings.lastBackupAt = System.currentTimeMillis()
        refreshState(running = false, failed = !worked)
        worked
    }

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
