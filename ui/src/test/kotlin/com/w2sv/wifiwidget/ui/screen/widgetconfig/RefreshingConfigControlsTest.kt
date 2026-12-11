package com.w2sv.wifiwidget.ui.screen.widgetconfig

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.w2sv.core.resources.R
import com.w2sv.wifiwidget.ui.designsystem.theme.WifiWidgetTheme
import com.w2sv.wifiwidget.ui.screen.widgetconfig.refreshing.RefreshIntervalPickerDialog
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class RefreshingConfigControlsTest : WidgetConfigControlsFixture() {
    @Test
    fun `periodic refreshing reveals an aligned interval action and saves edits`() {
        val initialInterval = 45.minutes
        config = config.copy(refreshing = config.refreshing.copy(refreshPeriodically = false, interval = initialInterval))
        val label = string(R.string.refresh_periodically)
        val checkbox = composeRule.onNodeWithContentDescription(label)
        val editInterval = composeRule.onNodeWithContentDescription(string(R.string.open_the_refresh_interval_configuration_dialog))
        setContent()
        list.performScrollToKey("refreshing")

        composeRule.onNodeWithText(label, useUnmergedTree = true).performTouchInput { click() }
        checkbox.assertIsOff()
        editInterval.assertDoesNotExist()
        checkbox.performClick().assertIsOn()
        editInterval.assertIsDisplayed()
        assertEquals(checkbox.fetchSemanticsNode().boundsInRoot.center.x, editInterval.fetchSemanticsNode().boundsInRoot.center.x, 0.5f)
        composeRule.onNodeWithText("45m").assertIsDisplayed()

        editInterval.performClick()
        composeRule.onNodeWithText(string(R.string.refresh_interval)).assertIsDisplayed()
        val apply = composeRule.onNodeWithText(string(R.string.apply)).assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(WidgetConfigDialog.RefreshIntervalPicker(initialInterval), openedDialogs.single())
        }
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("45"))).performTouchInput {
            swipeUp(startY = height * 0.65f, endY = height * 0.35f, durationMillis = 300)
        }
        apply.assertIsEnabled().performClick()
        val updatedInterval = composeRule.runOnIdle { config.refreshing.interval }
        assertNotEquals(initialInterval, updatedInterval)
        assertEquals(0L, updatedInterval.inWholeHours)
        val updatedValue = composeRule.onNodeWithText("${updatedInterval.inWholeMinutes}m")
        updatedValue.assertIsDisplayed()

        checkbox.performClick().assertIsOff()
        editInterval.assertDoesNotExist()
        checkbox.performClick().assertIsOn()
        updatedValue.assertIsDisplayed()

        editInterval.performClick()
        swipeWheelFromUnit("m", -48.dp)
        apply.assertIsEnabled()
        composeRule.onNodeWithText(string(R.string.cancel)).performClick()
        updatedValue.assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(updatedInterval, config.refreshing.interval) }
    }

    @Test
    fun `wheel selections restore below the minimum and apply at the minimum`() {
        val restoration = StateRestorationTester(composeRule)
        var appliedInterval: Duration? = null
        var dismissals = 0
        restoration.setContent {
            WifiWidgetTheme(useDynamicColors = false) {
                RefreshIntervalPickerDialog(
                    interval = 74.minutes,
                    setInterval = { appliedInterval = it },
                    onDismissRequest = { dismissals++ }
                )
            }
        }
        val apply = composeRule.onNodeWithText(string(R.string.apply)).assertIsNotEnabled()
        val warning = composeRule.onNodeWithText(string(R.string.interval_shorter_than_15_minutes_not_possible))
        warning.assertDoesNotExist()

        swipeWheelFromUnit("h", 48.dp)
        warning.assertIsDisplayed()
        apply.assertIsNotEnabled()

        restoration.emulateSavedInstanceStateRestore()
        warning.assertIsDisplayed()
        apply.assertIsNotEnabled()

        swipeWheelFromUnit("m", -48.dp)
        warning.assertDoesNotExist()
        apply.assertIsEnabled().performClick()
        composeRule.runOnIdle {
            assertEquals(15.minutes, appliedInterval)
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun `intervals with hours display only the remaining minutes`() {
        config = config.copy(refreshing = config.refreshing.copy(refreshPeriodically = true, interval = 75.minutes))
        setContent()
        list.performScrollToKey("refreshing")

        composeRule.onNodeWithText("1h 15m").assertIsDisplayed()
        composeRule.onNodeWithText("75m").assertDoesNotExist()
    }

    private fun swipeWheelFromUnit(unit: String, distance: Dp) {
        composeRule.onNodeWithText(unit).performTouchInput {
            swipe(start = center, end = center + Offset(0f, distance.toPx()), durationMillis = 600)
        }
    }
}
