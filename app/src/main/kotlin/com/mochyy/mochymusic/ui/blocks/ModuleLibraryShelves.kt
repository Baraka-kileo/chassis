// the Library block on the Library screen: what the person saved on each module's service, as
// shelves under their own music, with the module's name under each title. nothing shows while no
// module keeps a library

package com.mochyy.mochymusic.ui.blocks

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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.blocks.PlacedShelf

@Composable
fun ModuleLibraryShelves(navController: NavController) {
    val library = rememberBlocks().libraryBlock()
    val tap = rememberTicketTap(navController)
    // asks again when a module with a library goes on or off, or someone signs in
    val changes by remember(library) { library.changes }.collectAsState(initial = null)
    var shelves by remember(library) { mutableStateOf<List<PlacedShelf>>(library.last) }
    LaunchedEffect(library, changes) { shelves = library.load() }

    if (shelves.isEmpty()) return
    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        shelves.forEach { placed ->
            BlockShelfView(
                shelf = placed.shelf,
                onTap = tap,
                onMore = placed.shelf.more?.let { more -> { navController.navigate(BlockRoutes.page(more)) } },
                caption = library.moduleName(placed.moduleId),
            )
        }
    }
}
