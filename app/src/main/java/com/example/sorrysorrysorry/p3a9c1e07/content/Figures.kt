package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Kind
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import kotlin.math.cos
import kotlin.math.sin

/*
 * The bodies people are made of. Each part is welded into one shaded mesh and shared by everyone
 * who looks the same, so a detailed crowd costs about as much as the old capsules did.
 */

private val models = HashMap<String, Pair<MeshResource, UnlitMaterial>>()

private fun model(key: String, make: Baker.() -> Unit): Pair<MeshResource, UnlitMaterial> =
    models.getOrPut(key) { keep(Baker().also { it.make() }.model(key)) }

/**
 * A mesh is released when the last thing showing it changes to something else, which would leave
 * the cache holding a dead one. A keeper that's never drawn holds on to each.
 */
private val keepers = ArrayList<Entity>()

internal fun keep(m: Pair<MeshResource, UnlitMaterial>): Pair<MeshResource, UnlitMaterial> = m.also { keepers.add(Entity().apply { wear(m) }) }

internal fun Entity.wear(m: Pair<MeshResource, UnlitMaterial>) = components.set(ModelComponent(m.first, m.second))

private val SKINS = listOf(Color4(0.97f, 0.8f, 0.66f, 1f), Color4(0.87f, 0.64f, 0.47f, 1f), Color4(0.66f, 0.45f, 0.31f, 1f), Color4(0.47f, 0.31f, 0.22f, 1f))
private val HAIR = listOf(Color4(0.24f, 0.15f, 0.1f, 1f), Color4(0.09f, 0.08f, 0.1f, 1f), Color4(0.93f, 0.76f, 0.34f, 1f), Color4(0.7f, 0.31f, 0.16f, 1f), Color4(0.62f, 0.62f, 0.66f, 1f))
private val TROUSERS = listOf(Color4(0.2f, 0.27f, 0.47f, 1f), Color4(0.22f, 0.22f, 0.27f, 1f), Color4(0.45f, 0.33f, 0.24f, 1f), Color4(0.7f, 0.62f, 0.45f, 1f))
private val SHOES = Color4(0.13f, 0.11f, 0.12f, 1f)
private val SOLE = Color4(0.94f, 0.93f, 0.9f, 1f)
private val BELT = Color4(0.25f, 0.17f, 0.12f, 1f)
private val BUCKLE = Color4(1f, 0.82f, 0.3f, 1f)

internal const val HEAD = 0.25f

/** Everything about one kind of person's shape, in metres from the feet. */
internal class Figure(private val kind: Kind, private val body: Body, private val variant: Int) {
    private val r = body.radius
    private val costume = kind == Kind.MASCOT
    val headRadius = if (costume) 0.48f else HEAD
    val shoulderY = if (costume) 1.15f else body.eyeY - 0.25f
    val hipY = if (costume) 0.42f else minOf(body.height * 0.38f, shoulderY - 0.26f)
    val shoulderX = r * 0.95f + 0.05f
    val hipX = if (costume) 0.22f else r * 0.45f

    private val seed = variant + kind.ordinal * 2
    private val skin = when (kind) {
        Kind.MIME -> Color4(0.97f, 0.96f, 0.95f, 1f)
        else -> SKINS[seed % SKINS.size]
    }
    private val shirt = body.colour
    private val trousers = when (kind) {
        Kind.MIME -> Color4(0.12f, 0.12f, 0.15f, 1f)
        Kind.DAD, Kind.SLEEPWALKER -> shirt
        Kind.STRETCHER -> Color4(0.16f, 0.5f, 0.5f, 1f)
        Kind.BAND -> Color4(0.16f, 0.18f, 0.34f, 1f)
        Kind.GYM -> Color4(0.14f, 0.14f, 0.17f, 1f)
        Kind.MASCOT -> shirt
        else -> TROUSERS[seed % TROUSERS.size]
    }
    private val hair = when (kind) {
        Kind.GRANDMA, Kind.MUM, Kind.INFLUENCER -> null // their own hairdos are in the costume
        Kind.DAD -> HAIR[0]
        else -> HAIR[seed % HAIR.size]
    }
    private val bareLegs = kind == Kind.KID || kind == Kind.GYM || kind == Kind.GRANDMA || kind == Kind.MUM
    private val bareArms = kind == Kind.GYM
    private val key = "${kind.name}-$variant"

