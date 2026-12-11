package com.w2sv.domain.wifiproperty

import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AccessPointNamesTest {
    @Test fun `lookup assignment and removal use the same BSSID`() {
        val bssid = Bssid("aa:bb:cc:dd:ee:ff")
        val original = AccessPointNames.Empty.with(bssid, "   Upstairs  ")
        val renamed = original.with(bssid, "Office")

        assertEquals(mapOf(bssid to AccessPointName("Upstairs")), original.entries)
        assertEquals(AccessPointName("Upstairs"), original[bssid])
        assertEquals(AccessPointName("Office"), renamed[bssid])
        assertEquals(AccessPointNames.Empty, renamed.without(bssid))
    }

    @Test fun `renaming keeps the associated SSID until a new one is supplied`() {
        val bssid = Bssid("02:00:00:12:34:56")
        val home = Ssid("Home Wi-Fi")
        val work = Ssid("Work Wi-Fi")
        val names = AccessPointNames.Empty.with(bssid, "Upstairs", home)

        assertEquals(AccessPointName("Office", home), names.with(bssid, "Office")[bssid])
        assertEquals(AccessPointName("Office", work), names.with(bssid, "Office", work)[bssid])
    }

    @Test fun `bulk construction snapshots entries as supplied while assignments reject blanks`() {
        val bssid = Bssid("aa:bb:cc:dd:ee:ff")
        val unnamed = Bssid("02:00:00:12:34:56")
        val entries = mutableMapOf(bssid to AccessPointName(" Upstairs "), unnamed to AccessPointName("  "))
        val names = AccessPointNames.from(entries)
        entries.clear()

        assertEquals(AccessPointName(" Upstairs "), names[bssid])
        assertEquals(AccessPointName("  "), names[unnamed])
        assertThrows(IllegalArgumentException::class.java) { names.with(bssid, "  ") }
    }
}
