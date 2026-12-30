package com.lukeneedham.poetrybook.ui.shelf

import com.lukeneedham.common.uitag.TagGroup

object ShelfPageTags : TagGroup() {
    val personalTab by tag("Personal shelf tab")
    val collectedTab by tag("Collected shelf tab")
    val newPoem by tag("New poem book")
    val search by tag("Search button")
    val book by tag { name -> "$name book" }
}
