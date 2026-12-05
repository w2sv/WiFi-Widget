package com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun LabelContentRow(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Text(label, modifier = Modifier.weight(0.4f), fontWeight = FontWeight.Medium)
        Box(modifier = Modifier.weight(0.6f), contentAlignment = Alignment.Center) {
            content()
        }
    }
}
