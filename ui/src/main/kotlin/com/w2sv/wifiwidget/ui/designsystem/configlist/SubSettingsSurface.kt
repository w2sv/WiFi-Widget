package com.w2sv.wifiwidget.ui.designsystem.configlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.w2sv.composed.foundation.layout.deferredPadding
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListItemTokens

private val DefaultContentPadding = PaddingValues(
    start = ConfigListTokens.startPaddingIfNoToggleButton,
    top = ConfigListTokens.subSettingsVerticalContentPadding,
    end = ConfigListTokens.checkRowEndPadding,
    bottom = ConfigListTokens.subSettingsVerticalContentPadding
)

@Composable
internal fun PreviewSubSettingsSurface(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    SubSettingsSurfaceContainer {
        Column(modifier = Modifier.padding(contentPadding)) { content() }
    }
}

/**
 * Measures the surface around the visibility animation so its outline and shadow follow the
 * changing height. An outer visibility animation would clip a full-height surface's shadow
 * until the content reached its final bounds.
 */
@Composable
internal fun ExpandableSubSettingsSurface(
    transition: Transition<Boolean>,
    expansionProgress: () -> Float,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = DefaultContentPadding,
    shadowElevation: Dp = SegmentedListItemTokens.defaultElevation,
    content: @Composable () -> Unit
) {
    if (transition.currentState || transition.targetState || transition.isRunning) {
        val opacity = transition.animateFloat(
            transitionSpec = { spring(stiffness = Spring.StiffnessMediumLow) },
            label = "Settings surface opacity"
        ) { if (it) 1f else 0f }
        SubSettingsSurfaceContainer(
            modifier = modifier
                .deferredPadding(top = { lerp(0.dp, ListItemDefaults.SegmentedGap, expansionProgress().coerceIn(0f, 1f)) })
                .alphaWithShadow(shadowElevation) { opacity.value },
            shadowElevation = shadowElevation
        ) {
            transition.AnimatedVisibility(
                visible = { it },
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Column(modifier = Modifier.padding(contentPadding)) { content() }
            }
        }
    }
}

/**
 * Reads opacity in the draw layer. Partial opacity can rasterize the surface into an offscreen
 * buffer bounded by its layout size, which would clip the shadow. An outset of four times the
 * elevation is a conservative allowance for the blur and offset spot shadow outside those bounds.
 */
private fun Modifier.alphaWithShadow(shadowElevation: Dp, opacity: () -> Float): Modifier =
    graphicsLayer {
        alpha = opacity()
        outsets = if (alpha < 1f) LayerOutsets(shadowElevation * 4) else LayerOutsets.Zero
    }

@Composable
private fun SubSettingsSurfaceContainer(
    modifier: Modifier = Modifier,
    shadowElevation: Dp = SegmentedListItemTokens.defaultElevation,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = subSettingsShape(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = shadowElevation,
        content = content
    )
}

@Composable
private fun subSettingsShape(): Shape {
    val shapes = ListItemDefaults.shapes()
    val adjoining = shapes.shape.segmentedCorners()
    val dragged = shapes.draggedShape.segmentedCorners()
    return remember(adjoining, dragged) {
        adjoining.copy(bottomStart = dragged.bottomStart, bottomEnd = dragged.bottomEnd)
    }
}
