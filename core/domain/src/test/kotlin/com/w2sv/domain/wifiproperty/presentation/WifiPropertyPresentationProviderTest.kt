package com.w2sv.domain.wifiproperty.presentation

import android.content.res.Resources
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.RemoteNetworkData
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.ResolvedWifiProperty
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.domain.wifiproperty.WifiPropertyResolutionError
import com.w2sv.domain.wifiproperty.WifiPropertyResolver
import com.w2sv.domain.wifiproperty.WifiPropertyValue
import com.w2sv.domain.wifiproperty.txt
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WifiPropertyPresentationProviderTest {
    private val resources = mockk<Resources> {
        every { getString(any()) } answers {
            when (firstArg<Int>()) {
                R.string.ip -> "IP"
                R.string.public_ -> "Public"
                R.string.ssid -> "SSID"
                R.string.bssid -> "BSSID"
                R.string.access_point -> "Access point"
                R.string.dns -> "DNS"
                R.string.gps_disabled -> "GPS disabled"
                R.string.battery_saver_restricted -> "Restricted by Battery Saver"
                else -> error("Unexpected string resource")
            }
        }
    }

    @Test fun `named BSSIDs show the access point name and retain the canonical BSSID for display and copying`() =
        runTest {
            var bssid = "aa:bb:cc:dd:ee:ff"
            val names = AccessPointNames.Empty.with(Bssid("aa:bb:cc:dd:ee:ff"), "Office")
            val provider = WifiPropertyPresentationProvider(
                WifiPropertyResolver { properties, _, _ ->
                    properties.map { property ->
                        val value = if (property == WifiProperty.BSSID) bssid else "1.1.1.1"
                        ResolvedWifiProperty(property, listOf(WifiPropertyValue(value.txt)))
                    }
                },
                resources
            )

            suspend fun rows(names: AccessPointNames, properties: List<WifiProperty> = listOf(WifiProperty.BSSID)) =
                provider(properties, { emptyList() }, RemoteNetworkData.empty, names)

            val raw = WifiPropertyPresentation(SubscriptableText("BSSID"), bssid, stableKey = "${WifiProperty.BSSID.protoId}:0")
            val named = raw.copy(
                label = SubscriptableText("Access point"),
                value = "Office",
                subValues = listOf(bssid),
                clipboardOverride = ClipboardContent("BSSID", bssid)
            )
            assertEquals(named, rows(names).single())
            assertEquals(raw, rows(names.without(Bssid(bssid))).single())
            val properties = listOf(WifiProperty.DNS, WifiProperty.BSSID)
            assertEquals(rows(names, properties).reversed(), rows(names, properties.reversed()))

            bssid = "00:11:22:33:44:55"
            assertEquals(raw.copy(value = bssid), rows(names).single())
        }

    @Test fun `errors and unresolved placeholders never use aliases`() =
        runTest {
            val bssid = "aa:bb:cc:dd:ee:ff"
            val names = AccessPointNames.Empty.with(Bssid(bssid), "Office")
            var values = emptyList<WifiPropertyValue>()
            val provider = WifiPropertyPresentationProvider(
                WifiPropertyResolver { _, _, _ -> listOf(ResolvedWifiProperty(WifiProperty.BSSID, values)) },
                resources
            )
            for (error in listOf(WifiPropertyResolutionError.NoLocationAccessPermission, WifiPropertyResolutionError.GpsDisabled)) {
                val unresolved = WifiPropertyValue(bssid.txt, resolutionError = error)
                values = listOf(unresolved)
                assertEquals(
                    listOf(
                        WifiPropertyPresentation(
                            SubscriptableText("BSSID"),
                            bssid,
                            resolutionError = error,
                            stableKey = "${WifiProperty.BSSID.protoId}:0"
                        )
                    ),
                    provider(listOf(WifiProperty.BSSID), { emptyList() }, RemoteNetworkData.empty, names)
                )
            }
            values = emptyList()
            assertEquals(
                listOf(WifiPropertyPresentation(SubscriptableText("BSSID"), bssid, stableKey = "${WifiProperty.BSSID.protoId}:0")),
                provider(listOf(WifiProperty.BSSID), { emptyList() }, RemoteNetworkData.empty, names) {
                    WifiPropertyValue(bssid.txt)
                }
            )
        }

    @Test
    fun `converts labels values subvalues and errors in resolver order`() =
        runTest {
            val requested = listOf(WifiProperty.DNS, WifiProperty.PublicIp, WifiProperty.SSID)
            val resolutions = listOf(
                ResolvedWifiProperty(WifiProperty.DNS, emptyList()),
                ResolvedWifiProperty(
                    WifiProperty.PublicIp,
                    listOf(
                        WifiPropertyValue("192.0.2.1".txt, listOf("/24")),
                        WifiPropertyValue("2001:db8::1".txt)
                    )
                ),
                ResolvedWifiProperty(
                    WifiProperty.SSID,
                    listOf(WifiPropertyValue(R.string.gps_disabled.txt, resolutionError = WifiPropertyResolutionError.GpsDisabled))
                )
            )
            var receivedProperties: List<WifiProperty>? = null
            val resolver = WifiPropertyResolver { enabledProperties, enabledIpSettings, remoteNetworkData ->
                receivedProperties = enabledProperties
                assertEquals(emptyList<com.w2sv.domain.wifiproperty.settings.IpSetting>(), enabledIpSettings(WifiProperty.PublicIp))
                assertEquals(RemoteNetworkData.empty, remoteNetworkData)
                resolutions
            }

            val actual = WifiPropertyPresentationProvider(resolver, resources)(
                enabledProperties = requested,
                enabledIpSettings = { emptyList() },
                remoteNetworkData = RemoteNetworkData.empty
            )

            assertEquals(requested, receivedProperties)
            assertEquals(
                listOf(
                    WifiPropertyPresentation(
                        SubscriptableText("IP", "Public 1"),
                        "192.0.2.1",
                        listOf("/24"),
                        stableKey = "${WifiProperty.PublicIp.protoId}:0"
                    ),
                    WifiPropertyPresentation(
                        SubscriptableText("IP", "Public 2"),
                        "2001:db8::1",
                        stableKey = "${WifiProperty.PublicIp.protoId}:1"
                    ),
                    WifiPropertyPresentation(
                        SubscriptableText("SSID"),
                        "GPS disabled",
                        resolutionError = WifiPropertyResolutionError.GpsDisabled,
                        stableKey = "${WifiProperty.SSID.protoId}:0"
                    )
                ),
                actual
            )
        }

    @Test
    fun `single non IP value has an unnumbered localized label`() =
        runTest {
            val resolver = WifiPropertyResolver { _, _, _ ->
                listOf(ResolvedWifiProperty(WifiProperty.DNS, listOf(WifiPropertyValue("1.1.1.1".txt))))
            }

            assertEquals(
                listOf(WifiPropertyPresentation(SubscriptableText("DNS"), "1.1.1.1", stableKey = "${WifiProperty.DNS.protoId}:0")),
                WifiPropertyPresentationProvider(resolver, resources)(
                    enabledProperties = listOf(WifiProperty.DNS),
                    enabledIpSettings = { emptyList() },
                    remoteNetworkData = RemoteNetworkData.empty
                )
            )
        }

    @Test
    fun `fallback replaces only empty resolutions without changing order or multiple values`() =
        runTest {
            val requested = listOf(WifiProperty.PublicIp, WifiProperty.SSID, WifiProperty.DNS)
            val resolver = WifiPropertyResolver { _, _, _ ->
                listOf(
                    ResolvedWifiProperty(WifiProperty.PublicIp, emptyList()),
                    ResolvedWifiProperty(
                        WifiProperty.SSID,
                        listOf(WifiPropertyValue("Home".txt), WifiPropertyValue("Guest".txt))
                    ),
                    ResolvedWifiProperty(WifiProperty.DNS, emptyList())
                )
            }
            val unresolved = mutableListOf<WifiProperty>()

            val actual = WifiPropertyPresentationProvider(resolver, resources)(
                enabledProperties = requested,
                enabledIpSettings = { emptyList() },
                remoteNetworkData = RemoteNetworkData.empty,
                onUnresolved = { property ->
                    unresolved += property
                    if (property == WifiProperty.PublicIp) {
                        WifiPropertyValue(
                            R.string.battery_saver_restricted.txt,
                            resolutionError = WifiPropertyResolutionError.BatterySaverRestricted
                        )
                    } else {
                        null
                    }
                }
            )

            assertEquals(listOf(WifiProperty.PublicIp, WifiProperty.DNS), unresolved)
            assertEquals(
                listOf(
                    WifiPropertyPresentation(
                        SubscriptableText("IP", "Public"),
                        "Restricted by Battery Saver",
                        resolutionError = WifiPropertyResolutionError.BatterySaverRestricted,
                        stableKey = "${WifiProperty.PublicIp.protoId}:0"
                    ),
                    WifiPropertyPresentation(SubscriptableText("SSID 1"), "Home", stableKey = "${WifiProperty.SSID.protoId}:0"),
                    WifiPropertyPresentation(SubscriptableText("SSID 2"), "Guest", stableKey = "${WifiProperty.SSID.protoId}:1")
                ),
                actual
            )
        }
}
