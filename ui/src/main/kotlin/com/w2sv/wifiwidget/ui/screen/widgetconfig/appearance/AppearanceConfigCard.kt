package com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.domain.widget.FontSize
import com.w2sv.domain.widget.WidgetAppearance
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WifiPropertyValueAlignment
import com.w2sv.kotlinutils.enumEntryByOrdinal
import com.w2sv.wifiwidget.ui.designsystem.ElevatedCardWithHeader
import com.w2sv.wifiwidget.ui.designsystem.SingleChoiceConnectedButtonGroup
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigListDimens
import com.w2sv.wifiwidget.ui.util.PreviewOf
import kotlin.math.roundToInt

@Composable
internal fun AppearanceConfigCard(
    appearance: WidgetAppearance,
    updateAppearance: (WidgetAppearance.() -> WidgetAppearance) -> Unit,
    showDialog: (WidgetConfigDialog) -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCardWithHeader(
        modifier = modifier.testTag("appearance_section"),
        iconRes = R.drawable.ic_palette_24,
        stringRes = R.string.appearance,
        innerPadding = WidgetConfigListDimens.sectionCardInnerPadding
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ConfigListTokens.itemSpacing)
        ) {
            ConfigureColoring(
                config = appearance.coloring,
                update = { updateAppearance { copy(coloring = it) } },
                showDialog = showDialog
            )
            BackgroundOpacitySetting(
                opacity = appearance.backgroundOpacity,
                setOpacity = { updateAppearance { copy(backgroundOpacity = it) } }
            )
            FontSizeSetting(
                fontSize = appearance.fontSize,
                setFontSize = { updateAppearance { copy(fontSize = it) } }
            )
            ConfigurePropertyValueAlignment(
                alignment = appearance.propertyValueAlignment,
                update = { updateAppearance { copy(propertyValueAlignment = it) } }
            )
        }
    }
}

@Preview(name = "Theme", widthDp = 360)
@Preview(name = "Theme · narrow, large type", widthDp = 320, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun PresetAppearancePreview() {
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        AppearanceConfigCard(WidgetConfig.default.appearance, {}, {})
    }
}

@Preview(name = "Custom", widthDp = 360)
@Preview(name = "Custom · narrow, large type", widthDp = 320, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun CustomAppearancePreview() {
    val appearance = WidgetConfig.default.appearance
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        AppearanceConfigCard(
            appearance.copy(
                coloring = appearance.coloring.copy(useCustom = true),
                backgroundOpacity = 0.6f,
                fontSize = FontSize.VeryLarge
            ),
            {},
            {}
        )
    }
}

@Composable
private fun ConfigurePropertyValueAlignment(alignment: WifiPropertyValueAlignment, update: (WifiPropertyValueAlignment) -> Unit) {
    AppearanceSetting(label = stringResource(R.string.value_alignment)) {
        SingleChoiceConnectedButtonGroup(
            options = WifiPropertyValueAlignment.entries,
            selectedOption = alignment,
            label = { stringResource(it.labelRes) },
            onSelect = update
        )
    }
}

@Composable
private fun FontSizeSetting(fontSize: FontSize, setFontSize: (FontSize) -> Unit) {
    AppearanceSliderSetting(
        label = stringResource(R.string.font_size),
        valueLabel = stringResource(fontSize.labelRes),
        value = fontSize.ordinal.toFloat(),
        onValueChange = { setFontSize(enumEntryByOrdinal(it.roundToInt())) },
        steps = FontSize.entries.size - 2,
        valueRange = 0f..FontSize.entries.lastIndex.toFloat()
    )
}

@Composable
private fun BackgroundOpacitySetting(opacity: Float, setOpacity: (Float) -> Unit) {
    AppearanceSliderSetting(
        label = stringResource(R.string.background_opacity),
        valueLabel = "${(opacity * 100).roundToInt()}%",
        value = opacity,
        onValueChange = setOpacity,
        steps = 9
    )
}
