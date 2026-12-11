package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import com.w2sv.composed.material3.rememberSnackbarController
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItem
import com.w2sv.wifiwidget.ui.designsystem.configlist.rememberExpansionProgress
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog

/**
 * @property spacingAfterItem Supplies animated bottom padding. `null` for the final item.
 */
internal class WifiPropertyConfigPresentationState(
    val header: ConfigItem,
    val headerShapes: ListItemShapes,
    val isDragging: Boolean,
    val expandableSettings: ExpandableSettings?,
    val spacingAfterItem: (() -> Dp)?
) {
    class ExpandableSettings(
        val isExpanded: Boolean,
        val transition: Transition<Boolean>,
        val expansionProgress: () -> Float,
        val onToggleExpansion: () -> Unit,
        val contentPadding: PaddingValues,
        val content: @Composable () -> Unit
    )
}

@Composable
internal fun rememberWifiPropertyConfigPresentationState(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    index: Int,
    isDragging: Boolean,
    initiallyExpanded: Boolean = false
): WifiPropertyConfigPresentationState {
    val scope = rememberCoroutineScope()
    val snackbarController = rememberSnackbarController(LocalSnackbarHostState.current)
    val header = wifiPropertyHeaderConfig(property, config, updateConfig, showDialog, scope, snackbarController)
    val expandableSettings = wifiPropertySubSettings(
        property,
        config,
        updateConfig,
        accessPointConnection,
        openAccessPointSheet
    )?.let { content ->
        rememberExpandableSettings(property, header.isChecked, initiallyExpanded, content)
    }

    val dragAnimation = animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Property drag shape"
    )
    val dragProgress = remember(dragAnimation) { { dragAnimation.value } }
    val count = config.supportedProperties.size
    val expansionProgress = expandableSettings?.expansionProgress
    return WifiPropertyConfigPresentationState(
        header = header,
        headerShapes = propertyHeaderShapes(index, count, expansionProgress, dragProgress),
        isDragging = isDragging,
        expandableSettings = expandableSettings,
        spacingAfterItem = if (index < count - 1) {
            {
                lerp(
                    start = ListItemDefaults.SegmentedGap,
                    stop = WifiPropertySettingsTokens.expandedItemSpacing,
                    fraction = expansionProgress?.invoke() ?: 0f
                )
            }
        } else {
            null
        }
    )
}

@Composable
private fun rememberExpandableSettings(
    property: WifiProperty,
    isChecked: Boolean,
    initiallyExpanded: Boolean,
    content: @Composable () -> Unit
): WifiPropertyConfigPresentationState.ExpandableSettings {
    val expansion = rememberSaveable { mutableStateOf(initiallyExpanded) }
    if (!isChecked) {
        LaunchedEffect(expansion) { expansion.value = false }
    }
    val isExpanded = isChecked && expansion.value
    val transition = updateTransition(isExpanded, label = "Property settings")
    return WifiPropertyConfigPresentationState.ExpandableSettings(
        isExpanded = isExpanded,
        transition = transition,
        expansionProgress = transition.rememberExpansionProgress(),
        onToggleExpansion = { expansion.value = !expansion.value },
        contentPadding = if (property == WifiProperty.BSSID) {
            WifiPropertySettingsTokens.edgeToEdgeContentPadding
        } else {
            WifiPropertySettingsTokens.contentPadding
        },
        content = content
    )
}
