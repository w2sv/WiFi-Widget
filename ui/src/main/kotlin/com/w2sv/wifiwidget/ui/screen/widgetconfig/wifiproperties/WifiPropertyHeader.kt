package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemElevation
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.w2sv.composed.animation.shakenBy
import com.w2sv.core.resources.R
import com.w2sv.wifiwidget.ui.designsystem.SegmentedListItemTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.CheckableConfigHeader
import com.w2sv.wifiwidget.ui.designsystem.configlist.CheckableHeaderActions
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItem
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.rememberConfigItemShakeController
import com.w2sv.wifiwidget.ui.designsystem.configlist.rememberShakeAction
import com.w2sv.wifiwidget.ui.util.orAlphaDecreasedIf

@Composable
internal fun WifiPropertyHeader(
    item: ConfigItem,
    shapes: ListItemShapes,
    expanded: Boolean,
    isDragging: Boolean,
    interactionSource: MutableInteractionSource?,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    onToggleExpansion: (() -> Unit)? = null
) {
    val label = stringResource(item.property.labelRes)
    val shakeController = rememberConfigItemShakeController()
    val onRejectedChange = shakeController.rememberShakeAction()
    val expandable = onToggleExpansion != null
    val headerModifier = modifier
        .fillMaxWidth()
        .shakenBy(shakeController)
        .testTag("wifi_property_${item.property.labelRes}")
    val elevation = ListItemDefaults.elevation(
        elevation = if (!expandable && isDragging) {
            ConfigListTokens.Segmented.draggedElevation
        } else {
            SegmentedListItemTokens.defaultElevation
        },
        draggedElevation = ConfigListTokens.Segmented.draggedElevation
    )
    val labelContent: @Composable () -> Unit = {
        WifiPropertyLabel(label, item.isChecked, expandable, expanded, modifier = dragHandleModifier)
    }

    if (onToggleExpansion == null) {
        CheckableConfigHeader(
            item = item,
            shapes = shapes,
            contentPadding = ConfigListTokens.Segmented.contentPadding,
            elevation = elevation,
            onRejectedChange = onRejectedChange,
            modifier = headerModifier,
            content = labelContent
        )
    } else {
        ExpandablePropertyHeader(
            shapes = shapes,
            elevation = elevation,
            enabled = item.isChecked,
            interactionSource = interactionSource,
            trailingContent = { CheckableHeaderActions(item, onRejectedChange) },
            modifier = headerModifier.expansionSemantics(label, expanded),
            // A direct invocation of the semantics click action can still reach this callback when disabled.
            onClick = { if (item.isChecked && !isDragging) onToggleExpansion() },
            content = labelContent
        )
    }
}

@Composable
private fun Modifier.expansionSemantics(label: String, expanded: Boolean): Modifier {
    val actionDescription = stringResource(if (expanded) R.string.collapse_settings_cd else R.string.expand_settings_cd, label)
    return semantics {
        contentDescription = actionDescription
        role = Role.Button
    }
}

@Composable
private fun ExpandablePropertyHeader(
    shapes: ListItemShapes,
    elevation: ListItemElevation,
    enabled: Boolean,
    interactionSource: MutableInteractionSource?,
    onClick: () -> Unit,
    trailingContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = SegmentedListItemTokens.colors()
    CompositionLocalProvider(LocalRippleConfiguration provides ExpandableHeaderRippleConfiguration) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            verticalAlignment = Alignment.CenterVertically,
            colors = colors.copy(disabledContainerColor = colors.containerColor, draggedContainerColor = colors.containerColor),
            elevation = elevation,
            contentPadding = ConfigListTokens.Segmented.contentPadding,
            trailingContent = trailingContent,
            interactionSource = interactionSource,
            content = content
        )
    }
}

// SegmentedListItem owns its ripple and does not expose the per-interaction indication flags.
@Suppress("DEPRECATION")
private val ExpandableHeaderRippleConfiguration = RippleDefaults.RippleAlpha.run {
    RippleConfiguration(
        rippleAlpha = RippleAlpha(
            draggedAlpha = 0f,
            focusedAlpha = focusedAlpha,
            hoveredAlpha = hoveredAlpha,
            pressedAlpha = pressedAlpha
        )
    )
}

@Composable
private fun WifiPropertyLabel(
    label: String,
    enabled: Boolean,
    expandable: Boolean,
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    // The label and chevron share a drag handle within the native headline slot.
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = ConfigListTokens.headerControlSize),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(ConfigListTokens.headerControlSize), contentAlignment = Alignment.Center) {
            if (expandable) {
                ExpansionChevron(expanded, enabled)
            }
        }
        Text(text = label, color = MaterialTheme.colorScheme.onBackground.orAlphaDecreasedIf(!enabled))
    }
}

@Composable
private fun ExpansionChevron(expanded: Boolean, enabled: Boolean) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Expand settings chevron"
    )
    Icon(
        imageVector = Icons.Default.KeyboardArrowDown,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.orAlphaDecreasedIf(!enabled),
        modifier = Modifier.size(20.dp).rotate(rotation)
    )
}
