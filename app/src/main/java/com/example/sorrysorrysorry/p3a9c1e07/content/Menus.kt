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
import com.example.sorrysorrysorry.p3a9c1e07.game.Pocket
import com.example.sorrysorrysorry.p3a9c1e07.game.Item
import com.example.sorrysorrysorry.p3a9c1e07.game.Level
import com.example.sorrysorrysorry.p3a9c1e07.game.Levels
import com.example.sorrysorrysorry.p3a9c1e07.game.Progress
import com.example.sorrysorrysorry.p3a9c1e07.game.Phase
import com.example.sorrysorrysorry.p3a9c1e07.game.Settings
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text

/** Which menu is up, if any. The game phase decides most of it; Settings opens on top. */
enum class Screen { NONE, SAFETY, TITLE, LEVELS, BRIEFING, SETTINGS, PAUSE, RESULTS, POCKET }

/** Menu state shared with the scene (which places the panel) and the app (Quit). */
object Menus {
    var settingsOpen by mutableStateOf(false)
    var levelsOpen by mutableStateOf(false)
    /** The level being briefed, before it starts. */
    var briefing by mutableStateOf<Level?>(null)
    /** The safety notice is shown once each launch. */
    var safetySeen by mutableStateOf(false)
    /** The table-top Pocket Chaos mode is on. */
    var pocket by mutableStateOf(false)

    /** Playing levels 1 to 3 back to back. */
    var story = false

    /** Set by the activity: closes the app. */
    var quit: () -> Unit = {}

    /** Set by the scene: plays the UI click. */
    var click: () -> Unit = {}

