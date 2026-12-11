package com.w2sv.wifiwidget.ui.designsystem

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.w2sv.composed.ui.thenIf
import com.w2sv.core.resources.R
import com.w2sv.domain.preferences.Theme

@Preview
@Composable
private fun ThemeSelectionRowPrev() {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            ThemeSelectionRow(Theme.Default, {}, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ThemeSelectionRow(
    selected: Theme,
    onSelect: (Theme) -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 44.dp,
    badgeOutlineColor: Color = MaterialTheme.colorScheme.surface,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Center,
    equalWidthIndicators: Boolean = false
) {
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = if (equalWidthIndicators) Alignment.Bottom else Alignment.CenterVertically
    ) {
        ThemeOptions.forEach { option ->
            val isSelected = option.theme == selected
            ThemeIndicator(
                option = option,
                isSelected = isSelected,
                onClick = { if (!isSelected) onSelect(option.theme) },
                buttonSize = buttonSize,
                badgeOutlineColor = badgeOutlineColor,
                modifier = Modifier.thenIf(equalWidthIndicators) { weight(1f) }
            )
        }
    }
}

private val ThemeOptions =
    listOf(
        ThemeOption(
            theme = Theme.Light,
            labelRes = R.string.light,
            brush = SolidColor(Color.White)
        ),
        ThemeOption(
            theme = Theme.Default,
            labelRes = R.string.default_,
            brush = Brush.linearGradient(
                0.5f to Color.White,
                0.5f to Color.Black
            )
        ),
        ThemeOption(
            theme = Theme.Dark,
            labelRes = R.string.dark,
            brush = SolidColor(Color.Black)
        )
    )

@Immutable
private data class ThemeOption(val theme: Theme, @StringRes val labelRes: Int, val brush: Brush)

@Composable
private fun ThemeIndicator(
    option: ThemeOption,
    isSelected: Boolean,
    buttonSize: Dp,
    badgeOutlineColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeOverhang = ColorSwatchTokens.selectionBadgeOverhang
    LabeledColorSwatch(
        label = stringResource(option.labelRes),
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            // Keep the swatch's overhanging selection badge inside the clip.
            .padding(start = badgeOverhang, end = badgeOverhang, bottom = badgeOverhang)
    ) {
        ColorSwatch(
            brush = option.brush,
            size = buttonSize,
            badgeOutlineColor = badgeOutlineColor,
            selected = isSelected
        )
    }
}
