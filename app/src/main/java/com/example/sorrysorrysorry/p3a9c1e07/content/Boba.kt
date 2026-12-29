package com.example.sorrysorrysorry.p3a9c1e07.content

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.example.sorrysorrysorry.p3a9c1e07.game.Item
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val DROPS = 90
private const val PUDDLES = 45
private const val RESTING_PEARLS = 24
private const val GRAVITY = 9.8f
private val PEARL = Color4(0.12f, 0.07f, 0.06f, 1f)

private const val ORANGES = 6
private val ORANGE = Color4(0.96f, 0.56f, 0.08f, 1f)

/** An orange that escaped the bag: bounces, rolls, and stays where it stops. */
private class Orange(val mover: Mover) {
    var used = false
    var pos = Vector3(0f, -50f, 0f)
    var vel = Vector3(0f, 0f, 0f)

    fun fly(dt: Float) {
        if (abs(vel.x) + abs(vel.y) + abs(vel.z) < 0.05f) return
        vel = Vector3(vel.x, vel.y - GRAVITY * dt, vel.z)
        pos = pos + vel * dt
        if (pos.y < 0.04f) {
            pos = Vector3(pos.x, 0.04f, pos.z)
            val bounce = if (vel.y < -0.8f) -vel.y * 0.45f else 0f
            val drag = exp(-3f * dt)
            vel = Vector3(vel.x * drag, bounce, vel.z * drag)
        }
        mover.moveTo(pos.x, pos.y, pos.z)
    }
}

/** A flying bit of tea (or a tapioca pearl), in street space. */
private class Drop(val mover: Mover, val pearl: Boolean) {
    var alive = false
    var pos = Vector3(0f, -50f, 0f)
    var vel = Vector3(0f, 0f, 0f)
}

/** A tea puddle on the street: grows when drops land on it, then stays. */
private class Puddle(val mover: Mover) {
    var used = false
    var x = 0f
    var z = 0f
    var radius = 0f
    var target = 0f
}

/**
 * The boba: a clear cup whose tea level visibly drains, and every lost sip as real liquid.
 * Splashes burst out of the cup on a bump, a tilted cup pours a stream, and it all lands as
 * puddles (and the odd escaped pearl) that stay on the street.
 */
internal class BobaCup(rootSpace: Entity, private val street: Entity) {
    /** Carried things other than boba and groceries are built the first time a level needs them. */
    private val cup = Mover()
    private val tea = Mover()
    private val bag = Mover()
    private val bagOranges = ArrayList<Entity>()
    private val loose = ArrayList<Orange>()
    private var grocery = false
    private var item = Item.BOBA
    private val rootSpace = rootSpace
    private var load: Load? = null
    private val loads = HashMap<Item, Load>()
    private val scraps = ArrayList<Orange>()
    private var nextScrap = 0
    private val drops = ArrayList<Drop>()
    private val puddles = ArrayList<Puddle>()
    private val restingPearls = ArrayList<Mover>()
    private var nextPuddle = 0
    private var nextPearl = 0
    private var shownLevel = 100f
    private var jolt = 0f
    private var streamTimer = 0f

    init {
        val e = cup.entity
        e.addChild(shaped(cylinder(0.15f, 0.045f), glass(WHITE, 0.3f), Vector3(0f, 0f, 0f), null, null).entity)
        tea.entity.components.set(ModelComponent(cylinder(0.14f, 0.04f), material(TEA)))
        e.addChild(tea.entity)
        for (i in 0 until 6) {
            val a = i * PI.toFloat() / 3f
            e.addChild(solid(sphere(0.011f), PEARL, 0.022f * sin(a), -0.058f + (i % 2) * 0.012f, 0.022f * cos(a)).entity)
        }
        e.addChild(solid(cylinder(0.01f, 0.05f), Color4(1f, 0.45f, 0.65f, 1f), 0f, 0.078f, 0f).entity)
        e.addChild(shaped(cylinder(0.22f, 0.007f), material(PALETTE[3]), Vector3(0.012f, 0.12f, 0f), Quat(Z_AXIS, -0.15f), null).entity)
        rootSpace.addChild(e)
        buildBag(rootSpace)
        repeat(ORANGES * 3) {
            val m = solid(sphere(0.038f), ORANGE, 0f, -50f, 0f)
            street.addChild(m.entity)
            loose.add(Orange(m))
        }

        val teaDrop = sphere(0.014f)
        val pearlDrop = sphere(0.016f)
        val teaMat = material(TEA)
        val pearlMat = material(PEARL)
        repeat(DROPS) { i ->
            val pearl = i % 6 == 0
            val m = Mover().also { it.entity.components.set(ModelComponent(if (pearl) pearlDrop else teaDrop, if (pearl) pearlMat else teaMat)) }
            m.moveTo(0f, -50f, 0f)
            street.addChild(m.entity)
            drops.add(Drop(m, pearl))
        }
        val puddleMesh = cylinder(0.004f, 1f)
        val puddleMat = glass(Color4(0.62f, 0.42f, 0.26f, 1f), 0.8f)
        repeat(PUDDLES) {
            val m = Mover().also { it.entity.components.set(ModelComponent(puddleMesh, puddleMat)) }
            m.moveTo(0f, -50f, 0f)
            street.addChild(m.entity)
            puddles.add(Puddle(m))
        }
        repeat(RESTING_PEARLS) {
            val m = solid(pearlDrop, pearlMat, 0f, -50f, 0f)
            street.addChild(m.entity)
            restingPearls.add(m)
        }
    }

