// the menus for a module's things (Library edits block): long-press a song, album, playlist or artist
// to save it or add it to one of your playlists on that module's service; a playlist page's ⋮ saves,
// renames or deletes it. built from Mochy's own sheet parts, so they look like every other menu

package com.mochyy.mochymusic.ui.blocks

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.module.Item
import com.mochyy.mochymusic.module.ItemKind
import com.mochyy.mochymusic.module.ItemRef
import com.mochyy.mochymusic.module.PageHeader
import com.mochyy.mochymusic.ui.component.DefaultDialog
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.component.Material3MenuGroup
import com.mochyy.mochymusic.ui.component.Material3MenuItemData
import com.mochyy.mochymusic.ui.component.SheetHeader
import com.mochyy.mochymusic.ui.component.SheetHeaderGap
import com.mochyy.mochymusic.ui.component.TextFieldDialog
import kotlinx.coroutines.launch

/**
 * What a long-press on a module's item does: opens its menu when its module can save things, else
 * nothing. [inPlaylist] is the person's own playlist the item is shown in, so it can be taken out.
 */
@Composable
fun rememberItemMenu(inPlaylist: ItemRef? = null): (Item) -> Unit {
    val blocks = rememberBlocks()
    val menuState = LocalMenuState.current
    return remember(blocks, menuState, inPlaylist) {
        { item ->
            if (blocks.libraryEditBlock().edits(item.ref)) {
                menuState.show { ModuleItemMenu(item, inPlaylist, onDismiss = menuState::dismiss) }
            }
        }
    }
}

@Composable
fun ColumnScope.ModuleItemMenu(item: Item, inPlaylist: ItemRef?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val blocks = rememberBlocks()
    val edits = blocks.libraryEditBlock()
    val menuState = LocalMenuState.current
    val scope = edits.scope
    val marks by edits.marks.collectAsState()
    val saved = edits.isSaved(item, marks)
    val moduleName = blocks.libraryBlock().moduleName(item.ref.moduleId)

    SheetHeader(thumbnailUrl = rememberCover(item), title = item.title, subtitle = item.subtitle ?: stringResource(R.string.block_on_module, moduleName))
    Spacer(Modifier.height(SheetHeaderGap))

    Material3MenuGroup(
        items = buildList {
            add(
                Material3MenuItemData(
                    title = { Text(stringResource(saveLabel(item.kind, saved))) },
                    icon = { Icon(painterResource(if (saved) R.drawable.remove else R.drawable.library_add), null) },
                    onClick = {
                        scope.launch {
                            val done = edits.save(item.ref, item.kind, !saved)
                            if (!done) failed(context, moduleName)
                        }
                        onDismiss()
                    },
                ),
            )
            if (item.kind == ItemKind.SONG) {
                add(
                    Material3MenuItemData(
                        title = { Text(stringResource(R.string.block_add_to_playlist)) },
                        icon = { Icon(painterResource(R.drawable.playlist_add), null) },
                        // opens over this menu, which comes back behind it
                        onClick = { menuState.show { ModulePlaylistPicker(item.ref.moduleId, listOf(item.ref), onDismiss = menuState::dismiss) } },
                    ),
                )
            }
            if (inPlaylist != null && inPlaylist.moduleId == item.ref.moduleId) {
                add(
                    Material3MenuItemData(
                        title = { Text(stringResource(R.string.block_remove_from_playlist)) },
                        icon = { Icon(painterResource(R.drawable.delete), null) },
                        onClick = {
                            scope.launch {
                                if (!edits.removeFromPlaylist(inPlaylist, listOf(item.ref))) failed(context, moduleName)
                            }
                            onDismiss()
                        },
                    ),
                )
            }
        },
    )
    Spacer(Modifier.height(16.dp))
}

