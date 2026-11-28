package com.fusionlab.fusionmusic.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
    NavigationRail(
        containerColor = background,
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
                        Icons.Outlined.MusicNote,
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
            NavigationRailItem(
                selected = selected == destination.route,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (selected == destination.route) {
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

@Composable
internal fun FusionNavigationBar(
    selected: String,
    bottomBarAlpha: Float,
    onSelect: (TopDestination) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.withAlphaSafely(
            maxOf(bottomBarAlpha, 0.72f)
        )
    ) {
        TopDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = selected == destination.route,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (selected == destination.route) {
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
