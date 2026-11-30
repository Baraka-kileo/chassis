// the Search block: asks every module that searches for shelves matching what the person typed. The
// answers are the same shelves as Home's, drawn the same way, with a look's shelf styles applied

package com.mochyy.mochymusic.blocks

import android.content.Context
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.SearchModule
import com.mochyy.mochymusic.module.SearchRequest
import com.mochyy.mochymusic.modules.ModuleRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchBlock @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: ModuleRegistry,
    private val layout: HomeLayout,
) {
    /** the modules that search right now, in the person's module order */
    private fun searchers(): List<SearchModule> =
        registry.entries.value
            .filter { it.active && it.adds(ModuleFeature.Search) }
            .mapNotNull { it.module as? SearchModule }

    /** true when at least one module searches, so the screen knows to ask */
    val any: Boolean get() = searchers().isNotEmpty()

    /** the shelves for a search; a module that fails or is slow only loses its own */
    suspend fun search(query: String, chip: String? = null): List<PlacedShelf> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        val look = layout.lookStyles()
        return askForShelves(searchers(), TimeoutMs, Tag, context) { it.search(SearchRequest(text, chip)) }
            .map { placed -> placed.copy(shelf = placed.shelf.copy(style = ShelfLook.styleFor(placed.shelf.style, null, look))) }
    }

    /** the module's name, shown over its shelves */
    fun moduleName(moduleId: String): String = registry.module(moduleId)?.info?.name ?: moduleId

    private companion object {
        const val Tag = "SearchBlock"
        const val TimeoutMs = 8_000L
    }
}
