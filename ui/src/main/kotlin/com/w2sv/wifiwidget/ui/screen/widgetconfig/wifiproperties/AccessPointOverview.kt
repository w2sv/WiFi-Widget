package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.kotlinutils.makeIf

@Preview
@Composable
private fun AccessPointOverviewPreview(
    @PreviewParameter(AccessPointOverviewPreviewProvider::class) example: AccessPointOverviewPreviewState
) {
    AccessPointSheetPreview {
        AccessPointOverview(
            names = example.names,
            connection = example.connection,
            openEditor = {},
            remove = {},
            enabled = true
        )
    }
}

// Animate overview height changes via a wrapping Box to smooth bottom sheet resizing.
// Avoid .animateItem(), as its transitions visually conflict with the sheet's height changes.
@Composable
internal fun AccessPointOverview(
    names: AccessPointNames,
    connection: AccessPointConnection,
    openEditor: (AccessPointSheetPage.Editor) -> Unit,
    remove: (Bssid) -> Unit,
    enabled: Boolean
) {
    val currentAccessPoint = connection as? AccessPointConnection.Identified
    val currentBssid = currentAccessPoint?.bssid
    val entries = remember(names, currentBssid) { names.sortedEntries(currentBssid) }

    val colorScheme = MaterialTheme.colorScheme
    val entryColors = ListItemDefaults.segmentedColors(
        containerColor = colorScheme.surfaceContainerHigh,
        contentColor = colorScheme.onSurface,
        supportingContentColor = colorScheme.onSurfaceVariant,
        disabledContainerColor = colorScheme.surfaceContainerHigh
    )
    Box(
        modifier = Modifier
            .animateContentSize(animationSpec = tween(220))
            .wrapContentHeight()
            .fillMaxWidth()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            item {
                Column(Modifier.padding(bottom = 12.dp)) {
                    Text(
                        text = stringResource(R.string.manage_access_point_names),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .semantics { heading() }
                    )
                    AccessPointOverviewActions(
                        names = names,
                        connection = connection,
                        openEditor = openEditor,
                        enabled = enabled
                    )
                }
            }
            if (entries.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.no_access_point_names),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
            itemsIndexed(entries, key = { _, entry -> entry.key }) { index, (bssid, entry) ->
                val isCurrent = bssid == currentBssid
                val currentDescription = makeIf(isCurrent) { stringResource(R.string.current_access_point_cd) }
                SegmentedListItem(
                    onClick = { openEditor(AccessPointSheetPage.Editor(bssid, currentAccessPoint)) },
                    enabled = enabled,
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = entries.size),
                    colors = entryColors,
                    supportingContent = {
                        Text(
                            text = listOfNotNull(bssid.value, entry.ssid?.value).joinToString(" · "),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingContent = {
                        IconButton(onClick = { remove(bssid) }, enabled = enabled) {
                            Icon(
                                Icons.Default.Delete,
                                stringResource(R.string.remove_access_point_name, entry.name)
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { currentDescription?.let { stateDescription = it } }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isCurrent) CurrentAccessPointIndicator(lineHeight = LocalTextStyle.current.lineHeight)
                        Text(entry.name)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessPointOverviewActions(
    names: AccessPointNames,
    connection: AccessPointConnection,
    openEditor: (AccessPointSheetPage.Editor) -> Unit,
    enabled: Boolean
) {
    val current = connection as? AccessPointConnection.Identified
    val disabledReason = when (connection) {
        is AccessPointConnection.Identified -> null
        AccessPointConnection.Disconnected -> R.string.access_point_not_connected
        is AccessPointConnection.Unidentified -> R.string.current_bssid_unavailable
    }
    val currentActionLabel = if (current != null && current.bssid in names.entries) {
        R.string.edit_current_access_point
    } else {
        R.string.name_current_access_point
    }
    val colorScheme = MaterialTheme.colorScheme
    val colors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        contentColor = colorScheme.onSurface,
        leadingContentColor = colorScheme.primary,
        disabledContainerColor = Color.Transparent,
        disabledSupportingContentColor = colorScheme.onSurfaceVariant
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ListItem(
            onClick = {
                current?.let {
                    openEditor(
                        AccessPointSheetPage.Editor(
                            bssid = it.bssid,
                            currentAccessPoint = it,
                            fromCurrentAccessPoint = true
                        )
                    )
                }
            },
            enabled = enabled && current != null,
            supportingContent = disabledReason?.let { reason -> { Text(stringResource(reason)) } },
            colors = colors,
            leadingContent = {
                Icon(
                    painterResource(R.drawable.ic_wifi_find_24),
                    contentDescription = null
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(currentActionLabel))
        }
        ListItem(
            onClick = { openEditor(AccessPointSheetPage.Editor()) },
            enabled = enabled,
            colors = colors,
            leadingContent = { Icon(Icons.Default.Add, contentDescription = null) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.add_access_point_manually))
        }
    }
}
