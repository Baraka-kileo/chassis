// the Home block: the shapes a module uses to put shelves on the start screen. The same item and
// shelf shapes serve Search, pages and Library later. Added by chassis as an optional job, no api bump (docs/chassis/contract/HOME.md)

package com.mochyy.mochymusic.module

/**
 * A ticket for one thing a module showed. Only the module that made it reads [id]; the app hands
 * the ticket back to that module to open or play the thing.
 */
data class ItemRef(val moduleId: String, val id: String)

/** the kinds of item the app knows today; a kind it doesn't know is drawn as a plain item */
object ItemKind {
    const val SONG = "song"
    const val ALBUM = "album"
    const val ARTIST = "artist"
    const val PLAYLIST = "playlist"
    const val VIDEO = "video"
    const val EPISODE = "episode"
    const val BOOK = "book"
}

/** one thing on a shelf, with nothing in it that names the service it came from */
data class Item @JvmOverloads constructor(
    val ref: ItemRef,
    /** one of [ItemKind], or a new kind; text so a new kind never breaks an older app */
    val kind: String,
    val title: String,
    /** a second line, for example the artists */
    val subtitle: String? = null,
    /** a picture link */
    val art: String? = null,
    val durationMs: Long? = null,
    val explicit: Boolean = false,
    /** true when a tap can start audio */
    val playable: Boolean = false,
    /** true when the person saved it on the module's service, false when not, null when the module doesn't say */
    val saved: Boolean? = null,
)

/** how a shelf is drawn; text so a new style never breaks an older app, which draws it as [ROW] */
object ShelfStyle {
    /** a row of squares that scrolls sideways */
    const val ROW = "row"
    /** a row of circles, for artists */
    const val ROUND_ROW = "round-row"
    /** a list of lines with a small picture */
    const val LIST = "list"
    /** lines in short columns that scroll sideways */
    const val LIST_GRID = "list-grid"
    /** like [LIST_GRID], with a number in front of each line, for top lists */
    const val CHART = "chart"
    /** one big card, or a row of big cards */
    const val BIG_CARD = "big-card"
    /** squares in a grid */
    const val GRID = "grid"
    /** small buttons with text */
    const val CHIPS = "chips"
}

/** a row or group on a screen: a title and its items */
data class Shelf @JvmOverloads constructor(
    /** stable, for example "most-played"; the app keeps the user's hide and order with it, never with the title */
    val id: String,
    /** written by the module, in the user's language */
    val title: String,
    val items: List<Item>,
    /** one of [ShelfStyle] */
    val style: String = ShelfStyle.ROW,
    val subtitle: String? = null,
    /** a "See all" link; the app opens it as a page */
    val more: ItemRef? = null,
)

/** what the app asks Home for */
data class HomeRequest @JvmOverloads constructor(
    /** the filter the user tapped, null for none */
    val chip: String? = null,
    /** null for the first part; else the [HomeResult.cursor] of the last part, to get more */
    val cursor: String? = null,
)

/** a module's answer for Home */
data class HomeResult @JvmOverloads constructor(
    val shelves: List<Shelf>,
    /** filters for the top of Home */
    val chips: List<Item> = emptyList(),
    /** null when there is no more */
    val cursor: String? = null,
)

/** a module that puts shelves on Home */
interface HomeModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.Home)

    /** called off the main thread; keep it quick, Home waits a few seconds at most */
    suspend fun home(request: HomeRequest): HomeResult
}
