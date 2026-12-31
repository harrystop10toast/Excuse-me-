package com.example.sorrysorrysorry.p3a9c1e07.content

import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.CollisionComponent
import android.os.SystemClock
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sorrysorrysorry.p3a9c1e07.game.Act
import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.example.sorrysorrysorry.p3a9c1e07.game.KeyInput
import com.example.sorrysorrysorry.p3a9c1e07.game.Kind
import com.example.sorrysorrysorry.p3a9c1e07.game.Movement
import com.example.sorrysorrysorry.p3a9c1e07.game.Npc
import com.example.sorrysorrysorry.p3a9c1e07.game.Phase
import com.example.sorrysorrysorry.p3a9c1e07.game.Role
import com.example.sorrysorrysorry.p3a9c1e07.game.Scene
import com.example.sorrysorrysorry.p3a9c1e07.game.Settings
import com.example.sorrysorrysorry.p3a9c1e07.game.Traffic
import com.example.sorrysorrysorry.p3a9c1e07.platform.KeyRouter
import com.example.sorrysorrysorry.p3a9c1e07.game.Attack
import com.example.sorrysorrysorry.p3a9c1e07.game.Venue
import kotlin.math.PI
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.isActive
import kotlinx.coroutines.yield

private val CUP_FALLBACK = Vector3(0.2f, -0.3f, 0.5f) // right, up, ahead of the head when no hand holds it
private val GROUND = Color4(0.74f, 0.73f, 0.78f, 1f)
private const val STORY_PAUSE = 5f
private const val WALK_SPEED = 1.5f // smooth walking, m/s
private const val SNEAK_SPEED = 0.45f // fraction of walking speed while ducked
private const val TELEPORT_DISTANCE = 2.5f
private const val DASH_SPEED = 9f // metres per second
private const val DASH_SECONDS = 0.28f
private const val DASH_COOLDOWN = 2f

/** All 3D things of the game. Built once, then moved every frame. */
private class GameScene {
    val root = Entity() // Stage space
    val tracking = Tracking(root)
    private val rig = Rig()
    private val anchor = Mover() // your feet at the start of the run
    private val street = Mover() // the street; moved and turned by the rig
    val hud = Mover()
    val controls = Mover()
    val menu = Mover()
    private val views = ArrayList<NpcView>()
    private lateinit var bubble: RantBubble
    private lateinit var pickups: PickupArt
    private val venueRoots = ArrayList<Entity>()
    private val ring = Mover()
    private val arm = Mover()
    private lateinit var boba: BobaCup
    private lateinit var sky: Sky
    private lateinit var audio: Audio
    lateinit var pocket: PocketStage
        private set
    private lateinit var comfort: Comfort
    private lateinit var city: City
    private lateinit var house: House
    private val town = Entity()
    private var houseRoot: Entity? = null
    private var seenSplashes = 0
    private var seenPhase = Phase.TITLE
    private var hudYaw = 0f
    private var hudFollowing = false
    private var hudPos = Vector3(0f, 1.6f, -2f)
    private var anchorPos = Vector3(0f, 0f, 0f)
    private var teleportTarget: Vector3? = null
    private var snapReady = true
    private var wasFlying = false

    init {
        root.addChild(anchor.entity)
        anchor.entity.addChild(street.entity)
        root.addChild(hud.entity)
        root.addChild(controls.entity)
        root.addChild(menu.entity)
    }

    /**
     * Builds everything in small steps, handing the main thread back in between so input is always
     * answered (one long build made Android report the app as not responding).
     */
    suspend fun build() {
        sky = Sky(root)
        yield()
        street.entity.addChild(town)
        city = City(town, street.entity)
        city.build()
        val indoors = Entity()
        house = House(indoors)
        house.build()
        street.entity.addChild(indoors)
        houseRoot = indoors
        for (venue in Venue.entries) {
            val e = Entity()
            VenueArt(venue).build(e)
            e.enabled = false
            street.entity.addChild(e)
            venueRoots.add(e)
            yield()
        }
        audio = Audio(street.entity, root)
        pocket = PocketStage(audio, menu)
        root.addChild(pocket.board.entity)
        Menus.click = { audio.playFlat("click", 0.5f) }
        yield()
        for (npc in Game.npcs) {
            views.add(NpcView(street.entity, npc.kind, audio.makeVoice()))
            yield()
        }
        makeGrabbable()
        carry = Carry(street.entity)
        bubble = RantBubble(street.entity)
        boba = BobaCup(root, street.entity)
        pickups = PickupArt(street.entity)
        buildPalm()
        buildBlockers()
        comfort = Comfort(root, street.entity)
    }

