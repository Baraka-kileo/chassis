// OnlineSearchViewModel.kt

package com.mochyy.mochymusic.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.SearchSummaryPage
import com.mochyy.mochymusic.blocks.PlacedShelf
import com.mochyy.mochymusic.blocks.SearchBlock
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.modules.builtin.YouTubeModule
import com.mochyy.mochymusic.constants.HideExplicitKey
import com.mochyy.mochymusic.constants.HideVideoSongsKey
import com.mochyy.mochymusic.constants.HideYoutubeShortsKey
import com.mochyy.mochymusic.models.ItemsPage
import com.mochyy.mochymusic.utils.dataStore
import com.mochyy.mochymusic.utils.get
import com.mochyy.mochymusic.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnlineSearchViewModel
@Inject
constructor(
    @ApplicationContext val context: Context,
    savedStateHandle: SavedStateHandle,
    private val searchBlock: SearchBlock,
) : ViewModel() {
    // navigation already decoded it, decoding again turned a typed + into a space
    val query = savedStateHandle.get<String>("query").orEmpty()
    val filter = MutableStateFlow<YouTube.SearchFilter?>(null)
    var summaryPage by mutableStateOf<SearchSummaryPage?>(null)

    /** what the modules that search found (Search block), shown over YouTube's results */
    var moduleShelves by mutableStateOf<List<PlacedShelf>>(emptyList())
        private set

    /** the modules' shelves for the filter that's picked, and each module's cursor for more */
    var moduleFiltered by mutableStateOf<List<PlacedShelf>>(emptyList())
        private set
    private var moduleCursors: Map<String, String> = emptyMap()
    private var moduleFilter: String? = null
    val modulesHaveMore: Boolean get() = moduleCursors.isNotEmpty()

    val viewStateMap = mutableStateMapOf<String, ItemsPage?>()

    // YouTube's results come from its module (roadmap step 6); off, Search is left to the other modules
    private val youTube = searchBlock.youTube()
    private val notYouTube = setOf(YouTubeModule.Id)

    init {
        // asked next to YouTube's search, so a slow module never holds those results up
        viewModelScope.launch {
            if (!searchBlock.any(notYouTube)) return@launch
            moduleShelves = searchBlock.search(query, except = notYouTube)
        }
        viewModelScope.launch {
            filter.collect { filter ->
                val kind = filter?.let(::kindOf)
                if (kind != moduleFilter) {
                    moduleFilter = kind
                    moduleFiltered = emptyList()
                    moduleCursors = emptyMap()
                    if (kind != null && searchBlock.any(notYouTube)) {
                        launch {
                            val page = searchBlock.page(query, kind, null, notYouTube)
                            if (moduleFilter == kind) { moduleFiltered = page.shelves; moduleCursors = page.cursors }
                        }
                    }
                }
                if (filter == null) {
                    if (summaryPage == null) {
                        if (youTube == null) {
                            summaryPage = SearchSummaryPage(emptyList())
                            return@collect
                        }
                        youTube
                            .searchSummary(query)
                            .onSuccess {
                                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, true)
                                summaryPage =
                                    it.filterExplicit(
                                        hideExplicit,
                                    ).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts).withoutRepeats()
                            }.onFailure {
                                reportException(it)
                            }
                    }
                } else {
                    if (viewStateMap[filter.value] == null) {
                        if (youTube == null) {
                            viewStateMap[filter.value] = ItemsPage(emptyList(), null)
                            return@collect
                        }
                        youTube
                            .searchFiltered(query, filter)
                            .onSuccess { result ->
                                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, true)
                                viewStateMap[filter.value] =
                                    ItemsPage(
                                        result.items
                                            .distinctBy { it.id }
                                            .filterExplicit(
                                                hideExplicit,
                                            )
                                            .filterVideoSongs(hideVideoSongs)
                                            .filterYoutubeShorts(hideYoutubeShorts),
                                        result.continuation,
                                    )
                            }.onFailure {
                                reportException(it)
                            }
                    }
                }
            }
        }
    }

    /** the app's filters are kinds of item, the same words every module gets */
    private fun kindOf(filter: YouTube.SearchFilter): String? = when (filter.value) {
        YouTube.SearchFilter.FILTER_SONG.value -> ItemKind.SONG
        YouTube.SearchFilter.FILTER_ALBUM.value -> ItemKind.ALBUM
        YouTube.SearchFilter.FILTER_ARTIST.value -> ItemKind.ARTIST
        YouTube.SearchFilter.FILTER_VIDEO.value -> ItemKind.VIDEO
        YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST.value, YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST.value -> ItemKind.PLAYLIST
        else -> null
    }

    private var loadingModules = false

    /** the next part from the modules that said there is more, added under what they gave */
    private fun loadMoreFromModules() {
        val kind = moduleFilter ?: return
        val cursors = moduleCursors.takeIf { it.isNotEmpty() } ?: return
        if (loadingModules) return
        loadingModules = true
        viewModelScope.launch {
            val page = searchBlock.page(query, kind, cursors, notYouTube)
            if (moduleFilter == kind) {
                moduleFiltered = moduleFiltered + page.shelves
                moduleCursors = page.cursors
            }
            loadingModules = false
        }
    }

    // youtube sometimes lists the same song twice in one section, and two rows with one key closed the app
    private fun SearchSummaryPage.withoutRepeats() =
        copy(summaries = summaries.map { section -> section.copy(items = section.items.distinctBy { it.id }) })

    fun loadMore() {
        loadMoreFromModules()
        val filter = filter.value?.value
        val youTube = youTube ?: return
        viewModelScope.launch {
            if (filter == null) return@launch
            val viewState = viewStateMap[filter] ?: return@launch
            val continuation = viewState.continuation
            if (continuation != null) {
                val searchResult =
                    youTube.searchMore(continuation).getOrNull() ?: return@launch
                val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, true)
                val newItems = searchResult.items
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .filterYoutubeShorts(hideYoutubeShorts)
                viewStateMap[filter] = ItemsPage(
                    (viewState.items + newItems).distinctBy { it.id },
                    searchResult.continuation
                )
            }
        }
    }
}
