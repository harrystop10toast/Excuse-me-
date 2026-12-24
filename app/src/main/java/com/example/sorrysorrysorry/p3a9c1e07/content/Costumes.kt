package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Kind
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Body size, colour and everything that makes each newcomer recognisable at a glance. */
internal class Body(val height: Float, val radius: Float, val colour: Color4, val eyeY: Float = height - 0.3f)

private val SKIN = Color4(0.95f, 0.76f, 0.62f, 1f)
private val NAVY = Color4(0.18f, 0.22f, 0.45f, 1f)
private val GOLD = Color4(1f, 0.82f, 0.25f, 1f)
private val BROWN = Color4(0.55f, 0.36f, 0.22f, 1f)
private val METAL = Color4(0.75f, 0.8f, 0.86f, 1f)
private val DOG = Color4(0.82f, 0.6f, 0.36f, 1f)
private val SIDEWAYS = Vector3(1f, 0f, 0f)

internal fun bodyOf(kind: Kind): Body = when (kind) {
    Kind.COMMUTER -> Body(1.7f, 0.25f, PALETTE[0])
    Kind.GRANDMA -> Body(1.45f, 0.27f, Color4(0.72f, 0.6f, 0.88f, 1f), 1.15f)
    Kind.CART -> Body(1.7f, 0.25f, PALETTE[0])
    Kind.DAD -> Body(1.7f, 0.25f, Color4(0.36f, 0.5f, 0.78f, 1f))
    Kind.DOG -> Body(1.65f, 0.25f, Color4(0.55f, 0.62f, 0.4f, 1f))
    Kind.KID -> Body(1.1f, 0.2f, PALETTE[1])
    Kind.MUM -> Body(1.75f, 0.3f, Color4(0.85f, 0.3f, 0.5f, 1f))
    Kind.MIME -> Body(1.7f, 0.22f, Color4(0.14f, 0.14f, 0.17f, 1f))
    Kind.SKATER -> Body(1.6f, 0.22f, PALETTE[2])
    Kind.INFLUENCER -> Body(1.7f, 0.22f, PALETTE[5])
    Kind.GYM -> Body(1.75f, 0.4f, Color4(0.92f, 0.45f, 0.2f, 1f))
    Kind.SLEEPWALKER -> Body(1.65f, 0.25f, Color4(0.75f, 0.85f, 0.98f, 1f))
    Kind.STRETCHER -> Body(1.7f, 0.24f, Color4(0.2f, 0.65f, 0.62f, 1f))
    Kind.BAND -> Body(1.6f, 0.24f, Color4(0.82f, 0.16f, 0.22f, 1f))
    Kind.MASCOT -> Body(1.9f, 0.5f, Color4(0.98f, 0.72f, 0.3f, 1f), 1.55f)
}

private fun Entity.ball(r: Float, c: Color4, x: Float, y: Float, z: Float) = addChild(solid(sphere(r), c, x, y, z).entity)

private fun Entity.block(w: Float, h: Float, d: Float, c: Color4, x: Float, y: Float, z: Float, turn: Quat? = null) =
    addChild(shaped(box(w, h, d), material(c), Vector3(x, y, z), turn, null).entity)

private fun Entity.rod(length: Float, r: Float, c: Color4, x: Float, y: Float, z: Float, turn: Quat? = null) =
    addChild(shaped(cylinder(length, r), material(c), Vector3(x, y, z), turn, null).entity)

/** An arm held straight out in front, with a hand on the end. */
private fun Entity.reach(side: Float, y: Float, radius: Float, sleeve: Color4) {
    rod(0.5f, 0.05f, sleeve, side, y, radius + 0.22f, Quat(SIDEWAYS, (PI / 2).toFloat()))
    ball(0.065f, SKIN, side, y, radius + 0.5f)
}

