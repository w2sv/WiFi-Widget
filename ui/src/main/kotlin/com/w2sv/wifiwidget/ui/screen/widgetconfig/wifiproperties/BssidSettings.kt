package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.Margins
import com.w2sv.wifiwidget.ui.designsystem.TLayout
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens
import com.w2sv.wifiwidget.ui.util.WifiWidgetPreview

@Preview
@Preview(uiMode = UI_MODE_NIGHT_YES, fontScale = 1.25f)
@Composable
private fun ExpandedBssidItemPreview(@PreviewParameter(BssidRowPreviewProvider::class) example: BssidRowPreview) {
    val config = WidgetConfig.default
        .withUpdatedPropertyEnablement(WifiProperty.BSSID, true)
        .copy(accessPointNames = example.names)

    WifiWidgetPreview {
        Surface(modifier = Modifier.width(example.width)) {
            WifiPropertyConfigItem(
                state = rememberWifiPropertyConfigPresentationState(
                    property = WifiProperty.BSSID,
                    config = config,
                    updateConfig = {},
                    showDialog = {},
                    accessPointConnection = example.connection,
                    openAccessPointSheet = {},
                    index = config.supportedProperties.indexOf(WifiProperty.BSSID),
                    isDragging = false,
                    initiallyExpanded = true
                ),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/** Keeps the empty hint clear of the trailing action as the button changes width. */
private val ReservedTrailingActionWidth = 52.dp

/** Aligns the current access point action's label with the other settings text. */
private val TextButtonStartContentInset = 12.dp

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

    // The title and hint are inset while the tile viewport spans the settings surface.
    Column(modifier = Modifier.fillMaxWidth()) {
        // Enable smooth bounds interpolation when the below slot's content
        // and vertical anchoring change simultaneously.
        LookaheadScope {
            TLayout(modifier = Modifier.fillMaxWidth()) {
                central(margins = Margins(start = WifiPropertySettingsTokens.contentStartPadding)) {
                    Text(
                        text = stringResource(R.string.access_point_names),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                trailing {
                    AccessPointNamesAction(namesTransition) { openAccessPointSheet(AccessPointSheetPage.Overview) }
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
                    AccessPointNamesContent(namesTransition, currentAccessPoint, tilesEnabled = !isEmpty, openAccessPointSheet)
                }
            }
        }

        NameCurrentAccessPointAction(nameableAccessPoint, openAccessPointSheet)
    }
}

@Composable
private fun AccessPointNamesAction(transition: Transition<AccessPointNames>, onClick: () -> Unit) {
    transition.AnimatedContent(
        contentKey = { it.entries.isEmpty() },
        modifier = Modifier.padding(end = ConfigListTokens.checkRowEndPadding),
        transitionSpec = { fadeThroughWithoutDelay() }
    ) { displayedNames ->
        TextButton(onClick = onClick) {
            Text(stringResource(if (displayedNames.entries.isEmpty()) R.string.add else R.string.manage_access_point_names_short))
        }
    }
}

@Composable
private fun AccessPointNamesContent(
    transition: Transition<AccessPointNames>,
    currentAccessPoint: AccessPointConnection.Identified?,
    tilesEnabled: Boolean,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit
) {
    transition.AnimatedContent(
        contentKey = { it.entries.isEmpty() },
        modifier = Modifier.fillMaxWidth(),
        transitionSpec = { crossfadeAccessPointNamesContent() }
    ) { displayedNames ->
        if (displayedNames.entries.isEmpty()) {
            Text(
                text = stringResource(R.string.access_point_names_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = WifiPropertySettingsTokens.contentStartPadding,
                    end = ConfigListTokens.checkRowEndPadding + ReservedTrailingActionWidth
                )
            )
        } else {
            AccessPointTileRow(
                names = displayedNames,
                currentBssid = currentAccessPoint?.bssid,
                enabled = tilesEnabled,
                edit = { openAccessPointSheet(AccessPointSheetPage.Editor(it, currentAccessPoint)) }
            )
        }
    }
}

@Composable
private fun NameCurrentAccessPointAction(
    nameableAccessPoint: AccessPointConnection.Identified?,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit
) {
    CapturedAnimatedVisibility(
        visible = nameableAccessPoint != null,
        modifier = Modifier.padding(start = WifiPropertySettingsTokens.contentStartPadding - TextButtonStartContentInset),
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

/** Fades the hint and tiles while the size transform handles the changing slot bounds. */
private fun crossfadeAccessPointNamesContent(): ContentTransform =
    fadeIn(tween(220)) togetherWith fadeOut(tween(220))

/**
 * Retains AnimatedContent's default fade and scale transitions but removes
 * the enter delay to avoid a perceptible gap between outgoing and incoming content.
 */
private fun fadeThroughWithoutDelay(): ContentTransform =
    (
        fadeIn(tween(220)) +
            scaleIn(tween(220), initialScale = 0.92f)
        ) togetherWith fadeOut(tween(90))
