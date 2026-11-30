// TEMPORARY. A built-in module that still hands the app its old objects. Taps on a shelf need the
// Pages block (open a thing) and the Audio block (play a thing by its ticket), which don't exist
// yet; until then a built-in module can give back the old object or the old screen for a ticket.
// Modules from outside never use this. Delete it when the Pages and Audio blocks land.

package com.mochyy.mochymusic.blocks

import com.mochyy.mochymusic.module.ItemRef

interface LegacyItems {
    /** the app's own object behind a ticket, for example a saved song */
    fun legacyItem(ref: ItemRef): Any? = null

    /** the app screen that opens a ticket, for example a shelf's "See all" */
    fun legacyRoute(ref: ItemRef): String? = null
}
