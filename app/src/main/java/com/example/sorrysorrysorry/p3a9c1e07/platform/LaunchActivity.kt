package com.example.sorrysorrysorry.p3a9c1e07.platform

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.Window
import com.example.sorrysorrysorry.p3a9c1e07.content.Menus
import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

class LaunchActivity : SpatialLaunchActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hand tracking is a runtime permission; without it the cup falls back to controller or keys.
        if (checkSelfPermission(HAND_TRACKING) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(HAND_TRACKING), 1)
        }
        // The spatial framework can route keys around the activity, so also catch any key nobody handled.
        window.decorView.addOnUnhandledKeyEventListener { _, e -> routeKey(e) }
        Menus.quit = { finishAndRemoveTask() }
    }

    /** Headset off or app left: don't let the street carry on without you. */
    override fun onStop() {
        KeyRouter.releaseAll()
        if (!Game.paused) Game.togglePause()
        super.onStop()
    }

    override fun onPostResume() {
        super.onPostResume()
        // Wrap whatever window callback the framework installed, once, so keys reach the game first.
        val current = window.callback
        Log.i("SorryKeys", "window callback = ${current?.javaClass?.name}")
        if (current != null && current !is KeyFirstCallback) window.callback = KeyFirstCallback(current)
    }

    private fun routeKey(e: KeyEvent): Boolean =
        KeyRouter.onKey(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.repeatCount, e.eventTime)

    private inner class KeyFirstCallback(private val inner: Window.Callback) : Window.Callback by inner {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean = routeKey(event) || inner.dispatchKeyEvent(event)
    }

    // Keys only arrive when the emulator's keyboard input is switched to the app (otherwise the
    // emulator uses them for its camera). Bindings live in KeyRouter.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (routeKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    private companion object {
        const val HAND_TRACKING = "com.picovr.permission.HAND_TRACKING"
    }
}
