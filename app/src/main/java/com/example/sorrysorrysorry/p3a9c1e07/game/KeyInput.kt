package com.example.sorrysorrysorry.p3a9c1e07.game

import android.os.SystemClock

/**
 * Keyboard, on-screen button and controller-button state, written by input handlers, read each frame.
 * Every on-screen button has a key: Bow = B, Duck = Shift (hold), Pause = Esc/P, Restart = R.
 */
object KeyInput {
    /** Name of the last key the app received, shown on the HUD. */
    @Volatile var lastKey = "none yet"

    /** Shift / K / controller grip held: duck down (the same thing as sneaking). */
    @Volatile var duckHeld = false

    /** Z/C held: tilt the cup this many degrees, to test spilling without a hand or controller. */
    @Volatile var tiltDeg = 0f

    /** WASD / arrow keys held: walk. x = strafe right, y = forward. */
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f

    /** F held: the STOP palm. */
    @Volatile var palmHeld = false
    @Volatile private var palmUntil = 0L

    /** The on-screen button: palm out for a moment. */
    fun palm(seconds: Float) {
        palmUntil = SystemClock.uptimeMillis() + (seconds * 1000).toLong()
    }

    val palmWanted: Boolean get() = palmHeld || SystemClock.uptimeMillis() < palmUntil

    @Volatile private var jumpRequested = false
    @Volatile private var dipUntil = 0L
    @Volatile private var dashRequested = false

    fun requestDash() {
        dashRequested = true
    }

    fun consumeDash(): Boolean = dashRequested.also { dashRequested = false }

    fun requestJump() {
        jumpRequested = true
    }

    fun consumeJump(): Boolean = jumpRequested.also { jumpRequested = false }

    /** Dips the head for [seconds]: ~0.6 s is a bow, ~1.4 s is a duck. */
    fun dip(seconds: Float) {
        dipUntil = SystemClock.uptimeMillis() + (seconds * 1000).toLong()
    }

    /** How far the view should be lowered right now, metres (smoothed by the tracking code). */
    val crouchTarget: Float
        get() = when {
            duckHeld -> 0.45f
            SystemClock.uptimeMillis() < dipUntil -> 0.35f
            else -> 0f
        }
}
