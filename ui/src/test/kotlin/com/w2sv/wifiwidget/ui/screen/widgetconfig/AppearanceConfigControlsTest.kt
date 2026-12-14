package com.w2sv.wifiwidget.ui.screen.widgetconfig

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.w2sv.core.resources.R
import com.w2sv.domain.preferences.Theme
import com.w2sv.domain.widget.FontSize
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WifiPropertyValueAlignment
import com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance.WidgetColor
import com.w2sv.wifiwidget.ui.screen.widgetconfig.appearance.get
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class AppearanceConfigControlsTest : WidgetConfigControlsFixture() {
    @Test
    fun `custom color labels open their respective pickers and announce the current color`() {
        setContent()
        composeRule.onNodeWithText(string(R.string.custom)).performClick().assertIsOn()
        val custom = WidgetConfig.default.appearance.coloring.custom

        WidgetColor.entries.forEach { color ->
            val value = custom[color]
            val hex = "#${value.toUInt().toString(16).padStart(8, '0').uppercase()}"
            val label = string(color.labelRes)
            composeRule.onNodeWithText(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(R.string.current_color_cd, hex)))
            composeRule.onNodeWithText(label, useUnmergedTree = true).performTouchInput { click() }
            composeRule.onNode(isDialog()).assertIsDisplayed()
            composeRule.runOnIdle {
                assertEquals(WidgetConfigDialog.ColorPicker(color, value, value), openedDialogs.last())
            }
            composeRule.onNodeWithText(string(R.string.cancel)).performClick()
        }
        composeRule.runOnIdle { assertEquals(1, updates.size) }
    }

    @Test
    fun `appearance sliders show one value and announce the updated value`() {
        setContent()
        val opacity = composeRule.onNodeWithContentDescription(string(R.string.background_opacity))
        val fontSize = composeRule.onNodeWithContentDescription(string(R.string.font_size))

        assertSliderValue(opacity, "100%")
        assertSliderValue(fontSize, string(FontSize.Medium.labelRes))

        opacity.performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(0.6f) }
        fontSize.performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(FontSize.VeryLarge.ordinal.toFloat()) }

        assertSliderValue(opacity, "60%")
        assertSliderValue(fontSize, string(FontSize.VeryLarge.labelRes))
        composeRule.runOnIdle {
            assertEquals(0.6f, config.appearance.backgroundOpacity, 0.0001f)
            assertEquals(FontSize.VeryLarge, config.appearance.fontSize)
        }
    }

    @Test
    fun `value alignment selects one option and leaves it selected when clicked again`() {
        setContent()
        val left = composeRule.onNodeWithText(string(WifiPropertyValueAlignment.Left.labelRes))
        val right = composeRule.onNodeWithText(string(WifiPropertyValueAlignment.Right.labelRes))

        right.assertIsOn()
        left.assertIsOff().performClick().assertIsOn()
        right.assertIsOff()
        left.performClick().assertIsOn()
        composeRule.runOnIdle {
            assertEquals(WifiPropertyValueAlignment.Left, config.appearance.propertyValueAlignment)
            assertEquals(1, updates.size)
        }
    }

    @Test
    fun `theme labels select one theme and ignore a repeated selection`() {
        setContent()
        val radioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val defaultTheme = composeRule.onNodeWithText(string(R.string.default_)).assert(radioButton)
        val lightTheme = composeRule.onNodeWithText(string(R.string.light)).assert(radioButton)

        defaultTheme.assertIsSelected()
        lightTheme.assertIsNotSelected()
        composeRule.onNodeWithText(string(R.string.light), useUnmergedTree = true).performTouchInput { click() }
        lightTheme.assertIsSelected()
        defaultTheme.assertIsNotSelected()
        lightTheme.performClick().assertIsSelected()
        composeRule.runOnIdle {
            assertEquals(Theme.Light, config.appearance.coloring.preset.theme)
            assertEquals(1, updates.size)
        }
    }

    private fun assertSliderValue(slider: SemanticsNodeInteraction, value: String) {
        slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value))
        composeRule.onAllNodesWithText(value, useUnmergedTree = true).assertCountEquals(1)
    }
}
