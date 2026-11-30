// the Home block: asks every module that fills Home for its shelves and puts them together. The
// app never names a shelf or a service here; it only knows the shapes in module/Home.kt.

package com.mochyy.mochymusic.blocks

import com.mochyy.mochymusic.module.HomeModule
import com.mochyy.mochymusic.module.HomeRequest
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.modules.ModuleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/** one shelf on Home, with the module it came from */
data class PlacedShelf(val moduleId: String, val shelf: Shelf) {
    /** unique on Home: two modules may both call a shelf "recent" */
    val key: String get() = "$moduleId/${shelf.id}"
}

/** every ticket on a shelf belongs to the module that sent it, so a module can't hand out another module's tickets */
fun Shelf.ownedBy(moduleId: String): Shelf = copy(
    items = items.map { it.copy(ref = ItemRef(moduleId, it.ref.id)) },
    more = more?.let { ItemRef(moduleId, it.id) },
)

@Singleton
class HomeBlock @Inject constructor(
    private val registry: ModuleRegistry,
    /** the person's hidden shelves and order */
    val layout: HomeLayout,
) {
    /** the modules that fill Home right now, in the user's module order */
    private fun fillers(): List<HomeModule> =
        registry.entries.value
            .filter { it.active && it.adds(ModuleFeature.Home) }
            .mapNotNull { it.module as? HomeModule }

    /** changes when a module that fills Home is switched on or off, or its settings change */
    val changes: Flow<Any> = registry.entries
        .map { entries -> entries.filter { it.active && it.adds(ModuleFeature.Home) }.map { it.id to it.values } }
        .distinctUntilChanged()

    /** the module's name for a shelf's module id, for the settings list */
    fun moduleName(moduleId: String): String = registry.module(moduleId)?.info?.name ?: moduleId

    /**
     * Asks every module at once. A module that fails or takes too long only loses its own
     * shelves: it never takes Home down with it.
     */
    suspend fun load(request: HomeRequest = HomeRequest()): List<PlacedShelf> {
        val look = layout.lookStyles()
        return layout.arrange(ask(request)).map { layout.restyle(it, look) }
    }

    /** every shelf, the hidden ones too, in the person's order: for the Home shelves settings */
    suspend fun loadAll(): List<PlacedShelf> = layout.arrange(ask(HomeRequest()), withHidden = true)

    private suspend fun ask(request: HomeRequest): List<PlacedShelf> = withContext(Dispatchers.IO) {
        coroutineScope {
            fillers().map { module ->
                async {
                    val result = withTimeoutOrNull(TimeoutMs) {
                        runCatching { module.home(request) }
                            .onFailure { Timber.tag(Tag).w(it, "Home from ${module.info.id} failed") }
                            .getOrNull()
                    }
                    result?.shelves.orEmpty()
                        .filter { it.items.isNotEmpty() }
                        .map { PlacedShelf(module.info.id, it.ownedBy(module.info.id)) }
                }
            }.awaitAll().flatten().distinctBy { it.key }
        }
    }

    /** TEMPORARY, see [LegacyItems]: the app's old object behind a ticket */
    fun legacyItem(ref: ItemRef): Any? = (registry.module(ref.moduleId) as? LegacyItems)?.legacyItem(ref)

    /** TEMPORARY, see [LegacyItems]: the old screen for a ticket */
    fun legacyRoute(ref: ItemRef): String? = (registry.module(ref.moduleId) as? LegacyItems)?.legacyRoute(ref)

    private companion object {
        const val Tag = "HomeBlock"
        const val TimeoutMs = 8_000L
    }
}
