package com.w2sv.domain.wifiproperty

import com.w2sv.domain.networking.Ssid

data class AccessPointName(val name: String, val ssid: Ssid? = null)
