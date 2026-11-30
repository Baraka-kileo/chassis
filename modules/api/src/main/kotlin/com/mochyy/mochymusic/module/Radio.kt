// the Radio block: more songs like a seed song, so a queue from a module keeps playing after its
// last song, the way a service's own radio does. the songs are PlayableTracks, like the Play block's,
// so the app matches them and plays them from the person's own audio sources

package com.mochyy.mochymusic.module

/** what Radio asks a module */
data class RadioRequest @JvmOverloads constructor(
    /** the song to find more like: usually the last one that played */
    val seed: TrackQuery,
    /** the seed's ticket when it came from this module, so the module can use its own id; null otherwise */
    val seedRef: ItemRef? = null,
    /** null for the first part; else the cursor of the last answer, to get more */
    val cursor: String? = null,
)

/** the next songs of a radio, and a cursor when there are more */
data class RadioResult @JvmOverloads constructor(
    val tracks: List<PlayableTrack>,
    val cursor: String? = null,
)

/** a module that keeps a queue going with songs like the last one */
interface RadioModule : MochyModule {
    override val adds: Set<ModuleFeature> get() = setOf(ModuleFeature.Radio)

    /** called off the main thread when a queue runs out; empty tracks when it has nothing more */
    suspend fun radio(request: RadioRequest): RadioResult
}
