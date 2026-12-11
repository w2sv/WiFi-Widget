package com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.w2sv.composed.ui.focus.rememberFocusClearingController
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.BssidParser
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.wifiwidget.ui.screen.widgetconfig.UpdateWidgetConfig

@Composable
internal fun AccessPointManagementSheet(
    names: AccessPointNames,
    updateConfig: UpdateWidgetConfig,
    connection: AccessPointConnection,
    initialPage: AccessPointSheetPage,
    bssidParser: BssidParser,
    onDismiss: () -> Unit
) {
    val focusClearing = rememberFocusClearingController()
    val state = rememberAccessPointSheetState(initialPage) {
        focusClearing.requestClearFocus()
        onDismiss()
    }
    val pageStates = rememberSaveableStateHolder()
    val exitEditor = {
        focusClearing.requestClearFocus()
        val page = state.currentPage
        state.exitEditor()
        if (page != state.currentPage) pageStates.removeState(page)
    }
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    ModalBottomSheet(
        onDismissRequest = state::onSheetDismissed,
        sheetState = state.sheetState,
        sheetGesturesEnabled = !state.isDismissing,
        contentWindowInsets = { WindowInsets.safeDrawing },
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !state.isNestedEditor && !state.isDismissing,
            shouldDismissOnClickOutside = !state.isDismissing
        )
    ) {
        focusClearing.Bind(clearOnKeyboardHidden = true)
        BackHandler(enabled = state.isNestedEditor, onBack = exitEditor)
        AnimatedContent(
            targetState = state.currentPage,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = { accessPointPageTransition(forward) }
        ) { page ->
            val enabled = page == state.currentPage && !state.isDismissing
            pageStates.SaveableStateProvider(page) {
                when (page) {
                    AccessPointSheetPage.Overview -> {
                        AccessPointOverview(
                            names = names,
                            connection = connection,
                            openEditor = state::openEditor,
                            remove = { bssid -> updateConfig { copy(accessPointNames = accessPointNames.without(bssid)) } },
                            enabled = enabled
                        )
                    }

                    is AccessPointSheetPage.Editor -> AccessPointNameEditor(
                        target = page,
                        names = names,
                        bssidParser = bssidParser,
                        focusClearing = focusClearing,
                        save = { bssid, name ->
                            if (page == state.currentPage && !state.isDismissing) {
                                updateConfig { copy(accessPointNames = accessPointNames.with(bssid, name, page.ssid)) }
                                exitEditor()
                            }
                        },
                        cancel = exitEditor,
                        enabled = enabled
                    )
                }
            }
        }
    }
}

private fun AnimatedContentTransitionScope<AccessPointSheetPage>.accessPointPageTransition(forward: Int): ContentTransform {
    val direction = if (targetState == AccessPointSheetPage.Overview) -forward else forward

    val enter = slideInHorizontally(tween(220)) { direction * it / 8 } + fadeIn(tween(180))
    val exit = slideOutHorizontally(tween(220)) { -direction * it / 8 } + fadeOut(tween(120))

    return (enter togetherWith exit).using(SizeTransform(clip = false) { _, _ -> tween(220) })
}
