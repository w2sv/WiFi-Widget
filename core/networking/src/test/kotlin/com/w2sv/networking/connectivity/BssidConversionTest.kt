package com.w2sv.networking.connectivity

import com.w2sv.domain.networking.Bssid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BssidConversionTest {
    @Test fun `normalizes usable addresses including locally administered unicast addresses`() {
        assertEquals(Bssid("02:00:00:12:34:56"), "02-00-00-12-34-56".toBssidOrNull())
        assertEquals(Bssid("aa:bb:cc:dd:ee:ff"), " AA:BB:CC:DD:EE:FF ".toBssidOrNull())
    }

    @Test fun `rejects malformed redacted zero broadcast and multicast addresses`() {
        val addresses = listOf(
            "", "invalid", "aa:bb:cc", "aa:bb:cc:dd:ee:gg", "aa:bb-cc:dd:ee:ff", "aabbccddeeff",
            REDACTED_BSSID, " 02-00-00-00-00-00 ", "00:00:00:00:00:00", "ff:ff:ff:ff:ff:ff", "01:00:5e:00:00:01"
        )
        for (address in addresses) {
            assertNull(address, address.toBssidOrNull())
        }
    }
}
