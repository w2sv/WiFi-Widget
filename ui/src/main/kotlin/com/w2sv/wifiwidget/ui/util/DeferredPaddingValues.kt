package com.w2sv.wifiwidget.ui.util

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Padding values evaluated on demand, allowing animated state reads
 * to be deferred to the layout phase when used with Modifier.padding.
 */
data class DeferredPaddingValues(
    private val start: (() -> Dp)? = null,
    private val top: (() -> Dp)? = null,
    private val end: (() -> Dp)? = null,
    private val bottom: (() -> Dp)? = null
) : PaddingValues {

    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
        (if (layoutDirection == LayoutDirection.Ltr) start else end)?.invoke() ?: 0.dp

    override fun calculateTopPadding(): Dp =
        top?.invoke() ?: 0.dp

    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
        (if (layoutDirection == LayoutDirection.Ltr) end else start)?.invoke() ?: 0.dp

    override fun calculateBottomPadding(): Dp =
        bottom?.invoke() ?: 0.dp
}

/**
 * Applies direction-aware padding evaluated during layout rather than composition.
 * Null providers are treated as zero padding.
 */
fun Modifier.deferredPadding(
    start: (() -> Dp)? = null,
    top: (() -> Dp)? = null,
    end: (() -> Dp)? = null,
    bottom: (() -> Dp)? = null
): Modifier =
    padding(DeferredPaddingValues(start, top, end, bottom))
