// "Who fills each block": for Home, Search, Library and Radio, a switch per module that has the
// block. A module taken out of one block stays on for the rest. Works for any module, YouTube too.

package com.mochyy.mochymusic.ui.blocks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.modules.ChoosableBlocks
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.ui.screens.settings.modules.ModuleLogo
import com.mochyy.mochymusic.viewmodels.BlockFillersViewModel

@Composable
fun BlockFillersScreen(
    navController: NavController,
    viewModel: BlockFillersViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsState()

    SubSettingsScaffold(
        title = stringResource(R.string.block_fillers_title),
        onBack = { navController.navigateUp() },
    ) {
        Text(
            stringResource(R.string.block_fillers_about),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        ChoosableBlocks.forEach { block ->
            Text(
                stringResource(blockName(block)),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
            )
            // the modules that are on and have this block, in the person's module order
            val able = entries.filter { it.active && it.adds(block) }
            if (able.isEmpty()) {
                Text(stringResource(R.string.block_fillers_none), style = MaterialTheme.typography.bodyMedium)
            }
            able.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleLogo(entry.id, entry.module.info.name, size = 36, art = entry.icon)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(entry.module.info.name, style = MaterialTheme.typography.titleMedium)
                    }
                    Switch(checked = entry.fills(block), onCheckedChange = { on -> viewModel.setFills(entry.id, block, on) })
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}

private fun blockName(block: ModuleFeature): Int = when (block) {
    ModuleFeature.Home -> R.string.block_fillers_home
    ModuleFeature.Search -> R.string.block_fillers_search
    ModuleFeature.Library -> R.string.block_fillers_library
    else -> R.string.block_fillers_radio
}
