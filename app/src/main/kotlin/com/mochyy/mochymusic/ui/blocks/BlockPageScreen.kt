// a module's page (Pages block): a header and shelves, drawn in Mochy's own page layout. The app only
// reads the shapes; the module decides what is on the page.

package com.mochyy.mochymusic.ui.blocks

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import com.mochyy.mochymusic.modules.skin.ActiveSkin
import com.mochyy.mochymusic.modules.skin.SkinTemplate
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.ShelfStyle
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.ui.component.HomeCoverCard
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.component.detail.PlaylistTrackRow
import com.mochyy.mochymusic.ui.screens.playlist.GeneratedPlaylistPage
import com.mochyy.mochymusic.ui.utils.backToMain
import com.mochyy.mochymusic.viewmodels.BlockPageViewModel
import kotlinx.coroutines.launch

/** the styles drawn as song lines on a page; every other style is a row of cards */
private val LineStyles = setOf(ShelfStyle.LIST, ShelfStyle.LIST_GRID, ShelfStyle.CHART)

@Composable
fun BlockPageScreen(
    navController: NavController,
    snackbarHostState: SnackbarHostState,
    viewModel: BlockPageViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsState()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val queueTitle by playerConnection.queueTitle.collectAsState()
    val lazyListState = rememberLazyListState()
    var query by remember { mutableStateOf(TextFieldValue()) }

    val ready = state as? BlockPageViewModel.State.Ready
    if (ready == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            if (state is BlockPageViewModel.State.Loading) {
                CircularProgressIndicator()
            } else {
                Text(stringResource(R.string.block_page_unavailable), style = MaterialTheme.typography.bodyLarge)
            }
        }
        return
    }
    val page = ready.page
    val title = page.header.title
    val edits = viewModel.edits
    val marks by edits.marks.collectAsState()
    val pageEdits = edits.edits(viewModel.ref)
    // on the person's own playlist, a song's menu can take it out
    val menu = rememberItemMenu(inPlaylist = viewModel.ref.takeIf { page.header.editable })
    val menuState = LocalMenuState.current

    fun play(ref: ItemRef, queueName: String, shuffled: Boolean = false) {
        scope.launch {
            val queue = viewModel.queue(ref, queueName, shuffled)
            if (queue != null) {
                playerConnection.playQueue(queue)
            } else {
                snackbarHostState.showSnackbar(context.getString(R.string.block_nothing_to_play))
            }
        }
    }

    // the same rule as Home: a song plays, anything else opens as its own page
    fun open(item: Item) {
        val opens = viewModel.opens(item.ref)
        val plays = viewModel.plays(item.ref)
        when {
            plays && (item.kind == ItemKind.SONG || !opens) -> play(item.ref, item.title)
            opens -> navController.navigate(BlockRoutes.page(item.ref))
        }
    }

    val text = query.text.trim()
    val shelves = page.shelves.map { shelf ->
        shelf to if (text.isEmpty()) shelf.items else shelf.items.filter { it.title.contains(text, true) || it.subtitle?.contains(text, true) == true }
    }.filter { (_, items) -> items.isNotEmpty() }
    val count = page.shelves.sumOf { it.items.size }
    val thisQueue = queueTitle == title

    val active = ActiveSkin.templates
    val saveItem: (Item) -> Unit = { item ->
        edits.scope.launch { edits.save(item.ref, item.kind, !edits.isSaved(item, edits.marks.value)) }
    }
    val rows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        shelves.forEachIndexed { index, (shelf, items) ->
            if (shelves.size > 1 || shelf.title != title) {
                item(key = "shelf_title_${index}_${shelf.id}", contentType = "title") {
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
                    )
                }
            }
            if (shelf.style in LineStyles) {
                items.forEachIndexed { position, item ->
                    item(key = "shelf_${index}_${shelf.id}_${position}_${item.ref.id}", contentType = "track") {
                        val songTemplate = active?.templates?.get(SkinTemplate.SONG)
                        if (songTemplate != null && active != null) {
                            ItemTemplateView(
                                template = songTemplate,
                                item = item.copy(saved = edits.isSaved(item, marks)),
                                cover = rememberCover(item),
                                number = position + 1,
                                skin = active.skin,
                                values = active.values,
                                actions = ItemActions(tap = { open(item) }, menu = { menu(item) }, save = { saveItem(item) }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(onClick = { open(item) }, onLongClick = { menu(item) })
                                    .padding(horizontal = 20.dp, vertical = 4.dp),
                            )
                        } else PlaylistTrackRow(
                            thumbnailUrl = rememberCover(item),
                            title = if (shelf.style == ShelfStyle.CHART) "${position + 1}. ${item.title}" else item.title,
                            subtitle = item.subtitle.orEmpty(),
                            isActive = false,
                            isPlaying = isPlaying,
                            onClick = { open(item) },
                            onLongClick = { menu(item) },
                            onMenuClick = { menu(item) },
                            // a heart on songs when their module can save them
                            liked = if (item.kind == ItemKind.SONG && edits.edits(item.ref)) edits.isSaved(item, marks) else null,
                            onLikeClick = {
                                edits.scope.launch { edits.save(item.ref, item.kind, !edits.isSaved(item, edits.marks.value)) }
                            },
                            coverShape = if (item.kind == ItemKind.ARTIST) CircleShape else com.mochyy.mochymusic.ui.component.detail.TrackShape,
                        )
                    }
                }
            } else {
                item(key = "shelf_row_${index}_${shelf.id}", contentType = "cardRow") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(items, key = { position, item -> "${position}_${item.ref.id}" }) { position, item ->
                            val cardKind = if (shelf.style == ShelfStyle.ROUND_ROW || item.kind == ItemKind.ARTIST) SkinTemplate.ARTIST else SkinTemplate.CARD
                            val cardTemplate = active?.templates?.get(cardKind)
                            if (cardTemplate != null && active != null) {
                                ItemTemplateView(
                                    template = cardTemplate,
                                    item = item.copy(saved = edits.isSaved(item, marks)),
                                    cover = rememberCover(item),
                                    number = position + 1,
                                    skin = active.skin,
                                    values = active.values,
                                    actions = ItemActions(tap = { open(item) }, menu = { menu(item) }, save = { saveItem(item) }),
                                    modifier = Modifier.combinedClickable(onClick = { open(item) }, onLongClick = { menu(item) }),
                                )
                            } else HomeCoverCard(
                                title = item.title,
                                subtitle = item.subtitle,
                                thumbnailUrl = rememberCover(item),
                                circular = shelf.style == ShelfStyle.ROUND_ROW || item.kind == ItemKind.ARTIST,
                                modifier = Modifier.combinedClickable(onClick = { open(item) }, onLongClick = { menu(item) }),
                            )
                        }
                    }
                }
            }
        }
    }

    // a look with a "header" template draws the page's top itself: banner, cover, title, buttons, numbers
    val headerTemplate = active?.templates?.get(SkinTemplate.HEADER)
    if (headerTemplate != null && active != null) {
        val headerItem = Item(
            ref = viewModel.ref,
            kind = page.header.kind,
            title = title,
            subtitle = listOfNotNull(
                page.header.subtitle ?: stringResource(R.string.block_n_items, count),
                page.header.year?.toString(),
                page.header.stats,
            ).joinToString(" · "),
            art = page.header.art ?: page.header.banner,
            playable = page.header.playable,
            saved = edits.isSaved(Item(viewModel.ref, page.header.kind, title, saved = page.header.saved), marks),
        )
        TemplatePage(
            header = headerTemplate,
            active = active,
            item = headerItem,
            lazyListState = lazyListState,
            actions = ItemActions(
                tap = { if (thisQueue) playerConnection.togglePlayPause() else play(viewModel.ref, title) },
                menu = {
                    if (pageEdits) menuState.show {
                        ModulePageMenu(viewModel.ref, page.header, onDismiss = menuState::dismiss, onDeleted = { navController.navigateUp() })
                    }
                },
                save = { saveItem(headerItem) },
            ),
            onBack = { navController.navigateUp() },
            rows = rows,
        )
        return
    }

    GeneratedPlaylistPage(
        title = title,
        coverUrl = page.header.art ?: page.header.banner,
        // the description is a line about the page, not a person, so it goes with the count (no avatar)
        stats = listOfNotNull(
            page.header.subtitle ?: stringResource(R.string.block_n_items, count),
            page.header.year?.toString(),
            page.header.stats,
            page.header.description?.takeIf { it.isNotBlank() && it.length <= 60 },
        ).joinToString(" · "),
        lazyListState = lazyListState,
        contentPadding = LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
            .union(WindowInsets.ime).asPaddingValues(),
        isPlaying = thisQueue && isPlaying,
        onPlayClick = {
            if (thisQueue) playerConnection.togglePlayPause() else play(viewModel.ref, title)
        },
        onShuffleClick = { play(viewModel.ref, title, shuffled = true) },
        query = query,
        onQueryChange = { query = it },
        searchPlaceholder = stringResource(R.string.block_page_search, title),
        onBackClick = { navController.navigateUp() },
        onBackLongClick = { navController.backToMain() },
        onMoreClick = if (pageEdits) {
            {
                menuState.show {
                    ModulePageMenu(viewModel.ref, page.header, onDismiss = menuState::dismiss, onDeleted = { navController.navigateUp() })
                }
            }
        } else null,
    ) { rows() }
}

/** the page's top drawn from the look's "header" template, then the same rows, in the app's own list */
@Composable
private fun TemplatePage(
    header: SkinTemplate,
    active: com.mochyy.mochymusic.modules.skin.ActiveTemplates,
    item: Item,
    lazyListState: androidx.compose.foundation.lazy.LazyListState,
    actions: ItemActions,
    onBack: () -> Unit,
    rows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues(),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "template_header", contentType = "header") {
                ItemTemplateView(
                    template = header,
                    item = item,
                    cover = item.art,
                    number = 1,
                    skin = active.skin,
                    values = active.values,
                    actions = actions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
            rows()
        }
        androidx.compose.material3.IconButton(
            onClick = onBack,
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(4.dp),
        ) {
            androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.arrow_back), contentDescription = null)
        }
    }
}

