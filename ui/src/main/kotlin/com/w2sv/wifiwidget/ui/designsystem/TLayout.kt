package com.w2sv.wifiwidget.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstrainScope
import androidx.constraintlayout.compose.ConstrainedLayoutReference
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.constraintlayout.compose.ConstraintLayoutBaseScope.HorizontalAnchor
import androidx.constraintlayout.compose.ConstraintLayoutBaseScope.VerticalAnchor
import androidx.constraintlayout.compose.ConstraintLayoutScope
import androidx.constraintlayout.compose.Dimension
import com.w2sv.composed.ui.thenIf
import com.w2sv.core.resources.R
import com.w2sv.wifiwidget.ui.designsystem.theme.WifiWidgetTheme
import com.w2sv.wifiwidget.ui.designsystem.theme.explanation
import com.w2sv.wifiwidget.ui.util.BoxScopeComposable

/**
 * Spacing between a slot's edges and their respective constraint anchors.
 * Unlike padding, margins affect the slot's bounds and thus the positioning
 * of other slots anchored to it.
 */
@Immutable
data class Margins(val start: Dp = 0.dp, val top: Dp = 0.dp, val end: Dp = 0.dp, val bottom: Dp = 0.dp)

@DslMarker
private annotation class TLayoutDsl

data class SlotAnchors(
    val start: VerticalAnchor? = null,
    val end: VerticalAnchor? = null,
    val top: HorizontalAnchor? = null,
    val bottom: HorizontalAnchor? = null
)

/**
 * Exposes the available layout references and the default anchors of the
 * slot being configured, allowing individual constraints to be overridden.
 */
@TLayoutDsl
class TLayoutAnchorScope internal constructor(
    val parent: ConstrainedLayoutReference,
    val leading: ConstrainedLayoutReference?,
    val central: ConstrainedLayoutReference,
    val trailing: ConstrainedLayoutReference?,
    val below: ConstrainedLayoutReference?,
    val topRowBottom: HorizontalAnchor,
    val defaults: SlotAnchors
)

internal data class TLayoutSlot(
    val modifier: Modifier,
    val margins: Margins,
    val anchors: TLayoutAnchorScope.() -> SlotAnchors,
    val content: BoxScopeComposable
)

@TLayoutDsl
class TLayoutScope internal constructor() {

    internal var leadingSlot: TLayoutSlot? = null
        private set

    internal var centralSlot: TLayoutSlot? = null
        private set

    internal var trailingSlot: TLayoutSlot? = null
        private set

    internal var belowSlot: TLayoutSlot? = null
        private set

    fun leading(
        modifier: Modifier = Modifier,
        margins: Margins = Margins(),
        anchors: TLayoutAnchorScope.() -> SlotAnchors = { defaults },
        content: BoxScopeComposable
    ) {
        check(leadingSlot == null) { "Leading slot already declared" }
        leadingSlot = TLayoutSlot(modifier, margins, anchors, content)
    }

    fun central(
        modifier: Modifier = Modifier,
        margins: Margins = Margins(),
        anchors: TLayoutAnchorScope.() -> SlotAnchors = { defaults },
        content: BoxScopeComposable
    ) {
        check(centralSlot == null) { "Central slot already declared" }
        centralSlot = TLayoutSlot(modifier, margins, anchors, content)
    }

    fun trailing(
        modifier: Modifier = Modifier,
        margins: Margins = Margins(),
        anchors: TLayoutAnchorScope.() -> SlotAnchors = { defaults },
        content: BoxScopeComposable
    ) {
        check(trailingSlot == null) { "Trailing slot already declared" }
        trailingSlot = TLayoutSlot(modifier, margins, anchors, content)
    }

    fun below(
        modifier: Modifier = Modifier,
        margins: Margins = Margins(),
        anchors: TLayoutAnchorScope.() -> SlotAnchors = { defaults },
        content: BoxScopeComposable
    ) {
        check(belowSlot == null) { "Below slot already declared" }
        belowSlot = TLayoutSlot(modifier, margins, anchors, content)
    }
}

/**
 * Arranges a mandatory central slot alongside optional leading, trailing
 * and below slots. Each slot can override its default anchoring.
 */
@Composable
fun TLayout(modifier: Modifier = Modifier, content: TLayoutScope.() -> Unit) {
    val slots = TLayoutScope().apply(content)

    val centralSlot = requireNotNull(slots.centralSlot) { "TLayout requires a central slot" }
    val leadingSlot = slots.leadingSlot
    val trailingSlot = slots.trailingSlot
    val belowSlot = slots.belowSlot

    ConstraintLayout(modifier = modifier) {
        val refs = createTLayoutRefs(slots)

        // leading
        if (leadingSlot != null && refs.leading != null) {
            LayoutSlot(
                reference = refs.leading,
                slot = leadingSlot,
                anchorScope = {
                    refs.anchorScope(
                        parent = parent,
                        defaults = SlotAnchors(
                            start = parent.start,
                            top = parent.top,
                            bottom = refs.topRowBottom
                        )
                    )
                }
            )
        }

        // central
        LayoutSlot(
            reference = refs.central,
            slot = centralSlot,
            fillWidth = true,
            anchorScope = {
                refs.anchorScope(
                    parent = parent,
                    defaults = SlotAnchors(
                        start = refs.leading?.end ?: parent.start,
                        end = refs.trailing?.start ?: parent.end,
                        top = parent.top,
                        bottom = refs.topRowBottom
                    )
                )
            }
        )

        // trailing
        if (trailingSlot != null && refs.trailing != null) {
            LayoutSlot(
                reference = refs.trailing,
                slot = trailingSlot,
                anchorScope = {
                    refs.anchorScope(
                        parent = parent,
                        defaults = SlotAnchors(
                            start = refs.central.end,
                            end = parent.end,
                            top = parent.top,
                            bottom = refs.topRowBottom
                        )
                    )
                }
            )
        }

        // below
        if (belowSlot != null && refs.below != null) {
            LayoutSlot(
                reference = refs.below,
                slot = belowSlot,
                fillWidth = true,
                anchorScope = {
                    refs.anchorScope(
                        parent = parent,
                        defaults = SlotAnchors(
                            start = refs.central.start,
                            end = refs.central.end,
                            top = refs.central.bottom,
                            bottom = parent.bottom
                        )
                    )
                }
            )
        }
    }
}

