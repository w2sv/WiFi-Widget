package com.w2sv.widget

import com.w2sv.common.di.qualifier.AppDefaultScope
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.AccessPointConnectionSource
import com.w2sv.domain.networking.NetworkAvailabilitySnapshot
import com.w2sv.domain.networking.NetworkAvailabilitySource
import com.w2sv.domain.networking.RemoteNetworkDataRepository
import com.w2sv.domain.networking.WifiStatus
import com.w2sv.domain.networking.WifiStatusSource
import com.w2sv.domain.widget.WidgetConfigSource
import com.w2sv.domain.widget.WidgetManager
import com.w2sv.domain.widget.WidgetStatus
import com.w2sv.kotlinutils.coroutines.runOrHandle
import com.w2sv.widget.refreshing.WifiWidgetWorkScheduler
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import slimber.log.e

/**
 * Observes published remote-data and connected Wi-Fi changes for launcher widgets.
 *
 * This application-scoped observer handles changes independently of the component that
 * initiated them. Its remote-data subscription is established during application startup, before
 * initialization returns.
 *
 * The initial StateFlow emission is skipped because it represents the current baseline rather
 * than a new change. Android widget callbacks and recovery workers provide additional
 * opportunities to restore data after process recreation. Workers also request rendering for
 * observed data changes and await Glance dispatch before normal completion.
 *
 * The Wi-Fi and default-route subscriptions run only while this process has installed widgets;
 * the widget provider starts or stops them as widgets are added or removed. A killed process cannot receive
 * callbacks, so later widget renders still reconcile the current Wi-Fi identity independently.
 * Default-route events reconcile repository state and may enqueue recovery; HTTP remains in the
 * worker.
 */
