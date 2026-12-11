package com.w2sv.wifiwidget.ui.util

import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
internal fun VerticalAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    alignment: Alignment.Vertical = Alignment.Top,
    content: @Composable () -> Unit
) {
    CapturedAnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = verticalEnter(alignment),
        exit = verticalExit(alignment),
        content = content
    )
}

private fun verticalEnter(alignment: Alignment.Vertical) =
    fadeIn() + expandVertically(expandFrom = alignment)

private fun verticalExit(alignment: Alignment.Vertical) =
    fadeOut() + shrinkVertically(shrinkTowards = alignment)