/** Dresses one of the newcomers. +z is the way they face. */
internal fun dress(kind: Kind, e: Entity, body: Body) {
    val h = body.height
    val r = body.radius
    when (kind) {
        Kind.DOG -> {
            e.rod(0.12f, 0.2f, BROWN, 0f, h + 0.02f, 0f) // flat cap
            // Biscuit trots ahead on the right, with the leash stretched low between.
            val dx = -1.1f
            val dz = 0.8f
            e.block(0.26f, 0.24f, 0.48f, DOG, dx, 0.32f, dz)
            e.ball(0.15f, DOG, dx, 0.52f, dz + 0.3f)
            e.ball(0.04f, BLACK, dx, 0.52f, dz + 0.45f)
            for (s in listOf(-1f, 1f)) {
                e.ball(0.035f, BLACK, dx + s * 0.07f, 0.58f, dz + 0.41f)
                e.block(0.07f, 0.16f, 0.04f, BROWN, dx + s * 0.13f, 0.6f, dz + 0.26f)
                for (f in listOf(-0.17f, 0.17f)) e.block(0.07f, 0.2f, 0.07f, DOG, dx + s * 0.09f, 0.1f, dz + f)
            }
            e.block(0.05f, 0.22f, 0.05f, DOG, dx, 0.52f, dz - 0.27f, Quat(SIDEWAYS, -0.6f))
            val len = kotlin.math.sqrt(dx * dx + dz * dz)
            e.block(0.025f, 0.025f, len, PALETTE[0], dx / 2f, 0.42f, dz / 2f, Quat(Y_AXIS, kotlin.math.atan2(dx, dz)))
        }
        Kind.KID -> {
            e.ball(0.21f, PALETTE[0], 0f, h - 0.02f, -0.03f) // cap
            e.rod(0.9f, 0.006f, WHITE, 0.26f, 1.35f, 0f)
            e.addChild(shaped(sphere(0.2f), material(PALETTE[0]), Vector3(0.26f, 1.95f, 0f), null, Vector3(1f, 1.2f, 1f)).entity)
        }
        Kind.MUM -> {
            e.ball(0.24f, BROWN, 0f, h - 0.03f, -0.1f)
            e.ball(0.16f, BROWN, 0f, h + 0.18f, -0.08f)
            e.block(0.22f, 0.26f, 0.1f, PALETTE[3], -r - 0.08f, 0.75f, 0f)
        }
        Kind.MIME -> {
            for (y in listOf(0.72f, 0.86f, 1.0f, 1.12f)) e.rod(0.05f, r + 0.004f, WHITE, 0f, y, 0f)
                        e.rod(0.06f, 0.24f, BLACK, 0.04f, h + 0.02f, 0f) // beret
        }
        Kind.SKATER -> {
            e.ball(0.23f, NAVY, 0f, h - 0.02f, -0.05f)
            e.block(0.2f, 0.03f, 0.18f, NAVY, 0f, h - 0.02f, -0.24f) // cap worn backwards
            e.block(0.26f, 0.05f, 0.9f, PALETTE[4], 0f, 0.1f, 0f)
            for (s in listOf(-1f, 1f)) for (f in listOf(-0.3f, 0.3f)) e.ball(0.045f, BLACK, s * 0.1f, 0.05f, f)
        }
        Kind.INFLUENCER -> {
            e.ball(0.25f, GOLD, 0f, h - 0.06f, -0.08f)
            for (s in listOf(-1f, 1f)) e.block(0.11f, 0.07f, 0.02f, BLACK, s * 0.09f, body.eyeY, HEAD + 0.03f) // shades
            e.rod(0.75f, 0.012f, METAL, 0.28f, 1.35f, r + 0.28f, Quat(SIDEWAYS, 0.9f))
            e.block(0.14f, 0.24f, 0.025f, BLACK, 0.28f, 1.62f, r + 0.58f)
        }
        Kind.GYM -> {
            e.rod(0.08f, 0.25f, PALETTE[0], 0f, h - 0.12f, 0f) // sweatband
            for (s in listOf(-1f, 1f)) {
                e.ball(0.17f, SKIN, s * (r + 0.02f), 1.16f, 0f) // shoulders
                e.ball(0.1f, BLACK, s * (r + 0.13f), 0.6f, 0.06f) // dumbbells
            }
            e.rod(0.2f, 0.07f, PALETTE[2], r + 0.02f, 0.95f, 0.3f)
        }
        Kind.SLEEPWALKER -> {
            e.addChild(shaped(cone(0.45f, 0.22f), material(NAVY), Vector3(0.05f, h + 0.1f, -0.03f), Quat(Z_AXIS, -0.5f), null).entity)
            e.ball(0.07f, WHITE, 0.2f, h + 0.3f, -0.03f)
            for (s in listOf(-0.2f, 0.2f)) e.reach(s, 1.12f, r, body.colour)
            // A teddy, obviously.
            e.ball(0.11f, BROWN, -r - 0.06f, 0.62f, 0.1f)
            e.ball(0.08f, BROWN, -r - 0.06f, 0.78f, 0.1f)
        }
        Kind.STRETCHER -> {
            e.rod(0.12f, 0.2f, WHITE, 0f, h, 0f)
            e.block(0.1f, 0.03f, 0.02f, PALETTE[0], 0f, h, 0.21f)
            e.block(0.03f, 0.1f, 0.02f, PALETTE[0], 0f, h, 0.21f)
            // The stretcher itself, pushed ahead, very wide.
            e.block(1.35f, 0.08f, 0.8f, METAL, 0f, 0.72f, 0.95f)
            e.block(1.25f, 0.14f, 0.72f, WHITE, 0f, 0.83f, 0.95f)
            e.ball(0.17f, SKIN, -0.42f, 0.98f, 0.95f) // the patient
            e.block(0.7f, 0.18f, 0.55f, PALETTE[3], 0.18f, 0.93f, 0.95f)
            for (s in listOf(-0.6f, 0.6f)) for (f in listOf(0.65f, 1.25f)) {
                e.rod(0.6f, 0.02f, METAL, s, 0.38f, f)
                e.ball(0.08f, BLACK, s, 0.08f, f)
            }
            e.rod(1.1f, 0.015f, METAL, 0.62f, 1.35f, 0.62f) // IV pole
            e.block(0.14f, 0.2f, 0.06f, PALETTE[5], 0.62f, 1.85f, 0.62f)
            e.ball(0.09f, PALETTE[0], -0.6f, 0.92f, 1.3f) // siren light
        }
        Kind.BAND -> {
            e.rod(0.36f, 0.17f, NAVY, 0f, h + 0.16f, 0f)
            e.ball(0.07f, GOLD, 0f, h + 0.42f, 0f)
            for (y in listOf(0.75f, 0.92f, 1.09f)) e.block(0.26f, 0.035f, 0.02f, GOLD, 0f, y, r + 0.005f)
            // Cymbals held out, ready.
            for (s in listOf(-1f, 1f)) e.rod(0.015f, 0.17f, GOLD, s * 0.2f, 0.9f, r + 0.22f, Quat(Z_AXIS, (PI / 2).toFloat()))
        }
        Kind.MASCOT -> {
            for (s in listOf(-1f, 1f)) {
                e.ball(0.22f, body.colour, s * 0.4f, h + 0.02f, 0f) // ears
                e.ball(0.11f, PALETTE[5], s * 0.4f, h + 0.02f, 0.15f)
                e.ball(0.17f, body.colour, s * (r + 0.1f), 1.05f, 0.1f) // paws
                e.block(0.26f, 0.14f, 0.34f, BROWN, s * 0.24f, 0.07f, 0.12f)
            }
            e.ball(0.3f, Color4(1f, 0.92f, 0.75f, 1f), 0f, 0.8f, r - 0.2f) // tummy
            e.ball(0.09f, BLACK, 0f, body.eyeY - 0.05f, r + 0.05f) // nose
            for (i in 0 until 5) {
                val a = i * 2f * PI.toFloat() / 5f
                e.ball(0.05f, PALETTE[i % PALETTE.size], 0.1f * cos(a), 0.82f + 0.1f * sin(a), r + 0.1f)
            }
        }
        else -> {}
    }
}
