package com.w2sv.domain.networking

/**
 * Association with a Wi-Fi access point and the identity available for that association.
 * Unlike [WifiStatus], this represents AP identification independently of default routing
 * and internet connectivity.
 */
sealed interface AccessPointConnection {
    /** No Wi-Fi association is present. Identifier redaction alone cannot produce this state. */
    data object Disconnected : AccessPointConnection

    /**
     * Wi-Fi is associated, but the BSSID is missing, redacted, or invalid. Automatic naming
     * requires a usable BSSID and is unavailable for this association.
     *
     * @property ssid The network name when available, for context only. It cannot identify an AP.
     */
    data class Unidentified(val ssid: Ssid?) : AccessPointConnection

    /**
     * Wi-Fi is associated with an identifiable Basic Service Set. A BSS identifies a Wi-Fi
     * service instance and may share physical hardware or an SSID with other BSSs.
     *
     * @property ssid The network name when available. It can be unavailable independently of [bssid].
     */
    data class Identified(val bssid: Bssid, val ssid: Ssid?) : AccessPointConnection
}
