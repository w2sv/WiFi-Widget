package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

@Composable
internal fun CurrentAccessPointIndicator(lineHeight: TextUnit) {
    val size = 9.dp
    val topPadding = with(LocalDensity.current) { (lineHeight.toDp() - size) / 2 }
    Box(
        modifier = Modifier
            .padding(top = topPadding)
            .size(size)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
    )
}
