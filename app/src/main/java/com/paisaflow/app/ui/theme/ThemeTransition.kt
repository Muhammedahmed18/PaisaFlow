package com.paisaflow.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer

private const val FADE_MILLIS = 350

/**
 * Fades between light and dark instead of swapping in one frame: a picture of the screen as it was
 * is laid over the new theme and faded away. [content] is handed the theme to draw, which changes
 * only once that picture has been taken.
 */
@Composable
fun ThemeTransition(darkTheme: Boolean, content: @Composable (darkTheme: Boolean) -> Unit) {
    val screen = rememberGraphicsLayer()
    var shown by remember { mutableStateOf(darkTheme) }
    var before by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(0f) }

    LaunchedEffect(darkTheme) {
        if (darkTheme != shown) {
            // Without a picture the theme still changes, only without the fade.
            val picture = runCatching { screen.toImageBitmap() }.getOrNull()
            fade.snapTo(1f)
            before = picture
            shown = darkTheme
            fade.animateTo(0f, tween(FADE_MILLIS))
        }
        before = null
    }

    Box(
        Modifier.drawWithContent {
            screen.record { this@drawWithContent.drawContent() }
            drawLayer(screen)
        },
    ) {
        content(shown)
        before?.let { picture ->
            // Takes no touches, so the app stays usable while it fades.
            Canvas(Modifier.matchParentSize()) { drawImage(picture, alpha = fade.value) }
        }
    }
}
