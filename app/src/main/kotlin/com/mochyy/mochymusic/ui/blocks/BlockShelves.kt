// a module's shelf drawn anywhere outside Home (a module page's "shelves" block, Search), and the one
// tap rule every block shares: a song plays through the Play block, anything else opens its page

package com.mochyy.mochymusic.ui.blocks

import android.content.Context
import com.mochyy.mochymusic.models.toMediaMetadata
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.modules.skin.ActiveSkin
import com.mochyy.mochymusic.modules.skin.SkinTemplate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.blocks.HomeBlock
import com.mochyy.mochymusic.blocks.LibraryBlock
import com.mochyy.mochymusic.blocks.LibraryEditBlock
import com.mochyy.mochymusic.blocks.PageBlock
import com.mochyy.mochymusic.blocks.SearchBlock
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.Shelf
import com.mochyy.mochymusic.module.ShelfStyle
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.ui.component.HomeCoverCard
import com.mochyy.mochymusic.ui.component.detail.PlaylistTrackRow
import com.mochyy.mochymusic.ui.component.detail.TrackShape
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

/** the blocks, for UI that isn't behind a Hilt view model (module pages) */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BlocksEntryPoint {
    fun homeBlock(): HomeBlock
    fun pageBlock(): PageBlock
    fun searchBlock(): SearchBlock
    fun libraryBlock(): LibraryBlock
    fun libraryEditBlock(): LibraryEditBlock
}

fun blocksOf(context: Context): BlocksEntryPoint =
    EntryPointAccessors.fromApplication(context.applicationContext, BlocksEntryPoint::class.java)

@Composable
fun rememberBlocks(): BlocksEntryPoint {
    val context = LocalContext.current
    return remember(context) { blocksOf(context) }
}

/** what a tap on a module's item does, the same on Home, pages and Search */
@Composable
fun rememberTicketTap(navController: NavController, snackbarHostState: SnackbarHostState? = null): (Item) -> Unit {
    val blocks = rememberBlocks()
    val connection = LocalPlayerConnection.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(blocks, connection, navController) {
        { item ->
            val home = blocks.homeBlock()
            val pages = blocks.pageBlock()
            // TEMPORARY (blocks/LegacyItems): a built-in module's old song or screen
            val old = home.legacyItem(item.ref)
            val oldRoute = home.legacyRoute(item.ref)
            when {
                old is Song -> connection?.playQueue(ListQueue(title = item.title, items = listOf(old.toMediaItem())))
                old is com.music.innertube.models.SongItem -> connection?.playQueue(
                    com.mochyy.mochymusic.playback.queues.YouTubeQueue.forSong(old.endpoint, old.toMediaMetadata()),
                )
                oldRoute != null -> navController.navigate(oldRoute)
                pages.plays(item.ref) && (item.kind == ItemKind.SONG || !pages.opens(item.ref)) -> scope.launch {
                    val queue = pages.queue(item.ref, item.title)
                    if (queue != null) {
                        connection?.playQueue(queue)
                    } else {
                        snackbarHostState?.showSnackbar(context.getString(R.string.block_nothing_to_play))
                    }
                }
                pages.opens(item.ref) -> navController.navigate(BlockRoutes.page(item.ref))
            }
        }
    }
}

/**
 * An item's picture. A module may send none (it only knows names): then the Page block finds one, from
 * the item's first song or from the song the app matches, and the cover fills in when it arrives.
 */
@Composable
fun rememberCover(item: Item): String? {
    if (item.art != null) return item.art
    val blocks = rememberBlocks()
    val art by produceState<String?>(null, item.ref, item.title) { value = blocks.pageBlock().cover(item) }
    return art
}

/** the styles drawn as lines of songs; every other style is a row of covers */
val LineShelfStyles = setOf(ShelfStyle.LIST, ShelfStyle.LIST_GRID, ShelfStyle.CHART)

/**
 * One shelf: its title (a tap opens "see all" when the shelf has one), then its items in its style.
 * [lines] caps how many song lines show, so a long list doesn't take the whole screen.
 */
@Composable
fun BlockShelfView(
    shelf: Shelf,
    onTap: (Item) -> Unit,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
    caption: String? = null,
    lines: Int = 6,
    sidePadding: Dp = 20.dp,
) {
    val menu = rememberItemMenu()
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onMore != null) Modifier.combinedClickable(onClick = onMore) else Modifier)
                .padding(horizontal = sidePadding, vertical = 8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(shelf.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(shelf.subtitle, caption).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            if (onMore != null) Text("›", style = MaterialTheme.typography.titleLarge)
        }
        ShelfItems(shelf, onTap, menu, lines, sidePadding)
    }
}

/** what a template button's heart does: saves the item in its own module, or takes it out */
@Composable
fun rememberItemSave(): (Item) -> Unit {
    val blocks = rememberBlocks()
    return remember(blocks) {
        { item ->
            val edits = blocks.libraryEditBlock()
            if (edits.edits(item.ref)) edits.scope.launch { edits.save(item.ref, item.kind, !edits.isSaved(item)) }
        }
    }
}

