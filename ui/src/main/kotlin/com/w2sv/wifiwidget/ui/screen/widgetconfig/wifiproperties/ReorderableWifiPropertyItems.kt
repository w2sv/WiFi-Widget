package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import com.w2sv.composed.ui.unit.dpIfOrZero
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigListDimens
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState

internal fun LazyListScope.reorderableWifiPropertyItems(
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    reorderableState: ReorderableLazyListState,
    animateReorderPlacement: Boolean
) {
    val properties = config.supportedProperties

    itemsIndexed(properties, key = { _, property -> property.protoId }) { index, property ->
        val hapticFeedback = LocalHapticFeedback.current

        ReorderableItem(
            state = reorderableState,
            key = property.protoId,
            modifier = Modifier.padding(
                bottom = dpIfOrZero(index == properties.lastIndex) { WidgetConfigListDimens.sectionSpacing }
            ),
            // Only reorder offsets animate so subsequent rows follow changing settings heights immediately.
            animateItemModifier = if (animateReorderPlacement) Modifier.animateItem() else Modifier.animateItem(placementSpec = null)
        ) { isDragging ->
            val interactionSource = remember { MutableInteractionSource() }
            WifiPropertyConfigItem(
                state = rememberWifiPropertyConfigPresentationState(
                    property = property,
                    config = config,
                    updateConfig = updateConfig,
                    showDialog = showDialog,
                    accessPointConnection = accessPointConnection,
                    openAccessPointSheet = openAccessPointSheet,
                    index = index,
                    isDragging = isDragging
                ),
                interactionSource = interactionSource,
                dragHandleModifier = Modifier.longPressDraggableHandle(
                    interactionSource = interactionSource,
                    onDragStarted = { hapticFeedback.performHapticFeedback(LongPress) }
                )
            )
        }
    }
}
