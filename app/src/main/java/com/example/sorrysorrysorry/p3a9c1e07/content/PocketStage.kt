package com.example.sorrysorrysorry.p3a9c1e07.content

import android.util.Log
import com.example.sorrysorrysorry.p3a9c1e07.game.Npc
import com.example.sorrysorrysorry.p3a9c1e07.game.Pocket
import com.example.sorrysorrysorry.p3a9c1e07.game.Role
import com.example.sorrysorrysorry.p3a9c1e07.game.Settings
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** People are built at street size and shrunk by this to stand on the table (about 24 cm tall). */
private const val SCALE = 0.14f
private const val STEP = 1.1f // seconds for one person to march over and bump the next
private const val WALK = 0.75f

/** The table-top town: scenery, five grabbable people, their reach lines and the chain reaction. */
internal class PocketStage(private val audio: Audio, private val panel: Mover) {
    val board = Mover()

    private val holders = List(Pocket.toys.size) { Mover() }
    private val dolls = List(Pocket.toys.size) { Npc(Pocket.toys[it].kind).apply { alive = true } }
    private val views: List<NpcView>
    /** One shrunken space per figure, so each can be lifted on its own. */
    private val stands = List(Pocket.toys.size) { Mover() }
    private val firstLines = List(Pocket.toys.size) { Mover() }
    private val secondLines = List(Pocket.toys.size) { Mover() }
    private val ring = List(28) { Mover() }

    private var held = -1
    private var heldFromX = 0f
    private var heldFromZ = 0f
    private var yaw = 0f
    private var placed = false

    // The chain reaction being acted out.
    private var path = emptyList<Int>()
    private var brawl = false
    private var step = 0
    private var clock = 0f
    private var fromX = 0f
    private var fromZ = 0f
    private var bumped = false

    init {
        buildScenery()
        views = Pocket.toys.mapIndexed { i, toy ->
            val holder = holders[i].entity
            board.entity.addChild(stands[i].entity)
            val view = NpcView(stands[i].entity, toy.kind, Entity())
            // A generous grab box round the whole figure.
            holder.components.set(
                CollisionComponent(
                    collisionShape = listOf(ShapeResource.createBox(Vector3(0.13f, 0.26f, 0.13f)).offsetByTranslation(Vector3(0f, 0.13f, 0f))),
                    physicsMaterial = PhysicsMaterialResource(),
                ),
            )
            holder.components.set(InteractableComponent())
            board.entity.addChild(holder)
            view
        }
        val gold = material(Color4(1f, 0.78f, 0.15f, 1f))
        val grey = material(Color4(0.82f, 0.84f, 0.9f, 1f))
        for ((lines, mat) in listOf(firstLines to gold, secondLines to grey)) {
            for (line in lines) {
                val bar = if (mat === gold) box(1f, 0.006f, 0.012f) else box(1f, 0.004f, 0.005f)
                line.entity.addChild(solid(bar, mat, 0f, 0f, 0f).entity)
                // A bead near the far end says which way the blame goes.
                line.entity.addChild(shaped(box(0.07f, 0.018f, 0.03f), mat, Vector3(0.3f, 0f, 0f), null, null).entity)
                line.entity.enabled = false
                board.entity.addChild(line.entity)
            }
        }
        for (dot in ring) {
            dot.entity.addChild(solid(sphere(0.008f), gold, 0f, 0f, 0f).entity)
            dot.entity.enabled = false
            board.entity.addChild(dot.entity)
        }
        board.entity.enabled = false
    }

    private fun buildScenery() {
        val e = board.entity
        fun block(sx: Float, sy: Float, sz: Float, x: Float, y: Float, z: Float, c: Color4) {
            e.addChild(solid(box(sx, sy, sz), c, x, y, z).entity)
        }
        val wood = Color4(0.55f, 0.36f, 0.22f, 1f)
        val grass = Color4(0.45f, 0.72f, 0.4f, 1f)
        val path = Color4(0.86f, 0.8f, 0.68f, 1f)
        block(1.28f, 0.04f, 0.92f, 0f, -0.035f, 0f, wood)
        block(1.2f, 0.02f, 0.84f, 0f, -0.011f, 0f, grass)
        block(1.2f, 0.002f, 0.13f, 0f, 0f, 0f, path)
        block(0.13f, 0.002f, 0.84f, 0f, 0.0005f, 0f, path)
        // A row of little houses along the back.
        val walls = listOf(PALETTE[0], PALETTE[1], PALETTE[3], PALETTE[5])
        for ((i, x) in listOf(-0.45f, -0.22f, 0.22f, 0.45f).withIndex()) {
            val h = 0.11f + 0.03f * (i % 2)
            block(0.15f, h, 0.07f, x, h / 2f, -0.39f, walls[i])
            block(0.17f, 0.02f, 0.09f, x, h + 0.01f, -0.39f, Color4(0.35f, 0.2f, 0.2f, 1f))
            block(0.03f, 0.05f, 0.004f, x, 0.025f, -0.353f, wood)
            for (side in listOf(-1f, 1f)) block(0.03f, 0.03f, 0.004f, x + side * 0.045f, h - 0.035f, -0.353f, WHITE)
        }
        // Trees down both sides.
        for (x in listOf(-0.57f, 0.57f)) for (z in listOf(-0.14f, 0.14f)) {
            e.addChild(solid(cylinder(0.06f, 0.008f), wood, x, 0.03f, z).entity)
            e.addChild(solid(sphere(0.038f), Color4(0.25f, 0.55f, 0.3f, 1f), x, 0.085f, z).entity)
        }
    }

