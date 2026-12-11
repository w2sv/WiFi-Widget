package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp

// Material's segmented list shapes use corner-based shapes for adjoining and outer edges.
// Keep that assumption here so header and surface geometry use the same corner definitions.
internal fun Shape.segmentedCorners(): CornerBasedShape =
    this as CornerBasedShape

@Composable
internal fun expandedHeaderShape(index: Int, count: Int): CornerBasedShape =
    ListItemDefaults.segmentedShapes(index = index, count = count + 1).shape.segmentedCorners()

// Resolving radii at draw time keeps Material's ListItemShapes key stable throughout the animation.
internal fun CornerBasedShape.interpolateTowards(target: CornerBasedShape, progress: () -> Float): CornerBasedShape =
    copy(
        topStart = topStart.interpolateTowards(target.topStart, progress),
        topEnd = topEnd.interpolateTowards(target.topEnd, progress),
        bottomStart = bottomStart.interpolateTowards(target.bottomStart, progress),
        bottomEnd = bottomEnd.interpolateTowards(target.bottomEnd, progress)
    )

internal fun CornerSize.interpolateTowards(target: CornerSize, progress: () -> Float): CornerSize =
    if (this == target) this else TransitionCornerSize(this, target, progress)

private class TransitionCornerSize(private val from: CornerSize, private val to: CornerSize, private val progress: () -> Float) :
    CornerSize {
    // Keep spring overshoot visible where the resulting radius is valid.
    override fun toPx(shapeSize: Size, density: Density): Float =
        lerp(from.toPx(shapeSize, density), to.toPx(shapeSize, density), progress()).coerceAtLeast(0f)
}
