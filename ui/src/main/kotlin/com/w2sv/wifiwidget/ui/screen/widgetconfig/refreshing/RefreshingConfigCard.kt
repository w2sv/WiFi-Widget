package com.w2sv.wifiwidget.ui.screen.widgetconfig.refreshing

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.w2sv.common.time.minutes
import com.w2sv.core.resources.R
import com.w2sv.domain.widget.WidgetRefreshing
import com.w2sv.wifiwidget.ui.designsystem.IconHeadline
import com.w2sv.wifiwidget.ui.designsystem.IconHeadlineTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.CheckableConfigHeader
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigItem
import com.w2sv.wifiwidget.ui.designsystem.configlist.ConfigListTokens
import com.w2sv.wifiwidget.ui.designsystem.configlist.ExpandableSubSettingsSurface
import com.w2sv.wifiwidget.ui.designsystem.configlist.expandedHeaderShape
import com.w2sv.wifiwidget.ui.designsystem.configlist.interpolateTowards
import com.w2sv.wifiwidget.ui.designsystem.configlist.rememberHeaderExpansionProgress
import com.w2sv.wifiwidget.ui.designsystem.configlist.segmentedCorners
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigDialog
import com.w2sv.wifiwidget.ui.screen.widgetconfig.WidgetConfigListDimens
import com.w2sv.wifiwidget.ui.util.PreviewOf
import com.w2sv.wifiwidget.ui.util.orAlphaDecreasedIf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@Preview(name = "Refreshing · light", widthDp = 360)
@Preview(name = "Refreshing · narrow, large type", widthDp = 320, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun RefreshingConfigPreview() {
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        Surface {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(WidgetConfigListDimens.sectionSpacing)
            ) {
                RefreshingConfigCard(refreshing = WidgetRefreshing(interval = 75.minutes), updateRefreshing = {}, showDialog = {})
                RefreshingConfigCard(refreshing = WidgetRefreshing(refreshPeriodically = false), updateRefreshing = {}, showDialog = {})
            }
        }
    }
}

@Composable
internal fun RefreshingConfigCard(
    refreshing: WidgetRefreshing,
    updateRefreshing: (WidgetRefreshing.() -> WidgetRefreshing) -> Unit,
    showDialog: (WidgetConfigDialog) -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = updateTransition(refreshing.refreshPeriodically, label = "Refresh interval")
    val expansionProgress = transition.rememberHeaderExpansionProgress()
    Column(modifier = modifier.fillMaxWidth()) {
        IconHeadline(
            iconRes = R.drawable.ic_refresh_24,
            stringRes = R.string.refreshing,
            modifier = Modifier.padding(bottom = IconHeadlineTokens.bottomSpacing)
        )
        RefreshingHeader(refreshingHeaderConfig(refreshing, updateRefreshing, showDialog), expansionProgress)
        ExpandableSubSettingsSurface(transition = transition, expansionProgress = expansionProgress) {
            RefreshIntervalSubSettings(
                interval = refreshing.interval,
                onEdit = { showDialog(WidgetConfigDialog.RefreshIntervalPicker(refreshing.interval)) }
            )
        }
    }
}

@Composable
private fun RefreshingHeader(item: ConfigItem, expansionProgress: () -> Float) {
    val label = stringResource(item.property.labelRes)
    val collapsed = ListItemDefaults.segmentedShapes(index = 0, count = 1)
    val expanded = expandedHeaderShape(index = 0, count = 1)
    val shapes = remember(collapsed, expanded, expansionProgress) {
        collapsed.copy(shape = collapsed.shape.segmentedCorners().interpolateTowards(expanded, expansionProgress))
    }
    CheckableConfigHeader(
        item = item,
        shapes = shapes,
        contentPadding = PaddingValues(start = ConfigListTokens.startPaddingIfNoToggleButton, end = ConfigListTokens.checkRowEndPadding)
    ) {
        Text(text = label, color = MaterialTheme.colorScheme.onBackground.orAlphaDecreasedIf(!item.isChecked))
    }
}

private fun refreshingHeaderConfig(
    refreshing: WidgetRefreshing,
    updateRefreshing: (WidgetRefreshing.() -> WidgetRefreshing) -> Unit,
    showDialog: (WidgetConfigDialog) -> Unit
): ConfigItem =
    ConfigItem(
        property = WidgetRefreshingParameter.RefreshPeriodically,
        isChecked = refreshing.refreshPeriodically,
        trySetChecked = {
            updateRefreshing { copy(refreshPeriodically = it) }
            true
        },
        showInfoDialog = {
            showDialog(
                WidgetConfigDialog.Info(
                    titleRes = WidgetRefreshingParameter.RefreshPeriodically.labelRes,
                    descriptionRes = R.string.refresh_periodically_info
                )
            )
        }
    )

@Composable
private fun RefreshIntervalSubSettings(interval: Duration, onEdit: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(WidgetRefreshingParameter.Interval.labelRes),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(text = interval.toCompactDurationString())
        IconButton(
            onClick = onEdit,
            modifier = Modifier.padding(start = 8.dp).size(ConfigListTokens.headerControlSize)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_edit_24),
                contentDescription = stringResource(R.string.open_the_refresh_interval_configuration_dialog),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun Duration.toCompactDurationString(): String =
    when {
        inWholeHours == 0L -> "${minutes}m"
        minutes == 0 -> "${inWholeHours}h"
        else -> "${inWholeHours}h ${minutes}m"
    }
