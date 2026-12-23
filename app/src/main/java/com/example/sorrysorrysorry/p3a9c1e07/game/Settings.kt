package com.example.sorrysorrysorry.p3a9c1e07.game

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * PC and VR share every mechanic (bow, duck, spill, grudges); they differ only in how you do them.
 * VR: your body. Bow by bowing, duck by crouching, hold the cup in your hand, walk or teleport.
 * PC: stand-ins. B bows, Shift ducks, Z/C tilt, WASD walks, the mouse looks.
 */
enum class ControlMode(val label: String) { AUTO("Auto"), PC("PC"), VR("VR") }

/** How you travel in VR. Teleport is the comfortable default; smooth is for people with VR legs. */
enum class Movement(val label: String) { TELEPORT("Teleport"), SMOOTH("Smooth") }

/** Saved settings (spec: music 60, effects 80, seated mode off). */
object Settings {
    /** Running on the PICO emulator (QEMU "ranchu" hardware) rather than a headset. */
    val isEmulator = Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish"

    var controlMode by mutableStateOf(ControlMode.AUTO)
        private set
    var movement by mutableStateOf(Movement.TELEPORT)
        private set
    /** Snap turn step in degrees; 0 = off. */
    var snapTurn by mutableIntStateOf(45)
        private set
    var vignette by mutableStateOf(true)
        private set
    var music by mutableFloatStateOf(0.6f)
        private set
    var effects by mutableFloatStateOf(0.8f)
        private set

    /** The mode actually in use: Auto picks PC on the emulator and VR on a headset. */
    val isPc: Boolean
        get() = when (controlMode) {
            ControlMode.PC -> true
            ControlMode.VR -> false
            ControlMode.AUTO -> isEmulator
        }

    private var prefs: SharedPreferences? = null

    fun load(context: Context) {
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs = p
        controlMode = ControlMode.entries.getOrElse(p.getInt("control", 0)) { ControlMode.AUTO }
        movement = Movement.entries.getOrElse(p.getInt("movement", 0)) { Movement.TELEPORT }
        snapTurn = p.getInt("snapTurn", 45)
        vignette = p.getBoolean("vignette", true)
        music = p.getFloat("music", 0.6f)
        effects = p.getFloat("effects", 0.8f)
    }

    fun cycleControlMode() {
        controlMode = ControlMode.entries[(controlMode.ordinal + 1) % ControlMode.entries.size]
        save()
    }

    fun cycleMovement() {
        movement = Movement.entries[(movement.ordinal + 1) % Movement.entries.size]
        save()
    }

    fun cycleSnapTurn() {
        snapTurn = when (snapTurn) { 0 -> 30; 30 -> 45; 45 -> 90; else -> 0 }
        save()
    }

    fun toggleVignette() {
        vignette = !vignette
        save()
    }

    /** Steps a volume through 0, 20 ... 100 %. */
    fun cycleMusic() {
        music = nextVolume(music)
        save()
    }

    fun cycleEffects() {
        effects = nextVolume(effects)
        save()
    }

    private fun nextVolume(v: Float): Float = if (v >= 0.99f) 0f else ((v * 5f).toInt() + 1) / 5f

    private fun save() {
        prefs?.edit()?.apply {
            putInt("control", controlMode.ordinal)
            putInt("movement", movement.ordinal)
            putInt("snapTurn", snapTurn)
            putBoolean("vignette", vignette)
            putFloat("music", music)
            putFloat("effects", effects)
            apply()
        }
    }
}
