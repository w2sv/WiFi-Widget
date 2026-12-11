package com.w2sv.domain.networking

/** Parses a raw address into a usable, normalized BSSID when possible. */
fun interface BssidParser {
    operator fun invoke(address: String): Bssid?
}
