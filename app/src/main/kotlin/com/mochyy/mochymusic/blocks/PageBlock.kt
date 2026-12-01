// the Pages and Play blocks: hand a ticket back to the module that made it, to open it as a page or
// to get its songs. The app never reads a ticket's id; only its module does.

package com.mochyy.mochymusic.blocks

import android.util.LruCache
import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.PageModule
import com.mochyy.mochymusic.module.PageResult
import com.mochyy.mochymusic.module.PlayModule
import com.mochyy.mochymusic.module.PlayableTrack
import com.mochyy.mochymusic.module.TrackQuery
import com.mochyy.mochymusic.modules.ModuleEntry
import com.mochyy.mochymusic.modules.ModuleRegistry
import com.mochyy.mochymusic.playback.queues.BlockRadioQueue
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.playback.queues.Queue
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
    private val radio: RadioBlock,
    private val layout: HomeLayout,
) {
    /**
     * TEMPORARY (roadmap step 6): the YouTube module while it's on, for the app's own artist, album
     * and playlist screens, which still draw YouTube's pages with their rich parts.
     */
    fun youTube(): com.mochyy.mochymusic.modules.builtin.YouTubeModule? =
        if (registry.isEnabled(com.mochyy.mochymusic.modules.builtin.YouTubeModule.Id)) {
            registry.module(com.mochyy.mochymusic.modules.builtin.YouTubeModule.Id) as? com.mochyy.mochymusic.modules.builtin.YouTubeModule
        } else null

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

    /**
     * A ticket's songs as a queue that keeps going with a radio once they run out (the Radio block:
     * the ticket's own module first). Null when none of its songs could be found.
     */
    suspend fun queue(ref: ItemRef, title: String, shuffled: Boolean = false): Queue? {
        val tracks = tracks(ref).let { if (shuffled) it.shuffled() else it }
        val songs = matching.mediaItems(tracks)
        if (songs.isEmpty()) return null
        val seed = tracks.last()
        val station = radio.radioFor(ref.moduleId) ?: return ListQueue(title = title, items = songs)
        return BlockRadioQueue(title, songs) { cursor ->
            radio.next(station, seed, cursor)?.let { result -> matching.mediaItems(result.tracks) to result.cursor }
        }
    }

    /** covers found for items that came without one, by ticket */
    private val covers = LruCache<String, String>(MaxCovers)

    /**
     * A picture for an item its module sent without one: the first song's own picture, or the cover
     * of the song the Matching block finds for it. Null when there's nothing to find.
     */
    suspend fun cover(item: Item): String? {
        item.art?.let { return it }
        val key = "${item.ref.moduleId}/${item.ref.id}"
        covers.get(key)?.let { return it }
        val query: TrackQuery? = when {
            plays(item.ref) -> tracks(item.ref).firstOrNull()?.let { first -> first.item.art?.let { return remember(key, it) } ?: first.track }
            item.kind == ItemKind.SONG -> TrackQuery(item.title, item.subtitle?.split(", ").orEmpty().filter { it.isNotBlank() })
            else -> null
        }
        return query?.let { matching.cover(it) }?.let { remember(key, it) }
    }

    private fun remember(key: String, art: String): String = art.also { covers.put(key, it) }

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
        const val MaxCovers = 500
    }
}
