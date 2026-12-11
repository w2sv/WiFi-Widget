package com.w2sv.wifiwidget.ui.screen.home.components.wifistatus

import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.WifiStatus
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.presentation.SubscriptableText
import com.w2sv.domain.wifiproperty.presentation.WifiPropertyPresentation
import com.w2sv.domain.wifiproperty.presentation.withAccessPointName
import com.w2sv.wifiwidget.ui.designsystem.AppSnackbarVisuals
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.designsystem.SnackbarKind
import com.w2sv.wifiwidget.ui.location.capability.access.LocalLocationAccessCapability
import com.w2sv.wifiwidget.ui.location.capability.access.LocationAccessCapability
import com.w2sv.wifiwidget.ui.screen.home.model.wifistate.WifiState
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class OnPropertyClickTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val snackbarHost = SnackbarHostState()
    private val rawBssid = WifiPropertyPresentation(SubscriptableText("BSSID"), "00:11:22:33:44:55")
    private val bssid = mutableStateOf(rawBssid)
    private lateinit var scope: CoroutineScope

    @Test
    @Config(sdk = [32])
    fun `Android 12L copies values and replaces the custom success snackbar`() {
        setContent()
        copy("SSID")
        assertClipboard("SSID", "Home")
        assertSuccessSnackbar("SSID")

        composeRule.runOnIdle {
            bssid.value = rawBssid.withAccessPointName(
                AccessPointNames.Empty.with(Bssid(rawBssid.value), "Office"),
                composeRule.activity.resources
            )
        }
        copy("Access point")
        assertClipboard("BSSID", "00:11:22:33:44:55")
        assertSuccessSnackbar("BSSID")
    }

    @Test
    @Config(sdk = [33])
    fun `Android 13 copies values without showing or replacing a snackbar`() {
        setContent()
        copy("SSID")
        assertClipboard("SSID", "Home")
        composeRule.runOnIdle { assertNull(snackbarHost.currentSnackbarData) }

        val existing = AppSnackbarVisuals("Existing message")
        composeRule.runOnIdle {
            scope.launch { snackbarHost.showSnackbar(existing) }
        }
        composeRule.waitForIdle()
        copy("BSSID")
        assertClipboard("BSSID", "00:11:22:33:44:55")
        composeRule.runOnIdle { assertSame(existing, snackbarHost.currentSnackbarData?.visuals) }
    }

    private fun setContent() {
        val locationAccessCapability = mockk<LocationAccessCapability>()
        composeRule.setContent {
            scope = rememberCoroutineScope()
            CompositionLocalProvider(
                LocalSnackbarHostState provides snackbarHost,
                LocalLocationAccessCapability provides locationAccessCapability
            ) {
                WifiInformationList(
                    wifiState = WifiState.Connected(
                        WifiStatus.Connected,
                        listOf(
                            WifiPropertyPresentation(SubscriptableText("SSID"), "Home"),
                            bssid.value
                        )
                    ),
                    onMissingLocationAccess = { error("Resolved properties must copy") }
                )
            }
        }
    }

    private fun copy(label: String) {
        composeRule.onNodeWithText(label).performClick()
        composeRule.waitForIdle()
    }

    private fun assertClipboard(label: String, value: String) {
        val clip = composeRule.activity.getSystemService(ClipboardManager::class.java).primaryClip
        assertEquals(label, clip?.description?.label?.toString())
        assertEquals(value, clip?.getItemAt(0)?.text.toString())
    }

    private fun assertSuccessSnackbar(label: String) {
        composeRule.runOnIdle {
            val visuals = snackbarHost.currentSnackbarData?.visuals as AppSnackbarVisuals
            assertEquals(SnackbarKind.Success, visuals.kind)
            val message = visuals.msg as AnnotatedString
            val context = composeRule.activity
            assertEquals("${context.getString(R.string.copied)} $label ${context.getString(R.string.to_clipboard)}.", message.text)
            val labelStyle = message.spanStyles.single()
            assertEquals(FontWeight.SemiBold, labelStyle.item.fontWeight)
            assertEquals(label, message.text.substring(labelStyle.start, labelStyle.end))
        }
    }
}