// the items of one shelf in its style: a look's template when it brings one for that kind, else the app's own
@Composable
private fun ShelfItems(shelf: Shelf, onTap: (Item) -> Unit, menu: (Item) -> Unit, lines: Int, sidePadding: Dp) {
    val active = ActiveSkin.templates
    val save = rememberItemSave()
    val edits = rememberBlocks().libraryEditBlock()
    val marks by edits.marks.collectAsState()
    // what one item looks like from a template, or null when the look has none for it
    val drawn: @Composable (Item, Int, String, Modifier) -> Boolean = { item, index, kind, modifier ->
        val template = active?.templates?.get(kind)
        if (template != null && active != null) {
            ItemTemplateView(
                template = template,
                item = item.copy(saved = edits.isSaved(item, marks)),
                cover = rememberCover(item),
                number = index + 1,
                skin = active.skin,
                values = active.values,
                actions = ItemActions(tap = { onTap(item) }, menu = { menu(item) }, save = { save(item) }),
                modifier = modifier.combinedClickable(onClick = { onTap(item) }, onLongClick = { menu(item) }),
            )
            true
        } else false
    }
    val cardKind: (Item) -> String = { item ->
        if (shelf.style == ShelfStyle.ROUND_ROW || item.kind == ItemKind.ARTIST) SkinTemplate.ARTIST else SkinTemplate.CARD
    }
    when (shelf.style) {
        in LineShelfStyles -> shelf.items.take(lines).forEachIndexed { index, item ->
            val line = Modifier.fillMaxWidth().padding(horizontal = sidePadding, vertical = 4.dp)
            if (!drawn(item, index, SkinTemplate.SONG, line)) {
                PlaylistTrackRow(
                    thumbnailUrl = rememberCover(item),
                    title = if (shelf.style == ShelfStyle.CHART) "${index + 1}. ${item.title}" else item.title,
                    subtitle = item.subtitle.orEmpty(),
                    isActive = false,
                    isPlaying = false,
                    onClick = { onTap(item) },
                    onLongClick = { menu(item) },
                    onMenuClick = { menu(item) },
                    coverShape = if (item.kind == ItemKind.ARTIST) CircleShape else TrackShape,
                )
            }
        }
        // chassis: the three styles the app couldn't draw before; each falls back to the app's own drawing
        ShelfStyle.GRID -> {
            val cells = shelf.items.take(lines * 2)
            Column(Modifier.padding(horizontal = sidePadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                cells.chunked(2).forEachIndexed { rowIndex, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEachIndexed { i, item ->
                            val cell = Modifier.weight(1f)
                            if (!drawn(item, rowIndex * 2 + i, cardKind(item), cell)) {
                                GridCard(item, cell, onTap, menu)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        ShelfStyle.CHIPS -> FlowRow(
            modifier = Modifier.padding(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shelf.items.take(lines * 4).forEach { item ->
                Text(
                    item.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(onClick = { onTap(item) }, onLongClick = { menu(item) })
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        else -> LazyRow(
            contentPadding = PaddingValues(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // a module may repeat an id, so the place makes the key unique
            itemsIndexed(shelf.items, key = { index, item -> "$index/${item.ref.id}" }) { index, item ->
                val big = shelf.style == ShelfStyle.BIG_CARD
                val kind = if (big) SkinTemplate.BIG else cardKind(item)
                // a big card without a "big" template uses the look's card one, made wider
                val own = drawn(item, index, kind, Modifier) || (big && drawn(item, index, SkinTemplate.CARD, Modifier.width(BigCardWidth)))
                if (!own) {
                    if (big) BigCard(item, onTap, menu) else HomeCoverCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = rememberCover(item),
                        circular = shelf.style == ShelfStyle.ROUND_ROW || item.kind == ItemKind.ARTIST,
                        modifier = Modifier.combinedClickable(onClick = { onTap(item) }, onLongClick = { menu(item) }),
                    )
                }
            }
        }
    }
}

private val BigCardWidth = 300.dp

/** a wide card: the picture large, its title and second line under it */
@Composable
private fun BigCard(item: Item, onTap: (Item) -> Unit, menu: (Item) -> Unit) {
    Column(
        Modifier
            .width(BigCardWidth)
            .combinedClickable(onClick = { onTap(item) }, onLongClick = { menu(item) }),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AsyncImage(
            model = rememberCover(item),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        item.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** one square of a grid: the picture, then its title and second line */
@Composable
private fun GridCard(item: Item, modifier: Modifier, onTap: (Item) -> Unit, menu: (Item) -> Unit) {
    val round = item.kind == ItemKind.ARTIST
    Column(modifier.combinedClickable(onClick = { onTap(item) }, onLongClick = { menu(item) }), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AsyncImage(
            model = rememberCover(item),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(if (round) CircleShape else RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        item.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}