    /** Shows the cup, the grocery bag, or neither (levels where you carry nothing). */
    /** Puts everything down out of sight; the next [setCarried] brings it back. */
    fun hide() {
        clear()
        load?.entity?.enabled = false
        load = null
        item = Item.BOBA
        cup.entity.enabled = false
        bag.entity.enabled = false
    }

    private val shown = ArrayList<Entity>()
    private var visible = true

    /** Tucks your own cup out of sight while you're watching yourself from behind. */
    fun setVisible(show: Boolean) {
        if (show == visible) return
        visible = show
        if (show) {
            shown.forEach { it.enabled = true }
            shown.clear()
        } else {
            for (e in listOfNotNull(cup.entity, bag.entity, load?.entity)) if (e.enabled) {
                e.enabled = false
                shown.add(e)
            }
        }
    }

    fun setCarried(item: Item) {
        if (item != this.item) {
            load?.entity?.enabled = false
            load = loads[item] ?: buildLoad(item)?.also { loads[item] = it; rootSpace.addChild(it.entity) }
            load?.entity?.enabled = true
            load?.shown = -1
            this.item = item
        }
        grocery = item == Item.GROCERY
        if (!visible) return
        val showCup = item == Item.BOBA
        if (cup.entity.enabled != showCup) cup.entity.enabled = showCup
        if (bag.entity.enabled != grocery) bag.entity.enabled = grocery
    }

    /** A brown paper bag with bread and leeks sticking out, and oranges on top to lose. */
    private fun buildBag(parent: Entity) {
        val e = bag.entity
        val paper = material(Color4(0.76f, 0.58f, 0.36f, 1f))
        e.addChild(shaped(box(0.24f, 0.22f, 0.14f), paper, Vector3(0f, -0.02f, 0f), null, null).entity)
        e.addChild(shaped(box(0.25f, 0.03f, 0.15f), material(Color4(0.64f, 0.47f, 0.28f, 1f)), Vector3(0f, 0.09f, 0f), null, null).entity)
        e.addChild(shaped(capsule(0.22f, 0.025f), material(Color4(0.9f, 0.66f, 0.34f, 1f)), Vector3(-0.08f, 0.17f, -0.02f), Quat(Z_AXIS, 0.35f), null).entity)
        e.addChild(shaped(cylinder(0.2f, 0.012f), material(Color4(0.35f, 0.66f, 0.3f, 1f)), Vector3(0.08f, 0.18f, -0.03f), Quat(Z_AXIS, -0.3f), null).entity)
        val orange = sphere(0.038f)
        val skin = material(ORANGE)
        for (i in 0 until ORANGES) {
            val o = solid(orange, skin, -0.075f + (i % 3) * 0.075f, 0.11f + (i / 3) * 0.05f, 0.03f - (i / 3) * 0.02f).entity
            e.addChild(o)
            bagOranges.add(o)
        }
        parent.addChild(e)
        e.enabled = false
    }

