package com.paisaflow.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Choices in one row that swipes sideways, so that the form is as tall with forty as with four.
 * The selected one is brought into view when it is not.
 */
@Composable
fun <T, K> ChipRow(
    choices: List<T>,
    selected: K,
    keyOf: (T) -> K,
    modifier: Modifier = Modifier,
    choice: @Composable (item: T, selected: Boolean) -> Unit,
) {
    val state = rememberLazyListState()
    val index = choices.indexOfFirst { keyOf(it) == selected }
    LaunchedEffect(index) {
        if (index < 0) return@LaunchedEffect
        val layout = state.layoutInfo
        val fullyShown = layout.visibleItemsInfo.any {
            it.index == index && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
        }
        if (!fullyShown) state.scrollToItem(index)
    }
    LazyRow(
        state = state,
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(choices) { choice(it, keyOf(it) == selected) }
    }
}
