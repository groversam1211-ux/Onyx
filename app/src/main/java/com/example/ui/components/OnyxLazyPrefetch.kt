package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListPrefetchScope
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchScope
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchStrategy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutPrefetchState
import androidx.compose.foundation.lazy.layout.NestedPrefetchScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * High-refresh (120Hz / 144Hz) look-ahead [LazyListPrefetchStrategy] that pre-composes
 * up to [prefetchItemCount] items ahead of the scroll direction so fast flings never stall
 * on sudden composition spikes.
 */
@OptIn(ExperimentalFoundationApi::class)
private class OnyxAheadLazyListPrefetchStrategy(
    private val prefetchItemCount: Int = 3,
    private val nestedPrefetchItemCount: Int = 2
) : LazyListPrefetchStrategy {

    private var wasScrollingForward: Boolean = true
    private val activeHandles = LinkedHashMap<Int, LazyLayoutPrefetchState.PrefetchHandle>(prefetchItemCount + 1)

    override fun LazyListPrefetchScope.onScroll(delta: Float, layoutInfo: LazyListLayoutInfo) {
        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty() || layoutInfo.totalItemsCount <= 0) return

        val scrollingForward = delta < 0f
        if (scrollingForward != wasScrollingForward) {
            cancelAllHandles()
            wasScrollingForward = scrollingForward
        }

        val totalCount = layoutInfo.totalItemsCount
        val desiredIndices = if (scrollingForward) {
            val start = visibleItems.last().index + 1
            val endExclusive = (start + prefetchItemCount).coerceAtMost(totalCount)
            if (start < endExclusive) start until endExclusive else IntRange.EMPTY
        } else {
            val endInclusive = visibleItems.first().index - 1
            val start = (endInclusive - prefetchItemCount + 1).coerceAtLeast(0)
            if (start <= endInclusive) start..endInclusive else IntRange.EMPTY
        }

        val iterator = activeHandles.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in desiredIndices) {
                entry.value.cancel()
                iterator.remove()
            }
        }

        for (index in desiredIndices) {
            if (!activeHandles.containsKey(index)) {
                activeHandles[index] = schedulePrefetch(index)
            }
        }
    }

    override fun LazyListPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyListLayoutInfo) {
        if (activeHandles.isEmpty()) return
        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty()) {
            cancelAllHandles()
            return
        }
        val firstVisible = visibleItems.first().index
        val lastVisible = visibleItems.last().index
        val iterator = activeHandles.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val idx = entry.key
            val isStale = if (wasScrollingForward) {
                idx <= lastVisible
            } else {
                idx >= firstVisible
            }
            if (isStale) {
                entry.value.cancel()
                iterator.remove()
            }
        }
    }

    override fun NestedPrefetchScope.onNestedPrefetch(firstVisibleItemIndex: Int) {
        for (i in 0 until nestedPrefetchItemCount) {
            schedulePrecomposition(firstVisibleItemIndex + i)
        }
    }

    private fun cancelAllHandles() {
        for (handle in activeHandles.values) {
            handle.cancel()
        }
        activeHandles.clear()
    }
}

/**
 * High-refresh (120Hz / 144Hz) look-ahead [LazyGridPrefetchStrategy] that pre-composes
 * up to [prefetchLineCount] upcoming grid rows ahead of the viewport so Glass Pockets and
 * Video Grid flings stay frame-locked.
 */
@OptIn(ExperimentalFoundationApi::class)
private class OnyxAheadLazyGridPrefetchStrategy(
    private val prefetchLineCount: Int = 2,
    private val nestedPrefetchItemCount: Int = 2
) : LazyGridPrefetchStrategy {

    private var wasScrollingForward: Boolean = true
    private val activeLineHandles = LinkedHashMap<Int, List<LazyLayoutPrefetchState.PrefetchHandle>>(prefetchLineCount + 1)

    override fun LazyGridPrefetchScope.onScroll(delta: Float, layoutInfo: LazyGridLayoutInfo) {
        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty() || layoutInfo.totalItemsCount <= 0) return

        val scrollingForward = delta < 0f
        if (scrollingForward != wasScrollingForward) {
            cancelAllLineHandles()
            wasScrollingForward = scrollingForward
        }

        val isVertical = layoutInfo.orientation == androidx.compose.foundation.gestures.Orientation.Vertical
        val firstVisibleLine = visibleItems.minOf { if (isVertical) it.row else it.column }
        val lastVisibleLine = visibleItems.maxOf { if (isVertical) it.row else it.column }
        if (firstVisibleLine < 0 || lastVisibleLine < 0) return

        val desiredLines = if (scrollingForward) {
            (lastVisibleLine + 1)..(lastVisibleLine + prefetchLineCount)
        } else {
            val startLine = (firstVisibleLine - prefetchLineCount).coerceAtLeast(0)
            val endLine = firstVisibleLine - 1
            if (startLine <= endLine) startLine..endLine else IntRange.EMPTY
        }

        val iterator = activeLineHandles.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in desiredLines) {
                entry.value.forEach { it.cancel() }
                iterator.remove()
            }
        }

        for (line in desiredLines) {
            if (!activeLineHandles.containsKey(line)) {
                val handles = scheduleLinePrefetch(line)
                if (handles.isNotEmpty()) {
                    activeLineHandles[line] = handles
                }
            }
        }
    }

    override fun LazyGridPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyGridLayoutInfo) {
        if (activeLineHandles.isEmpty()) return
        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty()) {
            cancelAllLineHandles()
            return
        }
        val isVertical = layoutInfo.orientation == androidx.compose.foundation.gestures.Orientation.Vertical
        val firstVisibleLine = visibleItems.minOf { if (isVertical) it.row else it.column }
        val lastVisibleLine = visibleItems.maxOf { if (isVertical) it.row else it.column }

        val iterator = activeLineHandles.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val line = entry.key
            val isStale = if (wasScrollingForward) {
                line <= lastVisibleLine
            } else {
                line >= firstVisibleLine
            }
            if (isStale) {
                entry.value.forEach { it.cancel() }
                iterator.remove()
            }
        }
    }

    override fun NestedPrefetchScope.onNestedPrefetch(firstVisibleItemIndex: Int) {
        for (i in 0 until nestedPrefetchItemCount) {
            schedulePrecomposition(firstVisibleItemIndex + i)
        }
    }

    private fun cancelAllLineHandles() {
        for (handles in activeLineHandles.values) {
            handles.forEach { it.cancel() }
        }
        activeLineHandles.clear()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberOnyxLazyListState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
    prefetchItemCount: Int = 3
): LazyListState {
    val prefetchStrategy = remember(prefetchItemCount) {
        OnyxAheadLazyListPrefetchStrategy(prefetchItemCount = prefetchItemCount)
    }
    return rememberLazyListState(
        initialFirstVisibleItemIndex = initialFirstVisibleItemIndex,
        initialFirstVisibleItemScrollOffset = initialFirstVisibleItemScrollOffset,
        prefetchStrategy = prefetchStrategy
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberOnyxLazyGridState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
    prefetchLineCount: Int = 2
): LazyGridState {
    val prefetchStrategy = remember(prefetchLineCount) {
        OnyxAheadLazyGridPrefetchStrategy(prefetchLineCount = prefetchLineCount)
    }
    return rememberLazyGridState(
        initialFirstVisibleItemIndex = initialFirstVisibleItemIndex,
        initialFirstVisibleItemScrollOffset = initialFirstVisibleItemScrollOffset,
        prefetchStrategy = prefetchStrategy
    )
}
