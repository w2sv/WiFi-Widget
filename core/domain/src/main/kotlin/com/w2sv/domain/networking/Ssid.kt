package com.w2sv.domain.networking

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * An available Wi-Fi network identifier with platform-added formatting removed.
 *
 * Interpret and validate raw identifiers through the networking module before constructing an
 * [Ssid]. A persisted SSID already represents the network identifier and can be restored verbatim.
 */
@JvmInline
@Parcelize
value class Ssid(val value: String) : Parcelable
