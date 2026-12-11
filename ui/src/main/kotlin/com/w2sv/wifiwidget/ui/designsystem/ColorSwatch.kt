package com.w2sv.wifiwidget.ui.designsystem

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.w2sv.wifiwidget.ui.util.WifiWidgetPreview

@Preview(name = "Color swatches")
@Preview(name = "Color swatches · dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun ColorSwatchShapePreview() {
    WifiWidgetPreview {
        Surface {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                LabeledColorSwatch(label = "Unselected") {
                    ColorSwatch(brush = SolidColor(Color(0xFF8872AC)))
                }
                LabeledColorSwatch(label = "Selected") {
                    ColorSwatch(
                        brush = Brush.linearGradient(listOf(Color(0xFF2D5C82), Color(0xFFEAAC9A), Color(0xFFFFEFBB))),
                        selected = true
                    )
                }
            }
        }
    }
}

internal object ColorSwatchTokens {
    val selectionBadgeOverhang = 2.dp
}

@Composable
internal fun ColorSwatch(
    brush: Brush,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    badgeOutlineColor: Color = MaterialTheme.colorScheme.surface,
    selected: Boolean = false
) {
    val shape = MaterialShapes.Square.toShape()
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 3.dp else 1.dp,
        animationSpec = tween(200),
        label = "ColorSwatchBorderWidth"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(200),
        label = "ColorSwatchBorderColor"
    )

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .border(borderWidth, borderColor, shape)
                .padding(borderWidth + 2.dp)
                .background(brush, shape)
        )

        CapturedAnimatedVisibility(
            visible = selected,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = ColorSwatchTokens.selectionBadgeOverhang, y = ColorSwatchTokens.selectionBadgeOverhang),
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = tween(180)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.7f, animationSpec = tween(120))
        ) {
            SelectionBadge(
                outlineColor = badgeOutlineColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SelectionBadge(outlineColor: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .border(1.5.dp, outlineColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(10.dp)
        )
    }
}

@Composable
internal fun LabeledColorSwatch(
    label: String,
    modifier: Modifier = Modifier,
    swatch: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        swatch()
    }
}
