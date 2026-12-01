// the Library edits job: change what the person saved on a module's service. one verb for saving
// (a song goes to the liked songs, an album or playlist to the library, an artist is followed), and
// the person's own playlists. every method has a safe default, so a module writes only what its
// service can do. optional, no api bump (docs/chassis/contract/LIBRARY-EDITS.md)

package com.mochyy.mochymusic.module

/** a module that changes what the person saved on its service */
interface LibraryEditModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.LibraryEdits)

    /** saves the item (or takes it out when [saved] is false); true when the service did it */
    suspend fun save(ref: ItemRef, kind: String, saved: Boolean): Boolean = false

    /** the person's own playlists, the ones songs can be added to; empty when there are none */
    suspend fun playlists(): List<Item> = emptyList()

    /** adds [songs] to the end of [playlist]; true when the service did it */
    suspend fun addToPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean = false

    /** takes [songs] out of [playlist]; true when the service did it */
    suspend fun removeFromPlaylist(playlist: ItemRef, songs: List<ItemRef>): Boolean = false

    /** makes a playlist called [title] with [songs] in it; its ticket, or null when it failed */
    suspend fun createPlaylist(title: String, songs: List<ItemRef>): ItemRef? = null

    suspend fun renamePlaylist(playlist: ItemRef, title: String): Boolean = false

    suspend fun deletePlaylist(playlist: ItemRef): Boolean = false
}