    /** Torso, neck, head, hair and clothing details. */
    fun torso() = model("$key-body") {
        if (costume) {
            blob(0f, 0.82f, 0f, r, shirt, 1.05f, 8, 14)
            blob(0f, 1.52f, 0f, headRadius, shirt, 1f, 8, 14)
            blob(0f, 1.36f, headRadius - 0.14f, 0.2f, Color4(1f, 0.92f, 0.75f, 1f), 0.7f, 6, 10) // muzzle
            return@model
        }
        val waist = r * 0.86f
        cylinder(0f, hipY - 0.03f, 0f, shoulderY - hipY + 0.03f, waist, shirt, r * 0.98f, 14)
        blob(0f, shoulderY, 0f, r * 0.98f, shirt, 0.3f, 6, 14)
        cylinder(0f, hipY - 0.07f, 0f, 0.08f, waist * 0.98f, trousers, waist, 14)
        cylinder(0f, hipY, 0f, 0.05f, waist + 0.012f, BELT, waist + 0.012f, 14)
        box(0f, hipY + 0.025f, waist + 0.012f, 0.07f, 0.05f, 0.02f, BUCKLE)
        // Neck, collar and head.
        cylinder(0f, shoulderY, 0f, 0.12f, 0.085f, skin)
        cylinder(0f, shoulderY + r * 0.2f, 0f, 0.035f, 0.13f, SOLE, 0.1f, 12)
        val cy = body.eyeY + 0.04f
        blob(0f, cy, 0f, HEAD, skin, 1f, 9, 14)
        for (s in listOf(-1f, 1f)) {
            blob(s * (HEAD - 0.005f), cy - 0.03f, 0f, 0.055f, skin)
            blob(s * (HEAD + 0.03f), cy - 0.03f, 0.015f, 0.028f, Color4(skin.red * 0.82f, skin.green * 0.72f, skin.blue * 0.68f, 1f))
        }
        blob(0f, body.eyeY - 0.045f, HEAD - 0.002f, 0.024f, Color4(skin.red * 0.93f, skin.green * 0.84f, skin.blue * 0.8f, 1f))
        if (hair != null) hairdo(cy, hair)
        clothes()
    }

    private fun Baker.hairdo(cy: Float, c: Color4) {
        blob(0f, cy + 0.06f, -0.04f, HEAD + 0.012f, c, 0.92f, 7, 14)
        when ((variant + kind.ordinal) % 4) {
            0 -> for (i in -2..2) blob(i * 0.075f, cy + 0.24f - i * i * 0.012f, 0.11f, 0.06f, c) // fringe
            1 -> { // long, down the back
                box(0f, cy - 0.12f, -0.19f, 0.36f, 0.34f, 0.12f, c)
                for (s in listOf(-1f, 1f)) blob(s * 0.2f, cy - 0.2f, -0.08f, 0.09f, c)
            }
            2 -> blob(0f, cy + 0.3f, -0.09f, 0.1f, c) // top knot
            else -> for (i in 0 until 5) cylinder((i - 2) * 0.07f, cy + 0.24f - (i - 2) * (i - 2) * 0.015f, 0f, 0.13f, 0.045f, c, 0f, 6) // spikes
        }
    }

    /** The front of the outfit. */
    private fun Baker.clothes() {
        val front = r * 0.94f
        val mid = (hipY + shoulderY) / 2f
        val dark = Color4(shirt.red * 0.6f, shirt.green * 0.6f, shirt.blue * 0.6f, 1f)
        when (kind) {
            Kind.COMMUTER -> when (variant % 3) {
                0 -> { // shirt and tie
                    box(0f, shoulderY - 0.06f, front, 0.1f, 0.09f, 0.02f, SOLE)
                    box(0f, mid, front, 0.06f, shoulderY - mid - 0.02f + 0.16f, 0.025f, dark)
                }
                1 -> { // backpack and its straps
                    box(0f, mid + 0.04f, -r - 0.06f, 0.3f, 0.36f, 0.16f, dark)
                    box(0f, mid - 0.03f, -r - 0.15f, 0.2f, 0.14f, 0.05f, shirt)
                    for (s in listOf(-1f, 1f)) box(s * 0.11f, mid + 0.06f, front, 0.035f, 0.38f, 0.025f, SHOES)
                }
                else -> { // zipped jacket with pockets
                    box(0f, mid, front, 0.018f, shoulderY - hipY - 0.06f, 0.02f, SOLE)
                    for (s in listOf(-1f, 1f)) box(s * 0.12f, hipY + 0.13f, front - 0.02f, 0.11f, 0.022f, 0.02f, dark)
                }
            }
            Kind.GRANDMA, Kind.MUM -> {
                cylinder(0f, hipY - 0.26f, 0f, 0.3f, r * 1.15f, if (kind == Kind.MUM) dark else Color4(0.45f, 0.36f, 0.62f, 1f), r * 0.88f, 14)
                for (i in 0 until 3) blob(0f, shoulderY - 0.09f - i * 0.1f, front, 0.022f, BUCKLE)
                for (i in 0 until 9) blob(cos(i * 0.35f + 0.17f) * 0.13f, shoulderY + 0.02f - sin(i * 0.35f + 0.17f) * 0.1f, front - 0.01f, 0.019f, SOLE) // pearls
            }
            Kind.KID -> {
                box(0f, mid, front, 0.16f, 0.11f, 0.02f, BUCKLE)
                box(0f, mid, front + 0.012f, 0.07f, 0.05f, 0.01f, dark)
            }
            Kind.STRETCHER -> {
                box(-0.09f, mid + 0.08f, front, 0.09f, 0.09f, 0.02f, SOLE)
                box(-0.09f, mid + 0.08f, front + 0.012f, 0.065f, 0.022f, 0.01f, Color4(0.9f, 0.2f, 0.25f, 1f))
                box(-0.09f, mid + 0.08f, front + 0.012f, 0.022f, 0.065f, 0.01f, Color4(0.9f, 0.2f, 0.25f, 1f))
            }
            Kind.BAND -> for (s in listOf(-1f, 1f)) {
                blob(s * (r * 0.95f), shoulderY + 0.02f, 0f, 0.09f, BUCKLE, 0.45f)
                for (k in 0 until 3) box(s * 0.09f, shoulderY - 0.1f - k * 0.12f, front, 0.05f, 0.025f, 0.02f, BUCKLE)
            }
            Kind.GYM -> {
                for (s in listOf(-1f, 1f)) blob(s * 0.13f, shoulderY - 0.1f, r * 0.72f, 0.13f, shirt, 0.8f)
                box(0f, mid - 0.06f, front, 0.16f, 0.012f, 0.02f, dark)
                box(0f, mid - 0.12f, front, 0.012f, 0.16f, 0.02f, dark)
            }
            Kind.DOG, Kind.CART -> {
                for (s in listOf(-1f, 1f)) box(s * 0.09f, mid + 0.02f, front, 0.03f, shoulderY - hipY - 0.04f, 0.02f, BELT)
                box(0f, mid - 0.08f, front, 0.2f, 0.1f, 0.03f, dark)
            }
            Kind.INFLUENCER -> {
                for (i in 0 until 7) blob(cos(i * 0.45f + 0.2f) * 0.14f, shoulderY + 0.03f - sin(i * 0.45f + 0.2f) * 0.15f, front, 0.016f, BUCKLE)
                box(0f, hipY + 0.09f, front - 0.02f, r * 1.5f, 0.05f, 0.02f, skin)
            }
            Kind.SKATER -> {
                blob(0f, mid + 0.04f, front - 0.03f, 0.09f, SOLE, 1f)
                blob(0f, mid + 0.04f, front + 0.045f, 0.035f, SHOES)
                box(0f, hipY + 0.1f, front - 0.01f, r * 1.2f, 0.09f, 0.025f, dark)
            }
            else -> {}
        }
    }

