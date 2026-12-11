package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.w2sv.composed.material3.SnackbarController
import com.w2sv.composed.material3.rememberSnackbarController
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.domain.wifiproperty.settings.LocationParameter
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItem
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItemLayout
import com.w2sv.wifiwidget.ui.designsystem.configlist.makeTrySetChecked
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig
import kotlinx.coroutines.CoroutineScope

internal fun wifiPropertySubSettings(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit
): (@Composable () -> Unit)? =
    when (property) {
        WifiProperty.BSSID -> {
            { BssidSettings(config.accessPointNames, accessPointConnection, openAccessPointSheet) }
        }

        is WifiProperty.IpProperty -> {
            { IpPropertySubSettings(property, config, updateConfig) }
        }

        WifiProperty.Location -> {
            { LocationSubSettings(config, updateConfig) }
        }

        else -> null
    }

@Composable
private fun IpPropertySubSettings(
    property: WifiProperty.IpProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig
) {
    IpSubSettings(
        config = config.ipPropertyConfig(property),
        supportedSettings = property.settings,
        onSelectVersions = { selection ->
            updateConfig {
                withUpdatedPropertyConfig(property) { it.copy(settings = it.settings + selection.settings) }
            }
        },
        onSetOption = { setting, enabled ->
            updateConfig {
                withUpdatedPropertyConfig(property) { it.withUpdatedSetting(setting, enabled) }
            }
        }
    )
}

@Composable
private fun LocationSubSettings(config: WidgetConfig, updateConfig: UpdateWidgetConfig) {
    val scope = rememberCoroutineScope()
    val snackbarController = rememberSnackbarController(LocalSnackbarHostState.current)
    locationSettingItems(config, updateConfig, scope, snackbarController).forEach { setting ->
        ConfigItemLayout(item = setting, labelStyle = MaterialTheme.typography.bodyMedium, shakeOnRejectedChange = true)
    }
}

private fun locationSettingItems(
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    scope: CoroutineScope,
    snackbarController: SnackbarController
): List<ConfigItem> {
    val property = WifiProperty.Location
    val propertyConfig = config.propertyConfig(property)
    return LocationParameter.entries.map { parameter ->
        ConfigItem(
            property = parameter,
            isChecked = propertyConfig.isSettingEnabled(parameter),
            trySetChecked = makeTrySetChecked(
                allowUpdate = { newValue -> newValue || propertyConfig.enabledSettings.size > 1 },
                onUpdateDisallowed = { snackbarController.showLastPropertyWarning(scope) },
                update = { enabled ->
                    updateConfig {
                        withUpdatedPropertyConfig(property) { it.withUpdatedSetting(parameter, enabled) }
                    }
                }
            )
        )
    }
}
