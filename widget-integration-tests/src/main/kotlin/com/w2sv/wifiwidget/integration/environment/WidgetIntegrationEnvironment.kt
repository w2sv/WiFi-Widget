package com.w2sv.wifiwidget.integration.environment

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.hilt.work.HiltWorkerFactory
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Operation
import com.w2sv.domain.networking.WifiStatus
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.wifiwidget.integration.environment.http.TestRemoteHttpResponses
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Coordinates persistent state, HTTP fixtures, launcher UI, and work for one integration test. */
class WidgetIntegrationEnvironment(workerFactory: HiltWorkerFactory, val http: TestRemoteHttpResponses) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    val launcher = WidgetLauncherEnvironment(instrumentation, context, ::diagnostics)
    val work = WidgetWorkEnvironment(context, workerFactory) { description, condition ->
        await(description, condition = condition)
    }
    private lateinit var dependencies: WidgetIntegrationDependencies

    val configSource get() = dependencies.widgetConfigSource()
    val widgetManager get() = dependencies.widgetManager()
    val repository get() = dependencies.remoteNetworkDataRepository()

    fun start() {
        dependencies = EntryPointAccessors.fromApplication(context, WidgetIntegrationDependencies::class.java)
        http.reset()
        setConfig(widgetConfig())
        work.initialize()
        work.reset()
        launcher.prepare()

        prepareWifi()
        awaitUsableWifi()

        dependencies.remoteDataWidgetObserver().initialize()
        // Repeated initialization must leave the observer with one subscription.
        dependencies.remoteDataWidgetObserver().initialize()
    }

    fun close() {
        val failures = mutableListOf<Throwable>()
        fun attempt(action: () -> Unit): Boolean {
            try {
                action()
                return true
            } catch (failure: Throwable) {
                failures.add(failure)
                return false
            }
        }

        fun cancelWork() {
            val cancellations = mutableListOf<Operation>()
            if (work.isInitialized) {
                WidgetWorkEnvironment.UNIQUE_WORK_NAMES.forEach { name ->
                    attempt { cancellations.add(work.cancel(name)) }
                }
            }
            // Do not wait for work cancellation while an HTTP interceptor is still gated.
            attempt { http.releaseGates() }
            cancellations.forEach { operation ->
                attempt { work.awaitCancellation(operation) }
            }
            // Cancellation signals the coroutine but does not wait for an interceptor blocked in HTTP.
            attempt { http.awaitIdle() }
        }

        // A queued widget broadcast can enqueue work after cancellation if it has not run yet.
        attempt { launcher.awaitBroadcastIdle() }
        cancelWork()
        attempt { launcher.clearExistingWidgets() }
        if (::dependencies.isInitialized) attempt { setConfig(widgetConfig()) }
        // Removing the last widget invokes provider callbacks that can cancel or enqueue work.
        attempt { launcher.awaitBroadcastIdle() }
        cancelWork()
        if (work.isInitialized) attempt { work.prune() }
        val cleanupDiagnostics = if (failures.isEmpty()) null else runCatching { diagnostics() }.getOrNull()
        attempt { work.shutdown() }
        if (failures.isEmpty()) attempt { http.reset() }
        if (failures.isNotEmpty()) {
            val primary = failures.first()
            failures.drop(1).forEach(primary::addSuppressed)
            cleanupDiagnostics?.let { primary.addSuppressed(AssertionError("Cleanup state: $it")) }
            throw primary
        }
    }

    fun setConfig(config: WidgetConfig) {
        runBlocking {
            dependencies.widgetConfigDataSource().update { config }
            configSource.flow.first { it == config }
        }
        check(configSource.blockingSnapshot() == config) { "Configuration was not persisted: ${configSource.blockingSnapshot()}" }
    }

    fun changeConfig(transform: (WidgetConfig) -> WidgetConfig): WidgetConfig {
        val previous = configSource.blockingSnapshot()
        val current = transform(previous)
        setConfig(current)
        widgetManager.applyConfigurationChange(previous, current)
        return current
    }

    fun awaitRepositoryIsp(expected: String) =
        await("repository ISP '$expected'") { repository.data.value.ipApiData?.isp == expected }

    fun awaitRequest(endpoint: TestRemoteHttpResponses.Endpoint, count: Int) =
        await("$endpoint request count $count") { http.count(endpoint) >= count }

    private fun await(
        description: String,
        timeoutMs: Long = 30_000,
        condition: () -> Boolean
    ) =
        launcher.await(description, timeoutMs, condition)

    private fun prepareWifi() {
        fun shell(command: String): String =
            ParcelFileDescriptor.AutoCloseInputStream(
                instrumentation.uiAutomation.executeShellCommand(command)
            ).bufferedReader().use { it.readText().trim() }

        val wifiManager = context.getSystemService(WifiManager::class.java)
        if (shell("settings get global captive_portal_mode") != "0") {
            // Reconnect once so Android applies the disabled validation probes to a new connection.
            shell("settings put global captive_portal_mode 0")
            check(shell("settings get global captive_portal_mode") == "0") {
                "Failed to disable captive portal detection"
            }

            if (wifiManager.isWifiEnabled) {
                shell("svc wifi disable")
                await("Wi-Fi disabled") { !wifiManager.isWifiEnabled }
            }
        }

        if (!wifiManager.isWifiEnabled) {
            shell("svc wifi enable")
            await("Wi-Fi enabled") { wifiManager.isWifiEnabled }
        }

        // A fresh managed emulator can see AndroidWifi before it has a saved connection.
        if (Build.HARDWARE == "ranchu" && !hasUsableWifi() && shell("cmd wifi list-networks") == "No networks") {
            shell("cmd wifi connect-network AndroidWifi open")
        }
    }

    private fun awaitUsableWifi() =
        await("connected, validated Wi-Fi default route", timeoutMs = 60_000, condition = ::hasUsableWifi)

    private fun hasUsableWifi(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return dependencies.wifiStatusSource().snapshot() == WifiStatus.Connected &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun diagnostics(): String {
        val data = if (::dependencies.isInitialized) repository.data.value else null
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val network = connectivity.activeNetwork
        val capabilities = network?.let(connectivity::getNetworkCapabilities)
        val status = if (::dependencies.isInitialized) runCatching { dependencies.wifiStatusSource().snapshot() }.getOrNull() else null
        return "repository=$data, work=${work.diagnostics()}, HTTP=${http.recordedRequests()}, " +
            "wifiStatus=$status, network=$network, capabilities=$capabilities, ${launcher.diagnostics()}"
    }
}
