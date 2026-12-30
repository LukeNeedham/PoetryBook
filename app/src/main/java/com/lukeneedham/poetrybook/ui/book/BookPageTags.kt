package com.lukeneedham.poetrybook.ui.book

import com.lukeneedham.common.uitag.TagGroup

object BookPageTags : TagGroup() {
    val contentsRow by tag { name -> "$name in contents" }
    val author by tag("Author of the poem")
    val history by tag("History button")
    val edit by tag("Edit button")
}
