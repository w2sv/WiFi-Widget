package com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import com.w2sv.core.resources.R
import com.w2sv.domain.widget.WidgetColoringStrategy

internal enum class WidgetColor(@StringRes val labelRes: Int) {
    Background(R.string.widget_color_background),
    Primary(R.string.widget_color_labels),
    Secondary(R.string.widget_color_values)
}

internal operator fun WidgetColoringStrategy.Custom.get(color: WidgetColor): Int =
    when (color) {
        WidgetColor.Background -> colors.background
        WidgetColor.Primary -> colors.primary
        WidgetColor.Secondary -> colors.secondary
    }

internal fun WidgetColoringStrategy.Custom.set(color: WidgetColor, @ColorInt value: Int): WidgetColoringStrategy.Custom =
    WidgetColoringStrategy.Custom(
        when (color) {
            WidgetColor.Background -> colors.copy(background = value)
            WidgetColor.Primary -> colors.copy(primary = value)
            WidgetColor.Secondary -> colors.copy(secondary = value)
        }
    )
