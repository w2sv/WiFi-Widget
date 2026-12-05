package com.w2sv.networking.connectivity

import android.net.wifi.WifiInfo
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid

/** Placeholder used by Android when the BSSID is redacted. */
internal const val REDACTED_BSSID = "02:00:00:00:00:00"

/** Placeholder returned by Android when the SSID is unavailable or redacted. */
internal const val UNKNOWN_SSID = "<unknown ssid>"

private val bssidPattern = Regex("""[0-9a-f]{2}([:-])[0-9a-f]{2}(?:\1[0-9a-f]{2}){4}""")

/** Normalizes a raw BSSID if it can identify a Wi-Fi access point. */
internal fun String.toBssidOrNull(): Bssid? {
    val normalized = trim().lowercase()
    if (!bssidPattern.matches(normalized)) return null
    val canonical = normalized.replace('-', ':')
    // The first octet's low bit marks group addresses, including broadcast.
    if (canonical == REDACTED_BSSID || canonical == "00:00:00:00:00:00" || (canonical[1].digitToInt(16) and 1) != 0) {
        return null
    }
    return Bssid(canonical)
}

/** The normalized BSSID, or null if unavailable or unusable as an AP identifier. */
internal val WifiInfo.availableBssid: Bssid?
    get() = bssid?.toBssidOrNull()

/** The unquoted SSID, or null if blank or unavailable. */
internal val WifiInfo.availableSsid: Ssid?
    get() = unquotedSsid.takeUnless { it.isBlank() || it == UNKNOWN_SSID }?.let(::Ssid)

/**
 * The SSID without the surrounding quotation marks added by [WifiInfo.getSSID]
 * to UTF-8 SSIDs. Preserves embedded quotes and hexadecimal SSIDs.
 */
internal val WifiInfo.unquotedSsid: String
    get() = ssid.removeSurrounding("\"")
