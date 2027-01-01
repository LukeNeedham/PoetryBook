package com.lukeneedham.poetrybook.ui.editpoem

import com.lukeneedham.common.uitag.TagGroup

object EditPoemPageTags : TagGroup() {
    val titleField by tag("Title field")
    val authorField by tag("Author field")
    val bodyField by tag("Poem text field")
    val newTagField by tag("New tag field")
    val addTag by tag("Add tag button")
    val tagChip by tag { name -> "$name tag" }
    val save by tag("Save button")
}