    /** Wipes the street clean for a new run. */
    fun clear() {
        drops.forEach { it.alive = false; it.mover.moveTo(0f, -50f, 0f) }
        puddles.forEach { it.used = false; it.mover.moveTo(0f, -50f, 0f) }
        restingPearls.forEach { it.moveTo(0f, -50f, 0f) }
        loose.forEach { it.used = false; it.mover.moveTo(0f, -50f, 0f) }
        scraps.forEach { it.used = false; it.mover.moveTo(0f, -50f, 0f) }
        load?.shown = -1
        shownLevel = 100f
    }

    /**
     * [position] and [tilt] are the cup in root (Stage) space; [toStreet] converts root positions to
     * street space. [boba] is the true level; the visible tea drains toward it.
     */
    fun update(dt: Float, time: Float, position: Vector3, tilt: Quat, boba: Float, spilling: Boolean, toStreet: (Vector3) -> Vector3) {
        jolt = (jolt - dt * 2f).coerceAtLeast(0f)
        val wobble = Quat(Z_AXIS, jolt * 0.5f * sin(time * 35f)) * Quat(Vector3(1f, 0f, 0f), jolt * 0.3f * cos(time * 29f))
        cup.pose(position, tilt * wobble, null)
        if (grocery) {
            updateBag(dt, position, tilt * wobble, boba, spilling, toStreet)
            return
        }
        val carried = load
        if (carried != null) {
            updateLoad(carried, dt, position, tilt * wobble, boba, spilling, toStreet)
            return
        }
        shownLevel += (boba - shownLevel) * (1f - exp(-3f * dt))
        val f = (shownLevel / 100f).coerceIn(0.02f, 1f)
        tea.pose(Vector3(0f, -0.07f + 0.07f * f, 0f), null, Vector3(1f, f, 1f))

        val top = toStreet(position + tilt.rotateVector(Vector3(0f, 0.08f, 0f)))
        if (spilling && shownLevel > 1f) {
            // A steady pour out of the low side of the lip.
            streamTimer -= dt
            if (streamTimer <= 0f) {
                streamTimer = 0.035f
                val tip = tilt.rotateVector(Y_AXIS)
                launch(top, Vector3(tip.x * 0.9f + jitter(0.1f), 0.2f + jitter(0.1f), tip.z * 0.9f + jitter(0.1f)), pearlChance = 0.1f)
            }
        }
        for (d in drops) if (d.alive) fly(d, dt)
        for (p in puddles) {
            if (!p.used || p.radius >= p.target) continue
            p.radius = minOf(p.target, p.radius + dt * 0.6f)
            p.mover.pose(Vector3(p.x, 0.012f, p.z), null, Vector3(p.radius, 1f, p.radius * 0.85f))
        }
    }

    private fun updateBag(dt: Float, position: Vector3, rotation: Quat, boba: Float, spilling: Boolean, toStreet: (Vector3) -> Vector3) {
        bag.pose(position + Vector3(0f, -0.07f, 0f), rotation, Vector3(0.65f, 0.65f, 0.65f))
        shownLevel = boba
        val left = kotlin.math.ceil(boba / 100f * ORANGES).toInt()
        bagOranges.forEachIndexed { i, o -> if (o.enabled != i < left) o.enabled = i < left }
        streamTimer -= dt
        if (spilling && boba > 1f && streamTimer <= 0f) {
            streamTimer = 0.5f
            roll(toStreet(position + Vector3(0f, 0.04f, 0f)), 1)
        }
        for (o in loose) if (o.used) o.fly(dt)
    }

    private fun updateLoad(l: Load, dt: Float, position: Vector3, rotation: Quat, boba: Float, spilling: Boolean, toStreet: (Vector3) -> Vector3) {
        val mover = l.entity
        val t = com.pico.spatial.core.ecs.TransformComponent()
        t.position = position
        t.quaternion = rotation
        t.scaleVector = Vector3(0.5f, 0.5f, 0.5f)
        mover.components.set(t)
        l.show(boba)
        val water = l.water
        if (water != null) {
            val f = (boba / 100f).coerceIn(0.1f, 1f)
            water.pose(Vector3(0f, -0.05f + 0.07f * f, 0f), null, Vector3(1f, 0.75f * f, 1f))
        }
        streamTimer -= dt
        if (spilling && boba > 1f && streamTimer <= 0f) {
            streamTimer = if (water != null) 0.08f else 0.45f
            scatter(l, toStreet(position + Vector3(0f, 0.04f, 0f)), 1)
        }
        for (s in scraps) if (s.used) s.fly(dt)
        for (d in drops) if (d.alive) fly(d, dt)
        for (p in puddles) {
            if (!p.used || p.radius >= p.target) continue
            p.radius = minOf(p.target, p.radius + dt * 0.6f)
            p.mover.pose(Vector3(p.x, 0.012f, p.z), null, Vector3(p.radius, 1f, p.radius * 0.85f))
        }
    }

