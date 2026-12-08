package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import android.os.Looper
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.example.domain.model.FilterPresets
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.SelectionTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun awaitCondition(timeoutMs: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(50)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun appName_isClipForge() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ClipForge", context.getString(R.string.app_name))
    }

    @Test
    fun homeScreen_showsNewProjectAndOpensEditor() {
        composeRule.onNodeWithText("ClipForge").assertIsDisplayed()
        composeRule.onNodeWithTag("new_project_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("confirm_create_project_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_got_it_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("export_button").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun keyboardShortcuts_workInEditorAndYieldToTextInput() {
        composeRule.onNodeWithTag("new_project_button").performClick()
        composeRule.onNodeWithTag("confirm_create_project_button").performClick()
        composeRule.waitForIdle()
        if (composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("onboarding_got_it_button")).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("onboarding_got_it_button").performClick()
        }

        // Create a studio card clip so playback & shortcuts have media
        composeRule.onNodeWithTag("create_studio_card_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithText("Studio Intro").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Focus editor_root and test Spacebar Play/Pause
        composeRule.onNodeWithTag("editor_root")
            .performKeyInput { pressKey(Key.Spacebar) }
        composeRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_root").performKeyInput { pressKey(Key.Spacebar) }
        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()

        // Open Text tool and focus the text input field
        composeRule.onNodeWithTag("tool_text").performClick()
        composeRule.onNodeWithTag("text_editor_input").performClick()

        // Pressing Spacebar, S, Delete, Ctrl+Z/Y while text input is focused must NOT trigger editor shortcuts!
        composeRule.onNodeWithTag("text_editor_input").performKeyInput {
            pressKey(Key.Spacebar)
            pressKey(Key.S)
            withKeyDown(Key.CtrlLeft) {
                pressKey(Key.Z)
                pressKey(Key.Y)
            }
        }
        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()
        composeRule.onNodeWithText("Studio Intro").assertIsDisplayed()
    }

    @Test
    fun editorViewModel_importCardTrimSplitTextFilterUndoRedo() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = EditorViewModel(app)
        vm.loadProject("test_proj_1")
        awaitCondition { !vm.isBusy.value }

        vm.addStudioCardClip("Intro Card", 0xFF112233.toInt(), 0xFF445566.toInt())
        awaitCondition { vm.project.value.mainClips.size == 1 }
        assertEquals(1, vm.project.value.mainClips.size)

        val clip = vm.project.value.mainClips.first()
        vm.selectTarget(SelectionTarget.MainClip(clip.id))
        vm.setPlayheadMs(2000L)
        vm.splitSelectedAtPlayhead()
        assertEquals(2, vm.project.value.mainClips.size)

        vm.updateSelectedClipSpeed(2.0f)
        assertEquals(2.0f, vm.selectedMainClip()?.speed ?: 0f, 0.01f)

        vm.addDefaultText("Hello ClipForge")
        assertEquals(1, vm.project.value.textItems.size)

        val cinematic = FilterPresets.all.first { it.id == "cinematic" }.adjustments
        vm.updateSelectedAdjustments(cinematic)
        val secondClipId = vm.project.value.mainClips[1].id
        vm.selectTarget(SelectionTarget.MainClip(secondClipId))
        assertEquals("cinematic", vm.selectedMainClip()?.adjustments?.presetId)

        assertTrue(vm.canUndo.value)
        vm.undo()
        assertEquals("original", vm.selectedMainClip()?.adjustments?.presetId)
        vm.redo()
        assertEquals("cinematic", vm.selectedMainClip()?.adjustments?.presetId)
    }
}
