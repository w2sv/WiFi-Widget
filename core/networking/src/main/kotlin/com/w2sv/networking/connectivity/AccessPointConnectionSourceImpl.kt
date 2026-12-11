package com.w2sv.networking.connectivity

import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.AccessPointConnectionSource
import com.w2sv.domain.networking.WifiStatusSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Resolves Android's Wi-Fi association independently of mobile or VPN default routing. Uses
 * the shared Wi-Fi status observation so AP collectors require no additional callbacks.
 */
internal class AccessPointConnectionSourceImpl @Inject constructor(
    wifiStatusSource: WifiStatusSource,
    private val wifiManager: WifiManager,
    private val connectivityManager: ConnectivityManager
) : AccessPointConnectionSource {
    override val connection: Flow<AccessPointConnection> = wifiStatusSource.status
        // Reassociation and identifier availability changes can leave WifiStatus unchanged.
        .map { snapshot() }
        .distinctUntilChanged()

    @Suppress("DEPRECATION")
    override fun snapshot(): AccessPointConnection {
        val defaultNetwork = connectivityManager.activeNetwork
        val selection = connectivityManager.selectWifiNetwork(
            wifiEnabled = wifiManager.isWifiEnabled,
            defaultNetwork = defaultNetwork,
            defaultCapabilities = defaultNetwork?.let(connectivityManager::getNetworkCapabilities)
        )
        if (!selection.isConnected) return AccessPointConnection.Disconnected

        // Use the same WifiInfo as local property resolution. Android may redact each identifier independently.
        val info = try {
            wifiManager.connectionInfo
        } catch (_: SecurityException) {
            return AccessPointConnection.Unidentified(ssid = null)
        }
        val ssid = info?.availableSsid
        val bssid = info?.availableBssid ?: return AccessPointConnection.Unidentified(ssid)
        return AccessPointConnection.Identified(bssid, ssid)
    }
}
