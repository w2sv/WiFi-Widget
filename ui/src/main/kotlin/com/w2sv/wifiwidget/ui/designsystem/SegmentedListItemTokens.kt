package com.w2sv.wifiwidget.ui.designsystem

import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * Defaults for [androidx.compose.material3.SegmentedListItem]s that differ from the stock material ones.
 */
object SegmentedListItemTokens {
    val defaultElevation = 1.dp

    @Composable
    fun colors(): ListItemColors =
        ListItemDefaults.segmentedColors(containerColor = CardDefaults.elevatedCardColors().containerColor)
}
