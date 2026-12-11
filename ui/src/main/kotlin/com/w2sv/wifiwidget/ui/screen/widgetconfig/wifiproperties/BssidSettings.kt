package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.kotlinutils.makeIf
import com.w2sv.wifiwidget.ui.designsystem.Margins
import com.w2sv.wifiwidget.ui.designsystem.NestedSettingsTokens
import com.w2sv.wifiwidget.ui.designsystem.TLayout
import com.w2sv.wifiwidget.ui.designsystem.configlist.ExpandableListState
import com.w2sv.wifiwidget.ui.designsystem.nestedContentBackground
import com.w2sv.wifiwidget.ui.util.PreviewOf

@Preview
@Composable
private fun ExpandedBssidRowPreview(@PreviewParameter(BssidRowPreviewProvider::class) example: BssidRowPreview) {
    val config = WidgetConfig.default
        .withUpdatedPropertyEnablement(WifiProperty.BSSID, true)
        .copy(accessPointNames = example.names)

    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        Surface(modifier = Modifier.width(example.width)) {
            WifiPropertyConfigRow(
                property = WifiProperty.BSSID,
                config = config,
                updateConfig = {},
                showDialog = {},
                accessPointConnection = example.connection,
                openAccessPointSheet = {},
                index = config.supportedProperties.indexOf(WifiProperty.BSSID),
                isDragging = false,
                expansionState = remember { ExpandableListState(initialExpanded = true, allowCollapsing = true) },
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

private val BssidContentPadding = 12.dp
private val TileVerticalPadding = 8.dp
private val TileTextSpacing = 2.dp

private val ApNameTextStyle
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.typography.labelLarge

private val BssidTextStyle
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.typography.bodySmall

private const val AP_NAME_MAX_LINES = 2

private val TileHeight
    @Composable
    @ReadOnlyComposable
    get() = with(LocalDensity.current) {
        ApNameTextStyle.lineHeight.toDp() * AP_NAME_MAX_LINES + BssidTextStyle.lineHeight.toDp()
    } + TileVerticalPadding * 2 + TileTextSpacing

private val TileWidth = 144.dp

@Composable
internal fun BssidSettings(
    names: AccessPointNames,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit
) {
    val currentAccessPoint = accessPointConnection as? AccessPointConnection.Identified
    val nameableAccessPoint = currentAccessPoint?.takeUnless { it.bssid in names.entries }
    val namesTransition = updateTransition(names, label = "Access point names")
    val isEmpty = names.entries.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = NestedSettingsTokens.bottomMargin)
            .nestedContentBackground()
    ) {
        // Enable smooth bounds interpolation when the below slot's content
        // and vertical anchoring change simultaneously.
        LookaheadScope {
            TLayout(modifier = Modifier.fillMaxWidth()) {
                central(margins = Margins(start = BssidContentPadding)) {
                    Text(
                        text = stringResource(R.string.access_point_names),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                trailing {
                    namesTransition.AnimatedContent(
                        contentKey = { it.entries.isEmpty() },
                        modifier = Modifier.padding(end = 4.dp),
                        transitionSpec = { fadeThroughWithoutDelay() }
                    ) { displayedNames ->
                        TextButton(onClick = { openAccessPointSheet(AccessPointSheetPage.Overview) }) {
                            Text(
                                stringResource(
                                    if (displayedNames.entries.isEmpty()) {
                                        R.string.add
                                    } else {
                                        R.string.manage_access_point_names_short
                                    }
                                )
                            )
                        }
                    }
                }

                below(
                    modifier = Modifier.animateBounds(lookaheadScope = this@LookaheadScope),
                    // Keep horizontal bounds fixed across states to prevent the hint from
                    // reflowing and the tile row from shifting horizontally mid-transition.
                    anchors = {
                        defaults.copy(
                            start = parent.start,
                            end = parent.end,
                            top = if (isEmpty) central.bottom else topRowBottom
                        )
                    }
                ) {
                    namesTransition.AnimatedContent(
                        contentKey = { it.entries.isEmpty() },
                        modifier = Modifier.fillMaxWidth(),
                        // Retain the size transform so the slot contracts during the fade-out
                        // rather than after it. Omit scaling to reduce simultaneous spatial motion.
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) }
                    ) { displayedNames ->
                        if (displayedNames.entries.isEmpty()) {
                            Text(
                                text = stringResource(R.string.access_point_names_empty_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                // Reserve space for the trailing button without tying the hint's
                                // width to its animated bounds.
                                modifier = Modifier.padding(start = BssidContentPadding, end = 52.dp)
                            )
                        } else {
                            AccessPointTileRow(
                                names = displayedNames,
                                currentBssid = currentAccessPoint?.bssid,
                                enabled = !isEmpty,
                                edit = { openAccessPointSheet(AccessPointSheetPage.Editor(it, currentAccessPoint)) }
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 6.dp)
        ) {
            CapturedAnimatedVisibility(
                visible = nameableAccessPoint != null,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut(tween(90)) + shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                nameableAccessPoint?.let { accessPoint ->
                    TextButton(
                        onClick = {
                            openAccessPointSheet(
                                AccessPointSheetPage.Editor(
                                    bssid = accessPoint.bssid,
                                    currentAccessPoint = accessPoint,
                                    fromCurrentAccessPoint = true
                                )
                            )
                        }
                    ) {
                        Text(stringResource(R.string.name_current_access_point))
                    }
                }
            }
        }
    }
}

/**
 * Retains AnimatedContent's default fade and scale transitions but removes
 * the enter delay to avoid a perceptible gap between outgoing and incoming content.
 */
private fun fadeThroughWithoutDelay(): ContentTransform =
    (
        fadeIn(tween(220)) +
            scaleIn(tween(220), initialScale = 0.92f)
        ) togetherWith fadeOut(tween(90))

@Composable
private fun AccessPointTileRow(
    names: AccessPointNames,
    currentBssid: Bssid?,
    enabled: Boolean,
    edit: (Bssid) -> Unit
) {
    val entries = remember(names, currentBssid) { names.sortedEntries(currentBssid) }
    val state = rememberStartAnchoredLazyListState(entries.first().key)

    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = BssidContentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(entries, key = { it.key }) { (bssid, entry) ->
            AccessPointTile(
                name = entry.name,
                bssid = bssid,
                isCurrent = bssid == currentBssid,
                enabled = enabled,
                onClick = { edit(bssid) },
                modifier = Modifier
                    .width(TileWidth)
                    .heightIn(min = TileHeight)
                    .animateItem()
            )
        }
    }
}

@Composable
private fun AccessPointTile(
    name: String,
    bssid: Bssid,
    isCurrent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentDescription = makeIf(isCurrent) { stringResource(R.string.current_access_point_cd) }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.semantics {
            role = Role.Button
            currentDescription?.let { stateDescription = it }
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = TileVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(TileTextSpacing)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isCurrent) {
                    CurrentAccessPointIndicator(lineHeight = ApNameTextStyle.lineHeight)
                }

                Text(
                    text = name,
                    style = ApNameTextStyle,
                    maxLines = AP_NAME_MAX_LINES,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = bssid.value,
                style = BssidTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
        }
    }
}

/**
 * Keeps the row anchored at the start when its first item changes, ensuring a newly
 * prioritized current access point remains visible instead of preserving the previous
 * first item's position. Does not interfere with active scrolling or other positions.
 */
@Composable
private fun <K> rememberStartAnchoredLazyListState(firstItemKey: K): LazyListState {
    val state = rememberLazyListState()
    var previousFirstItemKey by remember { mutableStateOf(firstItemKey) }

    SideEffect {
        if (previousFirstItemKey != firstItemKey) {
            // Override key-based scroll preservation only when resting at the start.
            if (state.firstVisibleItemIndex == 0 &&
                state.firstVisibleItemScrollOffset == 0 &&
                !state.isScrollInProgress
            ) {
                state.requestScrollToItem(0)
            }
            previousFirstItemKey = firstItemKey
        }
    }

    return state
}
