package com.lukeneedham.poetrybook.uitest.routines

import com.lukeneedham.common.uitest.Routine
import com.lukeneedham.poetrybook.ui.shelf.ShelfPageTags

object CollectedShelfFlowRoutines {
    val openNewCollectedPoem = Routine {
        tap(ShelfPageTags.collectedTab)
        tap(ShelfPageTags.newPoem)
    }
}
