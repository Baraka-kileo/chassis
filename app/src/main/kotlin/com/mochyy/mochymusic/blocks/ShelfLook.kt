// which drawing a shelf gets. Three layers, the first that has an answer wins:
//   1. the person's own pick for that one shelf (Home shelves settings)
//   2. a look module's "shelfStyles" (LookSetting.SHELF_STYLES), for every shelf of a style
//   3. the style the module sent

package com.mochyy.mochymusic.blocks

import com.mochyy.mochymusic.module.ShelfStyle

object ShelfLook {
    private val Name = Regex("[a-z0-9-]{1,32}")

    /** the styles people can pick for a shelf, in the order the button goes through them; null is "as the module sent it" */
    val Picks: List<String?> = listOf(null, ShelfStyle.ROW, ShelfStyle.ROUND_ROW, ShelfStyle.LIST_GRID, ShelfStyle.CHART, ShelfStyle.BIG_CARD, ShelfStyle.GRID, ShelfStyle.CHIPS)

    /** "chart=row, list-grid=list" as a map; a pair that isn't two style names is left out */
    fun parse(raw: String?): Map<String, String> = raw.orEmpty()
        .split(',', '\n', ';')
        .mapNotNull { pair ->
            val parts = pair.split('=').map { it.trim().lowercase() }
            if (parts.size == 2 && parts.all { Name.matches(it) }) parts[0] to parts[1] else null
        }
        .toMap()

    /** the look setting kept in one tidy form, or null when nothing in it is usable */
    fun normalise(raw: String): String? = parse(raw).takeIf { it.isNotEmpty() }?.entries?.joinToString(", ") { "${it.key}=${it.value}" }

    fun styleFor(moduleStyle: String, personPick: String?, look: Map<String, String>): String =
        personPick ?: look[moduleStyle] ?: moduleStyle
}
