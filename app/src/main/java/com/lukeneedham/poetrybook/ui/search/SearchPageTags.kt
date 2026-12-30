package com.lukeneedham.poetrybook.ui.search

import com.lukeneedham.common.uitag.TagGroup

object SearchPageTags : TagGroup() {
    val field by tag("Search field")
    val result by tag { name -> "$name result" }
}