    /** Puts the table in front of you and starts the current puzzle. */
    fun open(head: Vector3, forward: Vector3) {
        val len = sqrt(forward.x * forward.x + forward.z * forward.z).coerceAtLeast(1e-3f)
        val fx = forward.x / len
        val fz = forward.z / len
        yaw = atan2(-fx, -fz)
        val spin = Quat(Y_AXIS, yaw)
        board.pose(Vector3(head.x + fx * 1.05f, head.y - 0.55f, head.z + fz * 1.05f), spin, null)
        panel.pose(Vector3(head.x + fx * 1.4f, head.y + 0.02f, head.z + fz * 1.4f), spin, Vector3(0.7f, 0.7f, 0.7f))
        board.entity.enabled = true
        placed = true
        Pocket.reset()
        restart()
    }

    fun close() {
        if (!placed) return
        placed = false
        board.entity.enabled = false
        held = -1
    }

    /** Forget any chain being acted out (after Try again or a new puzzle). */
    private fun restart() {
        path = emptyList()
        step = 0
        clock = 0f
        held = -1
        for (d in dolls) {
            d.role = Role.PASSERBY
            d.boing = 0f
            d.grumpy = false
            d.yaw = 0f // face the player again
        }
    }

    // ---------- Grabbing ----------

    /** [dx], [dy], [dz] are how far the pinch (or mouse) moved since last time, in stage metres. */
    fun drag(target: Entity, dx: Float, dy: Float, dz: Float) {
        if (Pocket.started) return
        if (held < 0) {
            held = holders.indexOfFirst { it.entity == target }
            if (held < 0) {
                Log.w("SorryPocket", "drag on something that isn't a person")
                return
            }
            heldFromX = Pocket.toys[held].x
            heldFromZ = Pocket.toys[held].z
            audio.playFlat("swish", 0.5f)
        }
        // A mouse only moves up and down the screen, so on PC up means further away. The table is seen
        // at a shallow angle, so depth needs extra reach to keep the figure under the pointer.
        val back = if (Settings.isPc) dz - dy * 2.2f else dz
        val c = cos(yaw)
        val s = sin(yaw)
        val toy = Pocket.toys[held]
        toy.x = (toy.x + dx * c - back * s).coerceIn(-Pocket.HALF_WIDTH, Pocket.HALF_WIDTH)
        toy.z = (toy.z + dx * s + back * c).coerceIn(-Pocket.HALF_DEPTH, Pocket.HALF_DEPTH)
    }

    fun drop() {
        val i = held
        held = -1
        if (i < 0 || Pocket.started) return
        val toy = Pocket.toys[i]
        val victim = Pocket.victimOf(i)
        if (victim != null) {
            start(i, victim)
            return
        }
        val moved = abs(toy.x - heldFromX) + abs(toy.z - heldFromZ) > 0.04f
        if (!moved || !Pocket.spendMove()) {
            toy.x = heldFromX
            toy.z = heldFromZ
        }
    }

    // ---------- The chain reaction ----------

    private fun start(culprit: Int, victim: Int) {
        val (p, b) = Pocket.chain(culprit, victim)
        path = p
        brawl = b
        step = 0
        clock = 0f
        bumped = false
        Pocket.started = true
        // Land just beside the victim rather than inside them.
        val v = Pocket.toys[victim]
        val t = Pocket.toys[culprit]
        t.x = v.x + if (v.x > 0f) -0.075f else 0.075f
        t.z = v.z
        hit(culprit, victim)
    }

    private fun hit(from: Int, to: Int) {
        dolls[from].role = Role.BRAWL
        dolls[to].role = Role.OFFENDED
        dolls[to].boing = 1f
        face(from, to)
        face(to, from)
        audio.playFlat("boing", 0.8f)
        audio.playFlat(VOICES[to], 1f)
        Pocket.message = "${Pocket.name(to)}: ${LINES[to]}"
    }

