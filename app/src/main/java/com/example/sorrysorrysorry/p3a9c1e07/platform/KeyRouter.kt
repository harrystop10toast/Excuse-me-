package com.example.sorrysorrysorry.p3a9c1e07.platform

import android.util.Log
import android.view.KeyEvent
import com.example.sorrysorrysorry.p3a9c1e07.content.Menus
import com.example.sorrysorrysorry.p3a9c1e07.content.Screen
import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.example.sorrysorrysorry.p3a9c1e07.game.KeyInput
import com.example.sorrysorrysorry.p3a9c1e07.game.Levels
import com.example.sorrysorrysorry.p3a9c1e07.game.Progress

/**
 * One place for every keyboard binding, fed by both the activity and the panels (on PICO the
 * focused window is often a spatial panel, so keys may arrive there instead).
 *
 * WASD/arrows: walk. Shift (or K): duck, hold. Space: jump. B: bow. F: hold out your STOP palm. Esc/P: pause (or back out of a
 * menu). R: restart. Enter: play from the title or results. Hold Z/C: tilt the cup (spill test).
 * Bow, duck and tilt are PC stand-ins; in VR mode the tracking code ignores them and reads your body.
 */
object KeyRouter {
    private val oneShot = setOf(
        KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_B,
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_O,
    )
    private var lastDown = -1
    private var lastDownTime = 0L

    /** Returns true when the key is one of ours (consumed). */
    fun onKey(keyCode: Int, down: Boolean, repeat: Int, eventTime: Long): Boolean {
        if (down) {
            // Both the activity and a panel may see the same press; act on it once.
            if (keyCode == lastDown && eventTime == lastDownTime) return true
            lastDown = keyCode
            lastDownTime = eventTime
            KeyInput.lastKey = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
            Log.i("SorryKeys", "down ${KeyInput.lastKey}")
            if (repeat > 0 && keyCode in oneShot) return true // holding R must not restart every frame
        }
        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> KeyInput.moveY = if (down) 1f else 0f
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> KeyInput.moveY = if (down) -1f else 0f
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> KeyInput.moveX = if (down) -1f else 0f
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> KeyInput.moveX = if (down) 1f else 0f
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_K -> KeyInput.duckHeld = down
            KeyEvent.KEYCODE_F -> KeyInput.palmHeld = down
            KeyEvent.KEYCODE_Z -> KeyInput.tiltDeg = if (down) -50f else 0f
            KeyEvent.KEYCODE_C -> KeyInput.tiltDeg = if (down) 50f else 0f
            KeyEvent.KEYCODE_SPACE -> if (down) KeyInput.requestJump()
            KeyEvent.KEYCODE_B -> if (down) KeyInput.dip(0.6f)
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P -> if (down) back() // consumed, so Esc never exits
            KeyEvent.KEYCODE_R -> if (down) Menus.play()
            KeyEvent.KEYCODE_O -> if (down) Menus.settingsOpen = !Menus.settingsOpen
            KeyEvent.KEYCODE_ENTER -> if (down) Menus.confirm()
            // 0 picks level 10.
            KeyEvent.KEYCODE_0 -> {
                if (Menus.screen != Screen.LEVELS) return false
                if (down) Levels.byNumber(10)?.takeIf { Progress.unlocked(it.number) }?.let { Menus.startLevel(it) }
            }
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> {
                if (Menus.screen != Screen.LEVELS) return false
                if (down) Levels.all[keyCode - KeyEvent.KEYCODE_1].takeIf { it.playable && Progress.unlocked(it.number) }?.let { Menus.startLevel(it) }
            }
            else -> return false
        }
        return true
    }

    private fun back() {
        when {
            Menus.settingsOpen -> Menus.settingsOpen = false
            Menus.briefing != null -> Menus.briefing = null
            Menus.levelsOpen -> Menus.levelsOpen = false
            else -> Game.togglePause()
        }
    }
}
