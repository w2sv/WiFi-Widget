package com.w2sv.wifiwidget.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun <T> SingleChoiceConnectedButtonGroup(
    options: List<T>,
    selectedOption: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToggleButtonDefaults.colors(
        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            .compositeOver(MaterialTheme.colorScheme.surfaceContainerHighest)
    )
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selectedOption
            val selectOption = { if (!isSelected) onSelect(option) }
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = isSelected,
                        onCheckedChange = { selectOption() },
                        colors = colors,
                        shapes = connectedButtonShapes(index, options.lastIndex),
                        // ToggleButton already exposes its checked state.
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(text = label(option), textAlign = TextAlign.Center)
                    }
                },
                menuContent = { menu ->
                    DropdownMenuItem(
                        text = { Text(label(option)) },
                        onClick = {
                            selectOption()
                            menu.dismiss()
                        },
                        modifier = Modifier.semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        }
                    )
                }
            )
        }
    }
}

/**
 * Returns position-appropriate shapes for a connected button group,
 * including the standalone button case not covered by [ButtonGroupDefaults].
 */
@Composable
private fun connectedButtonShapes(index: Int, lastIndex: Int): ToggleButtonShapes =
    when {
        lastIndex == 0 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        index == lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
    }