private data class TLayoutRefs(
    val leading: ConstrainedLayoutReference?,
    val central: ConstrainedLayoutReference,
    val trailing: ConstrainedLayoutReference?,
    val below: ConstrainedLayoutReference?,
    val topRowBottom: HorizontalAnchor
) {
    fun anchorScope(parent: ConstrainedLayoutReference, defaults: SlotAnchors) =
        TLayoutAnchorScope(
            parent = parent,
            leading = leading,
            central = central,
            trailing = trailing,
            below = below,
            topRowBottom = topRowBottom,
            defaults = defaults
        )
}

private fun ConstraintLayoutScope.createTLayoutRefs(slots: TLayoutScope): TLayoutRefs {
    val (leading, central, trailing, below) = createRefs()

    val leadingRef = leading.takeIf { slots.leadingSlot != null }
    val trailingRef = trailing.takeIf { slots.trailingSlot != null }
    val belowRef = below.takeIf { slots.belowSlot != null }

    return TLayoutRefs(
        leading = leadingRef,
        central = central,
        trailing = trailingRef,
        below = belowRef,
        topRowBottom = createBottomBarrier(
            *listOfNotNull(leadingRef, central, trailingRef).toTypedArray()
        )
    )
}

@Composable
private fun ConstraintLayoutScope.LayoutSlot(
    reference: ConstrainedLayoutReference,
    slot: TLayoutSlot,
    fillWidth: Boolean = false,
    anchorScope: ConstrainScope.() -> TLayoutAnchorScope
) {
    Box(
        modifier = Modifier
            .constrainAs(reference) {
                val anchors = slot.anchors(anchorScope())

                linkTo(anchors, slot.margins)

                // Filling the available width requires both horizontal
                // positioning constraints to be present.
                if (fillWidth && anchors.start != null && anchors.end != null) {
                    width = Dimension.fillToConstraints
                }
            }
            .then(slot.modifier),
        content = slot.content
    )
}

private fun ConstrainScope.linkTo(anchors: SlotAnchors, margins: Margins) {
    anchors.start?.let { start.linkTo(it, margin = margins.start) }
    anchors.end?.let { end.linkTo(it, margin = margins.end) }
    anchors.top?.let { top.linkTo(it, margin = margins.top) }
    anchors.bottom?.let { bottom.linkTo(it, margin = margins.bottom) }
}

@Preview
@Composable
private fun Complete() {
    TLayoutPreview()
}

@Preview
@Composable
private fun BelowEndAnchoredToParent() {
    TLayoutPreview(
        belowAnchors = { defaults.copy(end = parent.end) },
        highlightBelow = true
    )
}

@Preview
@Composable
private fun WithoutTrailing() {
    TLayoutPreview(showTrailing = false)
}

@Preview
@Composable
private fun WithoutLeading() {
    TLayoutPreview(showLeading = false)
}

@Preview
@Composable
private fun WithoutLeadingAndBelow() {
    TLayoutPreview(
        showLeading = false,
        showBelow = false
    )
}

@Composable
private fun TLayoutPreview(
    showLeading: Boolean = true,
    showTrailing: Boolean = true,
    showBelow: Boolean = true,
    highlightBelow: Boolean = false,
    belowAnchors: TLayoutAnchorScope.() -> SlotAnchors = { defaults }
) {
    WifiWidgetTheme {
        Surface {
            TLayout(modifier = Modifier.fillMaxWidth()) {
                if (showLeading) {
                    leading {
                        Icon(
                            painterResource(R.drawable.ic_palette_24),
                            contentDescription = null
                        )
                    }
                }

                central {
                    Text(
                        text = stringResource(R.string.dynamic_colors),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (showTrailing) {
                    trailing {
                        Switch(
                            checked = true,
                            onCheckedChange = {}
                        )
                    }
                }

                if (showBelow) {
                    below(anchors = belowAnchors) {
                        Text(
                            text = stringResource(
                                R.string.use_colors_derived_from_your_wallpaper
                            ),
                            style = MaterialTheme.typography.explanation,
                            modifier = Modifier.thenIf(highlightBelow) {
                                this
                                    .fillMaxWidth()
                                    .background(Color.Red)
                            }
                        )
                    }
                }
            }
        }
    }
}
