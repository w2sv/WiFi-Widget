package com.w2sv.networking.wifistatus

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import app.cash.turbine.test
import app.cash.turbine.turbineScope
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.networking.WifiStatus
import com.w2sv.domain.networking.WifiStatusSource
import com.w2sv.networking.connectivity.AccessPointConnectionSourceImpl
import com.w2sv.networking.connectivity.REDACTED_BSSID
import com.w2sv.networking.connectivity.UNKNOWN_SSID
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@SuppressLint("UnspecifiedRegisterReceiverFlag")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@Suppress("DEPRECATION")
@OptIn(ExperimentalCoroutinesApi::class)
class WifiStatusSourceImplTest {
    private val scope = TestScope()
    private val context = mockk<Context>(relaxed = true)
    private val wifiManager = mockk<WifiManager>()
    private val connectivity = mockk<ConnectivityManager>(relaxed = true)
    private val first = mockk<Network>()
    private val second = mockk<Network>()
    private val wifiWithInternet = capabilities(wifi = true, internet = true)
    private val wifiWithoutInternet = capabilities(wifi = true, internet = false)
    private val mobileWithInternet = capabilities(wifi = false, internet = true)
    private var enabled = true
    private var active: Network? = null
    private var networks = emptyArray<Network>()
    private var firstCapabilities: NetworkCapabilities? = null
    private var secondCapabilities: NetworkCapabilities? = null
    private lateinit var wifiCallback: ConnectivityManager.NetworkCallback
    private lateinit var defaultCallback: ConnectivityManager.NetworkCallback
    private lateinit var receiver: BroadcastReceiver
    private lateinit var receiverFilter: IntentFilter

    init {
        every { wifiManager.isWifiEnabled } answers { enabled }
        every { wifiManager.wifiState } answers {
            if (enabled) WifiManager.WIFI_STATE_ENABLED else WifiManager.WIFI_STATE_DISABLED
        }
        every { connectivity.activeNetwork } answers { active }
        every { connectivity.allNetworks } answers { networks }
        every { connectivity.getNetworkCapabilities(any()) } answers {
            when (firstArg<Network?>()) {
                first -> firstCapabilities
                second -> secondCapabilities
                else -> null
            }
        }
        every { connectivity.registerNetworkCallback(any(), any<ConnectivityManager.NetworkCallback>()) } answers {
            wifiCallback = secondArg()
        }
        every { connectivity.registerDefaultNetworkCallback(any()) } answers {
            defaultCallback = firstArg()
        }
        every { connectivity.unregisterNetworkCallback(any<ConnectivityManager.NetworkCallback>()) } just runs
        every { context.registerReceiver(any(), any<IntentFilter>(), null, null, any<Int>()) } answers {
            receiver = firstArg()
            receiverFilter = secondArg()
            null
        }
        every { context.unregisterReceiver(any<BroadcastReceiver>()) } just runs
    }

    private fun source() =
        WifiStatusSourceImpl(wifiManager, connectivity, context, scope.backgroundScope)

