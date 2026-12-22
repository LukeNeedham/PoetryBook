package com.lukeneedham.poetrybook.ui.bin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lukeneedham.poetrybook.data.BinPoem
import com.lukeneedham.poetrybook.data.PoetryRepository
import kotlinx.coroutines.launch

/** The bin: deleted poems. */
class BinViewModel(private val poetry: PoetryRepository) : ViewModel() {

    var binPoems: List<BinPoem> by mutableStateOf(emptyList())
        private set

    init {
        viewModelScope.launch { poetry.observeBinPoems().collect { binPoems = it } }
    }
}
