// the screens the blocks open: a module's page, and the Home shelves settings

package com.mochyy.mochymusic.ui.blocks

import android.net.Uri
import com.mochyy.mochymusic.module.ItemRef

object BlockRoutes {
    const val Page = "block_page/{moduleId}/{refId}"
    const val HomeShelves = "home_shelves"
    const val Fillers = "block_fillers"

    /** the page for a ticket; both parts are encoded, a ticket's id can hold any text */
    fun page(ref: ItemRef): String = "block_page/${Uri.encode(ref.moduleId)}/${Uri.encode(ref.id)}"
}
