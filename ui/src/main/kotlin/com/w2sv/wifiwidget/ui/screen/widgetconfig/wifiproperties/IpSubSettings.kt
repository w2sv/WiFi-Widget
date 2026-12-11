package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.domain.wifiproperty.WifiPropertyConfig
import com.w2sv.domain.wifiproperty.settings.IpSetting
import com.w2sv.wifiwidget.ui.designsystem.SingleChoiceConnectedButtonGroup
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItem
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItemLayout
import com.w2sv.wifiwidget.ui.designsystem.configlist.SubSettingsSurface
import com.w2sv.wifiwidget.ui.util.PreviewOf
import com.w2sv.wifiwidget.ui.util.VerticalAnimatedVisibility

internal enum class IpVersionSelection(@StringRes val labelRes: Int, v4Enabled: Boolean, v6Enabled: Boolean) {
    IPv4(R.string.ipv4, v4Enabled = true, v6Enabled = false),
    IPv6(R.string.ipv6, v4Enabled = false, v6Enabled = true),
    Both(R.string.ip_versions_both, v4Enabled = true, v6Enabled = true);

    val settings: Map<IpSetting, Boolean> = mapOf(IpSetting.V4Enabled to v4Enabled, IpSetting.V6Enabled to v6Enabled)

    companion object {
        fun from(config: WifiPropertyConfig<IpSetting>): IpVersionSelection {
            val v4 = config.isSettingEnabled(IpSetting.V4Enabled)
            val v6 = config.isSettingEnabled(IpSetting.V6Enabled)
            return when {
                v4 && !v6 -> IPv4
                v6 && !v4 -> IPv6
                // At least one IP version is always enabled, so both versions are enabled here.
                else -> Both
            }
        }
    }
}

@Preview(name = "IP settings", widthDp = 360)
@Preview(name = "IP settings · narrow, large type", widthDp = 320, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun IpSettingsPreview() {
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        Surface {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IpVersionSelection.entries.forEach { selection ->
                    val property = WifiProperty.SiteLocalIp
                    val config = WidgetConfig.default.ipPropertyConfig(property)
                    SubSettingsSurface(contentPadding = WifiPropertySettingsTokens.contentPadding) {
                        IpSubSettings(
                            config = config.copy(settings = config.settings + selection.settings),
                            supportedSettings = property.settings,
                            onSelectVersions = {},
                            onSetOption = { _, _ -> }
                        )
                    }
                }
                listOf(WifiProperty.ULA, WifiProperty.GUA, WifiProperty.PublicIp).forEach { property ->
                    SubSettingsSurface(contentPadding = WifiPropertySettingsTokens.contentPadding) {
                        IpSubSettings(
                            config = WidgetConfig.default.ipPropertyConfig(property),
                            supportedSettings = property.settings,
                            onSelectVersions = {},
                            onSetOption = { _, _ -> }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun IpSubSettings(
    config: WifiPropertyConfig<IpSetting>,
    supportedSettings: List<IpSetting>,
    onSelectVersions: (IpVersionSelection) -> Unit,
    onSetOption: (IpSetting, Boolean) -> Unit
) {
    Column {
        if (IpSetting.V4Enabled in supportedSettings && IpSetting.V6Enabled in supportedSettings) {
            Text(
                text = stringResource(R.string.displayed_versions),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 4.dp).semantics { heading() }
            )
            SingleChoiceConnectedButtonGroup(
                options = IpVersionSelection.entries,
                selectedOption = IpVersionSelection.from(config),
                label = { stringResource(it.labelRes) },
                onSelect = onSelectVersions,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
        if (IpSetting.ShowPrefixLength in supportedSettings) {
            IpSettingCheckbox(IpSetting.ShowPrefixLength, config, onSetOption)
        }
        if (IpSetting.ShowSubnetMask in supportedSettings) {
            VerticalAnimatedVisibility(visible = config.isSettingEnabled(IpSetting.V4Enabled)) {
                IpSettingCheckbox(IpSetting.ShowSubnetMask, config, onSetOption)
            }
        }
    }
}

@Composable
private fun IpSettingCheckbox(
    setting: IpSetting,
    config: WifiPropertyConfig<IpSetting>,
    onSetOption: (IpSetting, Boolean) -> Unit
) {
    ConfigItemLayout(
        item = ConfigItem(
            property = setting,
            isChecked = config.isSettingEnabled(setting),
            trySetChecked = {
                onSetOption(setting, it)
                true
            }
        ),
        labelStyle = MaterialTheme.typography.bodyMedium
    )
}
