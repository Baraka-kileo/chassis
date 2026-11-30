// the Pages and Play blocks: hand a ticket back to the module that made it, to open it as a page or
// to get its songs. The app never reads a ticket's id; only its module does.

package com.mochyy.mochymusic.blocks

import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.PageModule
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.PlayModule
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.modules.ModuleEntry
import com.mochyy.mochymusic.modules.ModuleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PageBlock @Inject constructor(
    private val registry: ModuleRegistry,
    private val matching: MatchingBlock,
    private val layout: HomeLayout,
) {
    /** the module behind a ticket, only while it's on and does [feature] */
    private fun owner(ref: ItemRef, feature: ModuleFeature): ModuleEntry? =
        registry.entries.value.firstOrNull { it.id == ref.moduleId && it.active && it.adds(feature) }

    /** the id of the module that's on and does Pages, for the id a page writer used ("my-shelves" finds "web.my-shelves") */
    fun moduleIdFor(written: String): String? =
        registry.entries.value.firstOrNull { it.active && it.adds(ModuleFeature.Pages) && moduleMatches(it.id, written) }?.id

    /** true when the ticket's module can open it as a page */
    fun opens(ref: ItemRef): Boolean = owner(ref, ModuleFeature.Pages)?.module is PageModule

    /** true when the ticket's module can turn it into songs */
    fun plays(ref: ItemRef): Boolean = owner(ref, ModuleFeature.Play)?.module is PlayModule

    /** the page for a ticket; null when its module is off, doesn't know it, fails or is too slow */
    suspend fun page(ref: ItemRef, cursor: String? = null): PageResult? {
        val module = owner(ref, ModuleFeature.Pages)?.module as? PageModule ?: return null
        val page = ask(ref) { module.page(ref, cursor) } ?: return null
        // a look's shelf styles reach pages too
        val look = layout.lookStyles()
        return page.copy(shelves = page.shelves.map { it.ownedBy(ref.moduleId).copy(style = ShelfLook.styleFor(it.style, null, look)) })
    }

    /** the songs a ticket plays, as its module lists them */
    suspend fun tracks(ref: ItemRef): List<PlayableTrack> {
        val module = owner(ref, ModuleFeature.Play)?.module as? PlayModule ?: return emptyList()
        return ask(ref) { module.tracks(ref) }.orEmpty()
            .map { it.copy(item = it.item.copy(ref = ItemRef(ref.moduleId, it.item.ref.id))) }
    }

    /** the songs a ticket plays, ready for the player; empty when none could be found */
    suspend fun mediaItems(ref: ItemRef): List<MediaItem> = matching.mediaItems(tracks(ref))

    private suspend fun <T> ask(ref: ItemRef, call: suspend () -> T?): T? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(TimeoutMs) {
            runCatching { call() }
                .onFailure { Timber.tag(Tag).w(it, "${ref.moduleId} couldn't answer for its ticket") }
                .getOrNull()
        }
    }

    private companion object {
        const val Tag = "PageBlock"
        const val TimeoutMs = 15_000L
    }
}
