package com.fusionlab.fusionmusic.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import com.fusionlab.fusionmusic.ui.theme.withAlphaSafely

@Composable
internal fun FusionNavigationRail(
    selected: String,
    onSelect: (TopDestination) -> Unit,
    bottomBarAlpha: Float
) {
    val background = MaterialTheme.colorScheme.surface.withAlphaSafely(
        maxOf(bottomBarAlpha, 0.72f)
    )
    val railState = rememberWideNavigationRailState()
    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded
    WideNavigationRail(
        state = railState,
        colors = WideNavigationRailDefaults.colors(containerColor = background),
        header = {
            Column(
                modifier = Modifier.padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Icon(
                        FusionIcons.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp).size(26.dp)
                    )
                }
                Text(
                    text = "Fusion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    ) {
        TopDestination.entries.forEach { destination ->
            val isSelected = selected == destination.route
            WideNavigationRailItem(
                selected = isSelected,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) {
                            destination.selectedIcon
                        } else {
                            destination.icon
                        },
                        contentDescription = stringResource(destination.labelRes)
                    )
                },
                label = { Text(stringResource(destination.labelRes)) },
                railExpanded = railExpanded
            )
        }
    }
}

@Composable
internal fun FusionNavigationBar(
    selected: String,
    bottomBarAlpha: Float,
    onSelect: (TopDestination) -> Unit
) {
    ShortNavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.withAlphaSafely(
            maxOf(bottomBarAlpha, 0.72f)
        )
    ) {
        TopDestination.entries.forEach { destination ->
            val isSelected = selected == destination.route
            ShortNavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) {
                            destination.selectedIcon
                        } else {
                            destination.icon
                        },
                        contentDescription = stringResource(destination.labelRes)
                    )
                },
                label = { Text(stringResource(destination.labelRes)) }
            )
        }
    }
}
