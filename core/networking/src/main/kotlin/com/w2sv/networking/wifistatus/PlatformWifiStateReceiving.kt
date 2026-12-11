package com.w2sv.networking.wifistatus

import android.content.BroadcastReceiver
import android.location.LocationManager
import android.net.wifi.WifiManager
import com.w2sv.common.android.broadcastReceiver
import slimber.log.d

/**
 * Signals adapter, Wi-Fi association, and location mode changes. The broadcasts are wakeups
 * for a fresh snapshot, since their extras may be redacted or already stale.
 */
@Suppress("DEPRECATION")
internal fun wifiStatusReceiver(onChanged: () -> Unit): BroadcastReceiver =
    broadcastReceiver { _, intent ->
        when (intent.action) {
            WifiManager.NETWORK_STATE_CHANGED_ACTION, WifiManager.SUPPLICANT_STATE_CHANGED_ACTION, LocationManager.MODE_CHANGED_ACTION -> {
                onChanged()
                return@broadcastReceiver
            }
            WifiManager.WIFI_STATE_CHANGED_ACTION -> Unit
            else -> return@broadcastReceiver
        }

        val stateInt = intent.getIntExtra(
            WifiManager.EXTRA_WIFI_STATE,
            WifiManager.WIFI_STATE_UNKNOWN
        )
        val state = PlatformWifiState[stateInt]
        d { "Wi-Fi adapter state observed: $state" }

        if (state != Unknown) onChanged()
    }

/**
 * Enum representation of [WifiManager].WIFI_STATE_* values for convenient logging.
 */
internal enum class PlatformWifiState(val value: Int) {
    Disabling(WifiManager.WIFI_STATE_DISABLING),
    Disabled(WifiManager.WIFI_STATE_DISABLED),
    Enabling(WifiManager.WIFI_STATE_ENABLING),
    Enabled(WifiManager.WIFI_STATE_ENABLED),
    Unknown(WifiManager.WIFI_STATE_UNKNOWN);

    companion object {
        /**
         * Parses entry from [WifiManager].WIFI_STATE_* Int received by a broadcast receiver.
         */
        operator fun get(value: Int): PlatformWifiState =
            entries.firstOrNull { it.value == value } ?: Unknown
    }
}