/** the person's playlists on one module's service, and a new one; a tap adds [songs] to it */
@Composable
fun ColumnScope.ModulePlaylistPicker(moduleId: String, songs: List<ItemRef>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val blocks = rememberBlocks()
    val edits = blocks.libraryEditBlock()
    val scope = edits.scope
    val moduleName = blocks.libraryBlock().moduleName(moduleId)
    val playlists by produceState<List<Item>?>(null, moduleId) { value = edits.playlists(moduleId) }
    var naming by remember { mutableStateOf(false) }

    SheetHeader(icon = R.drawable.playlist_add, title = stringResource(R.string.block_add_to_playlist), subtitle = stringResource(R.string.block_on_module, moduleName))
    Spacer(Modifier.height(SheetHeaderGap))

    Material3MenuGroup(
        items = buildList {
            add(
                Material3MenuItemData(
                    title = { Text(stringResource(R.string.block_new_playlist)) },
                    icon = { Icon(painterResource(R.drawable.add), null) },
                    onClick = { naming = true },
                ),
            )
            playlists.orEmpty().forEach { playlist ->
                add(
                    Material3MenuItemData(
                        title = { Text(playlist.title) },
                        icon = { Icon(painterResource(R.drawable.queue_music), null) },
                        onClick = {
                            scope.launch {
                                if (edits.addToPlaylist(playlist.ref, songs)) {
                                    toast(context, context.getString(R.string.block_added_to, playlist.title))
                                } else {
                                    failed(context, moduleName)
                                }
                            }
                            onDismiss()
                        },
                    ),
                )
            }
        },
    )
    when {
        playlists == null -> CircularProgressIndicator(Modifier.padding(24.dp))
        playlists!!.isEmpty() -> Text(
            stringResource(R.string.block_no_playlists),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
    Spacer(Modifier.height(16.dp))

    if (naming) {
        TextFieldDialog(
            title = { Text(stringResource(R.string.block_new_playlist)) },
            placeholder = { Text(stringResource(R.string.block_playlist_name)) },
            isInputValid = { it.isNotBlank() },
            onDone = { name ->
                scope.launch {
                    val made = edits.createPlaylist(moduleId, name, songs)
                    if (made != null) toast(context, context.getString(R.string.block_added_to, name.trim())) else failed(context, moduleName)
                }
                onDismiss()
            },
            onDismiss = { naming = false },
        )
    }
}

/** a module page's ⋮: save it, and for the person's own playlist, rename or delete it */
@Composable
fun ColumnScope.ModulePageMenu(ref: ItemRef, header: PageHeader, onDismiss: () -> Unit, onDeleted: () -> Unit) {
    val context = LocalContext.current
    val blocks = rememberBlocks()
    val edits = blocks.libraryEditBlock()
    val scope = edits.scope
    val marks by edits.marks.collectAsState()
    val saved = marks[ref] ?: header.saved ?: false
    val moduleName = blocks.libraryBlock().moduleName(ref.moduleId)
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    SheetHeader(thumbnailUrl = header.art, title = header.title, subtitle = stringResource(R.string.block_on_module, moduleName))
    Spacer(Modifier.height(SheetHeaderGap))

    Material3MenuGroup(
        items = buildList {
            // the person's own playlist is already theirs; saving is for someone else's page
            if (!header.editable) {
                add(
                    Material3MenuItemData(
                        title = { Text(stringResource(saveLabel(header.kind, saved))) },
                        icon = { Icon(painterResource(if (saved) R.drawable.remove else R.drawable.library_add), null) },
                        onClick = {
                            scope.launch { if (!edits.save(ref, header.kind, !saved)) failed(context, moduleName) }
                            onDismiss()
                        },
                    ),
                )
            }
            if (header.editable) {
                add(
                    Material3MenuItemData(
                        title = { Text(stringResource(R.string.block_rename_playlist)) },
                        icon = { Icon(painterResource(R.drawable.edit), null) },
                        onClick = { renaming = true },
                    ),
                )
                add(
                    Material3MenuItemData(
                        title = { Text(stringResource(R.string.block_delete_playlist)) },
                        icon = { Icon(painterResource(R.drawable.delete), null) },
                        onClick = { deleting = true },
                    ),
                )
            }
        },
    )
    Spacer(Modifier.height(16.dp))

    if (renaming) {
        TextFieldDialog(
            title = { Text(stringResource(R.string.block_rename_playlist)) },
            initialTextFieldValue = TextFieldValue(header.title, TextRange(header.title.length)),
            isInputValid = { it.isNotBlank() },
            onDone = { name ->
                scope.launch { if (!edits.renamePlaylist(ref, name)) failed(context, moduleName) }
                onDismiss()
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        DefaultDialog(
            onDismiss = { deleting = false },
            content = { Text(stringResource(R.string.block_delete_playlist_ask, header.title, moduleName)) },
            buttons = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(android.R.string.cancel)) }
                TextButton(onClick = {
                    deleting = false
                    scope.launch {
                        if (edits.deletePlaylist(ref)) onDeleted() else failed(context, moduleName)
                    }
                    onDismiss()
                }) { Text(stringResource(R.string.block_delete_playlist)) }
            },
        )
    }
}

// an artist is followed; everything else is saved
private fun saveLabel(kind: String, saved: Boolean): Int = when {
    kind == ItemKind.ARTIST -> if (saved) R.string.block_unfollow else R.string.block_follow
    saved -> R.string.block_unsave
    else -> R.string.block_save
}

private fun failed(context: Context, moduleName: String) = toast(context, context.getString(R.string.block_edit_failed, moduleName))

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
