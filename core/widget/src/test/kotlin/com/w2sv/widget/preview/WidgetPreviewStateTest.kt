package com.w2sv.widget.preview

import android.content.Context
import androidx.glance.appwidget.SizeMode
import androidx.test.core.app.ApplicationProvider
import com.w2sv.core.widget.R as WidgetR
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.widget.FontSize
import com.w2sv.domain.widget.WidgetColoring
import com.w2sv.domain.widget.WidgetColoringStrategy
import com.w2sv.domain.widget.WidgetColors
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WidgetUtility
import com.w2sv.domain.widget.WifiPropertyValueAlignment
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.widget.ui.WifiGlanceWidget
import com.w2sv.widget.ui.actions.WidgetButtonAction
import com.w2sv.widget.ui.state.WidgetWifiState
import com.w2sv.widget.ui.theme.resolve
import com.w2sv.widget.ui.theme.toRenderColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetPreviewStateTest {
    @Test fun `pin preview applies only a mapping for its fixed sample access point`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleBssid = "02:00:00:12:34:56"
        val unrelatedNames = AccessPointNames.Empty.with(Bssid("00:11:22:33:44:55"), "Office")
        val config = WidgetConfig.default.copy(
            propertyOrder = listOf(WifiProperty.SSID, WifiProperty.BSSID)
        ).withUpdatedPropertyEnablement(WifiProperty.SSID, true)
            .withUpdatedPropertyEnablement(WifiProperty.BSSID, true)

        val fallback = widgetPreviewState(
            context,
            config.copy(accessPointNames = unrelatedNames)
        ).wifiState as WidgetWifiState.Connected
        assertEquals("Coffee Shop Wi-Fi", fallback.rows.first().presentation.value)
        assertEquals("BSSID", fallback.rows.last().presentation.label.text)
        assertEquals(sampleBssid, fallback.rows.last().presentation.value)
        assertTrue(fallback.rows.last().presentation.subValues.isEmpty())

        val mapped = widgetPreviewState(
            context,
            config.copy(accessPointNames = unrelatedNames.with(Bssid(sampleBssid), "Counter", Ssid("Coffee Shop Wi-Fi")))
        ).wifiState as WidgetWifiState.Connected
        val presentation = mapped.rows.last().presentation
        assertEquals("Access point", presentation.label.text)
        assertEquals("Counter", presentation.value)
        assertEquals(listOf(sampleBssid), presentation.subValues)
    }

    @Test fun `static launcher fallback is available at the standard footprint`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preview = requireNotNull(context.getDrawable(WidgetR.drawable.widget_preview_fallback))
        val providerInfo = context.resources.getXml(WidgetR.xml.widget_info)
        providerInfo.use {
            while (it.eventType != XmlPullParser.START_TAG) it.next()
            assertEquals(
                WidgetR.drawable.widget_preview_fallback,
                it.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "previewImage", 0)
            )
        }

        assertTrue(preview.intrinsicWidth >= 250)
        assertTrue(preview.intrinsicHeight >= 140)
        assertTrue(kotlin.math.abs(preview.intrinsicWidth.toFloat() / preview.intrinsicHeight - 250f / 140f) < 0.02f)
    }

    @Test fun `launcher preview uses default configuration and resolved colors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val widget = WifiGlanceWidget()
        val state = widgetPreviewState(context)
        val rows = (state.wifiState as WidgetWifiState.Connected).rows

        assertEquals(SizeMode.Responsive(launcherPreviewSizes), widget.previewSizeMode)
        assertEquals(
            WidgetConfig.default.appearance.coloring.resolve(context).toRenderColors(WidgetConfig.default.appearance.backgroundOpacity),
            state.colors
        )
        assertTrue(rows.isNotEmpty())
        assertEquals(WidgetConfig.default.enabledProperties.map { it.protoId.toLong() * 1_000 }, rows.map { it.id })
        assertTrue(state.utilities.showRefreshTime)
        assertEquals(WidgetButtonAction.entries, state.utilities.actions)
        assertEquals(WidgetConfig.default.appearance.fontSize, state.fontSize)
        assertEquals(WidgetConfig.default.appearance.propertyValueAlignment, state.valueAlignment)
        assertEquals(255, android.graphics.Color.alpha(state.colors.background))
        assertTrue(state.renderTime.normal.contains(state.renderTime.compact))
        assertTrue(state.renderTime.compact.isNotBlank())
    }

    @Test fun `pin preview follows configured selection order and appearance`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val customColors = WidgetColors(0xFF112233.toInt(), 0xFF445566.toInt(), 0xFF778899.toInt())
        val config = WidgetConfig.default
            .withUpdatedPropertyEnablement(WifiProperty.SSID, true)
            .withUpdatedPropertyEnablement(WifiProperty.Frequency, false)
            .withUpdatedPropertyPosition(0, 2)
            .copy(
                appearance = WidgetConfig.default.appearance.copy(
                    coloring = WidgetColoring(custom = WidgetColoringStrategy.Custom(customColors), useCustom = true),
                    backgroundOpacity = 0.5f,
                    fontSize = FontSize.Large,
                    propertyValueAlignment = WifiPropertyValueAlignment.Left
                ),
                utilities = WidgetUtility.entries.associateWith { it == WidgetUtility.RefreshButton }
            )
        val state = widgetPreviewState(context, config)
        val rows = (state.wifiState as WidgetWifiState.Connected).rows

        assertEquals(config.enabledProperties.map { it.protoId.toLong() * 1_000 }, rows.map { it.id })
        assertEquals(listOf(WidgetButtonAction.Refresh), state.utilities.actions)
        assertFalse(state.utilities.showRefreshTime)
        assertTrue(rows.any { it.presentation.value == "Coffee Shop Wi-Fi" })
        assertEquals(customColors.toRenderColors(0.5f), state.colors)
        assertEquals(128, android.graphics.Color.alpha(state.colors.background))
        assertEquals(FontSize.Large, state.fontSize)
        assertEquals(WifiPropertyValueAlignment.Left, state.valueAlignment)
    }
}
