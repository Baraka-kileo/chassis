// a module's shelf drawn anywhere outside Home (a module page's "shelves" block, Search), and the one
// tap rule every block shares: a song plays through the Play block, anything else opens its page

package com.mochyy.mochymusic.ui.blocks

import android.content.Context
import com.mochyy.mochymusic.models.toMediaMetadata
import androidx.compose.foundation.combinedClickable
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
        if (shelf.style in LineShelfStyles) {
            shelf.items.take(lines).forEachIndexed { index, item ->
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
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // a module may repeat an id, so the place makes the key unique
                itemsIndexed(shelf.items, key = { index, item -> "$index/${item.ref.id}" }) { _, item ->
                    HomeCoverCard(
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
