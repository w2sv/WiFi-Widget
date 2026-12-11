package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.wifiproperty.AccessPointName
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.wifiwidget.ui.util.PreviewOf

private val livingRoomBssid = Bssid("28:87:10:33:54:71")
internal val officeBssid = Bssid("28:87:10:33:54:72")
internal val guestBssid = Bssid("28:87:10:33:54:73")
private const val LONG_NAME = "Guest access point in the upstairs meeting room"

internal val unnamedAccessPoint = AccessPointConnection.Identified(Bssid("00:11:22:33:44:88"), Ssid("Home Wi-Fi"))
internal val namedAccessPoint = AccessPointConnection.Identified(livingRoomBssid, Ssid("Home Wi-Fi"))
internal val oneSavedName = AccessPointNames.Empty.with(livingRoomBssid, "Living Room", namedAccessPoint.ssid)
internal val savedNames = oneSavedName
    .with(officeBssid, "Office")
    .with(guestBssid, LONG_NAME, Ssid("Guest Wi-Fi"))

internal enum class BssidRowPreview(
    val connection: AccessPointConnection,
    val names: AccessPointNames = savedNames,
    val width: Dp = 360.dp
) {
    Empty(AccessPointConnection.Disconnected, AccessPointNames.Empty),
    EmptyWithCurrentAction(unnamedAccessPoint, AccessPointNames.Empty, width = 320.dp),
    OneName(namedAccessPoint, oneSavedName),
    OneNameNarrow(namedAccessPoint, oneSavedName, width = 320.dp),
    Named(namedAccessPoint),
    Unnamed(unnamedAccessPoint),
    Disconnected(AccessPointConnection.Disconnected),
    Unavailable(AccessPointConnection.Unidentified(Ssid("Home Wi-Fi"))),
    ManyNamesNarrow(
        AccessPointConnection.Identified(guestBssid, Ssid("Guest Wi-Fi")),
        AccessPointNames.from(
            savedNames.entries + (1..12).associate { Bssid("02:00:00:00:01:%02x".format(it)) to AccessPointName("Access point $it") }
        ),
        width = 320.dp
    )
}

internal class BssidRowPreviewProvider : PreviewParameterProvider<BssidRowPreview> {
    override val values = BssidRowPreview.entries.asSequence()

    override fun getDisplayName(index: Int) =
        BssidRowPreview.entries[index].name
}

internal enum class AccessPointOverviewPreviewState(val names: AccessPointNames, val connection: AccessPointConnection) {
    Empty(AccessPointNames.Empty, unnamedAccessPoint),
    Populated(savedNames, namedAccessPoint),
    Disconnected(savedNames, AccessPointConnection.Disconnected),
    Unavailable(savedNames, AccessPointConnection.Unidentified(Ssid("Home Wi-Fi")))
}

internal class AccessPointOverviewPreviewProvider : PreviewParameterProvider<AccessPointOverviewPreviewState> {
    override val values = AccessPointOverviewPreviewState.entries.asSequence()

    override fun getDisplayName(index: Int) =
        AccessPointOverviewPreviewState.entries[index].name
}

@Composable
internal fun AccessPointSheetPreview(content: @Composable () -> Unit) {
    PreviewOf(useDarkTheme = isSystemInDarkTheme()) {
        Surface(modifier = Modifier.width(400.dp), color = BottomSheetDefaults.ContainerColor) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BottomSheetDefaults.DragHandle()
                content()
            }
        }
    }
}