    // ---------- Grab and throw ----------

    private lateinit var carry: Carry
    private var lastStreetX = 0f
    private var lastStreetZ = 0f
    private var heldX = 0f
    private var heldZ = 0f
    /** Where the held person has been lately (time ms, x, z): how fast you were moving at let-go. */
    private val swing = ArrayDeque<Triple<Long, Float, Float>>()

    /** Entities you can pinch (or click) on the street: one per person. */
    private fun makeGrabbable() {
        for (view in views) {
            view.root.entity.components.set(
                CollisionComponent(
                    collisionShape = listOf(ShapeResource.createBox(Vector3(0.8f, 1.9f, 0.8f)).offsetByTranslation(Vector3(0f, 0.95f, 0f))),
                    physicsMaterial = PhysicsMaterialResource(),
                ),
            )
            view.root.entity.components.set(InteractableComponent())
        }
    }

    /** [dx], [dy], [dz] are how far the pinch (or mouse) moved since last time, in stage metres. */
    fun dragPerson(target: Entity, dx: Float, dy: Float, dz: Float) {
        if (Settings.isPc) {
            // A click that wobbled: still a click.
            dragged = target
            return
        }
        if (Game.held == null) {
            val i = views.indexOfFirst { it.root.entity == target }
            if (i < 0 || !Game.grab(Game.npcs[i])) return
            heldX = Game.npcs[i].x
            heldZ = Game.npcs[i].z
            swing.clear()
        }
        // A mouse only moves up and down the screen, so on PC up means away from you.
        val f = tracking.headForward
        val flat = sqrt(f.x * f.x + f.z * f.z).coerceAtLeast(1e-3f)
        val push = if (Settings.isPc) dy else 0f
        val move = rig.dirToStreet(Vector3(dx + f.x / flat * push, 0f, dz + f.z / flat * push))
        // The further off they are, the more ground the same hand movement covers.
        val reach = sqrt((heldX - Game.playerX) * (heldX - Game.playerX) + (heldZ - Game.playerZ) * (heldZ - Game.playerZ)).coerceIn(2f, 4f) / 2f
        heldX += move.x * reach
        heldZ += move.z * reach
        Game.carry(heldX, heldZ)
        val now = SystemClock.uptimeMillis()
        swing.addLast(Triple(now, heldX, heldZ))
        while (swing.size > 2 && now - swing.first().first > SWING_MS) swing.removeFirst()
    }

    /** One click (or a quick pinch) flings someone away from you. */
    fun flick(target: Entity) {
        val i = views.indexOfFirst { it.root.entity == target }
        if (Settings.isPc) {
            // On PC: lift them overhead, then click again to throw.
            carry.click(Game.npcs.getOrNull(i), target)
            return
        }
        if (i < 0 || !Game.grab(Game.npcs[i])) return
        val dx = Game.npcs[i].x - Game.playerX
        val dz = Game.npcs[i].z - Game.playerZ
        val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
        Game.release(dx / d * TAP_THROW, dz / d * TAP_THROW)
    }

    private var dragged: Entity? = null

    fun letGo() {
        dragged?.let {
            dragged = null
            flick(it)
            return
        }
        if (Game.held == null) return
        val first = swing.firstOrNull()
        val last = swing.lastOrNull()
        var vx = 0f
        var vz = 0f
        // Pausing before you let go means you meant to put them down.
        if (first != null && last != null && SystemClock.uptimeMillis() - last.first < SWING_MS) {
            val seconds = ((last.first - first.first) / 1000f).coerceAtLeast(0.05f)
            vx = (last.second - first.second) / seconds * THROW_POWER
            vz = (last.third - first.third) / seconds * THROW_POWER
        }
        Game.release(vx, vz)
        swing.clear()
    }

    // ---------- Every frame ----------

