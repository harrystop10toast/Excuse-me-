package com.example.sorrysorrysorry.p3a9c1e07.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sorrysorrysorry.p3a9c1e07.game.ControlMode
import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.example.sorrysorrysorry.p3a9c1e07.game.Item
import com.example.sorrysorrysorry.p3a9c1e07.game.Level
import com.example.sorrysorrysorry.p3a9c1e07.game.Levels
import com.example.sorrysorrysorry.p3a9c1e07.game.Progress
import com.example.sorrysorrysorry.p3a9c1e07.game.Phase
import com.example.sorrysorrysorry.p3a9c1e07.game.Settings
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text

/** Which menu is up, if any. The game phase decides most of it; Settings opens on top. */
enum class Screen { NONE, TITLE, LEVELS, SETTINGS, PAUSE, RESULTS }

/** Menu state shared with the scene (which places the panel) and the app (Quit). */
object Menus {
    var settingsOpen by mutableStateOf(false)
    var levelsOpen by mutableStateOf(false)

    /** Set by the activity: closes the app. */
    var quit: () -> Unit = {}

    /** Set by the scene: plays the UI click. */
    var click: () -> Unit = {}

    val screen: Screen
        get() = when {
            settingsOpen -> Screen.SETTINGS
            levelsOpen -> Screen.LEVELS
            Game.phase == Phase.TITLE -> Screen.TITLE
            Game.phase == Phase.WON || Game.phase == Phase.LOST -> Screen.RESULTS
            Game.paused -> Screen.PAUSE
            else -> Screen.NONE
        }

    /** Replays the current level from the start. */
    fun play() {
        settingsOpen = false
        levelsOpen = false
        Game.restart()
    }

    fun startLevel(level: Level) {
        settingsOpen = false
        levelsOpen = false
        Game.startLevel(level)
    }

    fun toTitle() {
        settingsOpen = false
        levelsOpen = false
        Game.goToTitle()
    }

    /** The next level, if it exists and is built. */
    val nextLevel: Level? get() = Levels.all.firstOrNull { it.number == Game.level.number + 1 && it.playable }

    /** Enter / controller A: the obvious "go" for whatever screen is up. */
    fun confirm() {
        when (screen) {
            Screen.TITLE -> levelsOpen = true
            Screen.LEVELS -> startLevel(Game.level)
            Screen.RESULTS -> nextLevel?.takeIf { Game.phase == Phase.WON }?.let { startLevel(it) } ?: play()
            else -> {}
        }
    }
}

private val INK = Color(0xFF1B1530)
private val PANEL = Color(0xE61B1530)
private val GOLD = Color(0xFFFFD166)
private val PINK = Color(0xFFFF7A9C)
private val SOFT = Color(0xFFB9B3D6)

@Composable
fun MenuPanel() {
    Column(
        modifier = Modifier
            .gameKeys()
            .size(1400.dp, 1400.dp)
            .background(PANEL, RoundedCornerShape(64.dp))
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (Menus.screen) {
            Screen.TITLE -> TitleScreen()
            Screen.LEVELS -> LevelsScreen()
            Screen.SETTINGS -> SettingsScreen()
            Screen.PAUSE -> PauseScreen()
            Screen.RESULTS -> ResultsScreen()
            Screen.NONE -> {}
        }
    }
}

@Composable
private fun MenuButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = {
            if (enabled) {
                Menus.click()
                onClick()
            }
        },
        modifier = Modifier.width(620.dp).padding(vertical = 5.dp),
    ) {
        Text(label, fontSize = 44.sp, color = if (enabled) Color.White else Color(0xFF8C86A8))
    }
}

@Composable
private fun TitleScreen() {
    Text("SORRY! SORRY! SORRY!", fontSize = 96.sp, color = GOLD, textAlign = TextAlign.Center)
    Text("You're late, carrying boba, and the whole street holds grudges.", fontSize = 36.sp, color = SOFT, textAlign = TextAlign.Center)
    Text(controlsHint(), fontSize = 24.sp, color = GOLD, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    MenuButton("Play") { Menus.levelsOpen = true }
    MenuButton("Endless  (coming soon)", enabled = false) {}
    MenuButton("Settings") { Menus.settingsOpen = true }
    MenuButton("Credits  (coming soon)", enabled = false) {}
    MenuButton("Quit") { Menus.quit() }
}

private fun modeName(): String = when (Settings.controlMode) {
    ControlMode.AUTO -> "Auto (${if (Settings.isPc) "PC" else "VR"})"
    else -> Settings.controlMode.label
}

/** What your body (or keyboard) does, in the current mode. */
fun controlsHint(): String = if (Settings.isPc) {
    "PC controls: WASD walk · mouse look · B bow · Shift duck · Space jump · Esc pause"
} else {
    "VR: bow to apologise · crouch to duck · keep your hand steady · left stick teleports · right stick turns"
}

@Composable
private fun SettingRow(name: String, value: String, note: String = "", onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(560.dp).padding(vertical = 6.dp)) {
        Text(name, fontSize = 36.sp, color = Color.White)
        if (note.isNotEmpty()) Text(note, fontSize = 22.sp, color = SOFT, textAlign = TextAlign.Center)
        Button(onClick = { Menus.click(); onClick() }, modifier = Modifier.width(380.dp)) {
            Text(value, fontSize = 34.sp, color = GOLD)
        }
    }
}

