package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.AppColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates long-press drag-and-drop reordering for a single homogeneous [LazyColumn].
 *
 * Interaction safety guarantees:
 * - Drag activates strictly via [detectDragGesturesAfterLongPress], leaving single taps,
 *   completion toggles, pause/archive/delete buttons, and scrolling untouched.
 * - Pointer move/up events are consumed during an active drag so dropping never fires item clicks.
 * - Supports live visual insertion indicator and smooth edge auto-scrolling.
 */
class ReorderableLazyListState(
    val listState: LazyListState,
    private val scope: CoroutineScope,
    private val edgeScrollThresholdPx: Float
) {
    var draggedKey by mutableStateOf<Long?>(null)
        private set

    var dropTargetKey by mutableStateOf<Long?>(null)
        private set

    /** True when the dragged item should be inserted *after* [dropTargetKey], false for *before*. */
    var insertAfterTarget by mutableStateOf(false)
        private set

    var dragOffsetY by mutableFloatStateOf(0f)
        private set

    private var initialItemOffset: Int = 0
    private var lastOrderedKeys: List<Long> = emptyList()
    private var workingKeys: List<Long> = emptyList()
    private var currentOnOrderChanged: ((List<Long>) -> Unit)? = null
    private var autoScrollJob: Job? = null
    private var lastAutoScrollVelocity: Float = 0f

    val isDragging: Boolean
        get() = draggedKey != null

    fun onDragStart(
        key: Long,
        visibleOrderedKeys: List<Long>,
        onOrderChanged: (List<Long>) -> Unit
    ) {
        val itemInfo = findItemInfo(key) ?: return
        draggedKey = key
        initialItemOffset = itemInfo.offset
        dragOffsetY = 0f
        dropTargetKey = key
        insertAfterTarget = false
        lastOrderedKeys = visibleOrderedKeys
        workingKeys = visibleOrderedKeys
        currentOnOrderChanged = onOrderChanged
    }

    fun onDragDelta(dragAmountY: Float) {
        val activeKey = draggedKey ?: return
        dragOffsetY += dragAmountY
        updateDropTargetAndScroll(activeKey)
    }

    fun onDragEnd() {
        stopAutoScroll()
        val activeKey = draggedKey
        val targetKey = dropTargetKey
        val callback = currentOnOrderChanged
        if (activeKey != null && targetKey != null && activeKey != targetKey) {
            val fromIndex = workingKeys.indexOf(activeKey)
            val rawTargetIndex = workingKeys.indexOf(targetKey)
            if (fromIndex != -1 && rawTargetIndex != -1) {
                val mutable = workingKeys.toMutableList()
                val moved = mutable.removeAt(fromIndex)
                val targetIndexAfterRemove = mutable.indexOf(targetKey)
                val destIndex = if (targetIndexAfterRemove == -1) {
                    rawTargetIndex.coerceIn(0, mutable.size)
                } else {
                    (targetIndexAfterRemove + if (insertAfterTarget) 1 else 0).coerceIn(0, mutable.size)
                }
                mutable.add(destIndex, moved)
                if (mutable != lastOrderedKeys) {
                    callback?.invoke(mutable)
                }
            }
        }
        resetState()
    }

    fun onDragCancel() {
        stopAutoScroll()
        resetState()
    }

    private fun resetState() {
        draggedKey = null
        dropTargetKey = null
        insertAfterTarget = false
        dragOffsetY = 0f
        currentOnOrderChanged = null
        lastAutoScrollVelocity = 0f
    }

    private fun updateDropTargetAndScroll(activeKey: Long) {
        val activeInfo = findItemInfo(activeKey) ?: return
        val draggedCenterY = initialItemOffset + dragOffsetY + activeInfo.size / 2f

        // Compute the nearest sibling slot among keys belonging strictly to this reorderable list.
        val keySet = workingKeys.toHashSet()
        val candidates = listState.layoutInfo.visibleItemsInfo.filter { info ->
            (info.key as? Long) in keySet
        }
        if (candidates.isNotEmpty()) {
            val hovered = candidates.minByOrNull { info ->
                val center = info.offset + info.size / 2f
                kotlin.math.abs(center - draggedCenterY)
            }
            if (hovered != null) {
                val hoveredKey = hovered.key as Long
                val hoveredCenter = hovered.offset + hovered.size / 2f
                dropTargetKey = hoveredKey
                insertAfterTarget = draggedCenterY > hoveredCenter
            }
        }

        // Smooth edge auto-scroll when dragging near the top or bottom viewport boundaries.
        val viewportStart = listState.layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = listState.layoutInfo.viewportEndOffset.toFloat()
        val topDist = (draggedCenterY - viewportStart)
        val bottomDist = (viewportEnd - draggedCenterY)

        val velocity = when {
            topDist < edgeScrollThresholdPx && listState.canScrollBackward -> {
                val factor = ((edgeScrollThresholdPx - topDist) / edgeScrollThresholdPx).coerceIn(0f, 1.4f)
                -18f * factor
            }
            bottomDist < edgeScrollThresholdPx && listState.canScrollForward -> {
                val factor = ((edgeScrollThresholdPx - bottomDist) / edgeScrollThresholdPx).coerceIn(0f, 1.4f)
                18f * factor
            }
            else -> 0f
        }

        if (velocity == 0f) {
            stopAutoScroll()
        } else {
            lastAutoScrollVelocity = velocity
            startAutoScrollLoop()
        }
    }

    private fun startAutoScrollLoop() {
        if (autoScrollJob?.isActive == true) return
        autoScrollJob = scope.launch {
            while (isActive && draggedKey != null && lastAutoScrollVelocity != 0f) {
                val consumed = listState.scrollBy(lastAutoScrollVelocity)
                if (consumed != 0f) {
                    initialItemOffset -= consumed.toInt()
                    draggedKey?.let { updateDropTargetAndScroll(it) }
                } else {
                    break
                }
                delay(16L)
            }
        }
    }

    private fun stopAutoScroll() {
        autoScrollJob?.cancel()
        autoScrollJob = null
        lastAutoScrollVelocity = 0f
    }

    private fun findItemInfo(key: Long): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
}

