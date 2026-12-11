package com.w2sv.domain.networking

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * A usable access point identifier in lowercase, colon-delimited form.
 *
 * Interpret and validate raw addresses through the networking module before constructing a
 * [Bssid]. A canonical address from storage or property resolution can be used to reconstruct
 * the identifier.
 */
@JvmInline
@Parcelize
value class Bssid(val value: String) : Parcelable
