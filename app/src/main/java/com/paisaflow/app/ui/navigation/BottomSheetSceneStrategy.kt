package com.paisaflow.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

private object BottomSheetMetadata : NavMetadataKey<Boolean>

/** Marks an entry that draws itself in a bottom sheet, over the screen it was opened from. */
val bottomSheetEntry: Map<String, Any> = metadata { put(BottomSheetMetadata, true) }

/**
 * Keeps the previous screen on display under an entry marked with [bottomSheetEntry]. The entry
 * shows and hides its own sheet, because only it knows whether closing would lose typed input.
 */
class BottomSheetSceneStrategy<T : Any> : SceneStrategy<T> {
    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): OverlayScene<T>? {
        val last = entries.lastOrNull() ?: return null
        if (entries.size < 2 || last.metadata[BottomSheetMetadata] != true) return null
        return BottomSheetScene(last, entries.dropLast(1))
    }
}

private data class BottomSheetScene<T : Any>(
    val entry: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
) : OverlayScene<T> {
    override val key: Any = entry.contentKey
    override val entries = listOf(entry)
    override val overlaidEntries = previousEntries
    override val content: @Composable () -> Unit = { entry.Content() }
}
