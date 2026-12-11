package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Interpolatable
import androidx.compose.ui.graphics.Shape
import com.w2sv.wifiwidget.ui.designsystem.configlist.expandedHeaderShape
import com.w2sv.wifiwidget.ui.designsystem.configlist.interpolateTowards
import com.w2sv.wifiwidget.ui.designsystem.configlist.segmentedCorners

@Composable
internal fun propertyHeaderShapes(
    index: Int,
    count: Int,
    expansionProgress: (() -> Float)?,
    dragProgress: () -> Float
): ListItemShapes {
    val collapsed = ListItemDefaults.segmentedShapes(index = index, count = count)
    if (expansionProgress == null) {
        // The non-clickable header has no native drag morph.
        return collapsed.copy(shape = Interpolatable.lerp(collapsed.shape, collapsed.draggedShape, dragProgress()) as Shape)
    }
    val expanded = expandedHeaderShape(index, count)
    return remember(collapsed, expanded, expansionProgress, dragProgress) {
        val dragged = collapsed.draggedShape.segmentedCorners()
        val pressed = collapsed.pressedShape.segmentedCorners()
        val expandedHeader = expanded.copy(
            topStart = expanded.topStart.interpolateTowards(dragged.topStart, dragProgress),
            topEnd = expanded.topEnd.interpolateTowards(dragged.topEnd, dragProgress)
        )
        // The bottom corners stay adjoining while Material morphs between interaction shapes.
        collapsed.copy(
            shape = collapsed.shape.segmentedCorners().interpolateTowards(expandedHeader, expansionProgress),
            draggedShape = dragged.interpolateTowards(expandedHeader, expansionProgress),
            pressedShape = pressed.copy(
                bottomStart = pressed.bottomStart.interpolateTowards(expanded.bottomStart, expansionProgress),
                bottomEnd = pressed.bottomEnd.interpolateTowards(expanded.bottomEnd, expansionProgress)
            )
        )
    }
}
