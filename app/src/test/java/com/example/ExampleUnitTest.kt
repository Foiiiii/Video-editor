package com.example

import android.view.KeyEvent
import com.example.domain.model.AudioClip
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.FilterPresets
import com.example.domain.model.Keyframe
import com.example.domain.model.VideoClip
import com.example.domain.model.formatTimecode
import com.example.domain.model.interpolateKeyframes
import com.example.domain.model.volumeAtTimelinePosition
import com.example.ui.editor.KeyboardShortcutManager
import com.example.ui.editor.ShortcutAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun keyboardShortcutManager_resolvesAllCoreShortcutsWhenNotTyping() {
        assertEquals(
            ShortcutAction.SPLIT,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_S, true, isCtrlPressed = false, isShiftPressed = false, isTextInputFocused = false)
        )
        assertEquals(
            ShortcutAction.PLAY_PAUSE,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_SPACE, true, isCtrlPressed = false, isShiftPressed = false, isTextInputFocused = false)
        )
        assertEquals(
            ShortcutAction.DELETE,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_DEL, true, isCtrlPressed = false, isShiftPressed = false, isTextInputFocused = false)
        )
        assertEquals(
            ShortcutAction.DELETE,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_FORWARD_DEL, true, isCtrlPressed = false, isShiftPressed = false, isTextInputFocused = false)
        )
        assertEquals(
            ShortcutAction.UNDO,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_Z, true, isCtrlPressed = true, isShiftPressed = false, isTextInputFocused = false)
        )
        assertEquals(
            ShortcutAction.REDO,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_Y, true, isCtrlPressed = true, isShiftPressed = false, isTextInputFocused = false)
        )
        assertEquals(
            ShortcutAction.REDO,
            KeyboardShortcutManager.resolveAction(KeyEvent.KEYCODE_Z, true, isCtrlPressed = true, isShiftPressed = true, isTextInputFocused = false)
        )
    }

    @Test
    fun keyboardShortcutManager_blocksAllShortcutsWhileTextInputFocused() {
        val blockedKeys = listOf(
            Triple(KeyEvent.KEYCODE_S, false, false),
            Triple(KeyEvent.KEYCODE_SPACE, false, false),
            Triple(KeyEvent.KEYCODE_DEL, false, false),
            Triple(KeyEvent.KEYCODE_FORWARD_DEL, false, false),
            Triple(KeyEvent.KEYCODE_Z, true, false),
            Triple(KeyEvent.KEYCODE_Y, true, false)
        )
        blockedKeys.forEach { (code, ctrl, shift) ->
            assertNull(
                KeyboardShortcutManager.resolveAction(
                    keyCode = code,
                    isKeyDown = true,
                    isCtrlPressed = ctrl,
                    isShiftPressed = shift,
                    isTextInputFocused = true
                )
            )
        }
    }

    @Test
    fun filterPresets_hasAtLeast15Presets() {
        assertTrue(FilterPresets.all.size >= 15)
    }

    @Test
    fun videoClip_effectiveDurationRespectsTrimAndSpeed() {
        val clip = VideoClip(
            uriString = "file:///test.mp4",
            displayName = "Test",
            sourceDurationMs = 10_000L,
            trimStartMs = 2_000L,
            trimEndMs = 8_000L,
            speed = 2.0f
        )
        assertEquals(3_000L, clip.effectiveDurationMs)
    }

    @Test
    fun keyframeInterpolation_computesMidpointSmoothly() {
        val k1 = Keyframe(timeOffsetMs = 0L, posX = 0.2f, posY = 0.2f, scale = 1.0f, rotationDeg = 0f, opacity = 0f)
        val k2 = Keyframe(timeOffsetMs = 1000L, posX = 0.8f, posY = 0.8f, scale = 2.0f, rotationDeg = 90f, opacity = 1f)
        val mid = interpolateKeyframes(listOf(k1, k2), 500L, 0.5f, 0.5f, 1f, 0f, 1f)
        assertEquals(0.5f, mid.posX, 0.01f)
        assertEquals(1.5f, mid.scale, 0.01f)
        assertEquals(45f, mid.rotationDeg, 0.5f)
        assertEquals(0.5f, mid.opacity, 0.01f)
    }

    @Test
    fun audioClip_fadeInAndFadeOutEnvelopeWorks() {
        val audio = AudioClip(
            uriString = "file:///audio.m4a",
            title = "Beat",
            startTimeMs = 1000L,
            sourceDurationMs = 5000L,
            trimStartMs = 0L,
            trimEndMs = 4000L,
            volume = 1.0f,
            fadeInMs = 1000L,
            fadeOutMs = 1000L
        )
        assertEquals(0.5f, audio.volumeAtTimelinePosition(1500L), 0.02f)
        assertEquals(1.0f, audio.volumeAtTimelinePosition(3000L), 0.02f)
        assertEquals(0.5f, audio.volumeAtTimelinePosition(4500L), 0.02f)
    }

    @Test
    fun project_mainClipRangesAreContiguous() {
        val c1 = VideoClip(uriString = "a", displayName = "A", sourceDurationMs = 4000L)
        val c2 = VideoClip(uriString = "b", displayName = "B", sourceDurationMs = 3000L)
        val project = ClipForgeProject(mainClips = listOf(c1, c2))
        val ranges = project.mainClipRanges()
        assertEquals(0L, ranges[0].second)
        assertEquals(4000L, ranges[0].third)
        assertEquals(4000L, ranges[1].second)
        assertEquals(7000L, ranges[1].third)
        assertEquals("00:07.0", formatTimecode(project.totalDurationMs()))
    }
}
