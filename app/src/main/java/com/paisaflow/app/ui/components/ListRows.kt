package com.paisaflow.app.ui.components

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState

/**
 * The colours of the app's segmented list rows: a shade off the screen behind them, so that a group
 * of rows reads as one card.
 */
@Composable
fun rowColors(container: Color = MaterialTheme.colorScheme.surfaceContainerLow): ListItemColors =
    ListItemDefaults.segmentedColors(
        containerColor = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

/** A list row that is one switch: tapping anywhere on it flips it. */
@Composable
fun SwitchListItem(
    title: String,
    help: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = { onChange(!checked) },
        shapes = shapes,
        colors = rowColors(),
        verticalAlignment = Alignment.CenterVertically,
        // Said to be a switch, with its position, rather than a button.
        modifier = modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        supportingContent = { Text(help) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    ) {
        Text(title)
    }
}
