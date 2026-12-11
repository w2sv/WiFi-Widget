package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.w2sv.composed.material3.rememberSnackbarController
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.configlist.rememberHeaderExpansionProgress
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog
import com.w2sv.wifiwidget.ui.util.PreviewOf
import kotlinx.coroutines.flow.onStart

@Preview(name = "Property rows · light", widthDp = 360, heightDp = 1160)
@Preview(name = "Property rows · dark", widthDp = 360, heightDp = 1160, uiMode = UI_MODE_NIGHT_YES)
@Preview(name = "Property rows · narrow, large type", widthDp = 320, heightDp = 1260, fontScale = 1.5f)
@Composable
private fun PropertyRowsPreview() {
    PropertyPreviewRows()
}

@Preview(name = "Expanded property during drag", widthDp = 360, heightDp = 1160)
@Composable
private fun DraggedPropertyPreview() {
    PropertyPreviewRows(draggedProperty = WifiProperty.LoopbackIp)
}

@Preview(name = "Non-expandable property during drag", widthDp = 360, heightDp = 1160)
@Composable
private fun DraggedNonExpandablePropertyPreview() {
    PropertyPreviewRows(draggedProperty = WifiProperty.SSID)
}

@Composable
private fun PropertyPreviewRows(draggedProperty: WifiProperty? = null) {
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
    val dragInteractionSource = remember {
        val source = MutableInteractionSource()
        object : MutableInteractionSource by source {
            // Deliver the start when Material begins collecting the preview's interactions.
            override val interactions = source.interactions.onStart { emit(DragInteraction.Start()) }
        }
    }
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        Surface {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                config.supportedProperties.forEachIndexed { index, property ->
                    WifiPropertyConfigItem(
                        property = property,
                        config = config,
                        updateConfig = {},
                        showDialog = {},
                        accessPointConnection = AccessPointConnection.Disconnected,
                        openAccessPointSheet = {},
                        index = index,
                        isDragging = property == draggedProperty,
                        initiallyExpanded = property in expandedProperties,
                        interactionSource = dragInteractionSource.takeIf { property == draggedProperty }
                    )
                }
            }
        }
    }
}

@Composable
internal fun WifiPropertyConfigItem(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    index: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    interactionSource: MutableInteractionSource? = null
) {
    val scope = rememberCoroutineScope()
    val snackbarController = rememberSnackbarController(LocalSnackbarHostState.current)
    val item = wifiPropertyHeaderConfig(property, config, updateConfig, showDialog, scope, snackbarController)
    val subSettings = wifiPropertySubSettings(property, config, updateConfig, accessPointConnection, openAccessPointSheet)
    val expansion = subSettings?.let { rememberSaveable { mutableStateOf(initiallyExpanded) } }
    if (expansion != null && !item.isChecked) {
        LaunchedEffect(expansion) { expansion.value = false }
    }
    val expanded = item.isChecked && expansion?.value == true
    val transition = expansion?.let { updateTransition(expanded, label = "Property settings") }
    val expansionProgress = transition?.rememberHeaderExpansionProgress()
    val dragAnimation = animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Property drag shape"
    )
    val dragProgress = remember(dragAnimation) { { dragAnimation.value } }
    val count = config.supportedProperties.size

    Column(modifier = modifier.fillMaxWidth()) {
        WifiPropertyHeader(
            item = item,
            shapes = propertyHeaderShapes(index, count, expansionProgress, dragProgress),
            expanded = expanded,
            isDragging = isDragging,
            interactionSource = interactionSource,
            dragHandleModifier = dragHandleModifier,
            onToggleExpansion = expansion?.let { state -> { state.value = !state.value } }
        )
        if (subSettings != null && transition != null && expansionProgress != null) {
            ExpandablePropertySettings(
                transition = transition,
                expansionProgress = expansionProgress,
                contentPadding = if (property == WifiProperty.BSSID) {
                    WifiPropertySettingsTokens.edgeToEdgeContentPadding
                } else {
                    WifiPropertySettingsTokens.contentPadding
                },
                isDragging = isDragging,
                content = subSettings
            )
        }
        if (index < count - 1) {
            PropertySpacer(expansionProgress)
        }
    }
}

@Composable
private fun PropertySpacer(expansionProgress: (() -> Float)?) {
    Spacer(
        Modifier.height(
            lerp(ListItemDefaults.SegmentedGap, WifiPropertySettingsTokens.expandedItemSpacing, expansionProgress?.invoke() ?: 0f)
        )
    )
}
