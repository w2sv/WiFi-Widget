package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.wifiproperty.AccessPointName
import com.w2sv.domain.wifiproperty.AccessPointNames

internal fun AccessPointNames.sortedEntries(currentBssid: Bssid?): List<Map.Entry<Bssid, AccessPointName>> =
    entries.entries.sortedWith(
        compareBy<Map.Entry<Bssid, AccessPointName>> { it.key != currentBssid }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.value.name }
            .thenBy { it.key.value }
    )
