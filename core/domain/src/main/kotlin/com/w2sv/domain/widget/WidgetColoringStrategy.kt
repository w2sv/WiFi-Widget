package com.w2sv.domain.widget

import com.w2sv.domain.preferences.Theme

sealed interface WidgetColoringStrategy {

    data class Preset(val theme: Theme, val useDynamicColors: Boolean) : WidgetColoringStrategy

    @JvmInline
    value class Custom(val colors: WidgetColors) : WidgetColoringStrategy
}