    fun update(dt: Float, time: Float) {
        val calibrate = Game.calibrateRequested
        Game.calibrateRequested = false
        tracking.update(dt, calibrate)
        if (calibrate) rig.reset(Game.level.startX, Game.level.startZ, Game.level.faceSouth) // each run starts at the level's start
        if (tracking.consumeConfirm()) Menus.confirm()
        if (tracking.consumePause()) {
            if (Menus.pocket) Menus.pocket = false else Game.togglePause()
        }
        if (Menus.pocket) {
            updatePocket(dt, time)
            return
        }
        if (!anchor.entity.enabled) {
            pocket.close()
            anchor.entity.enabled = true
        }

        val home = tracking.home
        // The ground moves with gravity/crouch limits and jumps, so you always stand on the street.
        val groundY = tracking.floorY + tracking.groundOffset + tracking.crouch - tracking.jumpY - Game.launchHeight(Settings.isPc)
        if (Game.flying && !wasFlying && !Settings.isPc) comfort.blink()
        wasFlying = Game.flying
        // On PC only the keys move you: keep the street under the camera wherever the emulator puts it.
        val pinned = if (Settings.isPc) tracking.head else null
        val spot = pinned ?: home
        anchorPos = if (spot == null) Vector3(0f, groundY, 0f) else Vector3(spot.x, groundY, spot.z)
        anchor.pose(anchorPos, null, null)

        val input = tracking.input
        val headLocal = if (pinned != null) Vector3(0f, 0f, 0f) else Vector3(input.headLocalX, 0f, input.headLocalZ)
        val moving = travel(dt, headLocal)
        // Whatever threw you also carries you along the street.
        val (kx, kz) = Game.motion(if (Game.flying && Settings.isPc) dt * 0.45f else dt, Settings.isPc)
        if (kx != 0f || kz != 0f) {
            rig.move(Vector3(kx, 0f, kz))
            rig.keepInside(headLocal, props = !Game.flying)
        }
        val ahead = tracking.headForward
        val aheadOnStreet = rig.dirToStreet(ahead)
        street.pose(rig.offset + carry.boom(ahead.x, ahead.z, aheadOnStreet.x, aheadOnStreet.z), rig.rotation, null)
        // The game thinks in street space: where you stand and look on the street.
        val onStreet = rig.toStreet(headLocal)
        val look = rig.dirToStreet(tracking.headForward)
        input.headLocalX = onStreet.x
        input.headLocalZ = onStreet.z
        input.forwardX = look.x
        input.forwardZ = look.z
        // Sent flying on PC? Savour it in slow motion. (Never in VR: comfort.)
        val gameDt = if (Game.flying && Settings.isPc) dt * 0.45f else dt
        Game.update(gameDt, input)
        if (Game.phase == Phase.COUNTDOWN && seenPhase != Phase.COUNTDOWN) boba.clear()
        seenPhase = Game.phase

        if (Game.phase == Phase.PLAYING && Settings.isPc) {
            carry.update(dt, time, look.x, look.z, onStreet.x - lastStreetX, onStreet.z - lastStreetZ, Game.launchHeight(true).coerceAtLeast(tracking.jumpY), Game.carrying)
        } else {
            carry.reset()
        }
        lastStreetX = onStreet.x
        lastStreetZ = onStreet.z
        boba.setVisible(carry.view < 0.25f)

        val eye = input.headHeight
        for ((i, npc) in Game.npcs.withIndex()) views[i].update(npc, time, i, Game.playerX, Game.playerZ, eye)
        val scene = Game.level.scene
        val venue = Game.level.venue
        val inside = scene == Scene.HOUSE || venue?.indoors == true
        if (town.enabled != (scene == Scene.TOWN)) town.enabled = scene == Scene.TOWN
        venueRoots.forEachIndexed { i, e -> if (e.enabled != (i == venue?.ordinal)) e.enabled = i == venue?.ordinal }
        houseRoot?.let { if (it.enabled != (scene == Scene.HOUSE)) it.enabled = scene == Scene.HOUSE }
        city.update(time)
        pickups.update(time)
        house.chairs.update()
        sky.setVisible(!inside)
        sky.setTime(Game.level.sky)
        // Indoors keeps its own even lighting.
        Light.set(if (inside) com.example.sorrysorrysorry.p3a9c1e07.game.Sky.DAY else Game.level.sky)
        sky.update(time, headOrDefault())
        updateBubble()
        updateBlocker(time)
        updateCup(dt, time)
        updatePalmView()
        if (Traffic.maniac.alive) audio.moveEngine(Traffic.maniac.x, Traffic.maniac.z)
        updateStory(dt)
        updateSound(dt)
        comfort.update(dt, Settings.vignette && !Settings.isPc, moving, headOrDefault(), tracking.headRotation)
        updatePanels(dt)
        HudState.publish(tracking)
    }

