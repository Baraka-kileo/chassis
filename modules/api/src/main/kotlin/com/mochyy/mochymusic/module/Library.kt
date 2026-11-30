// the Library block: what the person saved on a module's service (liked songs, saved albums, their
// playlists, followed artists). the answer is shelves, the same shape as Home's, so Library draws
// them with the same parts. saving and unsaving come later, as their own optional job

package com.mochyy.mochymusic.module

/** what Library asks a module */
data class LibraryRequest @JvmOverloads constructor(
    /** only this kind of item ("song", "album", "artist", "playlist", see [ItemKind]); null for everything, as a few shelves */
    val kind: String? = null,
    /** null for the first part; else the cursor of the last answer, to get more */
    val cursor: String? = null,
)

/** a module that shows what the person saved on its service */
interface LibraryModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.Library)

    /** called off the main thread; Library waits a few seconds at most. empty shelves when nothing is saved or nobody is signed in */
    suspend fun library(request: LibraryRequest): HomeResult
}
