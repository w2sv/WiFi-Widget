package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.w2sv.composed.foundation.layout.deferredPadding
import com.w2sv.domain.wifiproperty.WifiProperty

@Preview(name = "Property rows · light", widthDp = 360, heightDp = 1160)
@Preview(name = "Property rows · dark", widthDp = 360, heightDp = 1160, uiMode = UI_MODE_NIGHT_YES)
@Preview(name = "Property rows · narrow, large type", widthDp = 320, heightDp = 1260, fontScale = 1.5f)
@Composable
private fun PropertyRowsPreview() {
    PropertyPreviewRows()
}

@Preview(name = "Expanded property during drag", widthDp = 360, heightDp = 1160)
@Composable
private fun DraggedPropertyPreview() {
    PropertyPreviewRows(draggedProperty = WifiProperty.LoopbackIp)
}

@Preview(name = "Non-expandable property during drag", widthDp = 360, heightDp = 1160)
@Composable
private fun DraggedNonExpandablePropertyPreview() {
    PropertyPreviewRows(draggedProperty = WifiProperty.SSID)
}

@Composable
internal fun WifiPropertyConfigItem(
    state: WifiPropertyConfigPresentationState,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .deferredPadding(bottom = state.spacingAfterItem)
    ) {
        WifiPropertyHeader(
            item = state.header,
            shapes = state.headerShapes,
            expanded = state.expandableSettings?.isExpanded == true,
            isDragging = state.isDragging,
            interactionSource = interactionSource,
            dragHandleModifier = dragHandleModifier,
            onToggleExpansion = state.expandableSettings?.onToggleExpansion
        )
        state.expandableSettings?.let {
            ExpandablePropertySettings(
                transition = it.transition,
                expansionProgress = it.expansionProgress,
                contentPadding = it.contentPadding,
                isDragging = state.isDragging,
                content = it.content
            )
        }
    }
}
