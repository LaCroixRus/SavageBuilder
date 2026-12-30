package com.savagebuilder.app.ui.components

internal const val VIRTUAL_PAGER_CYCLES = 100_000

internal fun initialCircularVirtualPage(pageCount: Int): Int {
    if (pageCount <= 0) return 0
    val total = pageCount * VIRTUAL_PAGER_CYCLES
    val mid = total / 2
    return mid - (mid % pageCount)
}

internal fun realCircularPageIndex(virtualPage: Int, pageCount: Int): Int {
    if (pageCount <= 0) return 0
    return ((virtualPage % pageCount) + pageCount) % pageCount
}

internal fun shortestCircularPageDelta(from: Int, to: Int, pageCount: Int): Int {
    if (pageCount <= 0) return 0
    val raw = ((to - from) % pageCount + pageCount) % pageCount
    return if (raw > pageCount / 2) raw - pageCount else raw
}
