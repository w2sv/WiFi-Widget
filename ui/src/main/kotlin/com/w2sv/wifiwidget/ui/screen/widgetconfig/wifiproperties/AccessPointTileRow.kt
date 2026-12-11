package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.kotlinutils.makeIf
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens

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

/** Displays a non-empty collection of saved names. The first tile anchors the scroll position. */
@Composable
internal fun AccessPointTileRow(
    names: AccessPointNames,
    currentBssid: Bssid?,
    enabled: Boolean,
    edit: (Bssid) -> Unit
) {
    require(names.entries.isNotEmpty()) { "AccessPointTileRow requires at least one saved name" }
    val entries = remember(names, currentBssid) { names.sortedEntries(currentBssid) }
    val state = rememberStartAnchoredLazyListState(entries.first().key)

    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = WifiPropertySettingsTokens.contentStartPadding,
            end = ConfigListTokens.checkRowEndPadding + 12.dp
        ),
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
            role = Button
            currentDescription?.let { stateDescription = it }
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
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
