package com.w2sv.wifiwidget.integration

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.work.WorkInfo
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.AccessPointConnectionSource
import com.w2sv.domain.networking.RemoteRefreshResult
import com.w2sv.domain.widget.WidgetUtility
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.integration.environment.WidgetWorkEnvironment
import com.w2sv.wifiwidget.integration.environment.http.TestRemoteHttpResponses
import com.w2sv.wifiwidget.integration.environment.widgetConfig
import com.w2sv.wifiwidget.testing.launcher.GridCells
import com.w2sv.wifiwidget.testing.launcher.LauncherDevice
import com.w2sv.wifiwidget.ui.WidgetConfigActivity
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class WidgetConfigurationIntegrationTest : WidgetIntegrationTestBase() {
    @Inject lateinit var accessPointConnectionSource: AccessPointConnectionSource

    @Test
    fun `applying an access point name and removing it updates the pinned widget`() {
        val device = LauncherDevice()
        val automation = device.instrumentation.uiAutomation
        automation.grantRuntimePermission(device.appPackage, Manifest.permission.ACCESS_COARSE_LOCATION)
        automation.grantRuntimePermission(device.appPackage, Manifest.permission.ACCESS_FINE_LOCATION)
        automation.grantRuntimePermission(device.appPackage, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        val accessPoint = device.awaitValue("identifiable Wi-Fi access point") {
            accessPointConnectionSource.snapshot() as? AccessPointConnection.Identified
        }
        val bssid = accessPoint.bssid
        val name = "Test access point"
        env.setConfig(widgetConfig(WifiProperty.BSSID).withDisabledPropertiesAtEnd())
        val widgetId = env.launcher.pinWidget()
        with(env.launcher) {
            awaitWidgetText(bssid.value)
            await("raw BSSID label") { widgetHasLabel("BSSID") }
        }

        device.editAccessPointNames(widgetId, AccessPointNames.Empty.with(bssid, name, accessPoint.ssid)) {
            findConfigItem(By.text("Name current access point")).click()
            find(By.clazz(EditText::class.java)).text = name
            find(By.text("Save")).click()
        }
        with(env.launcher) {
            awaitWidgetText(name)
            await("named access point with its BSSID") {
                widgetHasLabel("Access point") && widgetHasText(name) && widgetHasText(bssid.value)
            }
        }

        device.editAccessPointNames(widgetId, AccessPointNames.Empty) {
            findConfigItem(By.text("Manage")).click()
            find(By.desc("Remove name for $name")).click()
            find(By.text("No access point names yet."))
            ui.pressBack()
        }
        with(env.launcher) {
            awaitWidgetText(bssid.value)
            await("raw BSSID restored after name removal") {
                widgetHasLabel("BSSID") && widgetHasText(bssid.value) && widgetTextAbsent(name)
            }
        }
    }

    private fun LauncherDevice.editAccessPointNames(
        widgetId: Int,
        expected: AccessPointNames,
        edit: LauncherDevice.() -> Unit
    ) {
        val intent = Intent(instrumentation.targetContext, WidgetConfigActivity::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        ActivityScenario.launch<WidgetConfigActivity>(intent).use {
            findConfigItem(By.desc("Expand BSSID settings.").enabled(true)).click()
            edit()
            find(By.text("Apply")).click()
            find(By.text("Updated widget configuration."))
            assertEquals(expected, env.configSource.blockingSnapshot().accessPointNames)
        }
    }

    private fun LauncherDevice.find(selector: BySelector): UiObject2 =
        awaitValue(selector.toString()) { ui.findObject(selector) }

    private fun LauncherDevice.findConfigItem(selector: BySelector): UiObject2 =
        awaitValue(selector.toString()) {
            ui.findObject(selector) ?: run {
                ui.findObject(By.scrollable(true))?.scroll(Direction.DOWN, 0.3f)
                null
            }
        }

    /**
     * When only local presentation settings change, the pinned widget should reflect the persisted
     * configuration without fetching remote data or scheduling immediate work. This keeps ordinary
     * layout and utility edits responsive and free of unnecessary network traffic.
     */
    @Test
    fun `presentation changes render without remote requests or immediate work`() {
        env.setConfig(widgetConfig(WifiProperty.ISP))
        http.respondWithIpApi("Baseline ISP")
        assertEquals(RemoteRefreshResult.Complete, runBlocking { env.repository.refresh() })
        env.launcher.pinWidget(GridCells(3, 3))
        env.launcher.awaitWidgetText("Baseline ISP")
        assertFalse(env.launcher.widgetHasLabel("Frequency"))
        val requestsBefore = http.recordedRequests()
        val workBefore = env.work.infos(WidgetWorkEnvironment.IMMEDIATE_WORK).map { it.id }.toSet()

        val changed = env.changeConfig { previous ->
            previous.withUpdatedPropertyEnablement(WifiProperty.Frequency, true).copy(
                propertyOrder = listOf(WifiProperty.Frequency, WifiProperty.ISP) +
                    previous.propertyOrder.filterNot { it == WifiProperty.Frequency || it == WifiProperty.ISP },
                utilities = previous.utilities + (WidgetUtility.RefreshTimeDisplay to true)
            )
        }

        env.launcher.await("Frequency shown before ISP") {
            env.launcher.widgetLabelsInOrder("Frequency", "ISP")
        }
        assertEquals(changed, env.configSource.blockingSnapshot())
        assertEquals(requestsBefore, http.recordedRequests())
        assertEquals(workBefore, env.work.infos(WidgetWorkEnvironment.IMMEDIATE_WORK).map { it.id }.toSet())
    }

    /**
     * Changing required remote properties must render the new configuration and remove obsolete
     * data while HTTP is still pending. This keeps the widget current even when a refresh is slow.
     */
    @Test
    fun `remote requirement change renders before delayed HTTP completes`() {
        env.setConfig(widgetConfig(WifiProperty.ISP))
        http.respondWithIpApi("Old ISP")
        assertEquals(RemoteRefreshResult.Complete, runBlocking { env.repository.refresh() })
        env.launcher.pinWidget()
        env.launcher.awaitWidgetText("Old ISP")
        val recoveryWorkBefore = env.work.infos(WidgetWorkEnvironment.RECOVERY_WORK).map { it.id }.toSet()
        val immediateWorkBefore = env.work.infos(WidgetWorkEnvironment.IMMEDIATE_WORK).map { it.id }.toSet()
        val gate = http.respondWithDelayedIpApi("New ISP")
        val recovery = try {
            val changed = env.changeConfig {
                it.withUpdatedPropertyEnablement(WifiProperty.ISP, false)
                    .withUpdatedPropertyEnablement(WifiProperty.ASN, true)
                    .let { current -> current.copy(utilities = current.utilities + (WidgetUtility.RefreshTimeDisplay to true)) }
            }
            val recovery = env.work.awaitNewWork(WidgetWorkEnvironment.RECOVERY_WORK, recoveryWorkBefore)
            env.work.satisfyConstraints(recovery)
            env.awaitRequest(TestRemoteHttpResponses.Endpoint.IpApi, 2)
            env.launcher.await("old ISP removed while HTTP is held") {
                env.launcher.widgetTextAbsent("Old ISP")
            }
            assertEquals(changed, env.configSource.blockingSnapshot())
            assertFalse(env.repository.data.value.ipApiData?.isp == "Old ISP")
            assertEquals(immediateWorkBefore, env.work.infos(WidgetWorkEnvironment.IMMEDIATE_WORK).map { it.id }.toSet())
            recovery
        } finally {
            gate.countDown()
        }
        env.work.awaitWork(recovery.id, WorkInfo.State.SUCCEEDED)
        env.launcher.await("new ASN shown") { env.launcher.widgetHasText("AS424242") }
    }
}
