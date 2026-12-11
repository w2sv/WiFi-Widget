package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListItemTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.ExpandableSubSettingsSurface

internal object WifiPropertySettingsTokens {
    val expandedItemSpacing = 5.dp
    val contentStartPadding = 44.dp
    val contentPadding = PaddingValues(
        start = contentStartPadding,
        top = ConfigListTokens.subSettingsVerticalContentPadding,
        end = ConfigListTokens.checkRowEndPadding,
        bottom = ConfigListTokens.subSettingsVerticalContentPadding
    )
    val edgeToEdgeContentPadding = PaddingValues(vertical = ConfigListTokens.subSettingsVerticalContentPadding)
}

@Composable
internal fun ExpandablePropertySettings(
    transition: Transition<Boolean>,
    expansionProgress: () -> Float,
    contentPadding: PaddingValues,
    isDragging: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    val shadowElevation by animateDpAsState(
        targetValue = if (isDragging) ConfigListTokens.SegmentedItems.draggedElevation else SegmentedListItemTokens.defaultElevation,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Property settings shadow elevation"
    )
    ExpandableSubSettingsSurface(
        transition = transition,
        expansionProgress = expansionProgress,
        // Material places the elevated header at zIndex 1 among the Column's children.
        modifier = Modifier.zIndex(if (isDragging) 1f else 0f),
        contentPadding = contentPadding,
        shadowElevation = shadowElevation,
        content = content
    )
}
