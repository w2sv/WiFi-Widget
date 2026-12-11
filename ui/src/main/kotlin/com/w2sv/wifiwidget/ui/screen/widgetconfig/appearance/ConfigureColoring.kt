package com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.w2sv.androidutils.os.dynamicColorsSupported
import com.w2sv.core.resources.R
import com.w2sv.domain.widget.WidgetColoring
import com.w2sv.domain.widget.WidgetColoringStrategy
import com.w2sv.wifiwidget.ui.designsystem.ColorSwatch
import com.w2sv.wifiwidget.ui.designsystem.ConfigureUseDynamicColors
import com.w2sv.wifiwidget.ui.designsystem.LabeledColorSwatch
import com.w2sv.wifiwidget.ui.designsystem.SingleChoiceConnectedButtonGroup
import com.w2sv.wifiwidget.ui.designsystem.ThemeSelectionRow
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens
import com.w2sv.wifiwidget.ui.designsystem.theme.explanation
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog

private val coloringSettingsContainerColor: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surfaceContainer

@Composable
internal fun ConfigureColoring(
    config: WidgetColoring,
    update: (WidgetColoring) -> Unit,
    showDialog: (WidgetConfigDialog) -> Unit,
    modifier: Modifier = Modifier
) {
    AppearanceSetting(label = stringResource(R.string.color_scheme), modifier = modifier) {
        ColoringStrategySelector(config = config, update = update)

        AnimatedContent(
            targetState = config.useCustom,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .background(
                    color = coloringSettingsContainerColor,
                    shape = MaterialTheme.shapes.medium
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) { useCustomStrategy ->
            if (useCustomStrategy) {
                ConfigureCustomColoring(data = config.custom, showDialog = showDialog, modifier = Modifier.padding(bottom = 4.dp))
            } else {
                ConfigurePresetColoring(
                    data = config.preset,
                    update = { update(config.copy(preset = it)) }
                )
            }
        }
    }
}

@Composable
private fun ColoringStrategySelector(
    config: WidgetColoring,
    update: (WidgetColoring) -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceConnectedButtonGroup(
        options = ColoringOption.entries,
        selectedOption = if (config.useCustom) ColoringOption.Custom else ColoringOption.Theme,
        label = { stringResource(it.labelRes) },
        onSelect = { update(config.copy(useCustom = it == ColoringOption.Custom)) },
        modifier = modifier
    )
}

private enum class ColoringOption(@StringRes val labelRes: Int) {
    Theme(R.string.theme),
    Custom(R.string.custom)
}

@Composable
private fun ConfigurePresetColoring(
    data: WidgetColoringStrategy.Preset,
    update: (WidgetColoringStrategy.Preset) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        ThemeSelectionRow(
            modifier = Modifier.fillMaxWidth(),
            selected = data.theme,
            onSelect = { update(data.copy(theme = it)) },
            badgeOutlineColor = coloringSettingsContainerColor,
            equalWidthIndicators = true
        )
        if (dynamicColorsSupported) {
            ConfigureUseDynamicColors(
                useDynamicColors = data.useDynamicColors,
                toggleDynamicColors = { update(data.copy(useDynamicColors = it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ConfigListTokens.itemSpacing),
                below = {
                    AnimatedContent(data.useDynamicColors) { useDynamicColors ->
                        Text(
                            text = stringResource(
                                if (useDynamicColors) {
                                    R.string.use_colors_derived_from_your_wallpaper
                                } else {
                                    R.string.use_static_app_colors
                                }
                            ),
                            style = MaterialTheme.typography.explanation
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun ConfigureCustomColoring(
    data: WidgetColoringStrategy.Custom,
    showDialog: (WidgetConfigDialog) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom
    ) {
        WidgetColor.entries.forEach { widgetColor ->
            val value = data[widgetColor]
            val label = stringResource(widgetColor.labelRes)
            val colorHex = "#${value.toUInt().toString(16).padStart(8, '0').uppercase()}"
            val colorDescription = stringResource(R.string.current_color_cd, colorHex)
            LabeledColorSwatch(
                label = label,
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(
                        onClickLabel = stringResource(R.string.color_picker_button_cd, label),
                        onClick = {
                            showDialog(
                                WidgetConfigDialog.ColorPicker(
                                    widgetColor = widgetColor,
                                    color = value,
                                    initialColor = value
                                )
                            )
                        }
                    )
                    .semantics { stateDescription = colorDescription }
            ) {
                ColorSwatch(brush = SolidColor(Color(value)))
            }
        }
    }
}
