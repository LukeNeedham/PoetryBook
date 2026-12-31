package com.lukeneedham.poetrybook.di

import com.lukeneedham.poetrybook.data.Shelf
import com.lukeneedham.poetrybook.RootCoordinator
import com.lukeneedham.poetrybook.data.AlwaysRequiredBackup
import com.lukeneedham.poetrybook.data.BackupRequirement
import com.lukeneedham.poetrybook.data.BackupRepository
import com.lukeneedham.poetrybook.data.HistoryRepository
import com.lukeneedham.poetrybook.data.PoetryRepository
import com.lukeneedham.poetrybook.data.ReadingPlaces
import com.lukeneedham.poetrybook.ui.bin.BinPoemViewModel
import com.lukeneedham.poetrybook.ui.bin.BinViewModel
import com.lukeneedham.poetrybook.ui.book.BookViewModel
import com.lukeneedham.poetrybook.ui.editpoem.EditPoemViewModel
import com.lukeneedham.poetrybook.ui.history.HistoryViewModel
import com.lukeneedham.poetrybook.ui.search.SearchViewModel
import com.lukeneedham.poetrybook.ui.settings.SettingsViewModel
import com.lukeneedham.poetrybook.ui.shelf.ShelfViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

object KoinModules {
    private val data = module {
        single { PoetryRepository(androidContext()) }
        singleOf(::HistoryRepository)
        singleOf(::ReadingPlaces)
        single { BackupRepository(androidContext(), get()) }
        single<BackupRequirement> { AlwaysRequiredBackup() }
        singleOf(::RootCoordinator)
    }

    private val viewModels = module {
        viewModel { (shelf: Shelf) -> SearchViewModel(shelf, get()) }
        viewModelOf(::ShelfViewModel)
        viewModelOf(::SettingsViewModel)
        viewModelOf(::BinViewModel)
        viewModel { (bookId: String, poemToShow: String?) -> BookViewModel(bookId, poemToShow, get(), get(), get()) }
        viewModel { (poemId: String?, shelf: Shelf) -> EditPoemViewModel(poemId, shelf, get()) }
        viewModel { (poemId: String) -> HistoryViewModel(poemId, get(), get()) }
        viewModel { (poemId: String) -> BinPoemViewModel(poemId, get()) }
    }

    val modules: List<Module> = listOf(data, viewModels)
}
