// Home shelves settings: show, hide and reorder every shelf the modules put on Home. Works for any
// module, because the app keeps the choices by each shelf's key, not by its name.

package com.mochyy.mochymusic.ui.blocks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.viewmodels.HomeShelvesViewModel

@Composable
fun HomeShelvesScreen(
    navController: NavController,
    viewModel: HomeShelvesViewModel = hiltViewModel(),
) {
    val shelves by viewModel.shelves.collectAsState()
    // read so the switches and order draw again after each change
    @Suppress("UNUSED_VARIABLE") val version by viewModel.version.collectAsState()

    SubSettingsScaffold(
        title = stringResource(R.string.home_shelves_title),
        onBack = { navController.navigateUp() },
    ) {
        Text(
            stringResource(R.string.home_shelves_about),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        val list = shelves
        when {
            list == null -> CircularProgressIndicator(Modifier.padding(24.dp))
            list.isEmpty() -> Text(stringResource(R.string.home_shelves_empty), style = MaterialTheme.typography.bodyLarge)
            else -> {
                list.forEachIndexed { index, placed ->
                    val hidden = viewModel.isHidden(placed)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(placed.shelf.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.home_shelves_from, viewModel.moduleName(placed)),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            // the person's own drawing for this shelf beats the module's and any look's
                            TextButton(onClick = { viewModel.nextStyle(placed) }) {
                                Text(
                                    stringResource(
                                        R.string.home_shelves_show_as,
                                        viewModel.styleFor(placed) ?: stringResource(R.string.home_shelves_auto, placed.shelf.style),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.move(placed, -1) }, enabled = index > 0) {
                            Icon(painterResource(R.drawable.arrow_upward), stringResource(R.string.home_shelves_up), Modifier.size(20.dp))
                        }
                        IconButton(onClick = { viewModel.move(placed, 1) }, enabled = index < list.lastIndex) {
                            Icon(painterResource(R.drawable.arrow_downward), stringResource(R.string.home_shelves_down), Modifier.size(20.dp))
                        }
                        Switch(checked = !hidden, onCheckedChange = { on -> viewModel.setHidden(placed, !on) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { viewModel.reset() }) {
                    Text(stringResource(R.string.home_shelves_reset))
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}
