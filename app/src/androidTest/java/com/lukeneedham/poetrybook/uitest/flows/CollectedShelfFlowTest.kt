package com.lukeneedham.poetrybook.uitest.flows

import com.lukeneedham.common.uitest.UiTestRule
import com.lukeneedham.poetrybook.MainActivity
import com.lukeneedham.poetrybook.ui.book.BookPageTags
import com.lukeneedham.poetrybook.ui.editpoem.EditPoemPageTags
import com.lukeneedham.poetrybook.ui.search.SearchPageTags
import com.lukeneedham.poetrybook.ui.shelf.ShelfPageTags
import com.lukeneedham.poetrybook.uitest.BookPageItems
import com.lukeneedham.poetrybook.uitest.SearchPageItems
import com.lukeneedham.poetrybook.uitest.ShelfPageItems
import com.lukeneedham.poetrybook.uitest.routines.CollectedShelfFlowRoutines
import org.junit.Rule
import org.junit.Test

// The tests of one run share the app's data, so each writes a poem of its own.
class CollectedShelfFlowTest {
    @get:Rule
    val ui = UiTestRule(MainActivity::class)

    @Test
    fun keepACollectedPoemApart() = ui.scenario {
        demo("Keep a poem someone else wrote") {
            perform(CollectedShelfFlowRoutines.openNewCollectedPoem)
            typeText(EditPoemPageTags.titleField, "Hope")
            typeText(EditPoemPageTags.authorField, "Emily Dickinson")
            typeText(EditPoemPageTags.bodyField, "Hope is the thing with feathers")
            typeText(EditPoemPageTags.newTagField, "Birds")
            tap(EditPoemPageTags.addTag)
            tap(EditPoemPageTags.save)
            see(ShelfPageItems.birdsBook)
        }
        demo("Its book is not on Personal") {
            tap(ShelfPageTags.personalTab)
            seeNot(ShelfPageItems.birdsBook)
        }
    }

    @Test
    fun readACollectedPoem() = ui.scenario {
        perform(CollectedShelfFlowRoutines.openNewCollectedPoem)
        typeText(EditPoemPageTags.titleField, "Autumn")
        typeText(EditPoemPageTags.authorField, "John Keats")
        typeText(EditPoemPageTags.bodyField, "Season of mists and mellow fruitfulness")
        tap(EditPoemPageTags.save)
        demo("Read a collected poem") {
            tap(ShelfPageItems.otherBook)
            tap(BookPageItems.autumnRow)
            see(BookPageTags.author)
            seeNot(BookPageTags.history)
        }
    }

    @Test
    fun searchOneShelfAtATime() = ui.scenario {
        perform(CollectedShelfFlowRoutines.openNewCollectedPoem)
        typeText(EditPoemPageTags.titleField, "Daffodils")
        typeText(EditPoemPageTags.bodyField, "I wandered lonely as a cloud")
        tap(EditPoemPageTags.save)
        demo("Search one shelf at a time") {
            tap(ShelfPageTags.search)
            typeText(SearchPageTags.field, "Daffodils")
            see(SearchPageItems.daffodils)
            goBack()
            tap(ShelfPageTags.personalTab)
            tap(ShelfPageTags.search)
            typeText(SearchPageTags.field, "Daffodils")
            seeNot(SearchPageItems.daffodils)
        }
    }
}
