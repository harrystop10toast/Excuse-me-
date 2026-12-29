package com.example.sorrysorrysorry.p3a9c1e07.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * The player, seen in third person: a courier who is very late. Mustard hoodie, teal backpack,
 * red sneakers, headphones round the neck. Jointed at hips, knees, shoulders and elbows.
 */

private val HOODIE = Color4(0.98f, 0.72f, 0.16f, 1f)
private val HOODIE_DARK = Color4(0.82f, 0.55f, 0.08f, 1f)
private val JEANS = Color4(0.2f, 0.3f, 0.52f, 1f)
private val JEANS_DARK = Color4(0.14f, 0.21f, 0.39f, 1f)
private val FLESH = Color4(0.93f, 0.71f, 0.55f, 1f)
private val LOCKS = Color4(0.2f, 0.11f, 0.09f, 1f)
private val PACK = Color4(0.1f, 0.62f, 0.62f, 1f)
private val PACK_DARK = Color4(0.05f, 0.43f, 0.45f, 1f)
private val SNEAKER = Color4(0.9f, 0.22f, 0.24f, 1f)
private val SNOW = Color4(0.97f, 0.96f, 0.93f, 1f)
private val CHARCOAL = Color4(0.13f, 0.12f, 0.15f, 1f)

private const val THIGH = 0.38f
private const val SHIN = 0.36f
private const val HIP_Y = THIGH + SHIN + 0.08f
private const val UPPER = 0.29f
private const val FORE = 0.27f

private val parts = HashMap<String, Pair<MeshResource, UnlitMaterial>>()

private fun part(key: String, make: Baker.() -> Unit): Pair<MeshResource, UnlitMaterial> =
    parts.getOrPut(key) { keep(Baker().also { it.make() }.model("hero-$key")) }

private val PITCH = Vector3(1f, 0f, 0f)
private val ROLL = Vector3(0f, 0f, 1f)

internal class Hero(parent: Entity) {
    val root = Mover()
    private val hips = Mover()
    private val chest = Mover()
    private val head = Mover()
    private val thighs = listOf(Mover(), Mover())
    private val shins = listOf(Mover(), Mover())
    private val uppers = listOf(Mover(), Mover())
    private val fores = listOf(Mover(), Mover())
    private val cup = Mover()
    private var travelled = 0f
    private var lastX = 0f
    private var lastZ = 0f
    private var stride = 0f
    private var lifting = 0f

