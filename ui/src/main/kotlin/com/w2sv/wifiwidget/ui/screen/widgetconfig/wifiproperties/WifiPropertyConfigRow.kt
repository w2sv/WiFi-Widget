package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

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
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.NestedSettingsTokens
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItemLayout
import com.w2sv.wifiwidget.ui.designsystem.configlist.ExpandableListState
import com.w2sv.wifiwidget.ui.designsystem.configlist.SegmentedConfigListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.SubSettings
import com.w2sv.wifiwidget.ui.designsystem.configlist.rememberExpandableListState
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog

@Composable
internal fun WifiPropertyConfigRow(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    index: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    expansionState: ExpandableListState? = null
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
        WifiPropertyConfigContent(
            property = property,
            config = config,
            updateConfig = updateConfig,
            showDialog = showDialog,
            accessPointConnection = accessPointConnection,
            openAccessPointSheet = openAccessPointSheet,
            expansionState = expansionState
        )
    }
}

@Composable
private fun WifiPropertyConfigContent(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    expansionState: ExpandableListState?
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

    val expandedContent: (@Composable () -> Unit)? = if (property == WifiProperty.BSSID) {
        {
            BssidSettings(
                names = config.accessPointNames,
                accessPointConnection = accessPointConnection,
                openAccessPointSheet = openAccessPointSheet
            )
        }
    } else {
        subSettings?.let { elements ->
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
    }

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
        expansionState = if (expandedContent != null) {
            expansionState ?: rememberExpandableListState(
                isPropertyEnabled = config.propertyConfig(property).isEnabled,
                allowCollapsing = true
            )
        } else {
            null
        },
        expandedContent = expandedContent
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
