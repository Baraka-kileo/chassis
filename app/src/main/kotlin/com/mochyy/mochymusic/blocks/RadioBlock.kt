// the Radio block: when a module's songs run out, ask a module for more like the last one. the
// module that made the songs goes first (its radio knows its own catalog), then the person's other
// radio modules in their order. a module that fails or is slow just has no more

package com.mochyy.mochymusic.blocks

import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.RadioModule
import com.mochyy.mochymusic.module.RadioRequest
import com.mochyy.mochymusic.module.RadioResult
import com.mochyy.mochymusic.modules.ModuleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RadioBlock @Inject constructor(private val registry: ModuleRegistry) {

    /** the radio for songs from [moduleId]: its own when it has one, else the first one that's on */
    fun radioFor(moduleId: String?): RadioModule? {
        val radios = registry.entries.value.filter { it.active && it.adds(ModuleFeature.Radio) }
        val entry = radios.firstOrNull { it.id == moduleId } ?: radios.firstOrNull()
        return entry?.module as? RadioModule
    }

    /** the next songs like [seed], stamped with the radio's module; null when it has nothing more */
    suspend fun next(module: RadioModule, seed: PlayableTrack, cursor: String?): RadioResult? = withContext(Dispatchers.IO) {
        val id = module.info.id
        val result = withTimeoutOrNull(TimeoutMs) {
            runCatching { module.radio(RadioRequest(seed.track, seed.item.ref, cursor)) }
                .onFailure { Timber.tag(Tag).w(it, "$id couldn't answer for its radio") }
                .getOrNull()
        } ?: return@withContext null
        result.copy(tracks = result.tracks.map { it.copy(item = it.item.copy(ref = ItemRef(id, it.item.ref.id))) })
            .takeIf { it.tracks.isNotEmpty() }
    }

    private companion object {
        const val Tag = "RadioBlock"
        const val TimeoutMs = 15_000L
    }
}
