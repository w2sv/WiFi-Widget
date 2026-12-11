package com.w2sv.wifiwidget.ui.screen.widgetconfig

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.theme.WifiWidgetTheme
import org.junit.Rule

abstract class WidgetConfigControlsFixture {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    protected var config by mutableStateOf(WidgetConfig.default)
    private var dialog by mutableStateOf<WidgetConfigDialog?>(null)
    protected val updates = mutableListOf<WidgetConfig>()
    internal val openedDialogs = mutableListOf<WidgetConfigDialog>()
    private val updateConfig: UpdateWidgetConfig = { transform ->
        config = config.transform()
        updates += config
    }
    protected val list get() = composeRule.onNodeWithTag("widget_config_list")

    protected fun setContent(listState: LazyListState? = null) {
        composeRule.setContent {
            WifiWidgetTheme(useDynamicColors = false) {
                CompositionLocalProvider(LocalSnackbarHostState provides remember { SnackbarHostState() }) {
                    WidgetConfigList(
                        state = listState ?: rememberLazyListState(),
                        config = config,
                        updateConfig = updateConfig,
                        showDialog = {
                            dialog = it
                            openedDialogs += it
                        },
                        accessPointConnection = AccessPointConnection.Disconnected,
                        openAccessPointSheet = {}
                    )
                    dialog?.let { active ->
                        WidgetConfigDialog(
                            dialog = active,
                            updateDialog = { dialog = it },
                            updateConfig = updateConfig,
                            onDismissRequest = { dialog = null }
                        )
                    }
                }
            }
        }
    }

    protected fun string(res: Int, vararg args: Any) =
        composeRule.activity.getString(res, *args)
}
