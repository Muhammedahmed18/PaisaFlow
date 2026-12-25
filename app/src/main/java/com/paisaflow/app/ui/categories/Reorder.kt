package com.paisaflow.app.ui.categories

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import com.paisaflow.app.domain.model.Category
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** How far a dragged row moves the list each frame once it reaches the top or bottom edge. */
private const val EDGE_SCROLL_FRACTION = 0.12f

/**
 * Press-and-hold reordering of the category rows in a lazy list. The rows start at list position
 * [firstIndex]. [onReorder] gets the new order once the dropped row has settled into place.
 */
internal class ReorderState(
    initial: List<Category>,
    private val listState: LazyListState,
    private val firstIndex: Int,
    private val scope: CoroutineScope,
    private val haptics: HapticFeedback,
    private val onReorder: (List<Long>) -> Unit,
) {
    private val storedOrder = initial.map { it.id }

    var items by mutableStateOf(initial)
        private set

    private var draggingId by mutableStateOf<Long?>(null)
    private var settlingId by mutableStateOf<Long?>(null)

    /** Top of the dragged row within the list, following the finger. */
    private var top by mutableFloatStateOf(0f)
    private var travelled = 0f
    private val settle = Animatable(0f)

    val isActive: Boolean get() = draggingId != null

    fun isDragging(id: Long) = draggingId == id

    /** True while the row is dragged or gliding into place. */
    fun isHeld(id: Long) = draggingId == id || settlingId == id

    /** How far the held row is drawn from its place in the list. */
    fun offsetOf(id: Long): Float = when (id) {
        // The row follows the finger, but never leaves the list.
        draggingId -> row(id)?.let {
            val highest = listState.layoutInfo.viewportStartOffset.toFloat()
            val lowest = listState.layoutInfo.viewportEndOffset - it.size.toFloat()
            top.coerceIn(highest, lowest.coerceAtLeast(highest)) - it.offset
        } ?: 0f
        settlingId -> settle.value
        else -> 0f
    }

    private fun row(id: Long) = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }

    fun start(y: Float) {
        val hit = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return
        val category = items.firstOrNull { it.id == hit.key } ?: return
        if (settlingId != null) scope.launch { settle.stop() }
        settlingId = null
        top = hit.offset.toFloat()
        travelled = 0f
        draggingId = category.id
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun drag(delta: Float) {
        if (draggingId == null) return
        top += delta
        travelled += delta
        swap()
    }

    /** Takes the place of the row under the dragged one's middle. */
    private fun swap() {
        val id = draggingId ?: return
        val dragged = row(id) ?: return
        val from = items.indexOfFirst { it.id == id }
        // Wait for the list to lay out the last move before making another.
        if (dragged.index != firstIndex + from) return
        val rows = listState.layoutInfo.visibleItemsInfo.filter { info -> items.any { it.id == info.key } }
        // Rows differ in height when they have subcategories, so a place is taken only once the
        // dragged row's leading edge passes the other's middle. That can't swap straight back.
        val target = rows.lastOrNull { it.index > dragged.index && top + dragged.size > it.offset + it.size / 2f }
            ?: rows.firstOrNull { it.index < dragged.index && top < it.offset + it.size / 2f }
            ?: return
        val to = items.indexOfFirst { it.id == target.key }
        // Without this the list scrolls along when its first visible row moves.
        val first = listState.firstVisibleItemIndex
        if (dragged.index == first || target.index == first) {
            listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
        }
        move(from, to)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    private fun move(from: Int, to: Int) {
        items = items.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun drop() {
        val id = draggingId ?: return
        val from = offsetOf(id)
        scope.launch {
            settle.snapTo(from)
            settlingId = id
            draggingId = null
            settle.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            settlingId = null
            save()
        }
    }

    /** One place up or down, for screen readers. */
    fun step(id: Long, by: Int): Boolean {
        val from = items.indexOfFirst { it.id == id }
        val to = from + by
        if (from < 0 || to !in items.indices) return false
        move(from, to)
        save()
        return true
    }

    private fun save() {
        val order = items.map { it.id }
        if (order != storedOrder) onReorder(order)
    }

    /** Scrolls while the dragged row is pushed past the top or bottom of the list. */
    suspend fun scrollAtEdges() {
        val id = draggingId ?: return
        val row = row(id) ?: return
        val above = top - listState.layoutInfo.viewportStartOffset
        val below = top + row.size - listState.layoutInfo.viewportEndOffset
        val past = when {
            above < 0 && travelled < 0 -> above
            below > 0 && travelled > 0 -> below
            else -> return
        }
        // Once it is the end row and its place is fully in view, don't scroll on to what is below.
        val index = items.indexOfFirst { it.id == id }
        val arrived = if (past < 0) {
            index == 0 && row.offset >= listState.layoutInfo.viewportStartOffset
        } else {
            index == items.lastIndex && row.offset + row.size <= listState.layoutInfo.viewportEndOffset
        }
        if (arrived) return
        // Never so fast that the row's own place scrolls out of sight before it can move along.
        val limit = row.size / 3f
        listState.scrollBy((past * EDGE_SCROLL_FRACTION).coerceIn(-limit, limit))
        swap()
    }
}

@Composable
internal fun AutoScroll(state: ReorderState) {
    LaunchedEffect(state, state.isActive) {
        while (state.isActive) {
            withFrameNanos {}
            state.scrollAtEdges()
        }
    }
}

/** Starts a drag when a row is pressed and held. */
internal fun Modifier.reorderable(state: ReorderState): Modifier = pointerInput(state) {
    detectDragGesturesAfterLongPress(
        onDragStart = { state.start(it.y) },
        onDrag = { change, amount ->
            change.consume()
            state.drag(amount.y)
        },
        onDragEnd = state::drop,
        onDragCancel = state::drop,
    )
}