    /** Pocket Chaos: the street is put away and your real room shows round the table. */
    private fun updatePocket(dt: Float, time: Float) {
        if (anchor.entity.enabled) {
            anchor.entity.enabled = false
            hud.entity.enabled = false
            controls.entity.enabled = false
            menu.entity.enabled = true
            sky.setVisible(false)
            Light.set(com.example.sorrysorrysorry.p3a9c1e07.game.Sky.DAY)
            boba.hide()
            pocket.open(headOrDefault(), tracking.headForward)
        }
        audio.updateMusic(0, false)
        pocket.update(dt, time)
        HudState.publish(tracking)
    }

    /** Root (Stage) position → street space. */
    private fun toStreet(p: Vector3): Vector3 = rig.toStreet(p - anchorPos)

    /**
     * Artificial travel. PC: WASD walks smoothly. VR: teleport (push the left stick forward or pinch
     * and hold your left hand, aim with your head, let go) or smooth walking, plus snap turns on the
     * right stick. Real walking always works on its own. Returns true while the view is being moved,
     * for the comfort vignette.
     */
    private fun travel(dt: Float, headLocal: Vector3): Boolean {
        val input = tracking.input
        if (Game.phase != Phase.PLAYING || Game.paused) {
            teleportTarget = null
            comfort.aim(null, null)
            KeyInput.consumeDash() // don't save up a press from a menu
            dashLeft = 0f
            Game.dashing = false
            walkX = 0f
            walkZ = 0f
            return false
        }
        val pc = Settings.isPc
        val here = rig.toStreet(headLocal)
        val f = rig.dirToStreet(tracking.headForward)
        var moving = false

        // Dash: a short burst the way you're walking, or the way you're looking if standing still.
        dashWait -= dt
        if (KeyInput.consumeDash() && dashWait <= 0f) {
            val sx = if (input.moveX == 0f && input.moveY == 0f) 0f else input.moveX
            val sy = if (input.moveX == 0f && input.moveY == 0f) 1f else input.moveY
            val dx = f.x * sy - f.z * sx
            val dz = f.z * sy + f.x * sx
            val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f)
            dashX = dx / len
            dashZ = dz / len
            dashLeft = DASH_SECONDS
            dashWait = if (Game.sneakers > 0f) DASH_COOLDOWN / 2f else DASH_COOLDOWN
            audio.playFlat("swish", 0.8f)
        }
        Game.dashing = dashLeft > 0f
        // A long frame mustn't turn into a leap.
        val step = minOf(dt, 1f / 30f)
        if (dashLeft > 0f) {
            val far = DASH_SPEED * minOf(step, dashLeft)
            dashLeft -= step
            glide(dashX * far, dashZ * far, headLocal)
            moving = true
        } else if (pc || Settings.movement == Movement.SMOOTH) {
            // Ease in and out of walking; no dead stops or jerks.
            val speed = WALK_SPEED * (if (Game.sneaking) SNEAK_SPEED else 1f) * (if (Game.sneakers > 0f) 1.6f else 1f)
            val len = sqrt(input.moveX * input.moveX + input.moveY * input.moveY).coerceAtLeast(1f)
            val wantX = (f.x * input.moveY - f.z * input.moveX) / len * speed
            val wantZ = (f.z * input.moveY + f.x * input.moveX) / len * speed
            val ease = 1f - exp(-12f * step)
            walkX += (wantX - walkX) * ease
            walkZ += (wantZ - walkZ) * ease
            if (walkX * walkX + walkZ * walkZ > 0.0025f) {
                glide(walkX * step, walkZ * step, headLocal)
                moving = true
            }
        } else {
            val aiming = tracking.aimStick > 0.6f || tracking.leftPinch > 0.85f
            if (aiming) {
                val target = rig.teleportTarget(here, f, TELEPORT_DISTANCE)
                teleportTarget = target
                val hand = tracking.aimPose()?.let { toStreet(it) } ?: Vector3(here.x, tracking.input.headHeight - 0.5f, here.z)
                comfort.aim(hand, target)
            } else {
                teleportTarget?.let {
                    rig.move(Vector3(it.x - here.x, 0f, it.z - here.z))
                    comfort.blink()
                    audio.playFlat("swish", 0.4f)
                }
                teleportTarget = null
                comfort.aim(null, null)
            }
        }
        if (!pc && Settings.snapTurn > 0) {
            val stick = tracking.turnStick
            if (abs(stick) > 0.7f && snapReady) {
                // Right turns right: the street swings the other way around you.
                rig.turn(sign(stick) * Math.toRadians(Settings.snapTurn.toDouble()).toFloat(), headLocal)
                comfort.blink()
                snapReady = false
            } else if (abs(stick) < 0.3f) {
                snapReady = true
            }
        }
        rig.keepInside(headLocal)
        return moving && !pc
    }

    private var dashLeft = 0f
    private var dashWait = 0f
    private var dashX = 0f
    private var dashZ = 0f
    private var walkX = 0f
    private var walkZ = 0f

    /** Moves in small steps, so you slide along walls instead of jumping through or off them. */
    private fun glide(dx: Float, dz: Float, headLocal: Vector3) {
        val steps = (sqrt(dx * dx + dz * dz) / 0.08f).toInt() + 1
        for (i in 0 until steps) {
            rig.move(Vector3(dx / steps, 0f, dz / steps))
            rig.keepInside(headLocal)
        }
    }

    // ---------- STOP palm and story run ----------

    private val palm = Mover()
    private var storyWait = 0f

    private fun buildPalm() {
        val skin = Color4(0.98f, 0.8f, 0.66f, 1f)
        val e = palm.entity
        e.addChild(solid(box(0.09f, 0.1f, 0.025f), skin, 0f, 0f, 0f).entity)
        for (i in 0 until 4) e.addChild(solid(box(0.019f, 0.08f, 0.022f), skin, -0.035f + i * 0.0235f, 0.092f, 0f).entity)
        e.addChild(shaped(box(0.022f, 0.065f, 0.022f), material(skin), Vector3(0.062f, 0.012f, 0f), Quat(Z_AXIS, -0.8f), null).entity)
        // A red octagon-ish badge in the middle, so nobody mistakes it for a wave.
        val red = Color4(0.92f, 0.16f, 0.2f, 1f)
        for (turn in listOf(0f, (Math.PI / 4).toFloat())) e.addChild(shaped(box(0.055f, 0.055f, 0.004f), material(red), Vector3(0f, 0f, 0.015f), Quat(Z_AXIS, turn), null).entity)
        root.addChild(e)
        e.enabled = false
    }

    private fun updatePalmView() {
        val on = Game.palmActive
        if (palm.entity.enabled != on) palm.entity.enabled = on
        if (!on) return
        val head = headOrDefault()
        val f = tracking.headForward
        // At your hand in VR; on PC, out in front and to the left of the view.
        val at = tracking.palmPosition ?: Vector3(head.x + f.x * 0.62f + f.z * 0.2f, head.y - 0.14f, head.z + f.z * 0.62f - f.x * 0.2f)
        palm.pose(at, Quat(Y_AXIS, atan2(-f.x, -f.z)), null)
    }

    /** Story run: finishing a level rolls straight into the next one. */
    private fun updateStory(dt: Float) {
        if (!Menus.story || Game.phase != Phase.WON) {
            storyWait = 0f
            return
        }
        val next = Menus.nextLevel
        if (next == null) {
            Menus.story = false
            return
        }
        storyWait += dt
        if (storyWait > STORY_PAUSE) Game.startLevel(next)
    }

    private fun headOrDefault(): Vector3 = tracking.head ?: Vector3(0f, STANDING_EYE, 0f)

    private fun updateCup(dt: Float, time: Float) {
        val f = tracking.headForward
        val held = tracking.cupPosition
        val position = if (held != null) {
            held + Vector3(0f, 0.07f, 0f) // sits on top of the grip
        } else {
            // In front of you and a little right, turning with your head.
            headOrDefault() + Vector3(-f.z * CUP_FALLBACK.x + f.x * CUP_FALLBACK.z, CUP_FALLBACK.y - tracking.crouch * 0f, f.x * CUP_FALLBACK.x + f.z * CUP_FALLBACK.z)
        }
        val tilt = tracking.cupRelativeRotation
        if (Game.splashCount != seenSplashes) {
            seenSplashes = Game.splashCount
            boba.splash(Game.lastSplash, toStreet(position + tilt.rotateVector(Vector3(0f, 0.08f, 0f))))
        }
        boba.setCarried(Game.level.item)
        boba.update(dt, time, position, tilt, Game.boba, Game.spilling) { toStreet(it) }
    }

    private fun updateSound(dt: Float) {
        val voiceOf = { npc: Npc -> views.getOrNull(Game.npcs.indexOf(npc))?.voice }
        val playerAt = Vector3(Game.playerX, tracking.input.headHeight - 0.4f, Game.playerZ)
        audio.onEvents(Game.drainEvents(), voiceOf, playerAt)
        if (Game.phase == Phase.PLAYING && !Game.paused) audio.mutter(dt, Game.npcs, voiceOf, Game.playerX, Game.playerZ)
        audio.updateMusic(Game.grudges, Game.phase == Phase.PLAYING && !Game.paused)
    }

    /** The commuter's rant bubble pops up on his side, right in your face. */
    private fun updateBubble() {
        val ranter = Game.npcs.firstOrNull { it.alive && it.kind.attack == Attack.RANT && it.role == Role.FOLLOWER && it.act == Act.ATTACK }
        bubble.mover.entity.enabled = ranter != null
        if (ranter == null) return
        val fx = tracking.input.forwardX
        val fz = tracking.input.forwardZ
        val side = ranter.side * 0.5f
        val pos = Vector3(Game.playerX - fz * side + fx * 0.85f, tracking.input.headHeight + 0.02f, Game.playerZ + fx * side + fz * 0.85f)
        val grow = (ranter.timer * 6f).coerceIn(0.01f, 1f)
        bubble.mover.pose(pos, Quat(Y_AXIS, atan2(-fx, -fz)), Vector3(grow, grow, grow))
    }

    /** A ring light or a sleeping arm, parked right in front of one eye for a few seconds. */
    private fun updateBlocker(time: Float) {
        val who = Game.npcs.firstOrNull { it.alive && it.role == Role.FOLLOWER && it.act == Act.ATTACK && (it.kind.attack == Attack.RING || it.kind.attack == Attack.ARM) }
        val ringOn = who?.kind?.attack == Attack.RING
        val armOn = who?.kind?.attack == Attack.ARM
        if (ring.entity.enabled != ringOn) ring.entity.enabled = ringOn
        if (arm.entity.enabled != armOn) arm.entity.enabled = armOn
        if (who == null) return
        val fx = tracking.input.forwardX
        val fz = tracking.input.forwardZ
        val side = who.side * 0.22f
        val y = tracking.input.headHeight + 0.01f * sin(time * 3f)
        val pos = Vector3(Game.playerX - fz * side + fx * 0.75f, y, Game.playerZ + fx * side + fz * 0.75f)
        val facing = Quat(Y_AXIS, atan2(-fx, -fz))
        val grow = (who.timer * 5f).coerceIn(0.01f, 1f)
        (if (ringOn) ring else arm).pose(pos, facing, Vector3(grow, grow, grow))
    }

    private fun buildBlockers() {
        val glow = material(Color4(1f, 0.97f, 0.88f, 1f))
        for (i in 0 until 20) {
            val a = i * 2f * PI.toFloat() / 20f
            ring.entity.addChild(solid(sphere(0.035f), glow, 0.17f * cos(a), 0.17f * sin(a), 0f).entity)
        }
        ring.entity.addChild(shaped(sphere(0.15f), glass(Color4(1f, 0.98f, 0.9f, 1f), 0.55f), Vector3(0f, 0f, 0f), null, Vector3(1f, 1f, 0.05f)).entity)
        arm.entity.addChild(shaped(capsule(0.7f, 0.07f), material(Color4(0.75f, 0.85f, 0.98f, 1f)), Vector3(0f, -0.03f, 0f), Quat(Z_AXIS, 1.35f), null).entity)
        arm.entity.addChild(solid(sphere(0.1f), Color4(0.95f, 0.76f, 0.62f, 1f), -0.36f, 0.05f, 0f).entity)
        for (m in listOf(ring, arm)) {
            m.entity.enabled = false
            street.entity.addChild(m.entity)
        }
    }

    /**
     * Panels drift after your gaze, so they're always findable but never glued to your face.
     * The HUD and buttons show while playing; a menu (title, settings, pause, results) sits in front.
     */
    private fun updatePanels(dt: Float) {
        val head = headOrDefault()
        val f = tracking.headForward
        val targetYaw = atan2(-f.x, -f.z)
        var d = targetYaw - hudYaw
        while (d > Math.PI) d -= (2 * Math.PI).toFloat()
        while (d < -Math.PI) d += (2 * Math.PI).toFloat()
        // Only follow once you've looked well away, then catch up smoothly.
        if (abs(d) > 0.5f || hudFollowing) {
            hudFollowing = abs(d) > 0.05f
            hudYaw += d * (1f - exp(-4f * dt))
        }
        val fx = -sin(hudYaw)
        val fz = -cos(hudYaw)
        // Close and small, so walls and people rarely get between you and the panels.
        val target = Vector3(head.x + fx * 1.0f, head.y + 0.16f, head.z + fz * 1.0f)
        hudPos = hudPos + (target - hudPos) * (1f - exp(-6f * dt))
        val inMenu = Menus.screen != Screen.NONE
        val playing = Game.phase == Phase.PLAYING || Game.phase == Phase.COUNTDOWN
        if (hud.entity.enabled != (playing && !inMenu)) hud.entity.enabled = playing && !inMenu
        // The row of buttons would sit right across your back in third person.
        val buttons = playing && !inMenu && carry.view < 0.25f
        if (controls.entity.enabled != buttons) controls.entity.enabled = buttons
        if (menu.entity.enabled != inMenu) menu.entity.enabled = inMenu
        hud.pose(hudPos, Quat(Y_AXIS, hudYaw), Vector3(0.5f, 0.5f, 0.5f))
        controls.pose(Vector3(head.x + fx * 0.75f, head.y - 0.35f, head.z + fz * 0.75f), Quat(Y_AXIS, hudYaw), Vector3(0.58f, 0.58f, 0.58f))
        menu.pose(Vector3(head.x + fx * 0.9f, head.y - 0.06f, head.z + fz * 0.9f), Quat(Y_AXIS, hudYaw), Vector3(0.56f, 0.56f, 0.56f))
    }
}