@Composable
fun rememberReorderableLazyListState(
    listState: LazyListState,
    edgeScrollThreshold: Dp = 76.dp
): ReorderableLazyListState {
    val scope = rememberCoroutineScope()
    val thresholdPx = with(LocalDensity.current) { edgeScrollThreshold.toPx() }
    return remember(listState, scope, thresholdPx) {
        ReorderableLazyListState(
            listState = listState,
            scope = scope,
            edgeScrollThresholdPx = thresholdPx
        )
    }
}

/**
 * Wraps a single draggable card inside a [LazyColumn] item, providing:
 * - Long-press drag initiation with haptic feedback (no conflict with clicks/toggles).
 * - Smooth lifted scale, subtle border highlight, and GPU [graphicsLayer] translation while dragging.
 * - Clear glowing insertion line indicator showing exact drop position above or below target items.
 */
@Composable
fun ReorderableItemContainer(
    itemKey: Long,
    orderedKeys: List<Long>,
    state: ReorderableLazyListState,
    onCommitOrder: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    enabled: Boolean = true,
    content: @Composable (isDragging: Boolean) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val latestOrderedKeys by rememberUpdatedState(orderedKeys)
    val latestOnCommit by rememberUpdatedState(onCommitOrder)
    val isDragged = state.draggedKey == itemKey
    val showDropBefore = state.isDragging &&
        !isDragged &&
        state.dropTargetKey == itemKey &&
        !state.insertAfterTarget
    val showDropAfter = state.isDragging &&
        !isDragged &&
        state.dropTargetKey == itemKey &&
        state.insertAfterTarget

    val dragScale by animateFloatAsState(
        targetValue = if (isDragged) 1.024f else 1f,
        animationSpec = spring(stiffness = 480f, dampingRatio = 0.82f),
        label = "reorder_scale"
    )
    val dragElevation by animateDpAsState(
        targetValue = if (isDragged) 12.dp else 0.dp,
        animationSpec = spring(stiffness = 460f, dampingRatio = 0.85f),
        label = "reorder_elevation"
    )
    val shape = RoundedCornerShape(cornerRadius)

    val gestureModifier = if (enabled) {
        Modifier.pointerInput(itemKey, state) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    state.onDragStart(
                        key = itemKey,
                        visibleOrderedKeys = latestOrderedKeys,
                        onOrderChanged = latestOnCommit
                    )
                },
                onDragEnd = { state.onDragEnd() },
                onDragCancel = { state.onDragCancel() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    state.onDragDelta(dragAmount.y)
                }
            )
        }
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragged) 10f else 0f)
    ) {
        if (showDropBefore) {
            DropTargetIndicatorLine(
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = if (isDragged) state.dragOffsetY else 0f
                    scaleX = dragScale
                    scaleY = dragScale
                    alpha = if (isDragged) 0.96f else 1f
                }
                .then(
                    if (isDragged) {
                        Modifier
                            .shadow(dragElevation, shape, ambientColor = AppColors.primary.copy(alpha = 0.35f))
                            .border(BorderStroke(1.25.dp, AppColors.primary.copy(alpha = 0.72f)), shape)
                    } else {
                        Modifier
                    }
                )
                .then(gestureModifier)
        ) {
            content(isDragged)
        }
        if (showDropAfter) {
            DropTargetIndicatorLine(
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun DropTargetIndicatorLine(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .height(3.dp)
            .background(
                color = AppColors.primary,
                shape = RoundedCornerShape(50)
            )
    )
}
