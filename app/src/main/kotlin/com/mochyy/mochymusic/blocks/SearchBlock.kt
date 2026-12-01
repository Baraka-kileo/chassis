// the Search block: asks every module that searches for shelves matching what the person typed. The
// answers are the same shelves as Home's, drawn the same way, with a look's shelf styles applied

package com.mochyy.mochymusic.blocks

import android.content.Context
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.SearchModule
import com.mochyy.mochymusic.module.SearchRequest
import com.mochyy.mochymusic.module.SearchSuggestModule
import com.mochyy.mochymusic.modules.builtin.YouTubeModule
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withTimeoutOrNull
import com.mochyy.mochymusic.modules.ModuleRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** one part of a search: the shelves, and the cursor of each module that has more */
data class SearchPage(val shelves: List<PlacedShelf>, val cursors: Map<String, String>)

@Singleton
class SearchBlock @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: ModuleRegistry,
    private val layout: HomeLayout,
) {
    /** the modules that search right now, in the person's module order */
    private fun searchers(except: Set<String> = emptySet()): List<SearchModule> =
        registry.entries.value
            .filter { it.fills(ModuleFeature.Search) && it.id !in except }
            .mapNotNull { it.module as? SearchModule }

    /** true when at least one module searches, so the screen knows to ask */
    fun any(except: Set<String> = emptySet()): Boolean = searchers(except).isNotEmpty()

    /**
     * TEMPORARY (roadmap step 6): the YouTube module while it's on and fills Search. The app's own
     * Search draws its results with YouTube's rich parts, so it asks for them itself and leaves it out.
     */
    fun youTube(): YouTubeModule? {
        val id = YouTubeModule.Id
        // on, and left in this block on the "Who fills each block" screen
        return registry.entries.value.firstOrNull { it.id == id && it.fills(ModuleFeature.Search) }?.module as? YouTubeModule
    }

    /**
     * The shelves for a search; a module that fails or is slow only loses its own. With a filter
     * (a kind of item), only items of that kind stay, so a module that can't filter still fits.
     */
    suspend fun search(query: String, chip: String? = null, except: Set<String> = emptySet()): List<PlacedShelf> =
        page(query, chip, null, except).shelves

    /** one part of a search: the shelves, and each module's cursor for the next part */
    suspend fun page(query: String, chip: String?, cursors: Map<String, String>?, except: Set<String> = emptySet()): SearchPage {
        val text = query.trim()
        if (text.isEmpty()) return SearchPage(emptyList(), emptyMap())
        val look = layout.lookStyles()
        // load more asks only the modules that said there is more
        val asked = searchers(except).filter { cursors == null || it.info.id in cursors }
        val nextCursors = java.util.concurrent.ConcurrentHashMap<String, String>()
        val shelves = askForShelves(asked, TimeoutMs, Tag, context) { module ->
            module.search(SearchRequest(text, chip, cursors?.get(module.info.id)))
                .also { result -> result.cursor?.let { nextCursors[module.info.id] = it } }
        }
            .mapNotNull { placed ->
                val items = if (chip == null) placed.shelf.items else placed.shelf.items.filter { it.kind == chip }
                if (items.isEmpty()) null
                else placed.copy(shelf = placed.shelf.copy(items = items, style = ShelfLook.styleFor(placed.shelf.style, null, look)))
            }
        return SearchPage(shelves, nextCursors.toMap())
    }

    /** what the modules suggest while the person types, the first module's first, without repeats */
    suspend fun suggestions(query: String, except: Set<String> = emptySet()): List<String> {
        val text = query.trim()
        if (text.isEmpty()) return emptyList()
        val suggesters = registry.entries.value
            .filter { it.active && it.id !in except }
            .mapNotNull { it.module as? SearchSuggestModule }
        return kotlinx.coroutines.coroutineScope {
            suggesters.map { module ->
                async { withTimeoutOrNull(SuggestTimeoutMs) { runCatching { module.suggestions(text) }.getOrNull() }.orEmpty() }
            }.awaitAll()
        }.flatten().map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MaxSuggestions)
    }

    /** the module's name, shown over its shelves */
    fun moduleName(moduleId: String): String = registry.module(moduleId)?.info?.name ?: moduleId

    private companion object {
        const val Tag = "SearchBlock"
        const val TimeoutMs = 8_000L
        const val SuggestTimeoutMs = 2_500L
        const val MaxSuggestions = 10
    }
}
