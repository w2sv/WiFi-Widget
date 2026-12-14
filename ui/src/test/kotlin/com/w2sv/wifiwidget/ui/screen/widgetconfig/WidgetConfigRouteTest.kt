package com.w2sv.wifiwidget.ui.screen.widgetconfig

import android.Manifest
import android.content.pm.PackageManager
import android.os.Parcel
import android.view.inspector.WindowInspector
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.compose.setContent
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import com.w2sv.core.resources.R
import com.w2sv.domain.networking.AccessPointConnection
import com.w2sv.domain.networking.AccessPointConnectionSource
import com.w2sv.domain.networking.Bssid
import com.w2sv.domain.networking.BssidParser
import com.w2sv.domain.networking.Ssid
import com.w2sv.domain.widget.WidgetConfig
import com.w2sv.domain.widget.WidgetConfigDataSource
import com.w2sv.domain.widget.WidgetManager
import com.w2sv.domain.wifiproperty.AccessPointName
import com.w2sv.domain.wifiproperty.AccessPointNames
import com.w2sv.domain.wifiproperty.WifiProperty
import com.w2sv.wifiwidget.ui.designsystem.LocalSnackbarHostState
import com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties.AccessPointManagementSheet
import com.w2sv.wifiwidget.ui.screen.widgetconfig.wifiproperties.AccessPointSheetPage
import com.w2sv.wifiwidget.ui.util.snackbar.LocalSnackbarVisibility
import com.w2sv.wifiwidget.ui.util.snackbar.SnackbarVisibility
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetConfigRouteTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val applied = MutableStateFlow(WidgetConfig.default)
    private var stored = WidgetConfig.default
    private var publishUpdate = true
    private var updateGate: CompletableDeferred<Unit>? = null
    private val updateStarted = CompletableDeferred<Unit>()
    private val dataSource = mockk<WidgetConfigDataSource> {
        every { config } returns applied
        coEvery { update(any()) } coAnswers {
            updateStarted.complete(Unit)
            updateGate?.await()
            stored = firstArg<(WidgetConfig) -> WidgetConfig>()(stored)
            if (publishUpdate) applied.value = stored
        }
    }
    private val actions = mockk<WidgetManager>(relaxed = true)
    private val accessPointEvents = MutableSharedFlow<AccessPointConnection>(replay = 1)
    private val accessPointConnectionSource = mockk<AccessPointConnectionSource> {
        every { connection } returns accessPointEvents
        every { snapshot() } returns AccessPointConnection.Disconnected
    }
    private val bssidParser = BssidParser { address ->
        when (address) {
            "AA-BB-CC-DD-EE-FF", "aa:bb:cc:dd:ee:ff" -> Bssid("aa:bb:cc:dd:ee:ff")
            else -> null
        }
    }
    private val viewModel by lazy { WidgetConfigViewModel(dataSource, actions, accessPointConnectionSource, bssidParser) }
    private val snackbarHost = SnackbarHostState()
    private val snackbarVisibility = SnackbarVisibility()
    private var closeCount = 0
    private var backCount = 0

    @Test
    fun `resuming rechecks BSSID access after location permission is granted or revoked without reconnecting`() {
        val application = composeRule.activity.application
        val shadow = shadowOf(application)
        val permissions = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        val unidentified = AccessPointConnection.Unidentified(Ssid("Home Wi-Fi"))
        val identified = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Home Wi-Fi"))
        shadow.denyPermissions(*permissions)
        every { accessPointConnectionSource.snapshot() } answers {
            if (application.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                identified
            } else {
                unidentified
            }
        }
        every { accessPointConnectionSource.connection } returns accessPointEvents.onStart {
            emit(accessPointConnectionSource.snapshot())
        }
        expandBssidSettings(AccessPointNames.Empty)
        val nameCurrent = inlineNameCurrentAction()
        nameCurrent.assertDoesNotExist()
        assertEquals(unidentified, viewModel.accessPointConnection.value)

        val scenario = composeRule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.waitForIdle()
        shadow.grantPermissions(*permissions)
        scenario.moveToState(Lifecycle.State.RESUMED)
        nameCurrent.assertIsDisplayed().assertIsEnabled()
        assertEquals(identified, viewModel.accessPointConnection.value)

        scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.waitForIdle()
        shadow.denyPermissions(*permissions)
        scenario.moveToState(Lifecycle.State.RESUMED)
        nameCurrent.assertDoesNotExist()
        assertEquals(unidentified, viewModel.accessPointConnection.value)
    }

    @Test
    fun `naming the current access point saves to the reversible configuration`() {
        val bssid = Bssid("aa:bb:cc:dd:ee:ff")
        expandBssidSettings(AccessPointNames.Empty)
        observeAccessPoint(AccessPointConnection.Identified(bssid, Ssid("Home Wi-Fi")))

        inlineNameCurrentAction().performClick()
        val inSheet = hasAnyAncestor(isDialog())
        composeRule.onNode(hasText("Name current access point") and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText(bssid.value) and inSheet).assertIsDisplayed()
        editorInput("Access point name").performTextInput("Kitchen")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        tile("Kitchen").assertIsDisplayed()
        assertEquals(AccessPointNames.Empty.with(bssid, "Kitchen", Ssid("Home Wi-Fi")), viewModel.reversibleConfig.value.accessPointNames)
        assertEquals(AccessPointNames.Empty, stored.accessPointNames)
    }

    @Test
    fun `repeated dismissal requests notify the caller once after the sheet hides`() {
        val initialPage = AccessPointSheetPage.Editor(bssid = Bssid("00:11:22:33:44:55"))
        var dismissals = 0
        composeRule.setContent {
            AccessPointManagementSheet(
                names = AccessPointNames.Empty,
                updateConfig = { error("Cancel must not update the configuration") },
                connection = AccessPointConnection.Disconnected,
                initialPage = initialPage,
                bssidParser = bssidParser,
                onDismiss = { dismissals++ }
            )
        }
        val cancel = checkNotNull(
            composeRule.onNodeWithText("Cancel").fetchSemanticsNode().config[SemanticsActions.OnClick].action
        )
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.runOnIdle {
                val _ = cancel()
                val _ = cancel()
                accessPointSheetBackDispatcher().onBackPressed()
            }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.runOnIdle { assertEquals(0, dismissals) }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.runOnIdle { assertEquals(1, dismissals) }
    }

    @Test
    fun `inline naming keeps the displayed BSSID and SSID through roaming`() {
        val names = AccessPointNames.Empty.with(Bssid("00:11:22:33:44:55"), "Office")
        val displayed = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Home Wi-Fi"))
        val roamed = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:01"), Ssid("Guest Wi-Fi"))
        expandBssidSettings(names)
        observeAccessPoint(displayed)
        composeRule.onNodeWithTag("widget_config_list").performScrollToKey(WifiProperty.BSSID.protoId)
        val nameCurrent = inlineNameCurrentAction().assertIsDisplayed()
        val inSheet = hasAnyAncestor(isDialog())

        // The network has changed, but the action still represents the displayed access point.
        every { accessPointConnectionSource.snapshot() } returns roamed
        nameCurrent.performClick()
        observeAccessPoint(roamed)
        composeRule.onNode(hasText("Home Wi-Fi") and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText(displayed.bssid.value) and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText("Guest Wi-Fi") and inSheet).assertDoesNotExist()
        editorInput("Access point name").performTextInput("Kitchen")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(names.with(displayed.bssid, "Kitchen", displayed.ssid), viewModel.reversibleConfig.value.accessPointNames)
    }

    @Test
    fun `tile editing dismisses on Back and saves a rename on Save`() {
        val bssid = Bssid("00:11:22:33:44:55")
        val names = AccessPointNames.Empty.with(bssid, "Living Room", Ssid("Home Wi-Fi"))
        expandBssidSettings(names)
        observeAccessPoint(AccessPointConnection.Identified(Bssid("02:00:00:12:34:56"), Ssid("Guest Wi-Fi")))
        val sheet = composeRule.onNode(isDialog())

        tile("Living Room").performClick()
        composeRule.onNode(hasText("Home Wi-Fi") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        editorInput("Living Room").performTextReplacement("Unsaved")
        val dispatcher = accessPointSheetBackDispatcher()
        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 100f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(30f, 100f, 0.4f, BackEventCompat.EDGE_LEFT))
        }
        composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        editorInput("Unsaved").assertIsDisplayed()
        pressAccessPointSheetBack()
        sheet.assertDoesNotExist()
        assertEquals(names, viewModel.reversibleConfig.value.accessPointNames)

        tile("Living Room").performClick()
        editorInput("Living Room").performTextReplacement("Bedroom")
        composeRule.onNodeWithText("Save").performClick()
        sheet.assertDoesNotExist()
        tile("Bedroom").assertIsDisplayed()
        assertEquals(names.with(bssid, "Bedroom"), viewModel.reversibleConfig.value.accessPointNames)
    }

    @Test
    fun `tile editing captures the matching current SSID`() =
        assertRenameCapturesSsid(overviewAction = null, title = "Edit access point name")

    @Test
    fun `overview entry editing captures the matching current SSID`() =
        assertRenameCapturesSsid(overviewAction = "Living Room", title = "Edit access point name")

    @Test
    fun `current access point action captures the matching current SSID when renaming`() =
        assertRenameCapturesSsid(overviewAction = "Edit current access point", title = "Edit current access point")

    @Test
    fun `management overview adds edits and removes a name`() {
        openAccessPointNames(AccessPointNames.Empty)
        val inSheet = hasAnyAncestor(isDialog())
        val empty = composeRule.onNodeWithText(composeRule.activity.getString(R.string.no_access_point_names))
        empty.assertIsDisplayed()
        recreateConfiguration()
        empty.assertIsDisplayed()
        composeRule.onNodeWithText("Add manually").performClick()
        editorInput("Access point name").performTextInput("Office")
        val invalidBssid = composeRule.activity.getString(R.string.invalid_bssid)
        editorInput("BSSID").performTextReplacement("invalid")
        composeRule.onNodeWithText(invalidBssid).assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        editorInput("BSSID").performTextReplacement("AA-BB-CC-DD-EE-FF")
        recreateConfiguration()
        editorInput("Office").assertIsDisplayed()
        editorInput("AA-BB-CC-DD-EE-FF").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsEnabled().performClick()

        composeRule.onNodeWithText("Add manually").performClick()
        editorInput("BSSID").performTextInput("aa:bb:cc:dd:ee:ff")
        val duplicateBssid = composeRule.activity.getString(R.string.duplicate_access_point_bssid)
        composeRule.onNodeWithText(duplicateBssid).assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNode(hasText("Office") and inSheet).performClick()
        editorInput("Office").performTextReplacement("Studio")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNode(hasText("Studio") and inSheet).assertIsDisplayed()
        assertEquals(AccessPointName("Studio"), viewModel.reversibleConfig.value.accessPointNames[Bssid("aa:bb:cc:dd:ee:ff")])

        composeRule.onNodeWithContentDescription("Remove name for Studio").performClick()
        empty.assertIsDisplayed()
        assertEquals(AccessPointNames.Empty, viewModel.reversibleConfig.value.accessPointNames)
        pressAccessPointSheetBack()
        val hint = composeRule.activity.getString(R.string.access_point_names_empty_hint)
        composeRule.onNodeWithTag("widget_config_list").performScrollToNode(hasText(hint))
        composeRule.onNodeWithText(hint).assertIsDisplayed()
    }

    @Test
    fun `direct editor saves the restored draft and closes after recreation`() =
        assertRestoredEditorExit(fromOverview = false, EditorExit.Save)

    @Test
    fun `editor targets preserve their identifiers and session when parceled`() {
        val bssid = Bssid("aa:bb:cc:dd:ee:ff")
        val targets = listOf(
            AccessPointSheetPage.Editor(),
            AccessPointSheetPage.Editor(bssid = bssid),
            AccessPointSheetPage.Editor(bssid = bssid, ssid = Ssid("\"Home Wi-Fi\""), fromCurrentAccessPoint = true)
        )
        for (target in targets) {
            val parcel = Parcel.obtain()
            try {
                parcel.writeParcelable(target, 0)
                parcel.setDataPosition(0)
                assertEquals(target, parcel.readParcelable(target.javaClass.classLoader, AccessPointSheetPage.Editor::class.java))
            } finally {
                parcel.recycle()
            }
        }
    }

    @Test
    fun `direct editor discards the restored draft and closes on Cancel`() =
        assertRestoredEditorExit(fromOverview = false, EditorExit.Cancel)

    @Test
    fun `direct editor discards the restored draft and closes on Back`() =
        assertRestoredEditorExit(fromOverview = false, EditorExit.Back)

    @Test
    fun `nested editor saves the restored draft and returns to the overview after recreation`() =
        assertRestoredEditorExit(fromOverview = true, EditorExit.Save)

    @Test
    fun `nested editor discards the restored draft and returns to the overview on Cancel`() =
        assertRestoredEditorExit(fromOverview = true, EditorExit.Cancel)

    @Test
    fun `nested editor discards the restored draft and returns to the overview on Back`() =
        assertRestoredEditorExit(fromOverview = true, EditorExit.Back)

    @Test
    fun `Back returns to the scrolled management overview and discards the draft`() {
        val names = AccessPointNames.from(
            (10..40).associate { index -> Bssid("02:00:00:12:34:$index") to AccessPointName("Access point $index") }
        )
        openAccessPointNames(names)
        val inSheet = hasAnyAncestor(isDialog())
        val list = composeRule.onNode(hasScrollToIndexAction() and inSheet)
        list.performScrollToNode(hasText("Access point 35"))
        val item = composeRule.onNode(hasText("Access point 35") and inSheet)
        item.performClick()
        editorInput("Access point 35").performTextReplacement("Unsaved")

        pressAccessPointSheetBack()
        item.assertIsDisplayed().performClick()
        editorInput("Access point 35").assertIsDisplayed()
        assertEquals(names, viewModel.reversibleConfig.value.accessPointNames)
    }

    @Test
    fun `SSID and BSSID can be toggled while preserving other edits`() {
        setContent(launcher = false)
        val edited = nonDefaultConfig()
            .withUpdatedPropertyEnablement(WifiProperty.SSID, false)
            .withUpdatedPropertyEnablement(WifiProperty.BSSID, false)
        editConfig(edited)

        for (property in listOf(WifiProperty.SSID, WifiProperty.BSSID)) {
            val checkbox = propertyCheckbox(property)
            checkbox.assertIsOff().performClick()
            checkbox.assertIsOn()
            assertEquals(edited.withUpdatedPropertyEnablement(property, true), viewModel.reversibleConfig.value)
            checkbox.performClick().assertIsOff()
            assertEquals(edited, viewModel.reversibleConfig.value)
        }
        assertEquals(null, snackbarHost.currentSnackbarData)
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `the last enabled property still cannot be disabled`() {
        setContent(launcher = false)
        val edited = WifiProperty.entries.fold(nonDefaultConfig()) { config, property ->
            config.withUpdatedPropertyEnablement(property, property == WifiProperty.SSID)
        }
        editConfig(edited)

        propertyCheckbox(WifiProperty.SSID).assertIsOn().performClick().assertIsOn()

        composeRule.waitUntil { snackbarHost.currentSnackbarData != null }
        assertEquals(edited, viewModel.reversibleConfig.value)
        assertEquals(
            composeRule.activity.getString(R.string.leave_at_least_one_property_enabled),
            snackbarHost.currentSnackbarData?.visuals?.message
        )
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `in app screen has Back arrow without Close or Done`() {
        setContent(launcher = false)

        composeRule.onNodeWithContentDescription(back).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(close).assertDoesNotExist()
        composeRule.onNodeWithText("Done").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(back).performClick()
        assertEquals(1, backCount)
    }

    @Test
    fun `launcher screen has Close icon without Back or Done`() {
        setContent(launcher = true)

        composeRule.onNodeWithContentDescription(close).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(back).assertDoesNotExist()
        composeRule.onNodeWithText("Done").assertDoesNotExist()
    }

    @Test
    fun `launcher Close without edits completes without persistence`() {
        stored = nonDefaultConfig()
        applied.value = stored
        setContent(launcher = true)

        composeRule.onNodeWithContentDescription(close).performClick()

        assertEquals(1, closeCount)
        assertEquals(nonDefaultConfig(), stored)
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `launcher Close with unsaved edits warns and discards them`() {
        setContent(launcher = true)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithContentDescription(close).performClick()
        composeRule.waitUntil { snackbarHost.currentSnackbarData != null }
        assertEquals(0, closeCount)
        composeRule.onNodeWithContentDescription(close).performClick()

        assertEquals(1, closeCount)
        assertEquals(WidgetConfig.default, stored)
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `launcher system Back uses the same unsaved changes confirmation`() {
        setContent(launcher = true)
        editConfig(nonDefaultConfig())

        pressSystemBack()
        composeRule.waitUntil { snackbarHost.currentSnackbarData != null }
        assertEquals(0, closeCount)
        pressSystemBack()

        assertEquals(1, closeCount)
        assertEquals(WidgetConfig.default, stored)
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `launcher system Back closes clean configuration`() {
        setContent(launcher = true)

        pressSystemBack()

        assertEquals(1, closeCount)
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `Apply saves without closing and Close completes afterward`() {
        setContent(launcher = true)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithText(apply).performClick()
        composeRule.waitUntil { stored == nonDefaultConfig() }
        composeRule.waitUntil { snackbarHost.currentSnackbarData != null }
        composeRule.onNodeWithText(apply).assertDoesNotExist()
        assertEquals(0, closeCount)
        composeRule.onNodeWithContentDescription(close).performClick()

        assertEquals(1, closeCount)
        coVerify(exactly = 1) { dataSource.update(any()) }
        verify(exactly = 1) { actions.applyConfigurationChange(any(), any()) }
    }

    @Test
    fun `Reset reverts without persisting or leaving`() {
        setContent(launcher = false)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithText(reset).performClick()
        composeRule.waitUntil { !applyIsDisplayed() }

        assertEquals(WidgetConfig.default, viewModel.reversibleConfig.value)
        assertEquals(0, backCount)
        coVerify(exactly = 0) { dataSource.update(any()) }
    }

    @Test
    fun `successful Apply completes while applied state is stale`() {
        publishUpdate = false
        setContent(launcher = false)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithText(apply).performClick()
        composeRule.waitUntil { stored == nonDefaultConfig() }
        composeRule.waitUntil { !applyIsDisplayed() }
        composeRule.waitUntil { snackbarHost.currentSnackbarData != null }
        assertEquals(WidgetConfig.default, applied.value)
        assertEquals(false, viewModel.reversibleConfig.isDirty.value)
        assertEquals(
            composeRule.activity.getString(R.string.updated_widget_configuration),
            snackbarHost.currentSnackbarData?.visuals?.message
        )

        composeRule.runOnIdle { applied.value = stored }
        composeRule.waitForIdle()
        assertEquals(false, viewModel.reversibleConfig.isDirty.value)
        composeRule.onNodeWithText(apply).assertDoesNotExist()
    }

    @Test
    fun `new edit during pending Apply remains visible after first commit`() {
        updateGate = CompletableDeferred()
        setContent(launcher = false)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithText(apply).performClick()
        composeRule.waitUntil { updateStarted.isCompleted }
        val newer = WidgetConfig.default.copy(appearance = WidgetConfig.default.appearance.copy(backgroundOpacity = 0.7f))
        editConfig(newer)
        updateGate?.complete(Unit)
        composeRule.waitUntil { stored == nonDefaultConfig() }
        composeRule.waitForIdle()

        assertEquals(newer, viewModel.reversibleConfig.value)
        composeRule.onNodeWithText(apply).assertIsDisplayed()
    }

    @Test
    fun `repeated Apply requests serialize and persist once`() {
        updateGate = CompletableDeferred()
        setContent(launcher = false)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithText(apply).performClick()
        composeRule.waitUntil { updateStarted.isCompleted }
        composeRule.onNodeWithText(apply).performClick()
        updateGate?.complete(Unit)
        composeRule.waitUntil { stored == nonDefaultConfig() }
        composeRule.waitForIdle()

        coVerify(exactly = 1) { dataSource.update(any()) }
        verify(exactly = 1) { actions.applyConfigurationChange(any(), any()) }
    }

    @Test
    fun `failed Apply shows no success snackbar`() {
        coEvery { dataSource.update(any()) } throws IllegalStateException("write failed")
        setContent(launcher = false)
        editConfig(nonDefaultConfig())

        composeRule.onNodeWithText(apply).performClick()
        composeRule.waitForIdle()

        assertEquals(WidgetConfig.default, stored)
        assertEquals(null, snackbarHost.currentSnackbarData)
        composeRule.onNodeWithText(apply).assertIsDisplayed()
        verify(exactly = 0) { actions.applyConfigurationChange(any(), any()) }
    }

    private fun setContent(launcher: Boolean) {
        // The original and recreated activity use the same composition entry point.
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(
                    LocalSnackbarHostState provides snackbarHost,
                    LocalSnackbarVisibility provides snackbarVisibility
                ) {
                    WidgetConfigRoute(
                        onExit = { if (launcher) closeCount++ else backCount++ },
                        isLauncherConfiguration = launcher,
                        viewModel = viewModel
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun recreateConfiguration() {
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.recreate()
        setContent(launcher = false)
    }

    private fun assertRenameCapturesSsid(overviewAction: String?, title: String) {
        val current = AccessPointConnection.Identified(Bssid("00:11:22:33:44:55"), Ssid("Current Wi-Fi"))
        val names = AccessPointNames.Empty.with(current.bssid, "Living Room", Ssid("Stored Wi-Fi"))
        val inSheet = hasAnyAncestor(isDialog())
        observeAccessPoint(current)
        if (overviewAction == null) {
            expandBssidSettings(names)
            tile("Living Room").performClick()
        } else {
            openAccessPointNames(names)
            composeRule.onNode(hasText(overviewAction) and hasClickAction() and inSheet).performClick()
        }

        composeRule.onNode(hasText(title) and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText("Current Wi-Fi") and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText("Stored Wi-Fi") and inSheet).assertDoesNotExist()
        observeAccessPoint(current.copy(ssid = Ssid("Changed Wi-Fi")))
        composeRule.onNode(hasText("Current Wi-Fi") and inSheet).assertIsDisplayed()
        editorInput("Living Room").performTextReplacement("Bedroom")
        composeRule.onNodeWithText("Save").performClick()

        if (overviewAction == null) {
            composeRule.onNode(isDialog()).assertDoesNotExist()
        } else {
            composeRule.onNode(hasText("Manage access point names") and inSheet).assertIsDisplayed()
        }
        assertEquals(names.with(current.bssid, "Bedroom", current.ssid), viewModel.reversibleConfig.value.accessPointNames)
    }

    private enum class EditorExit { Save, Cancel, Back }

    private fun assertRestoredEditorExit(fromOverview: Boolean, exit: EditorExit) {
        val original = AccessPointConnection.Identified(Bssid("aa:bb:cc:dd:ee:ff"), Ssid("Home Wi-Fi"))
        val roamed = AccessPointConnection.Identified(Bssid("02:00:00:12:34:56"), Ssid("Guest Wi-Fi"))
        val inSheet = hasAnyAncestor(isDialog())
        val nameCurrent = hasText("Name current access point") and hasClickAction()
        observeAccessPoint(original)
        if (fromOverview) {
            openAccessPointNames(AccessPointNames.Empty)
            composeRule.onNode(nameCurrent and inSheet).performClick()
        } else {
            expandBssidSettings(AccessPointNames.Empty)
            inlineNameCurrentAction().performClick()
        }
        editorInput("Access point name").performTextInput("Kitchen")
        observeAccessPoint(roamed)

        recreateConfiguration()

        assertEquals(roamed, viewModel.accessPointConnection.value)
        editorInput("Kitchen").assertIsDisplayed()
        composeRule.onNode(hasText(original.bssid.value) and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText("Home Wi-Fi") and inSheet).assertIsDisplayed()
        composeRule.onNode(hasText(roamed.bssid.value) and inSheet).assertDoesNotExist()
        composeRule.onNode(hasText("Guest Wi-Fi") and inSheet).assertDoesNotExist()

        when (exit) {
            EditorExit.Save -> composeRule.onNodeWithText("Save").performClick()
            EditorExit.Cancel -> composeRule.onNodeWithText("Cancel").performClick()
            EditorExit.Back -> pressAccessPointSheetBack()
        }
        val expected = if (exit == EditorExit.Save) {
            AccessPointNames.Empty.with(original.bssid, "Kitchen", original.ssid)
        } else {
            AccessPointNames.Empty
        }
        if (fromOverview) {
            composeRule.onNode(hasText("Manage access point names") and inSheet).assertIsDisplayed()
            if (exit == EditorExit.Save) {
                composeRule.onNode(hasText("Kitchen") and hasText("aa:bb:cc:dd:ee:ff · Home Wi-Fi") and inSheet)
                    .assertIsDisplayed()
                    .performClick()
                composeRule.onNode(hasText("Home Wi-Fi") and inSheet).assertIsDisplayed()
            }
        } else {
            composeRule.onNode(isDialog()).assertDoesNotExist()
        }
        assertEquals(expected, viewModel.reversibleConfig.value.accessPointNames)
        assertEquals(0, backCount)
    }

    private fun propertyCheckbox(property: WifiProperty): SemanticsNodeInteraction {
        val label = composeRule.activity.getString(property.labelRes)
        composeRule.onNodeWithTag("widget_config_list").performScrollToNode(hasContentDescription(label))
        return composeRule.onNodeWithContentDescription(label)
    }

    private fun editorInput(text: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text) and hasSetTextAction())

    private fun accessPointSheetBackDispatcher() =
        WindowInspector.getGlobalWindowViews()
            .mapNotNull { it.findViewTreeOnBackPressedDispatcherOwner() as? ComponentDialog }
            .single()
            .onBackPressedDispatcher

    private fun observeAccessPoint(accessPoint: AccessPointConnection) {
        composeRule.runOnIdle {
            every { accessPointConnectionSource.snapshot() } returns accessPoint
            check(accessPointEvents.tryEmit(accessPoint))
        }
    }

    private fun inlineNameCurrentAction(): SemanticsNodeInteraction =
        composeRule.onNode(hasText("Name current access point") and hasClickAction())

    private fun tile(name: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(name) and hasClickAction())

    private fun pressAccessPointSheetBack() {
        composeRule.runOnIdle { accessPointSheetBackDispatcher().onBackPressed() }
    }

    private fun openAccessPointNames(names: AccessPointNames) {
        expandBssidSettings(names)
        val action = if (names.entries.isEmpty()) "Add" else "Manage"
        composeRule.onNodeWithText(action).performClick()
    }

    private fun expandBssidSettings(names: AccessPointNames) {
        stored = WidgetConfig.default.withUpdatedPropertyEnablement(WifiProperty.BSSID, true)
            .copy(accessPointNames = names)
        applied.value = stored
        setContent(launcher = false)
        val expand = composeRule.activity.getString(R.string.expand_settings_cd, "BSSID")
        val list = composeRule.onNodeWithTag("widget_config_list")
        list.performScrollToNode(hasContentDescription(expand))
        composeRule.onNodeWithContentDescription(expand).performClick()
        list.performScrollToNode(hasText(if (names.entries.isEmpty()) "Add" else "Manage"))
    }

    private fun editConfig(config: WidgetConfig) {
        composeRule.runOnIdle { viewModel.reversibleConfig.value = config }
        composeRule.waitUntil { viewModel.reversibleConfig.isDirty.value }
        composeRule.waitUntil(5_000) { applyIsDisplayed() }
        composeRule.onNodeWithText(apply).assertIsDisplayed()
    }

    private fun applyIsDisplayed(): Boolean =
        composeRule.onAllNodesWithText(apply).fetchSemanticsNodes().isNotEmpty()

    private fun pressSystemBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private fun nonDefaultConfig(): WidgetConfig =
        WidgetConfig.default.copy(appearance = WidgetConfig.default.appearance.copy(backgroundOpacity = 0.5f))

    private val back get() = composeRule.activity.getString(R.string.navigate_back)
    private val close get() = composeRule.activity.getString(R.string.close)
    private val apply get() = composeRule.activity.getString(R.string.apply)
    private val reset get() = composeRule.activity.getString(R.string.reset)
}
