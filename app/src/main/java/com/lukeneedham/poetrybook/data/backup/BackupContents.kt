package com.lukeneedham.poetrybook.data.backup

import com.lukeneedham.poetrybook.data.Shelf

/** A book (a tag) as the backup keeps it. [color] is ARGB, or null if the user never chose one. */
data class BackupBook(
    val id: String,
    val name: String,
    val color: Int?,
    val updatedAt: Long,
    val shelf: Shelf = Shelf.Personal,
)

/**
 * A poem as the backup keeps it: its current title and text, when that was saved, when it went in
 * the bin ([deletedAt], null if it is live) and the ids of the books it has as tags. History,
 * notes and page order are not backed up. [author] is empty for a personal poem and for an unknown author.
 */
data class BackupPoem(
    val id: String,
    val title: String,
    val body: String,
    val modifiedAt: Long,
    val deletedAt: Long?,
    val bookIds: List<String>,
    val shelf: Shelf = Shelf.Personal,
    val author: String = "",
)

/** Everything the backup keeps, read at one moment. */
data class BackupContents(val books: List<BackupBook>, val poems: List<BackupPoem>)
