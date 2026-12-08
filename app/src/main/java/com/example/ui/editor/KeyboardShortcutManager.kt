package com.example.ui.editor

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.type
import java.util.UUID

enum class ShortcutAction {
    PLAY_PAUSE,
    SPLIT,
    DELETE,
    UNDO,
    REDO,
    STEP_BACK,
    STEP_FORWARD,
    DUPLICATE
}

data class ShortcutBinding(
    val keysLabel: String,
    val description: String,
    val action: ShortcutAction
)

@Stable
class KeyboardShortcutState {
    private var focusedFieldIds by mutableStateOf<Set<String>>(emptySet())

    val isTextInputFocused: Boolean
        get() = focusedFieldIds.isNotEmpty()

    fun setFieldFocused(fieldId: String, focused: Boolean) {
        focusedFieldIds = if (focused) {
            focusedFieldIds + fieldId
        } else {
            focusedFieldIds - fieldId
        }
    }
}

val LocalKeyboardShortcutState = staticCompositionLocalOf { KeyboardShortcutState() }

fun Modifier.blocksEditorShortcuts(): Modifier = composed {
    val shortcutState = LocalKeyboardShortcutState.current
    val fieldId = remember { UUID.randomUUID().toString() }

    DisposableEffect(shortcutState, fieldId) {
        onDispose {
            shortcutState.setFieldFocused(fieldId, false)
        }
    }

    onFocusChanged { focusState ->
        shortcutState.setFieldFocused(fieldId, focusState.isFocused)
    }
}

object KeyboardShortcutManager {

    val bindings: List<ShortcutBinding> = listOf(
        ShortcutBinding("Space", "Play / Pause preview", ShortcutAction.PLAY_PAUSE),
        ShortcutBinding("S", "Split selected clip at playhead", ShortcutAction.SPLIT),
        ShortcutBinding("Delete / Backspace", "Remove selected clip, overlay, text, or audio", ShortcutAction.DELETE),
        ShortcutBinding("Ctrl + Z", "Undo last edit", ShortcutAction.UNDO),
        ShortcutBinding("Ctrl + Y / Ctrl + Shift + Z", "Redo edit", ShortcutAction.REDO),
        ShortcutBinding("Ctrl + D", "Duplicate selected item", ShortcutAction.DUPLICATE),
        ShortcutBinding("Left / Right Arrows", "Step playhead ±0.1s", ShortcutAction.STEP_BACK)
    )

    fun resolveAction(
        keyCode: Int,
        isKeyDown: Boolean,
        isCtrlPressed: Boolean,
        isShiftPressed: Boolean,
        isAltPressed: Boolean = false,
        isMetaPressed: Boolean = false,
        isTextInputFocused: Boolean
    ): ShortcutAction? {
        if (!isKeyDown || isTextInputFocused || isAltPressed || isMetaPressed) {
            return null
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> if (!isCtrlPressed) ShortcutAction.PLAY_PAUSE else null
            KeyEvent.KEYCODE_S -> if (!isCtrlPressed) ShortcutAction.SPLIT else null
            KeyEvent.KEYCODE_DEL,
            KeyEvent.KEYCODE_FORWARD_DEL -> if (!isCtrlPressed) ShortcutAction.DELETE else null
            KeyEvent.KEYCODE_Z -> when {
                isCtrlPressed && isShiftPressed -> ShortcutAction.REDO
                isCtrlPressed -> ShortcutAction.UNDO
                else -> null
            }
            KeyEvent.KEYCODE_Y -> if (isCtrlPressed && !isShiftPressed) ShortcutAction.REDO else null
            KeyEvent.KEYCODE_D -> if (isCtrlPressed && !isShiftPressed) ShortcutAction.DUPLICATE else null
            KeyEvent.KEYCODE_DPAD_LEFT -> if (!isCtrlPressed) ShortcutAction.STEP_BACK else null
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (!isCtrlPressed) ShortcutAction.STEP_FORWARD else null
            else -> null
        }
    }

    fun handleComposeKeyEvent(
        event: androidx.compose.ui.input.key.KeyEvent,
        isTextInputFocused: Boolean,
        onAction: (ShortcutAction) -> Unit
    ): Boolean {
        val action = resolveAction(
            keyCode = event.nativeKeyEvent.keyCode,
            isKeyDown = event.type == KeyEventType.KeyDown,
            isCtrlPressed = event.isCtrlPressed,
            isShiftPressed = event.isShiftPressed,
            isAltPressed = event.isAltPressed,
            isMetaPressed = event.isMetaPressed,
            isTextInputFocused = isTextInputFocused
        ) ?: return false

        onAction(action)
        return true
    }
}
