package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import android.os.Parcelable
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize

@Parcelize
internal sealed interface AccessPointSheetPage : Parcelable {
    data object Overview : AccessPointSheetPage

    // The session ID gives each editor opening its own saveable draft while surviving recreation.
    data class Editor(
        val bssid: Bssid? = null,
        val ssid: Ssid? = null,
        val fromCurrentAccessPoint: Boolean = false,
        private val sessionId: String = UUID.randomUUID().toString()
    ) : AccessPointSheetPage {

        constructor(
            bssid: Bssid,
            currentAccessPoint: AccessPointConnection.Identified?,
            fromCurrentAccessPoint: Boolean = false
        ) : this(
            bssid = bssid,
            ssid = currentAccessPoint?.takeIf { it.bssid == bssid }?.ssid,
            fromCurrentAccessPoint = fromCurrentAccessPoint
        )
    }
}

@Composable
internal fun rememberAccessPointSheetState(initialPage: AccessPointSheetPage, onDismiss: () -> Unit): AccessPointSheetState {
    val currentPage = rememberSaveable(initialPage) { mutableStateOf(initialPage) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    return remember(initialPage, currentPage, sheetState, scope) {
        AccessPointSheetState(initialPage, currentPage, sheetState, scope) { currentOnDismiss() }
    }
}

internal class AccessPointSheetState(
    private val initialPage: AccessPointSheetPage,
    currentPageState: MutableState<AccessPointSheetPage>,
    val sheetState: SheetState,
    private val scope: CoroutineScope,
    private val onDismiss: () -> Unit
) {
    var currentPage by currentPageState
        private set

    val isNestedEditor: Boolean
        get() = initialPage == AccessPointSheetPage.Overview && currentPage is AccessPointSheetPage.Editor

    private enum class Dismissal { Idle, Hiding, Dismissed }

    private var dismissal by mutableStateOf(Dismissal.Idle)
    val isDismissing: Boolean
        get() = dismissal != Dismissal.Idle

    fun openEditor(editor: AccessPointSheetPage.Editor) {
        if (!isDismissing && currentPage == AccessPointSheetPage.Overview) currentPage = editor
    }

    fun exitEditor() {
        if (isDismissing || currentPage !is AccessPointSheetPage.Editor) return
        if (isNestedEditor) {
            currentPage = AccessPointSheetPage.Overview
        } else {
            dismiss()
        }
    }

    fun dismiss() {
        if (isDismissing || (sheetState.isAnimationRunning && sheetState.targetValue == SheetValue.Hidden)) return
        dismissal = Dismissal.Hiding
        scope.launch {
            try {
                sheetState.hide()
                onSheetDismissed()
            } finally {
                // An interrupted hide leaves the sheet available for another dismissal attempt.
                if (dismissal == Dismissal.Hiding) dismissal = Dismissal.Idle
            }
        }
    }

    fun onSheetDismissed() {
        // Material can call back after an interrupted animation as well as a completed one.
        if (dismissal == Dismissal.Dismissed ||
            sheetState.isVisible ||
            sheetState.isAnimationRunning ||
            sheetState.targetValue != SheetValue.Hidden
        ) {
            return
        }
        dismissal = Dismissal.Dismissed
        onDismiss()
    }
}
