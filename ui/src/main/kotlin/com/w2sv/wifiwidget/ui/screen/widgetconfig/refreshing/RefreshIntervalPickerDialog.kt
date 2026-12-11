package com.w2sv.wifiwidget.ui.screen.widgetconfig.refreshing

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.w2sv.common.time.minutes
import com.w2sv.core.resources.R
import com.w2sv.wheelpicker.WheelPicker
import com.w2sv.wheelpicker.WheelPickerState
import com.w2sv.wheelpicker.rememberWheelPickerState
import com.w2sv.wifiwidget.ui.designsystem.ApplyCancelDialog
import com.w2sv.wifiwidget.ui.util.VerticalAnimatedVisibility
import com.w2sv.wifiwidget.ui.util.WifiWidgetPreview
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Preview(name = "Refresh interval picker", widthDp = 360, heightDp = 560)
@Preview(name = "Refresh interval picker · narrow, large type", widthDp = 320, heightDp = 420, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun RefreshIntervalPickerPreview() {
    WifiWidgetPreview {
        RefreshIntervalPickerDialog(interval = 75.minutes, setInterval = {}, onDismissRequest = {})
    }
}

@Preview(name = "Refresh interval below minimum", widthDp = 320, heightDp = 520, fontScale = 1.5f, uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun InvalidRefreshIntervalPickerPreview() {
    WifiWidgetPreview {
        RefreshIntervalPickerDialog(interval = 14.minutes, setInterval = {}, onDismissRequest = {})
    }
}

private val MinimumRefreshInterval = 15.minutes

@Composable
internal fun RefreshIntervalPickerDialog(
    interval: Duration,
    setInterval: (Duration) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hourPickerState = rememberWheelPickerState(itemCount = 24, startIndex = interval.inWholeHours.toInt())
    val minutePickerState = rememberWheelPickerState(itemCount = 60, startIndex = interval.minutes)
    val selectedInterval = hourPickerState.selectedIndex.hours + minutePickerState.selectedIndex.minutes
    val isSelectionValid = selectedInterval >= MinimumRefreshInterval

    ApplyCancelDialog(
        onDismiss = onDismissRequest,
        onApply = {
            setInterval(selectedInterval)
            onDismissRequest()
        },
        applyButtonEnabled = isSelectionValid && selectedInterval != interval,
        title = stringResource(R.string.refresh_interval),
        modifier = modifier
    ) {
        WheelPickerRow(hourPickerState = hourPickerState, minutePickerState = minutePickerState)
        InvalidIntervalWarning(visible = !isSelectionValid)
    }
}

/**
 * The library can publish a snap before the wheel reaches its initial or restored position.
 * Once the list is laid out, use its visible center item as the source of selection.
 */
private val WheelPickerState.selectedIndex: Int
    get() = if (layoutInfo.totalItemsCount == 0) {
        snappedIndex % itemCount
    } else {
        (firstVisibleItemIndex + unfocusedItemCountToEitherSide) % itemCount
    }

@Composable
private fun WheelPickerRow(hourPickerState: WheelPickerState, minutePickerState: WheelPickerState) {
    val itemWidth = with(LocalDensity.current) { (24.sp.toDp() * 2).coerceAtLeast(56.dp) }
    val itemSize = DpSize(itemWidth, 42.dp)
    Box(modifier = Modifier.fillMaxWidth().wrapContentWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeWheelPicker(state = hourPickerState, unitLabel = "h", itemSize = itemSize)
            TimeWheelPicker(state = minutePickerState, unitLabel = "m", itemSize = itemSize)
        }
        SelectionOutline(itemHeight = itemSize.height)
    }
}

@Composable
private fun BoxScope.SelectionOutline(itemHeight: Dp) {
    Spacer(
        modifier = Modifier
            .matchParentSize()
            .wrapContentHeight()
            .height(itemHeight)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.medium
            )
    )
}

@Composable
private fun TimeWheelPicker(
    state: WheelPickerState,
    unitLabel: String,
    itemSize: DpSize
) {
    WheelPicker(
        state = state,
        itemSize = itemSize,
        focusBoxOverlay = { modifier ->
            Box(
                modifier = modifier.fillMaxWidth().padding(end = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(text = unitLabel)
            }
        }
    ) {
        Text(text = it.toString(), modifier = Modifier.padding(end = 16.dp), maxLines = 1)
    }
}

@Composable
private fun InvalidIntervalWarning(visible: Boolean) {
    VerticalAnimatedVisibility(visible = visible) {
        Row(
            modifier = Modifier.fillMaxWidth(0.9f),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = stringResource(R.string.interval_shorter_than_15_minutes_not_possible),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
