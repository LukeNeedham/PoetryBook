package com.lukeneedham.poetrybook.ui.editpoem

import com.lukeneedham.poetrybook.data.Shelf
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Writes a poem and chooses its tags, outside any book. [poemId] is a poem to edit, or null to
 * write a new one on [shelf]. Leaving the page, in any way, saves the poem and calls [onDone].
 */
@Composable
fun EditPoemPage(
    poemId: String?,
    shelf: Shelf,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<EditPoemViewModel>(parameters = { parametersOf(poemId, shelf) })
    val uiState = viewModel.uiState

    LaunchedEffect(uiState.loadFailed) { if (uiState.loadFailed) onDone() }
    // Saved when the app goes to the background too, so nothing written is lost.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.save() }

    fun saveAndLeave() {
        viewModel.save()
        onDone()
    }
    BackHandler { saveAndLeave() }

    // Nothing is drawn until an existing poem has been read, which is quick
    if (!uiState.isLoaded) return

    EditPoemPageContent(
        uiState = uiState,
        onTitleChange = viewModel::updateTitle,
        onBodyChange = viewModel::updateBody,
        onAuthorChange = viewModel::updateAuthor,
        onToggleTag = viewModel::toggleTag,
        onCreateTag = viewModel::createTag,
        onSave = ::saveAndLeave,
        modifier = modifier,
    )
}
