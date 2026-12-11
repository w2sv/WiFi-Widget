package com.w2sv.wifiwidget.ui.screen.home.model.wifistate

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.w2sv.domain.location.IsLocationEnabled
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.IpApiData
import com.w2sv.domain.networking.RemoteNetworkData
import com.w2sv.domain.networking.RemoteNetworkDataRepository
import com.w2sv.domain.networking.WifiStatus
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WidgetConfigSource
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.ResolvedWifiProperty
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.domain.wifiproperty.WifiPropertyResolver
import com.w2sv.domain.wifiproperty.WifiPropertyValue
import com.w2sv.domain.wifiproperty.presentation.SubscriptableText
import com.w2sv.domain.wifiproperty.presentation.WifiPropertyPresentation
import com.w2sv.domain.wifiproperty.presentation.WifiPropertyPresentationProvider
import com.w2sv.domain.wifiproperty.txt
import com.w2sv.wifiwidget.ui.screen.home.synchronization.ReconciledWifiInputs
import com.w2sv.wifiwidget.ui.screen.home.synchronization.RemoteDataSynchronizer
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WifiStateProviderImplTest {
    private val inputs = MutableSharedFlow<ReconciledWifiInputs>(replay = 1)
    private val remoteData = MutableStateFlow(RemoteNetworkData.empty)
    private val config = MutableStateFlow(WidgetConfig.default)
    private val locationEnabled = MutableStateFlow(true)
    private val synchronizer = mockk<RemoteDataSynchronizer> { every { inputs } returns this@WifiStateProviderImplTest.inputs }
    private val repository = mockk<RemoteNetworkDataRepository> { every { data } returns remoteData }
    private val configSource = mockk<WidgetConfigSource> { every { flow } returns config }
    private val propertyProvider = mockk<WifiPropertyPresentationProvider>(relaxed = true)
    private val locationProvider = mockk<IsLocationEnabled> { every { flow } returns locationEnabled }

    private fun TestScope.provider(presentations: WifiPropertyPresentationProvider = propertyProvider) =
        WifiStateProviderImpl(
            synchronizer,
            configSource,
            presentations,
            repository,
            locationProvider,
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        )

    @Test fun `changing access point names recomputes BSSID rows from the same synchronized inputs`() =
        runTest {
            val bssid = "aa:bb:cc:dd:ee:ff"
            val resolver = WifiPropertyResolver { _, _, _ ->
                listOf(ResolvedWifiProperty(WifiProperty.BSSID, listOf(WifiPropertyValue(bssid.txt))))
            }
            val resources: Resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources
            val names = AccessPointNames.Empty.with(Bssid(bssid), "Office")
            val initialConfig = config.value.withUpdatedPropertyEnablement(WifiProperty.BSSID, true)
            config.value = initialConfig
            provider(WifiPropertyPresentationProvider(resolver, resources)).wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, initialConfig.remoteDataConfig))
                assertEquals(bssid, awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)

                config.value = initialConfig.copy(accessPointNames = names)
                val named = awaitItem().asConnectedOrNull!!.propertyPresentations.single()
                assertEquals("Office", named.value)
                assertEquals(bssid, named.clipboardOverride?.value)

                config.value = initialConfig
                assertEquals(bssid, awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
            }
            coVerify(exactly = 0) { repository.refresh(any()) }
            assertEquals(initialConfig.remoteDataConfig, config.value.remoteDataConfig)
        }

    @Test fun `property reorder updates presentation without synchronized inputs`() =
        runTest {
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                firstArg<List<WifiProperty>>().map { property ->
                    WifiPropertyPresentation(SubscriptableText(property.toString()), property.toString())
                }
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, config.value.remoteDataConfig))
                assertEquals(
                    config.value.enabledProperties.map(WifiProperty::toString),
                    awaitItem().asConnectedOrNull!!.propertyPresentations.map {
                        it.value
                    }
                )
                val enabled = config.value.enabledProperties
                config.value = config.value.withUpdatedPropertyPosition(
                    config.value.propertyOrder.indexOf(enabled.first()),
                    config.value.propertyOrder.indexOf(enabled.last())
                )
                assertEquals(
                    config.value.enabledProperties.map(WifiProperty::toString),
                    awaitItem().asConnectedOrNull!!.propertyPresentations.map {
                        it.value
                    }
                )
            }
        }

    @Test fun `local property change updates presentation without synchronized inputs`() =
        runTest {
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                listOf(WifiPropertyPresentation(SubscriptableText("count"), firstArg<List<WifiProperty>>().size.toString()))
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, config.value.remoteDataConfig))
                awaitItem()
                config.value = config.value.withUpdatedPropertyEnablement(WifiProperty.SSID, true)
                assertEquals(
                    config.value.enabledProperties.size.toString(),
                    awaitItem().asConnectedOrNull!!.propertyPresentations.single().value
                )
            }
        }

    @Test fun `remote requirements wait for reconciliation even when data changes`() =
        runTest {
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                listOf(WifiPropertyPresentation(SubscriptableText("order"), firstArg<List<WifiProperty>>().joinToString()))
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, config.value.remoteDataConfig))
                awaitItem()
                val changed = config.value.withUpdatedPropertyEnablement(WifiProperty.PublicIp, false)
                config.value = changed
                remoteData.value = RemoteNetworkData(IpApiData(null, null, "UTC", "ISP", null), emptyList())
                expectNoEvents()
                val enabled = changed.enabledProperties
                config.value = changed.withUpdatedPropertyPosition(
                    changed.propertyOrder.indexOf(enabled.first()),
                    changed.propertyOrder.indexOf(enabled.last())
                )
                assertNotEquals(enabled, config.value.enabledProperties)
                expectNoEvents()
                inputs.emit(ReconciledWifiInputs(Connected, changed.remoteDataConfig))
                assertEquals(
                    config.value.enabledProperties.joinToString(),
                    awaitItem().asConnectedOrNull!!.propertyPresentations.single().value
                )
            }
        }

    @Test fun `connected disconnected and disabled inputs produce home states`() =
        runTest {
            val provider = provider()
            provider.wifiState.test {
                assertEquals(WifiState.Disconnected, awaitItem())
                inputs.emit(ReconciledWifiInputs(Disabled, WidgetConfig.default.remoteDataConfig))
                assertEquals(WifiState.Disabled, awaitItem())
                inputs.emit(ReconciledWifiInputs(Connected, WidgetConfig.default.remoteDataConfig))
                assertEquals(WifiStatus.Connected, awaitItem().status)
                inputs.emit(ReconciledWifiInputs(ConnectedInactive, WidgetConfig.default.remoteDataConfig))
                assertEquals(WifiStatus.ConnectedInactive, awaitItem().status)
                inputs.emit(ReconciledWifiInputs(NotConnected, WidgetConfig.default.remoteDataConfig))
                assertEquals(WifiState.Disconnected, awaitItem())
            }
        }

    @Test fun `remote data and configuration recompute presentation`() =
        runTest {
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                listOf(
                    WifiPropertyPresentation(
                        SubscriptableText("value"),
                        thirdArg<RemoteNetworkData>().ipApiData?.isp.orEmpty() + firstArg<List<WifiProperty>>().size
                    )
                )
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, WidgetConfig.default.remoteDataConfig))
                val initial = awaitItem().asConnectedOrNull!!.propertyPresentations.single().value
                remoteData.value = RemoteNetworkData(IpApiData(null, null, "UTC", "ISP", null), emptyList())
                assertEquals(
                    "ISP${WidgetConfig.default.enabledProperties.size}",
                    awaitItem().asConnectedOrNull!!.propertyPresentations.single().value
                )
                val changed = WidgetConfig.default.withUpdatedPropertyEnablement(WifiProperty.SSID, true)
                config.value = changed
                inputs.emit(ReconciledWifiInputs(Connected, changed.remoteDataConfig))
                assertEquals("ISP${changed.enabledProperties.size}", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
                assertEquals(true, initial.isNotEmpty())
            }
        }

    @Test fun `location access recomputes only when dependent properties are enabled`() =
        runTest {
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                listOf(WifiPropertyPresentation(SubscriptableText("location"), if (locationEnabled.value) "available" else "unavailable"))
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, WidgetConfig.default.remoteDataConfig))
                assertEquals("available", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
                locationEnabled.value = false
                val locationConfig = WidgetConfig.default.withUpdatedPropertyEnablement(WifiProperty.SSID, true)
                config.value = locationConfig
                inputs.emit(ReconciledWifiInputs(Connected, locationConfig.remoteDataConfig))
                assertEquals("unavailable", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
                locationEnabled.value = true
                assertEquals("available", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
            }
        }

    @Test fun `repeated connected inputs recompute local values`() =
        runTest {
            var ssid = "first"
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                listOf(WifiPropertyPresentation(SubscriptableText("SSID"), ssid))
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, WidgetConfig.default.remoteDataConfig))
                assertEquals("first", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
                ssid = "second"
                inputs.emit(ReconciledWifiInputs(Connected, WidgetConfig.default.remoteDataConfig))
                assertEquals("second", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
            }
        }

    @Test fun `obsolete suspending computation cannot publish stale state`() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val cancelled = CompletableDeferred<Unit>()
            var calls = 0
            coEvery { propertyProvider(any(), any(), any()) } coAnswers {
                if (++calls == 1) {
                    started.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled.complete(Unit)
                    }
                }
                listOf(WifiPropertyPresentation(SubscriptableText("SSID"), "latest"))
            }
            val provider = provider()
            provider.wifiState.test {
                awaitItem()
                inputs.emit(ReconciledWifiInputs(Connected, WidgetConfig.default.remoteDataConfig))
                started.await()
                inputs.emit(ReconciledWifiInputs(ConnectedInactive, WidgetConfig.default.remoteDataConfig))
                cancelled.await()
                assertEquals("latest", awaitItem().asConnectedOrNull!!.propertyPresentations.single().value)
                assertEquals(WifiStatus.ConnectedInactive, provider.wifiState.value.status)
            }
        }
}
