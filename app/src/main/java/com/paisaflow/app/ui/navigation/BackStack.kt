package com.paisaflow.app.ui.navigation

/**
 * Switches the bottom bar destination. Home stays at the bottom of the stack, so system back
 * from any other tab returns to Home and back from Home leaves the app.
 */
fun <T> MutableList<T>.switchTopLevel(destination: T, start: T) {
    while (size > 1) removeAt(lastIndex)
    if (destination != start) add(destination)
}
