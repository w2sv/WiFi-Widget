package com.w2sv.wifiwidget.ui.util

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Devices.PHONE
import androidx.compose.ui.tooling.preview.Devices.TABLET
import androidx.compose.ui.tooling.preview.Preview
import com.w2sv.wifiwidget.ui.LocalAppVersionName
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.theme.WifiWidgetTheme
import com.w2sv.wifiwidget.ui.location.capability.access.LocalLocationAccessCapability
import com.w2sv.wifiwidget.ui.location.capability.access.PreviewLocationAccessCapability
import com.w2sv.wifiwidget.ui.util.snackbar.LocalSnackbarVisibility
import com.w2sv.wifiwidget.ui.util.snackbar.SnackbarVisibility

@Composable
fun WifiWidgetPreview(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    useAmoledBlackTheme: Boolean = false,
    useDynamicColors: Boolean = false,
    content: @Composable () -> Unit
) {
    check(LocalInspectionMode.current) { "WifiWidgetPreview must only be used in Compose previews." }

    WifiWidgetTheme(
        useDarkTheme = useDarkTheme,
        useAmoledBlackTheme = useAmoledBlackTheme,
        useDynamicColors = useDynamicColors
    ) {
        CompositionLocalProvider(
            LocalAppVersionName provides "Preview",
            LocalLocationAccessCapability provides PreviewLocationAccessCapability(),
            LocalSnackbarHostState provides SnackbarHostState(),
            LocalSnackbarVisibility provides SnackbarVisibility(),
            content = content
        )
    }
}

@Preview(
    name = "Phone",
    device = PHONE,
    showSystemUi = true
)
@Preview(
    name = "Phone - Landscape",
    device = "spec:width=411dp,height=891dp,orientation=landscape,dpi=420",
    showSystemUi = true
)
@Preview(
    name = "Tablet",
    device = "spec:width=1280dp,height=800dp,dpi=240,orientation=portrait",
    showSystemUi = true
)
@Preview(
    name = "Tablet - Landscape",
    device = TABLET,
    showSystemUi = true
)
annotation class PreviewFormFactors
