package com.w2sv.domain.networking

import kotlinx.coroutines.flow.Flow

/**
 * Resolves the current Wi-Fi association and its identifiers. [WifiStatusSource] reports general
 * connectivity and supplies change signals. Roaming can switch BSSIDs while both Wi-Fi status
 * and Android network identity remain the same.
 */
interface AccessPointConnectionSource {
    /**
     * Emits a current snapshot when collected, then changes to the association, BSSID, or SSID.
     * Equivalent consecutive snapshots are suppressed after resolving identifier availability.
     */
    val connection: Flow<AccessPointConnection>

    /** Reads the current association and available identifiers on demand without registering observers. */
    fun snapshot(): AccessPointConnection
}
