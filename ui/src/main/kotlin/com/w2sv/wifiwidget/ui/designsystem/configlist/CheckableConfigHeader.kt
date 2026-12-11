package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemElevation
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListItemTokens

@Composable
internal fun CheckableConfigHeader(
    item: ConfigItem,
    shapes: ListItemShapes,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    elevation: ListItemElevation = ListItemDefaults.elevation(SegmentedListItemTokens.defaultElevation),
    onRejectedChange: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    SegmentedListItem(
        shapes = shapes,
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        colors = SegmentedListItemTokens.colors(),
        elevation = elevation,
        contentPadding = contentPadding,
        trailingContent = { CheckableConfigHeaderActions(item, onRejectedChange) },
        content = content
    )
}

@Composable
internal fun CheckableConfigHeaderActions(item: ConfigItem, onRejectedChange: (() -> Unit)? = null) {
    // SegmentedListItem subtracts slot padding from the minimum for trailing controls.
    // Keep these controls at the same size as the corresponding subordinate actions.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides ConfigListTokens.headerControlSize) {
        CheckableTrailingContent(item, onRejectedChange)
    }
}
