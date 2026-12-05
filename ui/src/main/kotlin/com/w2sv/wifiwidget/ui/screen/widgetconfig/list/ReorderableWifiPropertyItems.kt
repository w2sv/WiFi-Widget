package com.w2sv.wifiwidget.ui.screen.widgetconfig.list

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListTokens
import com.w2sv.wifiwidget.ui.screen.widgetconfig.dialog.WidgetConfigDialog
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState

fun LazyListScope.reorderableWifiPropertyItems(
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    reorderableState: ReorderableLazyListState
) {
    val properties = config.supportedProperties

    itemsIndexed(properties, key = { _, property -> property.protoId }) { index, property ->
        val hapticFeedback = LocalHapticFeedback.current

        ReorderableItem(
            state = reorderableState,
            key = property.protoId,
            modifier = Modifier.padding(
                bottom = if (index == properties.lastIndex) {
                    WidgetConfigListDimens.sectionSpacing
                } else {
                    SegmentedListTokens.itemSpacing
                }
            )
        ) { isDragging ->
            SegmentedWifiPropertyItem(
                property = property,
                config = config,
                updateConfig = updateConfig,
                showDialog = showDialog,
                index = index,
                isDragging = isDragging,
                modifier = Modifier.longPressDraggableHandle(
                    onDragStarted = { hapticFeedback.performHapticFeedback(LongPress) }
                )
            )
        }
    }
}
