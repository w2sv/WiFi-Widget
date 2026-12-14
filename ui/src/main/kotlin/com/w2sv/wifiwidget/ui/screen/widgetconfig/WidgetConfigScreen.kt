package com.w2sv.wifiwidget.ui.screen.widgetconfig

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.w2sv.composed.ui.platform.isLandscapeModeActive
import com.w2sv.composed.ui.unit.dpIfOrZero
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.wifiwidget.ui.designsystem.AppSnackbarHost
import com.w2sv.wifiwidget.ui.screen.widgetconfig.editing.ConfigEditState
import com.w2sv.wifiwidget.ui.screen.widgetconfig.editing.EditingFabButtonRow
import com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties.AccessPointSheetPage
import com.w2sv.wifiwidget.ui.util.PreviewFormFactors
import com.w2sv.wifiwidget.ui.util.WifiWidgetPreview
import kotlinx.coroutines.flow.emptyFlow

@PreviewFormFactors
@Composable
private fun WidgetConfigScreenPrev() {
    WifiWidgetPreview {
        WidgetConfigScreen(
            config = WidgetConfig.default,
            updateConfig = {},
            configEditState = ConfigEditState(
                { true },
                { WidgetConfig.default },
                {},
                {},
                emptyFlow()
            ),
            showDialog = {},
            accessPointConnection = AccessPointConnection.Disconnected,
            openAccessPointSheet = {},
            onBackButtonClick = {},
            state = LazyListState(firstVisibleItemIndex = 0)
        )
    }
}

@Composable
internal fun WidgetConfigScreen(
    config: WidgetConfig,
    updateConfig: UpdateWidgetConfig,
    configEditState: ConfigEditState,
    showDialog: (WidgetConfigDialog) -> Unit,
    accessPointConnection: AccessPointConnection,
    openAccessPointSheet: (AccessPointSheetPage) -> Unit,
    onBackButtonClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCloseIcon: Boolean = false,
    state: LazyListState = rememberLazyListState()
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = { Text(stringResource(R.string.widget_configuration)) },
                collapsedHeight = 56.dp,
                navigationIcon = {
                    IconButton(onClick = onBackButtonClick) {
                        Icon(
                            imageVector = if (showCloseIcon) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(if (showCloseIcon) R.string.close else R.string.navigate_back)
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { AppSnackbarHost() },
        floatingActionButton = {
            EditingFabButtonRow(
                configEditState = configEditState,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(
                        top = 8.dp, // Snackbar padding
                        end = dpIfOrZero(isLandscapeModeActive) { 38.dp }
                    )
            )
        },
        contentWindowInsets = WindowInsets()
    ) { paddingValues ->
        WidgetConfigList(
            state = state,
            config = config,
            updateConfig = updateConfig,
            showDialog = showDialog,
            accessPointConnection = accessPointConnection,
            openAccessPointSheet = openAccessPointSheet,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        )
    }
}
