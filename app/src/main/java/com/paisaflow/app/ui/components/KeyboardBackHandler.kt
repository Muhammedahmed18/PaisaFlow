package com.paisaflow.app.ui.components

import android.os.Build
import android.view.View
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView

/**
 * While the keyboard is up, makes back close it and nothing else. Without this a bottom sheet takes
 * the gesture first and closes itself. Call it from inside the sheet, so that it acts on the sheet's
 * window. Before Android 13 the keyboard always gets back first.
 */
@Composable
fun KeyboardBackHandler() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) return
    val view = LocalView.current
    val focus = LocalFocusManager.current
    DisposableEffect(view, focus) {
        val unregister = view.onBackAboveOverlays { focus.clearFocus() }
        onDispose { unregister() }
    }
}

/** Registers [onBack] ahead of the sheet's own callback, and returns what takes it off again. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun View.onBackAboveOverlays(onBack: () -> Unit): () -> Unit {
    val dispatcher = findOnBackInvokedDispatcher() ?: return {}
    val callback = OnBackInvokedCallback { onBack() }
    dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
    return { dispatcher.unregisterOnBackInvokedCallback(callback) }
}