    val screen: Screen
        get() = when {
            !safetySeen -> Screen.SAFETY
            pocket -> Screen.POCKET
            settingsOpen -> Screen.SETTINGS
            briefing != null -> Screen.BRIEFING
            // While you're flying, enjoy the flight.
            Game.flying -> Screen.NONE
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

    /** Opens the briefing for a level; [begin] starts it. */
    fun startLevel(level: Level) {
        settingsOpen = false
        briefing = level
    }

    fun begin() {
        val level = briefing ?: return
        briefing = null
        levelsOpen = false
        Game.startLevel(level)
    }

    fun toTitle() {
        story = false
        briefing = null
        settingsOpen = false
        levelsOpen = false
        Game.goToTitle()
    }

    /** The next level, if it exists and is built. */
    val nextLevel: Level? get() = Levels.all.firstOrNull { it.number == Game.level.number + 1 && it.playable }

    /** Enter / controller A: the obvious "go" for whatever screen is up. */
    fun confirm() {
        when (screen) {
            Screen.SAFETY -> safetySeen = true
            Screen.BRIEFING -> begin()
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
            .size(1400.dp, if (Menus.screen == Screen.POCKET) 700.dp else 1400.dp)
            .background(PANEL, RoundedCornerShape(64.dp))
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (Menus.screen) {
            Screen.SAFETY -> SafetyScreen()
            Screen.BRIEFING -> BriefingScreen()
            Screen.TITLE -> TitleScreen()
            Screen.LEVELS -> LevelsScreen()
            Screen.SETTINGS -> SettingsScreen()
            Screen.PAUSE -> PauseScreen()
            Screen.RESULTS -> ResultsScreen()
            Screen.POCKET -> PocketScreen()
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
    MenuButton("Pocket Chaos (new)") { Menus.pocket = true }
    MenuButton("Story run") {
        Menus.story = true
        Menus.startLevel(Levels.byNumber(1))
    }
    MenuButton("Choose a level") {
        Menus.story = false
        Menus.levelsOpen = true
    }
    MenuButton("Settings") { Menus.settingsOpen = true }
    MenuButton("Quit") { Menus.quit() }
}

private fun modeName(): String = when (Settings.controlMode) {
    ControlMode.AUTO -> "Auto (${if (Settings.isPc) "PC" else "VR"})"
    else -> Settings.controlMode.label
}

/** What your body (or keyboard) does, in the current mode. */
fun controlsHint(): String = if (Settings.isPc) {
    "PC controls: WASD walk · mouse look · B ${if (Game.level.blame) "sorry" else "bow"} · Shift duck · Space jump · V dash · click a person to lift them, click again to throw · F stop · Esc pause · walk into open shops (gold marker) for goodies"
} else {
    "VR: bow to apologise · duck · raise your left hand to STOP · keep the cup steady · left stick teleports · B button dashes · pinch a person and swing to throw"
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

@Composable
private fun SafetyScreen() {
    Text("Before you play", fontSize = 80.sp, color = GOLD)
    Spacer(Modifier.height(24.dp))
    for (line in listOf(
        "Clear the space around you: you will lean, duck and bow.",
        "Stand or sit where one small step is safe.",
        "Feeling dizzy or unwell? Stop and take off the headset.",
        "Take a break every 30 minutes.",
    )) {
        Text(line, fontSize = 36.sp, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
    }
    Spacer(Modifier.height(32.dp))
    MenuButton("I understand (Enter)") { Menus.safetySeen = true }
}

@Composable
private fun BriefingScreen() {
    val level = Menus.briefing ?: return
    Text(if (level.endless) "High score run" else "Level ${level.number}", fontSize = 44.sp, color = SOFT)
    Text(level.route, fontSize = 60.sp, color = GOLD, textAlign = TextAlign.Center)
    Spacer(Modifier.height(24.dp))
    Text("Carry: ${level.item.label.lowercase()}", fontSize = 40.sp, color = Color.White)
    Text("Watch out for: ${level.newPeople}", fontSize = 40.sp, color = PINK, textAlign = TextAlign.Center)
    Text("${level.checkpoints.size} checkpoints: ${level.checkpoints.joinToString(" → ") { it.name }}", fontSize = 28.sp, color = SOFT, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    Text(level.tip, fontSize = 34.sp, color = Color.White, textAlign = TextAlign.Center)
    Spacer(Modifier.height(32.dp))
    MenuButton("Start (Enter)") { Menus.begin() }
    MenuButton("Back") { Menus.briefing = null }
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
    val endless = Levels.endless
    val open = Progress.unlocked(endless.number)
    MenuButton(
        if (!open) "Endless (finish level 10)" else if (Progress.best > 0) "Endless  ·  best ${Progress.best}" else "Endless",
        enabled = open,
    ) { Menus.startLevel(endless) }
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
    if (!Game.level.endless) Text("★".repeat(stars) + "☆".repeat(3 - stars), fontSize = 110.sp, color = GOLD)
    Text("Score ${Game.score}" + if (Game.level.endless) "   ·   Best ${Progress.best}" else "", fontSize = 56.sp, color = Color.White)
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

/** Behind the Pocket Chaos table: the goal, the latest outburst and three buttons. */
@Composable
private fun PocketScreen() {
    Text("POCKET CHAOS ${Pocket.puzzle + 1}/${Pocket.puzzles.size}", fontSize = 56.sp, color = GOLD, textAlign = TextAlign.Center)
    Text(Pocket.puzzles[Pocket.puzzle].goal, fontSize = 40.sp, color = SOFT, textAlign = TextAlign.Center)
    val result = Pocket.result
    if (result != null) Text(if (result) "NAILED IT!" else "Not quite.", fontSize = 56.sp, color = if (result) GOLD else PINK)
    Text(Pocket.message, fontSize = 32.sp, color = PINK, textAlign = TextAlign.Center)
    Text("Bumped people blame their closest neighbour, never straight back.", fontSize = 26.sp, color = SOFT, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    MenuButton("Try again") { Pocket.reset() }
    MenuButton(if (result == true) "Next puzzle" else "Skip puzzle") { Pocket.nextPuzzle() }
    MenuButton("Back to title") { Menus.pocket = false }
}
