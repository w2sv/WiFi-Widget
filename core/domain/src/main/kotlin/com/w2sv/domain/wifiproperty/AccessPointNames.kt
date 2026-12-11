package com.w2sv.domain.wifiproperty

import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid

/** User-assigned names keyed by normalized BSSID. The associated SSID provides display context. */
class AccessPointNames private constructor(val entries: Map<Bssid, AccessPointName>) {
    operator fun get(bssid: Bssid): AccessPointName? =
        entries[bssid]

    fun with(
        bssid: Bssid,
        name: String,
        ssid: Ssid? = null
    ): AccessPointNames {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Access point name must not be blank" }
        val entry = AccessPointName(trimmedName, ssid ?: entries[bssid]?.ssid)
        return AccessPointNames(entries + (bssid to entry))
    }

    fun without(bssid: Bssid): AccessPointNames =
        AccessPointNames(entries - bssid)

    override fun equals(other: Any?): Boolean =
        other is AccessPointNames && entries == other.entries

    override fun hashCode(): Int =
        entries.hashCode()

    companion object {
        val Empty = AccessPointNames(emptyMap())

        /** Takes a snapshot of previously validated entries. */
        fun from(entries: Map<Bssid, AccessPointName>): AccessPointNames =
            AccessPointNames(entries.toMap())
    }
}
