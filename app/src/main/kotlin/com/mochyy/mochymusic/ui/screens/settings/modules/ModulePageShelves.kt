// the "shelves" page block (a chassis block): module shelves inside any module page, so a look can
// rebuild Home, a playlist page or a "more like this" card in plain JSON while the data comes from
// whichever modules the person turned on

package com.mochyy.mochymusic.ui.screens.settings.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.blocks.PlacedShelf
import com.mochyy.mochymusic.blocks.moduleMatches
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.modules.skin.ShelvesFrom
import com.mochyy.mochymusic.ui.blocks.BlockRoutes
import com.mochyy.mochymusic.ui.blocks.BlockShelfView
import com.mochyy.mochymusic.ui.blocks.rememberBlocks
import com.mochyy.mochymusic.ui.blocks.rememberTicketTap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow

private val NoMeta = MutableStateFlow<MediaMetadata?>(null)


@Composable
internal fun PageShelvesBlock(block: PageBlock.Shelves, page: PageContext) {
    val blocks = rememberBlocks()
    val home = blocks.homeBlock()
    val connection = LocalPlayerConnection.current
    val tap = rememberTicketTap(page.navController)

    // a search's words may follow the song that's playing: {nowArtist}
    val follows = block.from == ShelvesFrom.Search && '{' in block.query.orEmpty()
    val playing by remember(connection, follows) { if (follows) connection?.mediaMetadata ?: NoMeta else NoMeta }.collectAsState()
    val query = block.query?.let { page.subject.fill(it, page.entry.values, playing) }
    // Home asks again when a module goes on or off or its settings change, and when the person rearranges
    val homeChanges by remember(block.from) { if (block.from == ShelvesFrom.Home) home.changes else emptyFlow() }.collectAsState(initial = null)
    val layoutVersion by home.layout.version.collectAsState()

    var shelves by remember { mutableStateOf<List<PlacedShelf>?>(null) }
    LaunchedEffect(block, query, homeChanges, layoutVersion) {
        shelves = when (block.from) {
            ShelvesFrom.Home -> home.load()
            ShelvesFrom.Search -> blocks.searchBlock().search(query.orEmpty())
            ShelvesFrom.Library -> blocks.libraryBlock().load()
            ShelvesFrom.Page -> {
                val pages = blocks.pageBlock()
                val moduleId = pages.moduleIdFor(block.module.orEmpty())
                if (moduleId == null) {
                    emptyList()
                } else {
                    pages.page(ItemRef(moduleId, block.id.orEmpty()))?.shelves.orEmpty().map { PlacedShelf(moduleId, it) }
                }
            }
        }
    }

    val shown = shelves.orEmpty()
        .filter { placed -> block.modules.isEmpty() || block.modules.any { moduleMatches(placed.moduleId, it) } }
        .filter { placed -> block.shelves.isEmpty() || placed.shelf.id in block.shelves }
        .take(block.limit)
    if (shelves != null && shown.isEmpty()) {
        block.empty?.takeIf { it.isNotBlank() }?.let {
            Text(it, fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp))
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        shown.forEach { placed ->
            BlockShelfView(
                shelf = placed.shelf,
                onTap = tap,
                onMore = placed.shelf.more?.let { more -> { page.navController.navigate(BlockRoutes.page(more)) } },
                caption = if (block.captions) home.moduleName(placed.moduleId) else null,
                lines = block.lines,
                sidePadding = 4.dp,
            )
        }
    }
}
