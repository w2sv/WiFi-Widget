package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.content.Context
import com.w2sv.composed.material3.SnackbarController
import com.w2sv.core.resources.R
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.domain.wifiproperty.settings.LocationParameter
import com.w2sv.wifiwidget.ui.designsystem.AppSnackbarVisuals
import com.w2sv.wifiwidget.ui.designsystem.SnackbarKind
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItem
import com.w2sv.wifiwidget.ui.designsystem.configlist.makeTrySetChecked
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal fun wifiPropertyHeaderConfig(
    property: WifiProperty,
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    showDialog: (WidgetConfigDialog) -> Unit,
    scope: CoroutineScope,
    snackbarController: SnackbarController
): ConfigItem =
    ConfigItem(
        property = property,
        isChecked = config.propertyConfig(property).isEnabled,
        trySetChecked = makeTrySetChecked(
            allowUpdate = { newValue -> newValue || config.enabledProperties.size > 1 },
            onUpdateDisallowed = { snackbarController.showLastPropertyWarning(scope) },
            update = { enabled -> updateConfig { withUpdatedPropertyEnablement(property, enabled) } }
        ),
        showInfoDialog = { showDialog(property.infoDialogData()) }
    )

internal fun locationSettingItems(
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    scope: CoroutineScope,
    snackbarController: SnackbarController
): ImmutableList<ConfigItem> {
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
    }.toPersistentList()
}

private fun SnackbarController.showLastPropertyWarning(scope: CoroutineScope) {
    scope.launch { replaceCurrentWith { leaveAtLeastOnePropertyEnabledSnackbar() } }
}

private fun Context.leaveAtLeastOnePropertyEnabledSnackbar() =
    AppSnackbarVisuals(
        msg = getString(R.string.leave_at_least_one_property_enabled),
        kind = SnackbarKind.Warning
    )

private fun WifiProperty.infoDialogData(): WidgetConfigDialog.Info =
    WidgetConfigDialog.Info(
        titleRes = labelRes,
        descriptionRes = descriptionRes,
        learnMoreUrl = learnMoreUrl
    )