    /** Hangs from the hip (its origin) down to the floor. */
    fun leg() = model("$key-leg") {
        val len = hipY
        val thick = if (costume) 0.14f else 0.082f
        if (bareLegs) {
            cylinder(0f, -len * 0.55f, 0f, len * 0.55f, thick + 0.008f, trousers, thick + 0.012f)
            cylinder(0f, -len + 0.07f, 0f, len * 0.45f - 0.07f, thick * 0.72f, skin, thick * 0.9f)
            cylinder(0f, -len + 0.07f, 0f, 0.09f, thick * 0.8f, SOLE)
        } else {
            cylinder(0f, -len + 0.07f, 0f, len - 0.07f, thick * 0.85f, trousers, thick)
            cylinder(0f, -len + 0.09f, 0f, 0.035f, thick * 0.95f, trousers)
        }
        blob(0f, 0f, 0f, thick, trousers)
        val shoe = if (kind == Kind.SKATER) Color4(0.9f, 0.25f, 0.3f, 1f) else if (costume) BELT else SHOES
        val wide = if (costume) 0.26f else 0.15f
        box(0f, -len + 0.06f, 0.035f, wide, 0.075f, wide * 1.45f, shoe, bottom = true)
        blob(0f, -len + 0.055f, 0.035f + wide * 0.7f, wide * 0.48f, shoe, 0.8f)
        box(0f, -len + 0.012f, 0.05f, wide + 0.015f, 0.024f, wide * 1.75f, SOLE)
        box(0f, -len + 0.1f, 0.06f, wide * 0.6f, 0.012f, wide * 0.5f, SOLE) // laces
    }

    /** Hangs from the shoulder (its origin). */
    fun arm() = model("$key-arm") {
        val len = (shoulderY - hipY + 0.06f).coerceIn(0.24f, 0.55f)
        val thick = if (bareArms) 0.105f else if (costume) 0.13f else 0.062f
        val sleeve = if (bareArms) skin else shirt
        blob(0f, 0f, 0f, thick * 1.15f, shirt)
        cylinder(0f, -len * 0.55f, 0f, len * 0.55f, thick * 0.85f, sleeve, thick)
        blob(0f, -len * 0.55f, 0f, thick * 0.88f, sleeve)
        cylinder(0f, -len, 0f, len * 0.45f, thick * 0.68f, if (kind == Kind.KID) skin else sleeve, thick * 0.82f)
        if (!bareArms && kind != Kind.KID) cylinder(0f, -len, 0f, 0.035f, thick * 0.82f, SOLE) // cuff
        val hand = if (kind == Kind.MIME || kind == Kind.BAND) SOLE else if (costume) shirt else skin
        blob(0f, -len - 0.045f, 0f, thick * 0.95f, hand, 1.1f)
        blob(thick * 0.6f, -len - 0.035f, thick * 0.55f, thick * 0.4f, hand)
    }
}

internal fun at(x: Float, y: Float, z: Float) = Vector3(x, y, z)
