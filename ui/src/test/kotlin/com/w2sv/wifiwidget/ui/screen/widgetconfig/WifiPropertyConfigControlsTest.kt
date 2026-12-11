package com.w2sv.wifiwidget.ui.screen.widgetconfig

import android.content.Intent
import android.view.ViewConfiguration
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.w2sv.core.resources.R
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.domain.wifiproperty.settings.IpSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class WifiPropertyConfigControlsTest : WidgetConfigControlsFixture() {
    @Test
    fun `every dual stack version transition writes both flags in one update`() {
        val property = WifiProperty.SiteLocalIp
        setContent()
        expand(property)
        val v4 = "IPv4"
        val v6 = "IPv6"
        val both = string(R.string.ip_versions_both)
        assertCheckedVersion(both, v4, v6, both)

        listOf(
            Triple(v4, true, false),
            Triple(v6, false, true),
            Triple(both, true, true),
            Triple(v6, false, true),
            Triple(v4, true, false),
            Triple(both, true, true)
        ).forEachIndexed { index, (selection, ipv4Enabled, ipv6Enabled) ->
            composeRule.onNodeWithText(selection).performClick()
            assertCheckedVersion(selection, v4, v6, both)
            composeRule.runOnIdle {
                assertEquals(index + 1, updates.size)
                val updated = updates.last().ipPropertyConfig(property)
                assertEquals(ipv4Enabled, updated.isSettingEnabled(IpSetting.V4Enabled))
                assertEquals(ipv6Enabled, updated.isSettingEnabled(IpSetting.V6Enabled))
                assertTrue(updated.isSettingEnabled(IpSetting.V4Enabled) || updated.isSettingEnabled(IpSetting.V6Enabled))
            }
        }

        composeRule.onNodeWithText(both).performClick().assertIsOn()
        composeRule.runOnIdle { assertEquals(6, updates.size) }
    }

    @Test
    fun `IPv6 alone hides the subnet mask and both enabled and disabled preferences survive`() {
        val property = WifiProperty.LoopbackIp
        setContent()
        expand(property)
        val mask = string(IpSetting.ShowSubnetMask.labelRes)
        val prefix = string(IpSetting.ShowPrefixLength.labelRes)
        val subnetMask = composeRule.onNodeWithContentDescription(mask)

        listOf(true, false).forEach { expected ->
            list.performScrollToNode(hasContentDescription(mask))
            if (expected) subnetMask.assertIsOn() else subnetMask.performClick().assertIsOff()

            list.performScrollToNode(hasText("IPv6"))
            composeRule.onNodeWithText("IPv6").performClick()
            subnetMask.assertDoesNotExist()
            composeRule.onNodeWithContentDescription(prefix).assertIsOn()
            composeRule.runOnIdle {
                assertEquals(expected, config.ipPropertyConfig(property).isSettingEnabled(IpSetting.ShowSubnetMask))
            }

            composeRule.onNodeWithText("IPv4").performClick()
            list.performScrollToNode(hasContentDescription(mask))
            if (expected) subnetMask.assertIsOn() else subnetMask.assertIsOff()
        }
    }

    @Test
    fun `IP controls follow each property supported settings`() {
        setContent()
        listOf(
            WifiProperty.LoopbackIp,
            WifiProperty.SiteLocalIp,
            WifiProperty.LinkLocalIp,
            WifiProperty.MulticastIp,
            WifiProperty.PublicIp,
            WifiProperty.ULA,
            WifiProperty.GUA
        ).forEach { property ->
            expand(property)
            val group = composeRule.onNodeWithText(string(R.string.displayed_versions))
            val prefix = composeRule.onNodeWithContentDescription(string(IpSetting.ShowPrefixLength.labelRes))
            val mask = composeRule.onNodeWithContentDescription(string(IpSetting.ShowSubnetMask.labelRes))
            when (property) {
                WifiProperty.ULA, WifiProperty.GUA -> {
                    group.assertDoesNotExist()
                    prefix.assertExists()
                    mask.assertDoesNotExist()
                }
                WifiProperty.PublicIp -> {
                    group.assertExists()
                    prefix.assertDoesNotExist()
                    mask.assertDoesNotExist()
                }
                else -> {
                    group.assertExists()
                    prefix.assertExists()
                    mask.assertExists()
                }
            }
            list.performScrollToNode(hasContentDescription(expansionDescription(property, expanded = true)))
            expansion(property, expanded = true).performClick()
        }
    }

    @Test
    fun `header expands independently of info and collapses when the property is disabled`() {
        val property = WifiProperty.LoopbackIp
        val label = string(property.labelRes)
        val checkbox = composeRule.onNodeWithContentDescription(label)
        val info = composeRule.onNodeWithContentDescription(string(R.string.info_icon_cd, label))
        setContent()

        list.performScrollToNode(hasContentDescription(expansionDescription(property)))
        composeRule.onNodeWithText(label, useUnmergedTree = true).performTouchInput { click() }
        expansion(property, expanded = true).assertExists()
        checkbox.assertIsOn()
        info.performTouchInput { click() }
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.close)).performClick()
        expansion(property, expanded = true).assertExists()
        checkbox.assertIsOn()
        composeRule.runOnIdle { assertTrue(updates.isEmpty()) }

        checkbox.assertIsOn().performTouchInput { click() }
        checkbox.assertIsOff()
        expansion(property).assertIsNotEnabled().performTouchInput { click() }
        expansion(property).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText(string(R.string.displayed_versions)).assertDoesNotExist()
        expansion(property).assertIsNotEnabled()
        info.performTouchInput { click() }
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.close)).performClick()
        expansion(property).assertIsNotEnabled()
        checkbox.assertIsOff()
        composeRule.runOnIdle { assertEquals(1, updates.size) }
    }

    @Test
    fun `long pressing the drag handle keeps the property collapsed and tapping the header expands it`() {
        val property = WifiProperty.LoopbackIp
        setContent()
        list.performScrollToKey(property.protoId)
        val label = composeRule.onNodeWithText(string(property.labelRes), useUnmergedTree = true)
        pressDragHandle(label)
        // Let the drag start while the pointer is still held.
        expansion(property).assertExists()
        label.performTouchInput { up() }
        expansion(property).assertExists()

        label.performTouchInput { click() }
        expansion(property, expanded = true).performClick()
        expansion(property).assertExists()
    }

    @Test
    fun `learn more opens the property URL while the dialog stays open`() {
        val property = WifiProperty.BSSID
        val label = string(property.labelRes)
        val infoDescription = string(R.string.info_icon_cd, label)
        setContent()
        list.performScrollToNode(hasContentDescription(infoDescription))
        composeRule.onNodeWithContentDescription(infoDescription).performClick()
        composeRule.onNodeWithText(string(R.string.learn_more)).performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        val intent = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(property.learnMoreUrl, intent.dataString)
    }

    @Test
    fun `the next property follows settings through expansion collapse and reversals`() {
        val property = WifiProperty.LoopbackIp
        val next = WifiProperty.SiteLocalIp
        val state = LazyListState()
        setContent(state)
        list.performScrollToKey(property.protoId)
        val header = composeRule.onNodeWithTag(propertyTag(property))
        val nextHeader = composeRule.onNodeWithTag(propertyTag(next))

        fun assertFollowingPosition(): Int {
            val measuredDistance = composeRule.runOnIdle {
                state.layoutInfo.visibleItemsInfo.single { it.key == property.protoId }.size
            }
            val displayedDistance = nextHeader.fetchSemanticsNode().boundsInRoot.top - header.fetchSemanticsNode().boundsInRoot.top
            assertEquals(
                "The following header must start after the measured item and its spacer",
                measuredDistance.toFloat(),
                displayedDistance,
                1f
            )
            return measuredDistance
        }

        val collapsedDistance = assertFollowingPosition()
        val collapsedGap = with(composeRule.density) { ListItemDefaults.SegmentedGap.roundToPx() }
        assertEquals(header.fetchSemanticsNode().boundsInRoot.height + collapsedGap, collapsedDistance.toFloat(), 1f)
        composeRule.mainClock.autoAdvance = false
        try {
            expansion(property).performSemanticsAction(SemanticsActions.OnClick)
            repeat(8) {
                composeRule.mainClock.advanceTimeByFrame()
                assertFollowingPosition()
            }
            val openingDistance = assertFollowingPosition()
            assertTrue(openingDistance > collapsedDistance)

            expansion(property, expanded = true).performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(openingDistance, assertFollowingPosition())
            repeat(8) {
                composeRule.mainClock.advanceTimeByFrame()
                assertFollowingPosition()
            }
            val closingDistance = assertFollowingPosition()
            assertTrue(closingDistance in (collapsedDistance + 1) until openingDistance)

            expansion(property).performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(closingDistance, assertFollowingPosition())
            repeat(8) {
                composeRule.mainClock.advanceTimeByFrame()
                assertFollowingPosition()
            }
            composeRule.mainClock.advanceTimeBy(1_000)
            val expandedDistance = assertFollowingPosition()
            assertTrue(expandedDistance > openingDistance)

            expansion(property, expanded = true).performSemanticsAction(SemanticsActions.OnClick)
            repeat(8) {
                composeRule.mainClock.advanceTimeByFrame()
                assertFollowingPosition()
            }
            assertTrue(assertFollowingPosition() < expandedDistance)
            composeRule.mainClock.advanceTimeBy(1_000)
            assertEquals(collapsedDistance, assertFollowingPosition())
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `property order changes still animate placement`() {
        val anchor = WifiProperty.SSID
        val property = WifiProperty.LoopbackIp
        val next = WifiProperty.SiteLocalIp
        config = config.copy(propertyOrder = listOf(anchor, property, next))
        setContent()
        list.performScrollToKey(anchor.protoId)
        val header = composeRule.onNodeWithTag(propertyTag(property))
        val nextHeader = composeRule.onNodeWithTag(propertyTag(next))
        val targetTop = header.fetchSemanticsNode().boundsInRoot.top
        val startTop = nextHeader.fetchSemanticsNode().boundsInRoot.top

        fun assertReorderMotion(movingHeader: SemanticsNodeInteraction) {
            val positions = List(8) {
                composeRule.mainClock.advanceTimeByFrame()
                movingHeader.fetchSemanticsNode().boundsInRoot.top
            }
            assertTrue(
                "Expected an intermediate reorder position between $startTop and $targetTop, got $positions",
                positions.any { it > targetTop && it < startTop }
            )
        }

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.runOnIdle { config = config.withMovedSupportedProperty(property, next) }
            assertReorderMotion(nextHeader)
            composeRule.mainClock.advanceTimeBy(1_000)
            assertEquals(targetTop, nextHeader.fetchSemanticsNode().boundsInRoot.top, 1f)

            val handle = composeRule.onNodeWithText(string(next.labelRes), useUnmergedTree = true)
            pressDragHandle(handle)
            handle.performTouchInput { moveBy(Offset(0f, startTop - targetTop)) }
            assertReorderMotion(header)
            handle.performTouchInput { up() }
            composeRule.mainClock.advanceTimeBy(1_000)
            assertEquals(targetTop, header.fetchSemanticsNode().boundsInRoot.top, 1f)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `expanded settings move with the header and only the header label starts a drag`() {
        val property = WifiProperty.LoopbackIp
        val next = WifiProperty.SiteLocalIp
        val label = string(property.labelRes)
        setContent()

        expand(property)
        val settings = composeRule.onNodeWithText(string(R.string.displayed_versions))
        val header = composeRule.onNodeWithTag(propertyTag(property))
        val nextHeader = composeRule.onNodeWithTag(propertyTag(next))
        list.performScrollToNode(hasTestTag(propertyTag(property)))
        val distance = nextHeader.fetchSemanticsNode().boundsInRoot.center.y - header.fetchSemanticsNode().boundsInRoot.center.y
        dragDown(composeRule.onNodeWithContentDescription(string(R.string.info_icon_cd, label)), distance)
        list.performScrollToNode(hasText(string(R.string.displayed_versions)))
        dragDown(settings, distance)
        composeRule.runOnIdle { assertTrue(updates.isEmpty()) }

        list.performScrollToNode(hasTestTag(propertyTag(property)))
        dragDown(composeRule.onNodeWithText(label, useUnmergedTree = true), distance)
        composeRule.runOnIdle {
            assertTrue(config.supportedProperties.indexOf(property) > config.supportedProperties.indexOf(next))
            assertTrue(config.propertyConfig(property).isEnabled)
        }
        list.performScrollToNode(hasTestTag(propertyTag(property)))
        expansion(property, expanded = true).assertExists()
        assertTrue(header.fetchSemanticsNode().boundsInRoot.bottom <= settings.fetchSemanticsNode().boundsInRoot.top)
        expansion(property, expanded = true).performClick()
        settings.assertDoesNotExist()
    }

    private fun dragDown(target: SemanticsNodeInteraction, distance: Float) {
        pressDragHandle(target)
        target.performTouchInput { moveBy(Offset(0f, distance)) }
        composeRule.waitForIdle()
        target.performTouchInput { up() }
    }

    private fun pressDragHandle(target: SemanticsNodeInteraction) {
        target.performTouchInput { down(center) }
        val pressDuration = ViewConfiguration.getLongPressTimeout().toLong() + 100
        composeRule.mainClock.advanceTimeBy(pressDuration)
        target.performTouchInput { advanceEventTime(pressDuration) }
    }

    private fun expand(property: WifiProperty) {
        list.performScrollToNode(hasContentDescription(expansionDescription(property)))
        expansion(property).performClick()
    }

    private fun expansion(property: WifiProperty, expanded: Boolean = false): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(expansionDescription(property, expanded))

    private fun expansionDescription(property: WifiProperty, expanded: Boolean = false): String =
        string(if (expanded) R.string.collapse_settings_cd else R.string.expand_settings_cd, string(property.labelRes))

    private fun propertyTag(property: WifiProperty) =
        "wifi_property_${property.labelRes}"

    private fun assertCheckedVersion(selection: String, vararg options: String) {
        options.toSet().forEach {
            val button = composeRule.onNodeWithText(it)
            if (it == selection) button.assertIsOn() else button.assertIsOff()
        }
    }
}
