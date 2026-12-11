package com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.colorpicker.model.ColorModel
import com.smarttoolfactory.colorpicker.picker.ColorPickerRingHSL
import com.smarttoolfactory.colorpicker.selector.SelectorRingProperties
import com.w2sv.wifiwidget.ui.designsystem.ApplyCancelDialog
import com.w2sv.wifiwidget.ui.designsystem.ColorSwatch
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog
import com.w2sv.wifiwidget.ui.util.PreviewOf

@Preview(name = "Color picker", widthDp = 360, heightDp = 640)
@Preview(name = "Color picker · narrow, large type", widthDp = 320, heightDp = 440, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun ColorPickerPreview() {
    val initialColor = Color.Red.toArgb()
    val color = Color.Blue.toArgb()
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        ColorPickerDialog(
            data = WidgetConfigDialog.ColorPicker(
                widgetColor = WidgetColor.Background,
                color = color,
                initialColor = initialColor
            ),
            onDismissRequest = {},
            updateColor = {},
            applyColor = {}
        )
    }
}

@Composable
internal fun ColorPickerDialog(
    data: WidgetConfigDialog.ColorPicker,
    updateColor: (Color) -> Unit,
    onDismissRequest: () -> Unit,
    applyColor: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val color = Color(data.color)
    ApplyCancelDialog(
        onDismiss = onDismissRequest,
        onApply = {
            applyColor(data.color)
            onDismissRequest()
        },
        modifier = modifier,
        titleAccessory = { ColorSwatch(brush = SolidColor(color)) },
        title = stringResource(id = data.widgetColor.labelRes),
        applyButtonEnabled = data.hasBeenConfigured
    ) {
        ColorPickerRingHSL(
            initialColor = color,
            colorModel = ColorModel.RGB,
            ringProperties = SelectorRingProperties(borderStrokeWidth = Dp.Hairline),
            showAlphaSlider = false,
            isColorModelSelectable = false,
            onColorChange = updateColor,
            sliderPanelModifier = Modifier
                .padding(top = 10.dp)
                .padding(horizontal = 10.dp)
        )
    }
}