    init {
        root.entity.addChild(hips.entity)
        hips.entity.addChild(chest.entity)
        chest.entity.addChild(head.entity)
        hips.entity.wear(part("pelvis") {
            cylinder(0f, -0.08f, 0f, 0.16f, 0.17f, JEANS, 0.18f, 12)
            cylinder(0f, 0.05f, 0f, 0.05f, 0.19f, CHARCOAL, 0.19f, 12)
        })
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            thighs[i].entity.wear(part("thigh") {
                blob(0f, 0f, 0f, 0.1f, JEANS, 1f, 6, 10)
                cylinder(0f, -THIGH, 0f, THIGH, 0.075f, JEANS, 0.1f, 10)
            })
            shins[i].entity.wear(part("shin") {
                blob(0f, 0f, 0f, 0.075f, JEANS, 1f, 6, 10)
                cylinder(0f, -SHIN, 0f, SHIN, 0.062f, JEANS, 0.072f, 10)
                cylinder(0f, -SHIN, 0f, 0.05f, 0.077f, JEANS_DARK, 0.077f, 10) // turn-up
                // Sneaker: sole, upper, toe cap and laces.
                box(0f, -SHIN - 0.075f, 0.05f, 0.15f, 0.04f, 0.29f, SNOW, bottom = true)
                box(0f, -SHIN - 0.02f, 0.03f, 0.14f, 0.09f, 0.22f, SNEAKER)
                blob(0f, -SHIN - 0.035f, 0.14f, 0.07f, SNOW, 0.7f, 5, 10)
                box(0f, -SHIN + 0.028f, 0.07f, 0.08f, 0.012f, 0.09f, SNOW)
            })
            thighs[i].entity.addChild(shins[i].entity)
            hips.entity.addChild(thighs[i].entity)

            uppers[i].entity.wear(part("upper") {
                blob(0f, 0f, 0f, 0.092f, HOODIE, 1f, 6, 10)
                cylinder(0f, -UPPER, 0f, UPPER, 0.062f, HOODIE, 0.08f, 10)
            })
            fores[i].entity.wear(part("fore") {
                blob(0f, 0f, 0f, 0.064f, HOODIE, 1f, 6, 10)
                cylinder(0f, -FORE + 0.04f, 0f, FORE - 0.04f, 0.052f, HOODIE, 0.062f, 10)
                cylinder(0f, -FORE + 0.02f, 0f, 0.045f, 0.06f, HOODIE_DARK, 0.06f, 10) // cuff
                blob(0f, -FORE - 0.035f, 0f, 0.058f, FLESH, 1.1f, 6, 10)
            })
            uppers[i].entity.addChild(fores[i].entity)
            chest.entity.addChild(uppers[i].entity)
        }
        chest.entity.wear(part("chest") {
            cylinder(0f, 0f, 0f, 0.46f, 0.19f, HOODIE, 0.225f, 14)
            blob(0f, 0.46f, 0f, 0.225f, HOODIE, 0.42f, 6, 14)
            cylinder(0f, -0.01f, 0f, 0.06f, 0.2f, HOODIE_DARK, 0.2f, 14) // hem
            box(0f, 0.14f, 0.19f, 0.24f, 0.13f, 0.04f, HOODIE_DARK) // front pocket
            for (s in listOf(-1f, 1f)) {
                box(s * 0.05f, 0.34f, 0.21f, 0.014f, 0.16f, 0.014f, SNOW) // drawstrings
                box(s * 0.12f, 0.3f, 0.195f, 0.045f, 0.34f, 0.03f, PACK_DARK) // straps
                blob(s * 0.13f, 0.54f, 0.08f, 0.072f, CHARCOAL, 1f, 6, 10) // headphone cups
                blob(s * 0.13f, 0.54f, 0.13f, 0.042f, SNEAKER, 1f, 5, 8)
            }
            blob(0f, 0.47f, -0.13f, 0.15f, HOODIE_DARK, 0.7f, 6, 12) // the hood, down
            // The backpack: what you see most of.
            box(0f, 0.21f, -0.28f, 0.34f, 0.38f, 0.17f, PACK, bottom = true)
            blob(0f, 0.4f, -0.28f, 0.17f, PACK, 0.45f, 6, 12)
            box(0f, 0.13f, -0.385f, 0.25f, 0.16f, 0.05f, PACK_DARK)
            box(0f, 0.215f, -0.412f, 0.2f, 0.018f, 0.012f, SNOW) // zip
            box(0f, 0.31f, -0.372f, 0.15f, 0.09f, 0.012f, SNOW) // patch: a red "!"
            box(0f, 0.325f, -0.381f, 0.025f, 0.045f, 0.008f, SNEAKER)
            box(0f, 0.284f, -0.381f, 0.025f, 0.018f, 0.008f, SNEAKER)
            for (s in listOf(-1f, 1f)) box(s * 0.19f, 0.14f, -0.28f, 0.05f, 0.2f, 0.11f, PACK_DARK) // side pockets
            blob(0.21f, 0.01f, -0.3f, 0.045f, SNEAKER, 1f, 5, 8) // swinging keyring
        })
        head.entity.wear(part("head") {
            cylinder(0f, -0.04f, 0f, 0.1f, 0.075f, FLESH, 0.075f, 10)
            blob(0f, 0.2f, 0f, 0.2f, FLESH, 1f, 10, 16)
            for (s in listOf(-1f, 1f)) {
                blob(s * 0.2f, 0.18f, 0f, 0.045f, FLESH)
                blob(s * 0.075f, 0.21f, 0.18f, 0.038f, SNOW, 1.15f, 5, 8)
                blob(s * 0.072f, 0.205f, 0.212f, 0.022f, CHARCOAL, 1.2f, 5, 8)
                box(s * 0.078f, 0.275f, 0.19f, 0.07f, 0.018f, 0.02f, LOCKS)
            }
            blob(0f, 0.155f, 0.2f, 0.025f, Color4(0.86f, 0.6f, 0.46f, 1f))
            box(0f, 0.095f, 0.18f, 0.07f, 0.018f, 0.02f, CHARCOAL)
            // Hair: cap, back, side tufts and a cowlick that will not lie down.
            blob(0f, 0.27f, -0.025f, 0.212f, LOCKS, 0.82f, 8, 16)
            blob(0f, 0.18f, -0.075f, 0.17f, LOCKS, 1f, 7, 12)
            for (i in -2..2) blob(i * 0.065f, 0.375f - abs(i) * 0.018f, 0.12f - abs(i) * 0.012f, 0.058f, LOCKS)
            cylinder(0.03f, 0.43f, -0.04f, 0.13f, 0.04f, LOCKS, 0f, 6)
        })
        cup.entity.wear(part("cup") {
            cylinder(0f, -0.06f, 0f, 0.12f, 0.042f, Color4(0.85f, 0.68f, 0.5f, 1f), 0.055f, 10)
            cylinder(0f, 0.06f, 0f, 0.02f, 0.058f, Color4(1f, 0.45f, 0.65f, 1f), 0.058f, 10)
            cylinder(0.01f, 0.08f, 0f, 0.09f, 0.009f, Color4(0.2f, 0.5f, 0.9f, 1f), 0.009f, 6)
            for (i in 0 until 4) blob((i - 1.5f) * 0.02f, -0.045f, 0.04f, 0.011f, CHARCOAL)
        })
        cup.moveTo(0f, -FORE - 0.04f, 0.05f)
        fores[1].entity.addChild(cup.entity)
        parent.addChild(root.entity)
        root.entity.enabled = false
    }

    fun hide() {
        if (root.entity.enabled) root.entity.enabled = false
    }

    /**
     * Stands at ([x], [z]) on the street facing [yaw]. [lift] 0..1 raises both arms to hold someone
     * overhead; [throwing] counts 0..1 through the follow-through (or -1); [jump] is metres off the ground.
     */
    fun update(dt: Float, time: Float, x: Float, z: Float, yaw: Float, lift: Float, throwing: Float, jump: Float, drink: Boolean) {
        if (!root.entity.enabled) {
            root.entity.enabled = true
            lastX = x
            lastZ = z
            stride = 0f
        }
        val moved = abs(x - lastX) + abs(z - lastZ)
        lastX = x
        lastZ = z
        val walking = moved > 0.004f && moved < 1f
        stride += ((if (walking) 1f else 0f) - stride) * (dt * 10f).coerceAtMost(1f)
        if (walking) travelled += moved
        lifting += (lift - lifting) * (dt * 14f).coerceAtMost(1f)
        val phase = travelled * 4.2f
        val breathe = sin(time * 2.2f) * 0.008f
        // Knees take the weight as the person goes up.
        val crouch = if (lift > 0f && lift < 1f) sin(lift * PI.toFloat()) * 0.14f else lifting * 0.025f
        val bounce = 0.035f * abs(sin(phase)) * stride
        root.pose(Vector3(x, jump, z), Quat(Y_AXIS, yaw), null)
        hips.pose(Vector3(0f, HIP_Y - crouch + bounce, 0f), Quat(Y_AXIS, 0.12f * sin(phase) * stride), null)

        // The follow-through: whole body leans into it.
        val swing = if (throwing >= 0f) sin((throwing * PI.toFloat()).coerceIn(0f, PI.toFloat())) else 0f
        val lean = 0.1f * stride - 0.1f * lifting + 0.5f * swing
        chest.pose(Vector3(0f, 0.05f + breathe, 0f), Quat(PITCH, lean) * Quat(Y_AXIS, -0.18f * sin(phase) * stride), null)
        head.pose(Vector3(0f, 0.56f, 0f), Quat(PITCH, -lean * 0.6f - 0.12f * lifting), null)

        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            val step = sin(phase + i * PI.toFloat())
            val knee = (sin(phase + i * PI.toFloat() + 1.9f).coerceAtLeast(0f) * 1.2f) * stride + crouch * 4f + if (jump > 0.05f) 1.1f else 0f
            val thigh = -step * 0.65f * stride - crouch * 2f - if (jump > 0.05f) 0.6f else 0f
            thighs[i].pose(Vector3(side * 0.1f, -0.03f, 0f), Quat(PITCH, thigh), null)
            shins[i].pose(Vector3(0f, -THIGH, 0f), Quat(PITCH, knee), null)

            // Arms: swinging, then up over the head, then flung forward.
            val walkArm = step * 0.7f * stride
            var shoulder = walkArm * (1f - lifting) + -2.95f * lifting
            var elbow = -0.25f - 0.5f * stride * (1f - lifting) + 0.05f * lifting
            var out = side * (0.13f + 0.1f * lifting)
            // The right hand holds the drink steady when it isn't busy.
            if (drink && i == 1 && lifting < 0.1f && throwing < 0f) {
                shoulder = -0.35f
                elbow = -1.2f
            }
            if (throwing >= 0f) {
                val t = (throwing / 0.45f).coerceAtMost(1f)
                val back = (1f - (throwing - 0.45f).coerceAtLeast(0f) / 0.55f)
                shoulder = (-2.95f + 2.2f * t) * back
                elbow = -0.2f
                out = side * 0.18f
            }
            uppers[i].pose(Vector3(side * 0.265f, 0.43f, 0f), Quat(ROLL, out) * Quat(PITCH, shoulder), null)
            fores[i].pose(Vector3(0f, -UPPER, 0f), Quat(PITCH, elbow), null)
        }
        val showCup = drink && lifting < 0.1f && throwing < 0f
        if (cup.entity.enabled != showCup) cup.entity.enabled = showCup
        // Keep the cup upright, whatever the arm is doing.
        if (showCup) cup.pose(Vector3(0f, -FORE - 0.05f, 0.04f), Quat(PITCH, 1.55f - lean), null)
    }
}
