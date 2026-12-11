package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

object ConfigListTokens {
    /** To be applied when item does not contain a checkbox, since they already come with plenty of padding. */
    val itemSpacing = 12.dp
    val checkRowEndPadding = 8.dp
    val startPaddingIfNoToggleButton = 16.dp
    val headerControlSize = 48.dp
    internal val subSettingsVerticalContentPadding = 4.dp

    object Segmented {
        val contentPadding = PaddingValues(end = checkRowEndPadding)
        val draggedElevation = 6.dp
    }
}