    private fun face(who: Int, at: Int) {
        val a = Pocket.toys[who]
        val b = Pocket.toys[at]
        dolls[who].yaw = atan2(b.x - a.x, b.z - a.z)
    }

    private fun act(dt: Float) {
        if (path.isEmpty() || Pocket.result != null) return
        clock += dt
        if (step + 2 >= path.size) {
            if (clock > STEP) finish()
            return
        }
        // path[step + 1] has been bumped and now goes to have words with path[step + 2].
        val who = path[step + 1]
        val next = path[step + 2]
        val toy = Pocket.toys[who]
        val goal = Pocket.toys[next]
        if (clock - dt <= STEP * 0.3f) {
            fromX = toy.x
            fromZ = toy.z
        }
        val t = ((clock - STEP * 0.3f) / (STEP * WALK * 0.7f)).coerceIn(0f, 1f)
        if (t > 0f) {
            val dx = goal.x - fromX
            val dz = goal.z - fromZ
            val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f)
            val reach = (len - 0.075f).coerceAtLeast(0f) / len
            toy.x = fromX + dx * reach * t
            toy.z = fromZ + dz * reach * t
            face(who, next)
            if (t >= 1f && !bumped) {
                bumped = true
                hit(who, next)
            }
        }
        if (clock >= STEP) {
            clock = 0f
            step++
            bumped = false
        }
    }

    private fun finish() {
        val won = Pocket.puzzles[Pocket.puzzle].won(path, brawl)
        Pocket.result = won
        val count = path.toSet().size
        val ending = if (brawl) "It's a brawl!" else "${Pocket.name(path.last())} has nobody left to blame."
        Pocket.message = "$count of 5 dragged in. $ending"
        audio.playFlat(if (won) "win" else "lose", 0.8f)
        if (won && !brawl) for (d in dolls) if (d !== dolls[path.last()]) d.role = Role.LEAVING
    }

    // ---------- Every frame ----------

    fun update(dt: Float, time: Float) {
        // The panel's buttons only change the puzzle state; notice and tidy up.
        if (!Pocket.started && path.isNotEmpty()) restart()
        act(dt)
        for ((i, toy) in Pocket.toys.withIndex()) {
            val doll = dolls[i]
            doll.x = toy.x / SCALE
            doll.z = toy.z / SCALE
            doll.boing = (doll.boing - dt * 2f).coerceAtLeast(0f)
            // Picked up, or jumping with the shock of being bumped.
            val lift = if (i == held) 0.07f else 0.04f * sin(doll.boing * PI.toFloat())
            stands[i].pose(Vector3(0f, lift, 0f), null, Vector3(SCALE, SCALE, SCALE))
            holders[i].moveTo(toy.x, lift, toy.z)
            views[i].update(doll, time, i, 0f, 100f, 1.6f)
        }
        drawReach()
    }

    private fun drawReach() {
        val planning = !Pocket.started
        for (i in Pocket.toys.indices) {
            val near = if (planning) Pocket.reachable(i) else emptyList()
            line(firstLines[i], i, near.getOrNull(0), 0.012f)
            line(secondLines[i], i, near.getOrNull(1), 0.006f)
        }
        for ((k, dot) in ring.withIndex()) {
            val on = held >= 0
            if (dot.entity.enabled != on) dot.entity.enabled = on
            if (!on) continue
            val toy = Pocket.toys[held]
            val a = k * 2f * PI.toFloat() / ring.size
            dot.moveTo(toy.x + toy.reach * cos(a), 0.01f, toy.z + toy.reach * sin(a))
        }
    }

    private fun line(mover: Mover, from: Int, to: Int?, height: Float) {
        if (mover.entity.enabled != (to != null)) mover.entity.enabled = to != null
        if (to == null) return
        val a = Pocket.toys[from]
        val b = Pocket.toys[to]
        val dx = b.x - a.x
        val dz = b.z - a.z
        val len = sqrt(dx * dx + dz * dz)
        // Offset sideways so two people pointing at each other show as two lines.
        val side = 0.014f / len.coerceAtLeast(1e-3f)
        mover.pose(
            Vector3((a.x + b.x) / 2f - dz * side, height, (a.z + b.z) / 2f + dx * side),
            Quat(Y_AXIS, atan2(-dz, dx)),
            Vector3(len, 1f, 1f),
        )
    }

    private companion object {
        val VOICES = listOf("grandma0", "commuter0", "swish", "bark", "giggle")
        val LINES = listOf(
            "\"In MY day we said excuse me!\"",
            "\"Unbelievable. UNBELIEVABLE.\"",
            "(furious silent gesturing)",
            "\"Biscuit is SENSITIVE!\"",
            "\"I'm telling my MUM!\"",
        )
    }
}