@Composable
private fun SettingsScreen() {
    Text("Settings", fontSize = 72.sp, color = GOLD)
    Row {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SettingRow("Controls", modeName(), "PC: keyboard stand-ins. VR: your body.") { Settings.cycleControlMode() }
            SettingRow("VR movement", Settings.movement.label, "Teleport is the comfy one.") { Settings.cycleMovement() }
            SettingRow("Snap turn", if (Settings.snapTurn == 0) "Off" else "${Settings.snapTurn}°", "Right stick turns in steps.") { Settings.cycleSnapTurn() }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SettingRow("Comfort vignette", if (Settings.vignette) "On" else "Off", "Narrows your view while moving.") { Settings.toggleVignette() }
            SettingRow("Music", "${(Settings.music * 100).toInt()}%") { Settings.cycleMusic() }
            SettingRow("Effects", "${(Settings.effects * 100).toInt()}%") { Settings.cycleEffects() }
        }
    }
    MenuButton("Back") { Menus.settingsOpen = false }
}

/** The ten levels of the spec. Built ones are playable; finishing one unlocks the next. */
@Composable
private fun LevelsScreen() {
    Text("Choose a route", fontSize = 64.sp, color = GOLD)
    Row {
        for (column in Levels.all.chunked(5)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                for (level in column) LevelButton(level)
            }
        }
    }
    MenuButton("Back") { Menus.levelsOpen = false }
}

@Composable
private fun LevelButton(level: Level) {
    val open = level.playable && Progress.unlocked(level.number)
    val stars = Progress.stars.getOrElse(level.number - 1) { 0 }
    val status = when {
        !level.playable -> "coming soon"
        !open -> "locked"
        else -> "★".repeat(stars) + "☆".repeat(3 - stars) + "  ·  carry: " + level.item.label.lowercase()
    }
    Button(
        onClick = { if (open) { Menus.click(); Menus.startLevel(level) } },
        modifier = Modifier.width(600.dp).padding(6.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${level.number}. ${level.route}", fontSize = 26.sp, color = if (open) Color.White else Color(0xFF8C86A8), textAlign = TextAlign.Center)
            Text(status, fontSize = 20.sp, color = if (open) GOLD else Color(0xFF8C86A8))
        }
    }
}

@Composable
private fun PauseScreen() {
    Text("Paused", fontSize = 90.sp, color = GOLD)
    Text("Your boba waits. The grudges do not.", fontSize = 36.sp, color = SOFT)
    Spacer(Modifier.height(28.dp))
    MenuButton("Resume") { Game.togglePause() }
    MenuButton("Restart") { Menus.play() }
    MenuButton("Settings") { Menus.settingsOpen = true }
    MenuButton("Main menu") { Menus.toTitle() }
}

@Composable
private fun ResultsScreen() {
    val won = Game.phase == Phase.WON
    Text(if (won) "Made it!" else "Oh no.", fontSize = 96.sp, color = if (won) GOLD else PINK)
    Text(Game.message, fontSize = 38.sp, color = Color.White, textAlign = TextAlign.Center)
    Spacer(Modifier.height(20.dp))
    val stars = if (won) Game.stars else 0
    Text("★".repeat(stars) + "☆".repeat(3 - stars), fontSize = 110.sp, color = GOLD)
    Text("Score ${Game.score}", fontSize = 56.sp, color = Color.White)
    Text(
        (if (Game.carrying) "${Game.level.item.meter} left ${Game.boba.toInt()}%   ·   " else "") +
            "People bumped ${Game.bumps}   ·   Apologies ${Game.apologies}   ·   Still angry ${Game.grudges}",
        fontSize = 32.sp,
        color = SOFT,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(28.dp))
    val next = Menus.nextLevel
    if (won && next != null) MenuButton("Next: level ${next.number}") { Menus.startLevel(next) }
    MenuButton("Try again") { Menus.play() }
    MenuButton("Main menu") { Menus.toTitle() }
}
