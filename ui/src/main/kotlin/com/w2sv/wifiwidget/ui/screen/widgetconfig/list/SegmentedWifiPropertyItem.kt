package com.w2sv.wifiwidget.ui.screen.widgetconfig.list

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Interpolatable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import com.w2sv.composed.material3.rememberSnackbarController
import com.w2sv.composed.ui.thenIf
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.NestedSettingsTokens
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItemLayout
import com.w2sv.wifiwidget.ui.designsystem.configlist.SegmentedConfigListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.SubSettings
import com.w2sv.wifiwidget.ui.screen.widgetconfig.dialog.WidgetConfigDialog
import com.w2sv.wifiwidget.ui.screen.widgetconfig.model.wifiPropertyConfigItem
import com.w2sv.wifiwidget.ui.screen.widgetconfig.model.wifiPropertySubSettingItems

@Composable
internal fun SegmentedWifiPropertyItem(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    index: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier
) {
    val elevation by animateDpAsState(
        targetValue = if (isDragging) {
            SegmentedConfigListTokens.draggedElevation
        } else {
            SegmentedListTokens.defaultElevation
        }
    )

    SegmentedListItem(
        shapes = morphedListItemShapes(
            index = index,
            elementCount = config.supportedProperties.size,
            isDragging = isDragging
        ),
        colors = SegmentedListTokens.colors(),
        elevation = ListItemDefaults.elevation(elevation),
        verticalAlignment = Alignment.Top,
        modifier = modifier.testTag("wifi_property_${property.labelRes}"),
        contentPadding = SegmentedConfigListTokens.contentPadding
    ) {
        WifiPropertyItemContent(
            property = property,
            config = config,
            updateConfig = updateConfig,
            showDialog = showDialog
        )
    }
}

@Composable
private fun WifiPropertyItemContent(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarController = rememberSnackbarController(LocalSnackbarHostState.current)

    val subSettings = wifiPropertySubSettingItems(
        property,
        config,
        updateConfig,
        scope,
        snackbarController
    )

    ConfigItemLayout(
        item = wifiPropertyConfigItem(
            property = property,
            config = config,
            updateConfig = updateConfig,
            showDialog = showDialog,
            scope = scope,
            snackbarController = snackbarController
        ),
        padStartIfNoExpandButton = true,
        shakeOnRejectedChange = true,
        expandButtonModifier = Modifier.thenIf(property is WifiProperty.IpProperty) {
            testTag("expand_ip_settings_${property.labelRes}")
        },
        expandedContent = subSettings?.let { elements ->
            {
                val modifier = Modifier.padding(
                    bottom = NestedSettingsTokens.bottomMargin
                )

                if (property is WifiProperty.IpProperty) {
                    IpSubSettings(elements = elements, modifier = modifier)
                } else {
                    SubSettings(elements = elements, modifier = modifier)
                }
            }
        }
    )
}

@Composable
private fun morphedListItemShapes(
    index: Int,
    elementCount: Int,
    isDragging: Boolean
): ListItemShapes {
    val defaultShapes = ListItemDefaults.segmentedShapes(index = index, count = elementCount)
    val morphProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(150)
    )
    val animatedShape = Interpolatable.lerp(defaultShapes.shape, defaultShapes.draggedShape, morphProgress) as Shape
    return defaultShapes.copy(shape = animatedShape)
}