@Singleton
class RemoteDataWidgetObserver @Inject internal constructor(
    private val remoteNetworkDataRepository: RemoteNetworkDataRepository,
    private val wifiStatusSource: WifiStatusSource,
    private val accessPointConnectionSource: AccessPointConnectionSource,
    private val networkAvailabilitySource: NetworkAvailabilitySource,
    private val widgetConfigSource: WidgetConfigSource,
    private val workScheduler: WifiWidgetWorkScheduler,
    private val widgetManager: WidgetManager,
    private val widgetStatus: WidgetStatus,
    @AppDefaultScope private val scope: CoroutineScope
) {
    private var initialized = false
    private var wifiObservationJob: Job? = null
    private var defaultEgressObservationJob: Job? = null

    /** Starts the remote-data subscription once and observes networks while widgets are installed. */
    @Synchronized
    fun initialize() {
        if (initialized) return
        initialized = true
        // UNDISPATCHED consumes StateFlow's baseline before callers can publish a new value.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            remoteNetworkDataRepository.data.drop(1).collect {
                runOrHandle(onFailure = { exception ->
                    e { "Failed requesting widget render after remote-data change: error=$exception" }
                }) {
                    if (widgetStatus.hasInstalledWidgets) {
                        widgetManager.render()
                    }
                }
            }
        }
        if (widgetStatus.hasInstalledWidgets) {
            startNetworkObservation()
            // A recreated process need not receive APPWIDGET_UPDATE or a new default-route callback.
            // Reconcile the baseline once. Recovery uses unique KEEP work if onUpdate also runs.
            // Render-only Glance updates never schedule recovery.
            scope.launch {
                runOrHandle(onFailure = { exception ->
                    e { "Failed scheduling widget recovery after process recreation: error=$exception" }
                }) {
                    scheduleRecoveryAfterWifiChange()
                }
            }
        }
    }

    /** Starts network observation after a widget is added or restored, without duplicate collectors. */
    @Synchronized
    fun onWidgetsAvailable() {
        if (!initialized) initialize()
        startNetworkObservation()
    }

    /** Releases both network callbacks after the last widget is removed. */
    @Synchronized
    fun onLastWidgetRemoved() {
        wifiObservationJob?.cancel()
        wifiObservationJob = null
        defaultEgressObservationJob?.cancel()
        defaultEgressObservationJob = null
    }

    private fun startNetworkObservation() {
        if (wifiObservationJob?.isActive != true) {
            wifiObservationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                observeWifiConnections()
            }
        }
        if (defaultEgressObservationJob?.isActive != true) {
            defaultEgressObservationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                observeDefaultEgress()
            }
        }
    }

    /** Tracks general connectivity, network identity, and AP identity for presentation invalidation. */
    private suspend fun observeWifiConnections() {
        var previous: ObservedWifiConnection? = null
        // Wi-Fi observations also cover reassociation and changes to identifier availability.
        wifiStatusSource.status.collect { status ->
            runOrHandle(onFailure = { exception ->
                e { "Failed requesting widget render after Wi-Fi change: error=$exception" }
            }) {
                val current = ObservedWifiConnection(
                    status = status,
                    identity = wifiStatusSource.connectedWifiIdentity(),
                    accessPoint = accessPointConnectionSource.snapshot()
                )
                val before = previous
                if (before != null && before != current && widgetStatus.hasInstalledWidgets) {
                    // Presentation reconciles its own route before exposing remote rows.
                    widgetManager.render()
                    if (status.isConnected && (before.status != status || before.identity != current.identity)) {
                        scheduleRecoveryAfterWifiChange()
                    }
                }
                previous = current
            }
        }
    }

    /** A VPN default can remain unchanged while Wi-Fi reconnects and makes widget HTTP eligible. */
    private suspend fun scheduleRecoveryAfterWifiChange() {
        if (!networkAvailabilitySource().canRefreshWidgetRemoteData) return

        val config = widgetConfigSource.snapshot().remoteDataConfig
        if (remoteNetworkDataRepository.needsRecovery(config)) {
            workScheduler.enqueueRecovery()
        }
    }

    /** Reconciles default-route changes even when the connected Wi-Fi identity stays the same. */
    private suspend fun observeDefaultEgress() {
        var previous: ObservedDefaultEgress? = null
        wifiStatusSource.defaultEgressChanges.collect {
            runOrHandle(onFailure = { exception -> e { "Failed reconciling widget after default-route change: error=$exception" } }) {
                val availability = networkAvailabilitySource()
                val current = ObservedDefaultEgress(
                    availability.defaultNetworkIdentity,
                    availability.hasUsableDefaultNetwork,
                    availability.isDirectWifiDefaultNetwork,
                    availability.isVpnDefaultNetwork
                )
                if (current == previous || !widgetStatus.hasInstalledWidgets) {
                    return@collect
                }

                reconcileDefaultEgress(availability)
                previous = current
            }
        }
    }

    /** Schedules recovery only for widget-eligible egress and renders when reconciliation publishes no data change. */
    private suspend fun reconcileDefaultEgress(availability: NetworkAvailabilitySnapshot) {
        val config = widgetConfigSource.snapshot().remoteDataConfig
        val before = remoteNetworkDataRepository.data.value
        val needsRecovery = remoteNetworkDataRepository.needsRecovery(config)
        // Publication already requests a render through the data collector. When it stays equal,
        // availability or local routing may still change rows.
        if (before == remoteNetworkDataRepository.data.value) {
            widgetManager.render()
        }
        if (availability.canRefreshWidgetRemoteData && needsRecovery) {
            workScheduler.enqueueRecovery()
        }
    }
}

/** The network identity, AP association, and status can each change independently. */
private data class ObservedWifiConnection(val status: WifiStatus, val identity: Long?, val accessPoint: AccessPointConnection)

/** Tracks the default route's identity, usability, and transport-dependent presentation eligibility. */
private data class ObservedDefaultEgress(val identity: Long?, val isUsable: Boolean, val isDirectWifi: Boolean, val isVpn: Boolean)
