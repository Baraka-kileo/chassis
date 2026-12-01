// the Pages and Play blocks: open a ticket as a page, and turn a ticket into songs to play. Added in
// chassis jobs next to Home, optional, no api bump (docs/chassis/contract/PAGES.md)

package com.mochyy.mochymusic.module

/** the top of a page: what the page is about */
data class PageHeader @JvmOverloads constructor(
    val title: String,
    val subtitle: String? = null,
    /** a picture link */
    val art: String? = null,
    /** one of [ItemKind]: an artist's page shows a round picture */
    val kind: String = ItemKind.PLAYLIST,
    /** a few lines about it */
    val description: String? = null,
    /** true when the whole page can be played, which shows a play button */
    val playable: Boolean = false,
    /** true when the person saved this album, playlist or artist; null when the module doesn't say */
    val saved: Boolean? = null,
    /** true when it's the person's own playlist: songs can be taken out, and it can be renamed or deleted */
    val editable: Boolean = false,
)

/** a module's answer for one page */
data class PageResult @JvmOverloads constructor(
    val header: PageHeader,
    val shelves: List<Shelf>,
    /** null when there is no more */
    val cursor: String? = null,
)

/** a module that opens its tickets as pages: an album, an artist, a playlist, a "see all" */
interface PageModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.Pages)

    /** null when the module doesn't know this ticket; [cursor] is null for the first part */
    suspend fun page(ref: ItemRef, cursor: String?): PageResult?
}

/** one song a ticket plays: what people see, and what the audio sources look for */
data class PlayableTrack(val item: Item, val track: TrackQuery)

/** a module that turns its tickets into songs: a song is one, an album or playlist is many */
interface PlayModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.Play)

    /** empty when there's nothing to play; the songs play from the audio sources the person picked */
    suspend fun tracks(ref: ItemRef): List<PlayableTrack>
}
