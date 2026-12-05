package com.w2sv.wifiwidget.ui.screen.widgetconfig

import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.AccessPointConnectionSource
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.BssidParser
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WidgetConfigDataSource
import com.w2sv.domain.widget.WidgetManager
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.wifiwidget.test.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WidgetConfigViewModelTest {
    private val bssidParser = BssidParser { error("Unexpected BSSID parsing") }

    @get:Rule val mainDispatcherRule = MainDispatcherRule(UnconfinedTestDispatcher())

    private val persisted = MutableStateFlow(WidgetConfig.default)
    private val accessPointConnectionSource = mockk<AccessPointConnectionSource> {
        every { connection } returns emptyFlow()
        every { snapshot() } returns AccessPointConnection.Disconnected
    }
    private val dataSource = mockk<WidgetConfigDataSource> {
        every { config } returns persisted
        coEvery { update(any()) } coAnswers {
            persisted.value = firstArg<(WidgetConfig) -> WidgetConfig>()(persisted.value)
        }
    }
    var configurationChangeHasBeenApplied = false
    private val actions = mockk<WidgetManager>(relaxed = true) {
        every { applyConfigurationChange(any(), any()) } answers { configurationChangeHasBeenApplied = true }
    }

    @Test fun `connection starts with a synchronous snapshot and updates from the source`() =
        runTest {
            val initial = AccessPointConnection.Unidentified(Ssid("Office"))
            val identified = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Office"))
            val updates = MutableStateFlow<AccessPointConnection>(initial)
            every { accessPointConnectionSource.snapshot() } returns initial
            every { accessPointConnectionSource.connection } returns updates
            val viewModel = WidgetConfigViewModel(dataSource, actions, accessPointConnectionSource, bssidParser)

            assertEquals(initial, viewModel.accessPointConnection.value)
            assertEquals(0, updates.subscriptionCount.value)
            val observing = backgroundScope.launch(mainDispatcherRule.dispatcher) {
                assertEquals(identified, viewModel.accessPointConnection.first { it != initial })
            }
            updates.value = identified
            observing.join()
            verify(exactly = 1) { accessPointConnectionSource.snapshot() }
        }

    @Test fun `successful commit calls applyConfigurationChange before emitting on changesHaveBeenCommitted`() =
        runTest {
            val viewModel = WidgetConfigViewModel(dataSource, actions, accessPointConnectionSource, bssidParser)
            val previous = persisted.value
            val edited = previous.withUpdatedPropertyPosition(0, 1)

            val notified = backgroundScope.launch(mainDispatcherRule.dispatcher) {
                assertEquals(edited, viewModel.changesHaveBeenCommitted.first())
                assertTrue(configurationChangeHasBeenApplied)
            }

            viewModel.reversibleConfig.value = edited
            viewModel.reversibleConfig.commit()
            notified.join()

            assertEquals(edited, persisted.value)
            verify(exactly = 1) { actions.applyConfigurationChange(previous, edited) }
        }

    @Test fun `failed persistence has no widget side effects or commit notification`() =
        runTest {
            coEvery { dataSource.update(any()) } throws IllegalStateException("write failed")
            val viewModel = WidgetConfigViewModel(dataSource, actions, accessPointConnectionSource, bssidParser)
            val notifications = mutableListOf<WidgetConfig>()
            backgroundScope.launch(mainDispatcherRule.dispatcher) {
                viewModel.changesHaveBeenCommitted.collect { notifications += it }
            }
            viewModel.reversibleConfig.value = persisted.value.withUpdatedPropertyPosition(0, 1)

            assertFailsWith<IllegalStateException> { viewModel.reversibleConfig.commit() }

            assertEquals(WidgetConfig.default, persisted.value)
            assertTrue(notifications.isEmpty())
            verify(exactly = 0) { actions.applyConfigurationChange(any(), any()) }
        }

    @Test fun `external applied change updates a clean editor`() =
        runTest {
            val viewModel = WidgetConfigViewModel(dataSource, actions, accessPointConnectionSource, bssidParser)
            val externallyApplied = WidgetConfig.default.withUpdatedPropertyPosition(0, 1)

            persisted.value = externallyApplied

            assertEquals(externallyApplied, viewModel.reversibleConfig.value)
            assertEquals(false, viewModel.reversibleConfig.isDirty.value)
        }

    @Test fun `Apply persists access point names and Reset restores the applied mappings`() =
        runTest {
            val bssid = Bssid("aa:bb:cc:dd:ee:ff")
            val initial = persisted.value
            val viewModel = WidgetConfigViewModel(dataSource, actions, accessPointConnectionSource, bssidParser)
            val named = initial.copy(
                accessPointNames = AccessPointNames.Empty.with(bssid, "Office")
            )
            viewModel.reversibleConfig.value = named
            assertEquals(initial, persisted.value)

            viewModel.reversibleConfig.commit()

            assertEquals(named, persisted.value)
            assertEquals(initial.remoteDataConfig, named.remoteDataConfig)
            verify(exactly = 1) { actions.applyConfigurationChange(initial, named) }

            viewModel.reversibleConfig.update { it.copy(accessPointNames = it.accessPointNames.without(bssid)) }
            assertEquals(AccessPointNames.Empty, viewModel.reversibleConfig.value.accessPointNames)
            viewModel.reversibleConfig.revert()
            assertEquals(named, viewModel.reversibleConfig.value)
        }
}
