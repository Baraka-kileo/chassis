// the Library block: asks every module that keeps a library (what the person saved on its service)
// for its shelves. they show in Library under the person's own music, drawn like Home's shelves

package com.mochyy.mochymusic.blocks

import android.content.Context
import com.mochyy.mochymusic.module.LibraryModule
import com.mochyy.mochymusic.module.LibraryRequest
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.modules.ModuleRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryBlock @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: ModuleRegistry,
    private val layout: HomeLayout,
    private val edits: LibraryEditBlock,
) {
    /** the modules that keep a library right now, in the person's module order */
    private fun keepers(): List<LibraryModule> =
        registry.entries.value
            .filter { it.active && it.adds(ModuleFeature.Library) }
            .mapNotNull { it.module as? LibraryModule }

    /** changes when a module with a library is switched on or off, its settings change (a sign-in, say), or something was saved */
    val changes: Flow<Any> = combine(
        registry.entries
            .map { entries -> entries.filter { it.active && it.adds(ModuleFeature.Library) }.map { it.id to it.values } }
            .distinctUntilChanged(),
        edits.version,
    ) { modules, version -> modules to version }

    /** the last answer for everything, so Library draws it at once while it asks again */
    @Volatile var last: List<PlacedShelf> = emptyList()
        private set

    /** the shelves of every module's library; [kind] asks for one kind only ("playlist", see ItemKind) */
    suspend fun load(kind: String? = null): List<PlacedShelf> {
        val look = layout.lookStyles()
        return askForShelves(keepers(), TimeoutMs, Tag, context) { it.library(LibraryRequest(kind)) }
            .map { placed -> placed.copy(shelf = placed.shelf.copy(style = ShelfLook.styleFor(placed.shelf.style, null, look))) }
            .also { if (kind == null) last = it }
    }

    /** the module's name, shown under its shelves */
    fun moduleName(moduleId: String): String = registry.module(moduleId)?.info?.name ?: moduleId

    private companion object {
        const val Tag = "LibraryBlock"
        const val TimeoutMs = 10_000L
    }
}
