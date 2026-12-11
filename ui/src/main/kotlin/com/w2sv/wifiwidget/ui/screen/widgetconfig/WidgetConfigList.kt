package com.w2sv.wifiwidget.ui.screen.widgetconfig

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.kotlinutils.copy
import com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance.AppearanceConfigCard
import com.w2sv.wifiwidget.ui.screen.widgetconfig.refreshing.RefreshingConfigCard
import com.w2sv.wifiwidget.ui.screen.widgetconfig.utilities.UtilitiesConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties.AccessPointSheetPage
import com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties.WifiPropertiesConfigHeader
import com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties.reorderableWifiPropertyItems
import com.w2sv.wifiwidget.ui.util.WifiWidgetPreview
import sh.calvin.reorderable.rememberReorderableLazyListState

@Preview(showBackground = true)
@Composable
private fun Prev() {
    WifiWidgetPreview {
        WidgetConfigList(
            rememberLazyListState(),
            WidgetConfig.default,
            {},
            {},
            AccessPointConnection.Disconnected,
            {}
        )
    }
}

@Composable
internal fun WidgetConfigList(
    state: LazyListState,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val propertyByKey = config.supportedProperties.associateBy { it.protoId }
    val reorderableState = rememberReorderableLazyListState(state) { from, to ->
        val source = propertyByKey.getValue(from.key as Int)
        val destination = propertyByKey.getValue(to.key as Int)
        updateConfig { withMovedSupportedProperty(source, destination) }
    }
    var lastPlacedPropertyOrder by remember(state) { mutableStateOf(config.supportedProperties) }
    val hasPendingReorder = config.supportedProperties != lastPlacedPropertyOrder

    LazyColumn(
        state = state,
        modifier = modifier
            .testTag("widget_config_list")
            // Acknowledge the order after placement so the layout can start the reorder animation.
            .onPlaced { lastPlacedPropertyOrder = config.supportedProperties },
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = WidgetConfigListDimens.screenContentPadding,
        userScrollEnabled = !reorderableState.isAnyItemDragging
    ) {
        item(key = "appearance") {
            AppearanceConfigCard(
                appearance = config.appearance,
                updateAppearance = { updateAppearance -> updateConfig { copy(appearance = updateAppearance(appearance)) } },
                showDialog = showDialog,
                modifier = Modifier.padding(bottom = WidgetConfigListDimens.sectionSpacing)
            )
        }
        item(key = "wifi_properties_header") {
            WifiPropertiesConfigHeader(
                config = config,
                updateConfig = updateConfig
            )
        }
        reorderableWifiPropertyItems(
            config = config,
            updateConfig = updateConfig,
            showDialog = showDialog,
            accessPointConnection = accessPointConnection,
            openAccessPointSheet = openAccessPointSheet,
            reorderableState = reorderableState,
            animateReorderPlacement = hasPendingReorder
        )
        item(key = "utilities") {
            UtilitiesConfig(
                isEnabled = { config.utilities.getValue(it) },
                update = { property, isEnabled ->
                    updateConfig { copy(utilities = utilities.copy { put(property, isEnabled) }) }
                },
                modifier = Modifier.padding(bottom = WidgetConfigListDimens.sectionSpacing)
            )
        }
        item(key = "refreshing") {
            RefreshingConfigCard(
                refreshing = config.refreshing,
                updateRefreshing = { updateRefreshing -> updateConfig { copy(refreshing = updateRefreshing(refreshing)) } },
                showDialog = showDialog
            )
        }
    }
}
