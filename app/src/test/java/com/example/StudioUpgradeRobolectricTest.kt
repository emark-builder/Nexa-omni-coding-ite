package com.example

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.core.StudioSettings
import com.example.data.model.ProgrammingLanguage
import com.example.services.CodingSensorEngine
import com.example.ui.components.StudioIntroOverlay
import com.example.ui.screens.EditorTab
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MotionPreference
import com.example.ui.theme.NexaMotion
import com.example.ui.theme.NexaOmniTheme
import com.example.ui.theme.rememberShouldReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioUpgradeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun introOverlay_skipButtonTriggersOnSkip() {
        var skipCount = 0
        var startCount = 0

        composeRule.setContent {
            NexaOmniTheme(motionPreference = MotionPreference.REDUCED) {
                StudioIntroOverlay(
                    visible = true,
                    onSkip = { skipCount++ },
                    onStartCoding = { startCount++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("intro_skip_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, skipCount)
        assertEquals(0, startCount)
    }

    @Test
    fun introOverlay_startCodingButtonTriggersOnStartCoding() {
        var skipCount = 0
        var startCount = 0

        composeRule.setContent {
            NexaOmniTheme(motionPreference = MotionPreference.REDUCED) {
                StudioIntroOverlay(
                    visible = true,
                    onSkip = { skipCount++ },
                    onStartCoding = { startCount++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("intro_enter_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(0, skipCount)
        assertEquals(1, startCount)
    }

    @Test
    fun introOverlay_workspaceButtonTriggersOnSkip() {
        var skipCount = 0

        composeRule.setContent {
            NexaOmniTheme(motionPreference = MotionPreference.REDUCED) {
                StudioIntroOverlay(
                    visible = true,
                    onSkip = { skipCount++ },
                    onStartCoding = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("intro_workspace_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, skipCount)
    }

    @Test
    fun introOverlay_defaultsNotSeenAndHidesWhenInvisible() {
        assertFalse(StudioSettings().hasSeenIntro)

        composeRule.setContent {
            NexaOmniTheme(motionPreference = MotionPreference.REDUCED) {
                StudioIntroOverlay(
                    visible = false,
                    onSkip = {},
                    onStartCoding = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("intro_skip_button").assertDoesNotExist()
    }

    @Test
    fun motionTokens_reducedFallbackResolvesToSnapAndNone() {
        assertTrue(NexaMotion.microTween<Float>(reduced = true) is SnapSpec)
        assertTrue(NexaMotion.microSpring<Float>(reduced = true) is SnapSpec)
        assertTrue(NexaMotion.microTween<Float>(reduced = false) is TweenSpec)
        assertTrue(NexaMotion.microSpring<Float>(reduced = false) is SpringSpec)

        assertEquals(EnterTransition.None, NexaMotion.routeEnter(reduced = true))
        assertEquals(ExitTransition.None, NexaMotion.routeExit(reduced = true))
        assertEquals(EnterTransition.None, NexaMotion.routePopEnter(reduced = true))
        assertEquals(ExitTransition.None, NexaMotion.routePopExit(reduced = true))
    }

    @Test
    fun motionPreference_explicitOverridesWorkInCompose() {
        var reducedFlag = false
        var fullFlag = true

        composeRule.setContent {
            reducedFlag = rememberShouldReduceMotion(MotionPreference.REDUCED)
            fullFlag = rememberShouldReduceMotion(MotionPreference.FULL)
        }

        composeRule.waitForIdle()
        assertTrue(reducedFlag)
        assertFalse(fullFlag)
    }

    @Test
    fun introOverlay_remainsInteractiveWhenReducedMotionProvided() {
        var dismissed = false

        composeRule.setContent {
            NexaOmniTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    StudioIntroOverlay(
                        visible = true,
                        onSkip = { dismissed = true },
                        onStartCoding = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("intro_skip_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun editorTabSwitch_preservesHoistedDraftTextAndCursorSelection() {
        val initialDraft = "def greet(name):\n    return f'Hi {name}'"
        val targetSelection = TextRange(4, 9)
        var observedSelection = TextRange.Zero

        composeRule.setContent {
            NexaOmniTheme(motionPreference = MotionPreference.REDUCED) {
                var activeTab by remember { mutableStateOf(EditorTab.CODE) }
                var tfv by remember {
                    mutableStateOf(TextFieldValue(text = initialDraft, selection = targetSelection))
                }
                val vScroll = rememberScrollState()
                observedSelection = tfv.selection

                Column {
                    Button(
                        onClick = { activeTab = EditorTab.SENSOR },
                        modifier = Modifier.testTag("switch_to_sensor")
                    ) { Text("Sensor") }
                    Button(
                        onClick = { activeTab = EditorTab.CODE },
                        modifier = Modifier.testTag("switch_to_code")
                    ) { Text("Code") }

                    when (activeTab) {
                        EditorTab.CODE -> {
                            BasicTextField(
                                value = tfv,
                                onValueChange = { tfv = it },
                                modifier = Modifier
                                    .verticalScroll(vScroll)
                                    .testTag("hoisted_editor_field")
                            )
                        }
                        EditorTab.SENSOR -> {
                            Text("Sensor Active", modifier = Modifier.testTag("sensor_panel_marker"))
                        }
                        else -> Unit
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hoisted_editor_field").assertTextEquals(initialDraft)

        composeRule.onNodeWithTag("switch_to_sensor").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sensor_panel_marker").assertIsDisplayed()

        composeRule.onNodeWithTag("switch_to_code").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hoisted_editor_field").assertTextEquals(initialDraft)
        assertEquals(targetSelection, observedSelection)
    }

    @Test
    fun codingSensor_autoDetectsPythonHtmlAndJavaScript() {
        val pythonReport = CodingSensorEngine.analyze(
            source = "def fib(n):\n    if n <= 1:\n        return n\n    return fib(n-1) + fib(n-2)\nprint(fib(6))",
            manualLanguage = null,
            fileName = "",
            autoDetectEnabled = true
        )
        assertEquals(ProgrammingLanguage.PYTHON, pythonReport.effectiveLanguage)
        assertTrue(pythonReport.isAutoDetected)
        assertEquals(5, pythonReport.totalLines)

        val htmlReport = CodingSensorEngine.analyze(
            source = "<!DOCTYPE html>\n<html><body><h1>Nexa</h1></body></html>",
            manualLanguage = null,
            fileName = "",
            autoDetectEnabled = true
        )
        assertEquals(ProgrammingLanguage.HTML, htmlReport.effectiveLanguage)
        assertTrue(htmlReport.isAutoDetected)

        val jsReport = CodingSensorEngine.analyze(
            source = "const greet = (name) => {\n  console.log(`Hello ${'$'}{name}`);\n};\nexport default greet;",
            manualLanguage = null,
            fileName = "",
            autoDetectEnabled = true
        )
        assertEquals(ProgrammingLanguage.JAVASCRIPT, jsReport.effectiveLanguage)
        assertTrue(jsReport.isAutoDetected)
    }
}
