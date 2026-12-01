// view models for the block screens: a module's page, and the Home shelves settings

package com.mochyy.mochymusic.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.blocks.HomeBlock
import com.mochyy.mochymusic.blocks.LibraryEditBlock
import com.mochyy.mochymusic.blocks.PageBlock
import com.mochyy.mochymusic.blocks.PlacedShelf
import com.mochyy.mochymusic.blocks.ShelfLook
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.modules.ModuleEntry
import com.mochyy.mochymusic.modules.ModuleRegistry
import com.mochyy.mochymusic.module.PageResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BlockPageViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val pages: PageBlock,
    val edits: LibraryEditBlock,
) : ViewModel() {
    val ref = ItemRef(
        savedStateHandle.get<String>("moduleId").orEmpty(),
        savedStateHandle.get<String>("refId").orEmpty(),
    )

    sealed interface State {
        data object Loading : State
        data object Unavailable : State
        data class Ready(val page: PageResult) : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        load()
        // after a save or a playlist change, the page asks its module again (quietly, no spinner)
        viewModelScope.launch { edits.version.drop(1).collect { reload() } }
    }

    fun load() {
        _state.value = State.Loading
        viewModelScope.launch {
            _state.value = pages.page(ref)?.let { State.Ready(it) } ?: State.Unavailable
        }
    }

    private suspend fun reload() {
        pages.page(ref)?.let { _state.value = State.Ready(it) }
    }

    fun opens(ref: ItemRef) = pages.opens(ref)
    fun plays(ref: ItemRef) = pages.plays(ref)
    suspend fun queue(ref: ItemRef, title: String, shuffled: Boolean = false) = pages.queue(ref, title, shuffled)
}

@HiltViewModel
class HomeShelvesViewModel @Inject constructor(
    private val home: HomeBlock,
) : ViewModel() {
    private val _shelves = MutableStateFlow<List<PlacedShelf>?>(null)

    /** every shelf, hidden ones too, in the person's order; null while loading */
    val shelves: StateFlow<List<PlacedShelf>?> = _shelves.asStateFlow()

    val version = home.layout.version

    init {
        viewModelScope.launch { home.layout.version.collect { reload() } }
    }

    private suspend fun reload() {
        _shelves.value = home.loadAll()
    }

    fun isHidden(shelf: PlacedShelf) = home.layout.isHidden(shelf.key)
    fun setHidden(shelf: PlacedShelf, hidden: Boolean) = home.layout.setHidden(shelf.key, hidden)
    fun moduleName(shelf: PlacedShelf) = home.moduleName(shelf.moduleId)

    fun move(shelf: PlacedShelf, by: Int) {
        val shown = _shelves.value.orEmpty().map { it.key }
        home.layout.move(shelf.key, by, shown)
    }

    fun reset() = home.layout.reset()

    /** the person's drawing for a shelf, null for "auto" */
    fun styleFor(shelf: PlacedShelf): String? = home.layout.styleFor(shelf.key)

    /** goes to the next drawing in [ShelfLook.Picks] */
    fun nextStyle(shelf: PlacedShelf) {
        val picks = ShelfLook.Picks
        val next = picks[(picks.indexOf(styleFor(shelf)) + 1) % picks.size]
        home.layout.setStyle(shelf.key, next)
    }
}

/** "Who fills each block": every module, and a switch per block it has */
@HiltViewModel
class BlockFillersViewModel @Inject constructor(
    private val registry: ModuleRegistry,
) : ViewModel() {
    val entries: StateFlow<List<ModuleEntry>> = registry.entries

    fun setFills(id: String, block: ModuleFeature, fills: Boolean) = registry.setFills(id, block, fills)
}
