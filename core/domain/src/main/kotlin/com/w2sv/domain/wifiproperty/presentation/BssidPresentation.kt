package com.w2sv.domain.wifiproperty.presentation

import android.content.res.Resources
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.wifiproperty.AccessPointNames

/** Looks up the canonical value supplied by BSSID resolution and retains it for copying. */
fun WifiPropertyPresentation.withAccessPointName(names: AccessPointNames, resources: Resources): WifiPropertyPresentation {
    if (resolutionError != null) return this
    val name = names[Bssid(value)]?.name ?: return this
    return copy(
        label = SubscriptableText(resources.getString(R.string.access_point)),
        value = name,
        subValues = listOf(value),
        clipboardOverride = ClipboardContent(label.text, value)
    )
}
