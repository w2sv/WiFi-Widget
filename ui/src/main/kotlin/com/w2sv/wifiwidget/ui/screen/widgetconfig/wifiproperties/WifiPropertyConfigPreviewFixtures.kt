package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.util.WifiWidgetPreview
import kotlinx.coroutines.flow.onStart

@Composable
internal fun PropertyPreviewRows(draggedProperty: WifiProperty? = null) {
    val expandedProperties = setOf(WifiProperty.BSSID, WifiProperty.LoopbackIp, WifiProperty.ULA, WifiProperty.Location)
    val properties = listOf(
        WifiProperty.SSID,
        WifiProperty.BSSID,
        WifiProperty.SiteLocalIp,
        WifiProperty.LoopbackIp,
        WifiProperty.ULA,
        WifiProperty.PublicIp,
        WifiProperty.Location
    )
    val config = WidgetConfig.default
        .copy(propertyOrder = properties, accessPointNames = oneSavedName)
        .withUpdatedPropertyEnablement(WifiProperty.SSID, true)
        .withUpdatedPropertyEnablement(WifiProperty.BSSID, true)
        .withUpdatedPropertyEnablement(WifiProperty.Location, true)
        .withUpdatedPropertyEnablement(WifiProperty.PublicIp, false)
    val dragInteractionSource = if (draggedProperty != null) rememberDraggedPreviewInteractionSource() else null
    WifiWidgetPreview {
        Surface {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                config.supportedProperties.forEachIndexed { index, property ->
                    val isDragging = property == draggedProperty
                    WifiPropertyConfigItem(
                        state = rememberWifiPropertyConfigPresentationState(
                            property = property,
                            config = config,
                            updateConfig = {},
                            showDialog = {},
                            accessPointConnection = AccessPointConnection.Disconnected,
                            openAccessPointSheet = {},
                            index = index,
                            isDragging = isDragging,
                            initiallyExpanded = property in expandedProperties
                        ),
                        interactionSource = dragInteractionSource.takeIf { isDragging }
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberDraggedPreviewInteractionSource(): MutableInteractionSource =
    remember {
        val source = MutableInteractionSource()
        object : MutableInteractionSource by source {
            // Deliver the start when Material begins collecting the preview's interactions.
            override val interactions = source.interactions.onStart { emit(DragInteraction.Start()) }
        }
    }
