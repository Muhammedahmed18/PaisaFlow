package com.paisaflow.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity

private const val LARGE_TEXT = 1.3f

/** Whether the user's text is so large that things meant to sit side by side no longer fit. */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT

/**
 * Connected toggle buttons: side by side and equally wide, or one under another with large text so
 * that no label is cut. Each button takes the modifier [content] is given.
 */
@Composable
fun ToggleRow(modifier: Modifier = Modifier, content: @Composable (button: Modifier) -> Unit) {
    val spacing = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    if (isLargeText()) {
        Column(modifier = modifier, verticalArrangement = spacing) {
            content(Modifier.fillMaxWidth())
        }
    } else {
        // All as tall as the tallest, in case a label wraps.
        Row(modifier = modifier.height(IntrinsicSize.Min), horizontalArrangement = spacing) {
            content(Modifier.weight(1f).fillMaxHeight())
        }
    }
}
