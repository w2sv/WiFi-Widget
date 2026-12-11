package com.w2sv.domain.networking

import kotlinx.coroutines.flow.Flow

/**
 * Provides synchronous snapshots and reactive updates of Wi-Fi connectivity, including
 * default-egress changes relevant to remotely fetched network data. Callers that need a
 * one-time status can avoid the callback lifetime owned by a flow subscription.
 *
 * [AccessPointConnectionSource] resolves the associated AP's identity using these connectivity
 * signals. General Wi-Fi status alone does not identify a Basic Service Set.
 *
 * Wi-Fi status collectors share a callback registration while subscribed. Default egress
 * has its own cold stream because it can change while Wi-Fi status stays the same.
 */
interface WifiStatusSource {

    /** Returns the current Wi-Fi status without registering connectivity callbacks. */
    fun snapshot(): WifiStatus

    /**
     * Returns the selected connected Wi-Fi network's process-local identity, or null when Wi-Fi
     * is absent or ambiguous. Equal status values do not imply equal network identities.
     */
    fun connectedWifiIdentity(): Long?

    /**
     * Emits the initial Wi-Fi status and subsequent connectivity updates.
     * Consecutive emissions may be identical. Reassociation and changes in identifier availability
     * can affect local Wi-Fi properties while both status and Android network identity stay equal.
     * Consumers resolving those properties must deduplicate after taking their own snapshot.
     */
    val status: Flow<WifiStatus>

    /**
     * Signals changes to the default network's identity or INTERNET capability, including
     * transitions to and from having no default network. The initial state is the baseline;
     * unchanged initial callbacks do not emit.
     */
    val defaultEgressChanges: Flow<Unit>
}