    @Test fun `access point snapshots classify and normalize identifiers independently`() {
        val accessPoint = AccessPointConnectionSourceImpl(source(), wifiManager, connectivity)
        assertEquals(AccessPointConnection.Disconnected, accessPoint.snapshot())
        active = first
        firstCapabilities = wifiWithInternet

        for (bssid in listOf(null, REDACTED_BSSID, "invalid", "00:00:00:00:00:00", "ff:ff:ff:ff:ff:ff", "01:00:5e:00:00:01")) {
            setWifiInfo(bssid, "\"Office\"")
            assertEquals(AccessPointConnection.Unidentified(Ssid("Office")), accessPoint.snapshot())
        }
        val ssid = "Office \"East\""
        setWifiInfo(" AA-BB-CC-DD-EE-FF ", "\"$ssid\"")
        assertEquals(AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid(ssid)), accessPoint.snapshot())
        setWifiInfo("aa:bb:cc:dd:ee:ff", UNKNOWN_SSID)
        assertEquals(AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), null), accessPoint.snapshot())
        every { wifiManager.connectionInfo } throws SecurityException()
        assertEquals(AccessPointConnection.Unidentified(null), accessPoint.snapshot())
        verify(exactly = 0) { connectivity.registerNetworkCallback(any(), any<ConnectivityManager.NetworkCallback>()) }
    }

    @Test fun `access point snapshots find Wi-Fi behind mobile and VPN defaults`() {
        active = second
        firstCapabilities = wifiWithInternet
        secondCapabilities = mobileWithInternet
        networks = arrayOf(first, second)
        val accessPoint = AccessPointConnectionSourceImpl(source(), wifiManager, connectivity)
        setWifiInfo("aa:bb:cc:dd:ee:ff", "Office")
        val expected = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Office"))
        assertEquals(expected, accessPoint.snapshot())

        secondCapabilities = capabilities(wifi = true, internet = true, vpn = true)
        assertEquals(expected, accessPoint.snapshot())
        networks = arrayOf(second)
        assertEquals(AccessPointConnection.Disconnected, accessPoint.snapshot())
    }

    @Test fun `access point observations deduplicate normalized identities and emit SSID changes`() =
        scope.runTest {
            active = first
            firstCapabilities = wifiWithInternet
            val statusSource = mockk<WifiStatusSource> {
                every { status } returns flow {
                    setWifiInfo("aa:bb:cc:dd:ee:ff", "Office")
                    emit(WifiStatus.Connected)
                    setWifiInfo("aa-bb-cc-dd-ee-ff", "Office")
                    emit(WifiStatus.Connected)
                    setWifiInfo("aa:bb:cc:dd:ee:ff", "Annex")
                    emit(WifiStatus.Connected)
                    setWifiInfo("aa:bb:cc:dd:ee:ff", UNKNOWN_SSID)
                    emit(WifiStatus.Connected)
                }
            }
            val accessPoint = AccessPointConnectionSourceImpl(statusSource, wifiManager, connectivity)
            assertEquals(
                listOf(
                    AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Office")),
                    AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Annex")),
                    AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), null)
                ),
                accessPoint.connection.toList()
            )
        }

    @Test fun `access point collectors share Wi-Fi callbacks through reassociation and redaction`() =
        scope.runTest {
            val statusSource = source()
            val accessPoint = AccessPointConnectionSourceImpl(statusSource, wifiManager, connectivity)
            turbineScope {
                val firstCollector = accessPoint.connection.testIn(backgroundScope)
                assertEquals(AccessPointConnection.Disconnected, firstCollector.awaitItem())
                val secondCollector = accessPoint.connection.testIn(backgroundScope)
                assertEquals(AccessPointConnection.Disconnected, secondCollector.awaitItem())
                verify(exactly = 1) { connectivity.registerNetworkCallback(any(), any<ConnectivityManager.NetworkCallback>()) }
                verify(exactly = 1) { context.registerReceiver(any(), any<IntentFilter>(), null, null, any<Int>()) }

                active = first
                firstCapabilities = wifiWithInternet
                every { first.networkHandle } returns 101L
                setWifiInfo("aa:bb:cc:dd:ee:01", "Office")
                wifiCallback.onAvailable(first)
                val connected = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:01"), Ssid("Office"))
                assertEquals(connected, firstCollector.awaitItem())
                assertEquals(connected, secondCollector.awaitItem())

                firstCollector.cancel()
                runCurrent()
                verify(exactly = 0) { connectivity.unregisterNetworkCallback(wifiCallback) }
                verify(exactly = 0) { context.unregisterReceiver(receiver) }
                assertTrue(receiverFilter.hasAction(WifiManager.NETWORK_STATE_CHANGED_ACTION))
                setWifiInfo("aa:bb:cc:dd:ee:02", "Office")
                receiver.onReceive(context, Intent(WifiManager.NETWORK_STATE_CHANGED_ACTION))
                assertEquals(connected.copy(bssid = Bssid("aa:bb:cc:dd:ee:02")), secondCollector.awaitItem())
                assertEquals(WifiStatus.Connected, statusSource.snapshot())
                assertEquals(101L, statusSource.connectedWifiIdentity())

                assertTrue(receiverFilter.hasAction(LocationManager.MODE_CHANGED_ACTION))
                setWifiInfo(REDACTED_BSSID, "Office")
                receiver.onReceive(context, Intent(LocationManager.MODE_CHANGED_ACTION))
                assertEquals(AccessPointConnection.Unidentified(Ssid("Office")), secondCollector.awaitItem())
                active = null
                wifiCallback.onLost(first)
                assertEquals(AccessPointConnection.Disconnected, secondCollector.awaitItem())
                secondCollector.cancel()
            }
            runCurrent()
            verify(exactly = 1) { connectivity.unregisterNetworkCallback(wifiCallback) }
            verify(exactly = 1) { context.unregisterReceiver(receiver) }
        }

    @Test
    @Config(sdk = [28])
    fun `legacy Wi-Fi association broadcasts emit even with unchanged status`() =
        scope.runTest {
            active = first
            firstCapabilities = wifiWithInternet
            source().status.test {
                assertEquals(WifiStatus.Connected, awaitItem())
                for (action in listOf(WifiManager.NETWORK_STATE_CHANGED_ACTION, WifiManager.SUPPLICANT_STATE_CHANGED_ACTION)) {
                    assertTrue(receiverFilter.hasAction(action))
                    receiver.onReceive(context, Intent(action))
                    assertEquals(WifiStatus.Connected, awaitItem())
                }
            }
            runCurrent()
            verify(exactly = 1) { context.unregisterReceiver(receiver) }
        }

    @Test fun `snapshot classifies Wi-Fi and default route without subscribing`() {
        val source = source()
        enabled = false
        assertEquals(WifiStatus.Disabled, source.snapshot())
        enabled = true
        assertEquals(WifiStatus.NotConnected, source.snapshot())
        active = first
        networks = arrayOf(first)
        firstCapabilities = wifiWithInternet
        assertEquals(WifiStatus.Connected, source.snapshot())
        firstCapabilities = wifiWithoutInternet
        assertEquals(WifiStatus.ConnectedNoInternet, source.snapshot())
        active = second
        secondCapabilities = mobileWithInternet
        assertEquals(WifiStatus.ConnectedInactive, source.snapshot())
        networks = emptyArray()
        assertEquals(WifiStatus.NotConnected, source.snapshot())
        verify(exactly = 0) { connectivity.registerNetworkCallback(any(), any<ConnectivityManager.NetworkCallback>()) }
        verify(exactly = 0) { connectivity.registerDefaultNetworkCallback(any()) }
        verify(exactly = 0) { context.registerReceiver(any(), any<IntentFilter>(), null, null, any<Int>()) }
    }

    @Test fun `connected Wi-Fi identity changes while both connections are inactive`() {
        val source = source()
        active = second
        secondCapabilities = mobileWithInternet
        firstCapabilities = wifiWithInternet
        every { first.networkHandle } returns 101L
        networks = arrayOf(first, second)
        assertEquals(WifiStatus.ConnectedInactive, source.snapshot())
        assertEquals(101L, source.connectedWifiIdentity())

        val replacement = mockk<Network> {
            every { networkHandle } returns 303L
        }
        every { connectivity.getNetworkCapabilities(replacement) } returns wifiWithInternet
        networks = arrayOf(replacement, second)
        assertEquals(WifiStatus.ConnectedInactive, source.snapshot())
        assertEquals(303L, source.connectedWifiIdentity())

        networks = arrayOf(second)
        assertEquals(WifiStatus.NotConnected, source.snapshot())
        assertEquals(null, source.connectedWifiIdentity())
        verify(exactly = 0) { connectivity.registerNetworkCallback(any(), any<ConnectivityManager.NetworkCallback>()) }
    }

    @Test fun `Wi-Fi collection emits initial and repeated identical statuses and cleans up`() =
        scope.runTest {
            val source = source()
            source.status.test {
                assertEquals(WifiStatus.NotConnected, awaitItem())
                wifiCallback.onAvailable(first)
                assertEquals(WifiStatus.NotConnected, awaitItem())
                wifiCallback.onLost(first)
                assertEquals(WifiStatus.NotConnected, awaitItem())
            }
            runCurrent()
            verify(exactly = 1) { connectivity.unregisterNetworkCallback(wifiCallback) }
            verify(exactly = 1) { context.unregisterReceiver(receiver) }
        }

    @Test fun `overlapping Wi-Fi collectors share callbacks and restart with a fresh status after cleanup`() =
        scope.runTest {
            val status = source().status
            turbineScope {
                val widget = status.testIn(backgroundScope)
                assertEquals(WifiStatus.NotConnected, widget.awaitItem())
                val configuration = status.testIn(backgroundScope)
                assertEquals(WifiStatus.NotConnected, configuration.awaitItem())
                verify(exactly = 1) { connectivity.registerNetworkCallback(any(), wifiCallback) }
                verify(exactly = 1) { context.registerReceiver(any(), any<IntentFilter>(), null, null, any<Int>()) }

                widget.cancel()
                runCurrent()
                verify(exactly = 0) { connectivity.unregisterNetworkCallback(wifiCallback) }
                receiver.onReceive(context, Intent(WifiManager.NETWORK_STATE_CHANGED_ACTION))
                assertEquals(WifiStatus.NotConnected, configuration.awaitItem())

                configuration.cancel()
                runCurrent()
                verify(exactly = 1) { connectivity.unregisterNetworkCallback(wifiCallback) }
                verify(exactly = 1) { context.unregisterReceiver(receiver) }
            }

            enabled = false
            status.test {
                assertEquals(WifiStatus.Disabled, awaitItem())
                verify(exactly = 2) { connectivity.registerNetworkCallback(any(), any<ConnectivityManager.NetworkCallback>()) }
            }
        }

    @Test fun `API 35 registers exported receiver and removes it after collection`() =
        scope.runTest {
            source().status.test {
                assertEquals(WifiStatus.NotConnected, awaitItem())
                verify(exactly = 1) {
                    context.registerReceiver(receiver, any<IntentFilter>(), null, null, ContextCompat.RECEIVER_EXPORTED)
                }
            }
            runCurrent()
            verify(exactly = 1) { context.unregisterReceiver(receiver) }
        }

    @Test
    @Config(sdk = [32])
    fun `API 32 receiver refreshes status and is removed after collection`() =
        scope.runTest {
            source().status.test {
                assertEquals(WifiStatus.NotConnected, awaitItem())
                verify(exactly = 1) { context.registerReceiver(receiver, any<IntentFilter>(), null, null, 0) }

                enabled = false
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLED))
                assertEquals(WifiStatus.Disabled, awaitItem())
            }
            runCurrent()
            verify(exactly = 1) { context.unregisterReceiver(receiver) }
        }

    @Test fun `receiver registration failure cleans up network callback and propagates error`() =
        scope.runTest {
            val registrationFailure = IllegalStateException("receiver registration failed")
            every { context.registerReceiver(any(), any<IntentFilter>(), null, null, any<Int>()) } answers { throw registrationFailure }

            source().status.test {
                val error = awaitError()
                assertEquals(registrationFailure::class, error::class)
                assertEquals(registrationFailure.message, error.message)
            }

            verify(exactly = 1) { connectivity.registerNetworkCallback(any(), wifiCallback) }
            verify(exactly = 1) { connectivity.unregisterNetworkCallback(wifiCallback) }
            verify(exactly = 0) { context.unregisterReceiver(any<BroadcastReceiver>()) }
        }

    @Test fun `Wi-Fi broadcasts follow the current enabled state without a connection`() =
        scope.runTest {
            source().status.test {
                assertEquals(WifiStatus.NotConnected, awaitItem())
                enabled = false
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLING))
                assertEquals(WifiStatus.Disabled, awaitItem())
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLED))
                assertEquals(WifiStatus.Disabled, awaitItem())
                enabled = true
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_ENABLING))
                assertEquals(WifiStatus.NotConnected, awaitItem())
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_ENABLED))
                assertEquals(WifiStatus.NotConnected, awaitItem())
            }
        }

    @Test fun `late enabled broadcast still reports disabled Wi-Fi`() =
        scope.runTest {
            source().status.test {
                assertEquals(WifiStatus.NotConnected, awaitItem())
                enabled = false
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLED))
                assertEquals(WifiStatus.Disabled, awaitItem())
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_ENABLED))
                assertEquals(WifiStatus.Disabled, awaitItem())
            }
        }

    @Test fun `late network loss still reports disabled Wi-Fi`() =
        scope.runTest {
            active = first
            networks = arrayOf(first)
            firstCapabilities = wifiWithInternet
            source().status.test {
                assertEquals(WifiStatus.Connected, awaitItem())
                enabled = false
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLED))
                assertEquals(WifiStatus.Disabled, awaitItem())
                active = null
                networks = emptyArray()
                wifiCallback.onLost(first)
                assertEquals(WifiStatus.Disabled, awaitItem())
            }
        }

    @Test fun `disabling connected Wi-Fi stays disabled through network loss and broadcasts`() =
        scope.runTest {
            active = first
            networks = arrayOf(first)
            firstCapabilities = wifiWithInternet
            source().status.test {
                assertEquals(WifiStatus.Connected, awaitItem())
                enabled = false
                active = null
                networks = emptyArray()
                wifiCallback.onLost(first)
                assertEquals(WifiStatus.Disabled, awaitItem())
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLING))
                assertEquals(WifiStatus.Disabled, awaitItem())
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_DISABLED))
                assertEquals(WifiStatus.Disabled, awaitItem())
            }
        }

    @Test fun `network loss while Wi-Fi remains enabled reports not connected`() =
        scope.runTest {
            active = first
            networks = arrayOf(first)
            firstCapabilities = wifiWithInternet
            source().status.test {
                assertEquals(WifiStatus.Connected, awaitItem())
                active = null
                networks = emptyArray()
                wifiCallback.onLost(first)
                assertEquals(WifiStatus.NotConnected, awaitItem())
            }
        }

    @Test fun `re-enabling Wi-Fi with an available connection reports connected`() =
        scope.runTest {
            enabled = false
            source().status.test {
                assertEquals(WifiStatus.Disabled, awaitItem())
                enabled = true
                active = first
                networks = arrayOf(first)
                firstCapabilities = wifiWithInternet
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_ENABLING))
                assertEquals(WifiStatus.Connected, awaitItem())
                receiver.onReceive(context, wifiStateIntent(WifiManager.WIFI_STATE_ENABLED))
                assertEquals(WifiStatus.Connected, awaitItem())
            }
        }

    @Test fun `non-default Wi-Fi link and capability changes emit connected inactive status`() =
        scope.runTest {
            active = second
            networks = arrayOf(first, second)
            firstCapabilities = wifiWithInternet
            secondCapabilities = mobileWithInternet
            source().status.test {
                assertEquals(WifiStatus.ConnectedInactive, awaitItem())
                wifiCallback.onLinkPropertiesChanged(first, mockk<LinkProperties>())
                assertEquals(WifiStatus.ConnectedInactive, awaitItem())
                wifiCallback.onCapabilitiesChanged(first, wifiWithInternet)
                assertEquals(WifiStatus.ConnectedInactive, awaitItem())
            }
        }

    @Test fun `loss and late callbacks recalculate status after network replacement`() =
        scope.runTest {
            active = first
            networks = arrayOf(first)
            firstCapabilities = wifiWithInternet
            source().status.test {
                assertEquals(WifiStatus.Connected, awaitItem())
                active = second
                networks = arrayOf(second)
                secondCapabilities = wifiWithoutInternet
                wifiCallback.onLost(first)
                assertEquals(WifiStatus.ConnectedNoInternet, awaitItem())
                wifiCallback.onCapabilitiesChanged(first, wifiWithInternet)
                assertEquals(WifiStatus.ConnectedNoInternet, awaitItem())
                wifiCallback.onLinkPropertiesChanged(first, mockk<LinkProperties>())
                assertEquals(WifiStatus.ConnectedNoInternet, awaitItem())
                wifiCallback.onCapabilitiesChanged(second, wifiWithoutInternet)
                assertEquals(WifiStatus.ConnectedNoInternet, awaitItem())
                networks = emptyArray()
                active = null
                wifiCallback.onLinkPropertiesChanged(first, mockk<LinkProperties>())
                assertEquals(WifiStatus.NotConnected, awaitItem())
            }
        }

    @Test fun `network callbacks defer connectivity queries`() =
        scope.runTest {
            val inCallback = ThreadLocal.withInitial { false }
            every { connectivity.activeNetwork } answers {
                assertFalse(checkNotNull(inCallback.get()))
                active
            }
            source().status.test {
                awaitItem()
                inCallback.set(true)
                wifiCallback.onAvailable(first)
                inCallback.set(false)
                awaitItem()
                inCallback.set(true)
                wifiCallback.onCapabilitiesChanged(first, wifiWithInternet)
                inCallback.set(false)
                awaitItem()
                inCallback.set(true)
                wifiCallback.onLinkPropertiesChanged(first, mockk<LinkProperties>())
                inCallback.set(false)
                awaitItem()
                inCallback.set(true)
                wifiCallback.onLost(first)
                inCallback.set(false)
                awaitItem()
            }
        }

    @Test fun `default route tracks identity capability loss and restoration without initial duplicates`() =
        scope.runTest {
            active = first
            firstCapabilities = wifiWithInternet
            source().defaultEgressChanges.test {
                defaultCallback.onAvailable(first)
                defaultCallback.onCapabilitiesChanged(first, wifiWithInternet)
                expectNoEvents()
                defaultCallback.onCapabilitiesChanged(first, wifiWithoutInternet)
                awaitItem()
                defaultCallback.onCapabilitiesChanged(first, wifiWithoutInternet)
                expectNoEvents()
                defaultCallback.onAvailable(second)
                expectNoEvents()
                defaultCallback.onCapabilitiesChanged(second, mobileWithInternet)
                awaitItem()
                defaultCallback.onLost(first)
                expectNoEvents()
                defaultCallback.onLost(second)
                awaitItem()
                defaultCallback.onAvailable(first)
                defaultCallback.onCapabilitiesChanged(first, wifiWithInternet)
                awaitItem()
            }
            verify(exactly = 1) { connectivity.unregisterNetworkCallback(defaultCallback) }
            verify(exactly = 0) { context.registerReceiver(any(), any<IntentFilter>(), null, null, any<Int>()) }
        }

    private fun wifiStateIntent(state: Int) =
        Intent(WifiManager.WIFI_STATE_CHANGED_ACTION).putExtra(WifiManager.EXTRA_WIFI_STATE, state)

    private fun setWifiInfo(address: String?, networkName: String) {
        every { wifiManager.connectionInfo } returns mockk<WifiInfo> {
            every { bssid } returns address
            every { ssid } returns networkName
        }
    }

    private fun capabilities(
        wifi: Boolean,
        internet: Boolean,
        vpn: Boolean = false
    ) =
        mockk<NetworkCapabilities> {
            every { hasTransport(NetworkCapabilities.TRANSPORT_WIFI) } returns wifi
            every { hasTransport(NetworkCapabilities.TRANSPORT_VPN) } returns vpn
            every { hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } returns internet
            every { hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) } returns internet
        }
}
