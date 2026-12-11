package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

/** Shared spacing and control sizes for configuration rows and subordinate settings. */
object ConfigListTokens {
    /** Separates items whose controls supply less vertical padding than checkbox rows. */
    val itemSpacing = 12.dp
    val checkRowEndPadding = 8.dp
    val startPaddingIfNoToggleButton = 16.dp
    val headerControlSize = 48.dp
    internal val subSettingsVerticalContentPadding = 4.dp

    /** Insets and drag elevation shared by segmented configuration items. */
    object Segmented {
        val contentPadding = PaddingValues(end = checkRowEndPadding)
        val draggedElevation = 6.dp
    }
}