    /** Bits of whatever you're carrying, flung onto the floor where they stay. */
    private fun scatter(l: Load, from: Vector3, count: Int) {
        repeat(count) {
            val s = if (scraps.size < 24) {
                Orange(Mover().also { m -> street.addChild(m.entity) }).also { s -> scraps.add(s) }
            } else {
                scraps[nextScrap++ % scraps.size]
            }
            s.mover.entity.components.set(ModelComponent(sphere(0.028f), scrapMaterial(l.scraps)))
            s.used = true
            s.pos = from
            s.vel = Vector3(jitter(1.3f), 0.8f + Random.nextFloat() * 1.2f, jitter(1.3f))
            s.mover.moveTo(from.x, from.y, from.z)
        }
    }

    private fun roll(from: Vector3, count: Int) {
        repeat(count) {
            val o = loose.firstOrNull { !it.used } ?: loose[Random.nextInt(loose.size)]
            o.used = true
            o.pos = from
            o.vel = Vector3(jitter(1.1f), 0.8f + Random.nextFloat(), jitter(1.1f))
        }
    }

    /** A bump: tea bursts out of the cup (or oranges leap out of the bag), more for a bigger hit. */
    fun splash(amount: Float, cupTopStreet: Vector3) {
        jolt = 1f
        val carried = load
        if (carried != null) {
            scatter(carried, cupTopStreet, (amount / 4f).toInt().coerceIn(3, 10))
            return
        }
        if (grocery) {
            roll(cupTopStreet, (amount / 7f).toInt().coerceIn(1, 4))
            return
        }
        Log.i("SorryBoba", "splash amount=$amount at=$cupTopStreet puddles=${puddles.count { it.used }}")
        val count = (amount * 1.8f).toInt().coerceIn(8, 40)
        repeat(count) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            // Mostly a heavy slop near your feet, with a few long flyers: an organic splat, not a ring.
            val r = Random.nextFloat()
            val out = 0.05f + r * r * 1.4f
            launch(cupTopStreet, Vector3(cos(a) * out, 0.6f + Random.nextFloat() * 1.6f, sin(a) * out), pearlChance = 0.2f)
        }
    }

    private fun launch(from: Vector3, velocity: Vector3, pearlChance: Float) {
        val wantPearl = Random.nextFloat() < pearlChance
        val d = drops.firstOrNull { !it.alive && it.pearl == wantPearl } ?: drops.firstOrNull { !it.alive } ?: return
        d.alive = true
        d.pos = from
        d.vel = velocity
    }

    private fun fly(d: Drop, dt: Float) {
        d.vel = Vector3(d.vel.x, d.vel.y - GRAVITY * dt, d.vel.z)
        d.pos = d.pos + d.vel * dt
        if (d.pos.y > 0.01f) {
            d.mover.moveTo(d.pos.x, d.pos.y, d.pos.z)
            return
        }
        d.alive = false
        d.mover.moveTo(0f, -50f, 0f)
        if (d.pearl) {
            // Escaped pearls lie on the street where they land.
            restingPearls[nextPearl].moveTo(d.pos.x, 0.012f, d.pos.z)
            nextPearl = (nextPearl + 1) % restingPearls.size
        } else {
            land(d.pos.x, d.pos.z)
        }
    }

    /** Drops landing near a puddle make it bigger; otherwise they start a new one. */
    private fun land(x: Float, z: Float) {
        val near = puddles.firstOrNull { it.used && sq(it.x - x) + sq(it.z - z) < sq(it.target + 0.1f) }
        if (near != null) {
            near.target = minOf(0.45f, sqrt(near.target * near.target + 0.004f))
            return
        }
        val p = puddles[nextPuddle]
        nextPuddle = (nextPuddle + 1) % puddles.size
        p.used = true
        p.x = x
        p.z = z
        p.radius = 0.01f
        p.target = 0.05f + Random.nextFloat() * 0.04f
    }

    private fun jitter(r: Float) = (Random.nextFloat() * 2f - 1f) * r

    private fun sq(v: Float) = v * v
}