/** Status for the HUD. Only written when it changes, so panels do not recompose every frame. */
private object HudState {
    var head by mutableStateOf("waiting")
    var cup by mutableStateOf("keys")
    var key by mutableStateOf("none yet")

    fun publish(t: Tracking) {
        val k = KeyInput.lastKey
        if (k != key) key = k
        val h = if (t.headTracked) "tracked" else "not tracked"
        if (h != head) head = h
        if (t.cupSource != cup) cup = t.cupSource
    }
}

/** Free-roaming street: walk your boba to the bus stop through a crowd that holds grudges. */
@Composable
fun HomeStage() {
    var scene by remember { mutableStateOf<GameScene?>(null) }

    DisposableEffect(scene) {
        val s = scene
        s?.tracking?.start()
        onDispose { s?.tracking?.stop() }
    }

    LaunchedEffect(scene) {
        val s = scene ?: return@LaunchedEffect
        var previous = withFrameNanos { it }
        var time = 0f
        while (isActive) {
            withFrameNanos { now ->
                val dt = ((now - previous) / 1_000_000_000f).coerceIn(0f, 0.1f)
                previous = now
                time += dt
                s.update(dt, time)
            }
        }
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current

    SpatialView(
        // One click flings a person.
        Modifier.pointerInput(Unit) {
            detectSpatialTapGesture(context, TargetEntity.any()) { value ->
                if (!Menus.pocket) value.targetEntity?.let { scene?.flick(it) }
            }
        }
        // Pinch (or click) and drag a person: on the street to throw them, or in Pocket Chaos.
        .pointerInput(Unit) {
            detectSpatialDragGesture(
                context,
                onDragEnd = {
                    scene?.letGo()
                    scene?.pocket?.drop()
                },
                onDragCancel = {
                    scene?.letGo()
                    scene?.pocket?.drop()
                },
            ) { value ->
                val target = value.targetEntity ?: return@detectSpatialDragGesture
                fun metres(px: Float) = converter.dpToLength(with(density) { px.toDp() }, LengthUnit.Meters)
                val dx = metres(value.dragAmount.x)
                val dy = -metres(value.dragAmount.y)
                val dz = metres(value.dragAmount.z)
                if (Menus.pocket) scene?.pocket?.drag(target, dx, dy, dz) else scene?.dragPerson(target, dx, dy, dz)
            }
        },
        attachments = {
            AttachmentPanel("hud") { PicoTheme { HudPanel() } }
            AttachmentPanel("controls") { PicoTheme { ControlsPanel() } }
            AttachmentPanel("menu") { PicoTheme { KeyCatcher("menu"); MenuPanel() } }
        },
    ) { content, attachment ->
        val s = GameScene()
        attachment.entity("hud")?.let { s.hud.entity.addChild(it) }
        attachment.entity("controls")?.let { s.controls.entity.addChild(it) }
        attachment.entity("menu")?.let { s.menu.entity.addChild(it) }
        content.addEntity(s.root)
        s.build()
        scene = s
    }
}

/**
 * On PICO each floating panel is its own window, and the keyboard goes to whichever one has focus
 * rather than to the activity. Hook the panel's host view so keys reach the game from any of them.
 */
@Composable
private fun KeyCatcher(name: String) {
    val view = LocalView.current
    DisposableEffect(view) {
        val root = view.rootView
        Log.i("SorryKeys", "panel $name hosted by ${root.javaClass.name}")
        val unhandled = android.view.View.OnUnhandledKeyEventListener { _, e -> routeKey(e) }
        root.addOnUnhandledKeyEventListener(unhandled)
        view.setOnKeyListener { _, _, e -> routeKey(e) }
        view.isFocusableInTouchMode = true
        view.requestFocus()
        onDispose { root.removeOnUnhandledKeyEventListener(unhandled) }
    }
}

private fun routeKey(e: android.view.KeyEvent): Boolean =
    KeyRouter.onKey(e.keyCode, e.action == android.view.KeyEvent.ACTION_DOWN, e.repeatCount, e.eventTime)

/**
 * Put on each panel's root: catches keys before any button does. Without it, arrow keys move focus
 * onto a button and Enter would click that button as well as doing the game's action.
 */
fun Modifier.gameKeys(): Modifier = onPreviewKeyEvent { routeKey(it.nativeKeyEvent) }

private fun grudgeDots(n: Int): String = "●".repeat(n) + "○".repeat((Game.MAX_GRUDGES - n).coerceAtLeast(0))

@Composable
private fun HudPanel() {
    KeyCatcher("hud")
    Column(
        modifier = Modifier
            .gameKeys()
            .size(1300.dp, 360.dp)
            .background(Color(0xB31B1530), RoundedCornerShape(48.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        val headline = if (Game.sneaking) "(ducking)  " + Game.message else Game.message
        Text(text = headline, fontSize = 54.sp, color = Color.White, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) {
            Text(text = "GRUDGES ${grudgeDots(Game.grudges)}", fontSize = 44.sp, color = Color(0xFFFF7A9C))
            val cp = Game.checkpoint
            val total = Game.level.checkpoints.size
            Text(
                text = if (cp == null) "ARRIVED" else "${Game.checkpointIndex + 1}/$total ${cp.name.uppercase()} ${Game.metresLeft} m",
                fontSize = 44.sp,
                color = Color(0xFF7CF29A),
            )
            Text(text = "SCORE ${Game.score}", fontSize = 44.sp, color = Color(0xFFB9C7FF))
        }
        Text(
            text = "${controlsHint()}   |   ${if (Settings.isPc) "PC" else "VR"} · head ${HudState.head} · cup ${HudState.cup} · key ${HudState.key}",
            fontSize = 22.sp,
            color = Color(0xFF9A93B5),
            textAlign = TextAlign.Center,
        )
    }
}

/** PC shows Bow and Duck buttons (stand-ins); in VR your body does those, so only Pause/Restart. */
@Composable
private fun ControlsPanel() {
    KeyCatcher("controls")
    Row(
        modifier = Modifier.gameKeys().size(1500.dp, 180.dp).padding(16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (Settings.isPc) {
            Button(onClick = { KeyInput.dip(0.6f) }) { Text(if (Game.level.blame) "Sorry! (B)" else "Bow (B)", fontSize = 36.sp) }
            Button(onClick = { KeyInput.dip(1.4f) }) { Text("Duck (Shift)", fontSize = 36.sp) }
            Button(onClick = { KeyInput.palm(1.2f) }) { Text("Stop (F)", fontSize = 36.sp) }
            Button(onClick = { KeyInput.requestDash() }) { Text("Dash (V)", fontSize = 36.sp) }
        }
        Button(onClick = { Game.togglePause() }) { Text("Pause (Esc)", fontSize = 36.sp) }
        Button(onClick = { Menus.play() }) { Text("Restart (R)", fontSize = 36.sp) }
    }
}

private const val TAP_THROW = 8f
private const val SWING_MS = 180L
private const val THROW_POWER = 2f
