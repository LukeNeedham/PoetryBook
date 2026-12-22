package com.lukeneedham.poetrybook.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lukeneedham.common.logger.Logger
import com.lukeneedham.poetrybook.data.backup.BackupFolder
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

    /** Makes [treeUri] the backup folder, keeps access to it across restarts, and backs up into it now. */
    suspend fun chooseFolder(treeUri: Uri): Boolean {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.onFailure { Logger.w("Could not keep access to the backup folder: ${it.message}") }
        settings.backupFolderUri = treeUri.toString()
        return backUp()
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
                if (!folder.canWrite()) throw IOException("The backup folder is gone or can't be written to")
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
