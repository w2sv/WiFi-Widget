package com.w2sv.wifiwidget.ui.screen.widgetconfig

import com.w2sv.domain.widget.WidgetConfig

internal typealias UpdateWidgetConfig = (WidgetConfig.() -> WidgetConfig) -> Unit
