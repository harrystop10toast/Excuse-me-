package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Item
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CARD = Color4(0.72f, 0.62f, 0.5f, 1f)
private val EGG = Color4(1f, 0.95f, 0.84f, 1f)
private val PIZZA_BOX = Color4(0.86f, 0.68f, 0.46f, 1f)
private val SPONGE = Color4(0.98f, 0.82f, 0.55f, 1f)
private val ICING = Color4(1f, 0.62f, 0.75f, 1f)
private val PORCELAIN = Color4(0.95f, 0.97f, 1f, 1f)
private val BLUE_GLAZE = Color4(0.16f, 0.35f, 0.75f, 1f)
private val FISHY = Color4(1f, 0.5f, 0.1f, 1f)

/**
 * Something you carry. [parts] disappear one by one as it's lost, so the thing itself is your meter.
 * [scraps] is the colour of the bits that fall on the floor; [water] shrinks with the level (fish).
 */
internal class Load(val entity: Entity, val parts: List<Entity>, val scraps: Color4, val water: Mover? = null) {
    var shown = -1

    fun show(level: Float) {
        val left = kotlin.math.ceil(level / 100f * parts.size).toInt()
        if (left == shown) return
        shown = left
        parts.forEachIndexed { i, p -> p.enabled = i < left }
    }
}

private fun Entity.part(list: MutableList<Entity>?, m: Mover) {
    addChild(m.entity)
    list?.add(m.entity)
}

private fun block(w: Float, h: Float, d: Float, c: Color4, x: Float, y: Float, z: Float, turn: Quat? = null) =
    shaped(box(w, h, d), material(c), Vector3(x, y, z), turn, null)

private fun ball(r: Float, c: Color4, x: Float, y: Float, z: Float, squash: Float = 1f) =
    shaped(sphere(r), material(c), Vector3(x, y, z), null, Vector3(1f, squash, 1f))

/** Builds the model for [item], or null for the ones drawn elsewhere (boba, groceries, nothing). */
internal fun buildLoad(item: Item): Load? {
    val e = Entity()
    val parts = ArrayList<Entity>()
    return when (item) {
        Item.EGGS -> {
            e.part(null, block(0.22f, 0.035f, 0.15f, CARD, 0f, -0.03f, 0f))
            e.part(null, block(0.22f, 0.02f, 0.15f, CARD, 0f, 0.03f, -0.11f, Quat(Vector3(1f, 0f, 0f), 1.2f)))
            for (i in 0 until 6) e.part(parts, ball(0.028f, EGG, -0.065f + (i % 3) * 0.065f, 0.005f, -0.032f + (i / 3) * 0.064f, 1.3f))
            Load(e, parts, Color4(1f, 0.8f, 0.15f, 1f))
        }
        Item.BALLOONS -> {
            e.part(null, ball(0.025f, SKIN_TONE, 0f, -0.05f, 0f))
            for (i in 0 until 5) {
                val a = i * 2f * PI.toFloat() / 5f
                val bunch = Entity()
                val x = 0.09f * cos(a)
                val z = 0.09f * sin(a)
                val y = 0.3f + (i % 3) * 0.045f
                bunch.addChild(shaped(cylinder(y, 0.0025f), material(WHITE), Vector3(x / 2f, y / 2f - 0.05f, z / 2f), Quat(Z_AXIS, -x / y) * Quat(Vector3(1f, 0f, 0f), z / y), null).entity)
                bunch.addChild(ball(0.055f, PALETTE[i % PALETTE.size], x, y, z, 1.2f).entity)
                e.addChild(bunch)
                parts.add(bunch)
            }
            Load(e, parts, PALETTE[0])
        }
        Item.BOOKS -> {
            for (i in 0 until 5) {
                val book = Entity()
                val turn = Quat(Y_AXIS, (i % 3 - 1) * 0.18f)
                book.addChild(block(0.18f, 0.036f, 0.13f, PALETTE[(i + 1) % PALETTE.size], 0f, -0.04f + i * 0.042f, 0f, turn).entity)
                book.addChild(block(0.185f, 0.022f, 0.12f, PORCELAIN, 0.006f, -0.04f + i * 0.042f, 0.008f, turn).entity)
                e.addChild(book)
                parts.add(book)
            }
            Load(e, parts, PALETTE[3])
        }
        Item.FISH -> {
            e.addChild(shaped(sphere(0.115f), glass(Color4(0.85f, 0.95f, 1f, 1f), 0.22f), Vector3(0f, 0.04f, 0f), null, Vector3(1f, 0.9f, 1f)).entity)
            val water = shaped(sphere(0.1f), glass(Color4(0.35f, 0.65f, 1f, 1f), 0.45f), Vector3(0f, 0.02f, 0f), null, Vector3(1f, 0.75f, 1f))
            e.addChild(water.entity)
            e.addChild(ball(0.03f, FISHY, 0.01f, 0.015f, 0.02f, 0.75f).entity) // Gerald
            e.addChild(block(0.008f, 0.04f, 0.03f, FISHY, -0.028f, 0.015f, 0.02f, Quat(Z_AXIS, 0.5f)).entity)
            e.addChild(ball(0.007f, BLACK, 0.03f, 0.025f, 0.045f).entity)
            e.addChild(shaped(cylinder(0.015f, 0.065f), material(PORCELAIN), Vector3(0f, 0.14f, 0f), null, null).entity)
            Load(e, parts, Color4(0.4f, 0.7f, 1f, 1f), water)
        }
        Item.PIZZA -> {
            for (i in 0 until 4) {
                val b = Entity()
                b.addChild(block(0.24f, 0.038f, 0.24f, PIZZA_BOX, 0f, -0.04f + i * 0.044f, 0f, Quat(Y_AXIS, (i % 2) * 0.08f)).entity)
                b.addChild(shaped(cylinder(0.004f, 0.045f), material(PALETTE[0]), Vector3(0f, -0.019f + i * 0.044f, 0f), null, null).entity)
                e.addChild(b)
                parts.add(b)
            }
            Load(e, parts, Color4(0.9f, 0.45f, 0.2f, 1f))
        }
        Item.CAKE -> {
            e.part(null, shaped(cylinder(0.015f, 0.14f), material(PORCELAIN), Vector3(0f, -0.055f, 0f), null, null))
            // Lost from the top down: candles first, then whole tiers.
            for ((i, tier) in listOf(0.115f to -0.02f, 0.085f to 0.045f, 0.055f to 0.1f).withIndex()) {
                val t = Entity()
                t.addChild(shaped(cylinder(0.055f, tier.first), material(SPONGE), Vector3(0f, tier.second, 0f), null, null).entity)
                t.addChild(shaped(cylinder(0.016f, tier.first + 0.006f), material(ICING), Vector3(0f, tier.second + 0.03f, 0f), null, null).entity)
                if (i > 0) t.addChild(ball(0.012f, PALETTE[0], tier.first * 0.6f, tier.second + 0.045f, 0f).entity)
                e.addChild(t)
                parts.add(t)
            }
            for (k in 0 until 3) {
                val c = Entity()
                c.addChild(block(0.01f, 0.045f, 0.01f, PALETTE[k + 1], -0.025f + k * 0.025f, 0.162f, 0f).entity)
                c.addChild(ball(0.009f, Color4(1f, 0.8f, 0.2f, 1f), -0.025f + k * 0.025f, 0.195f, 0f, 1.5f).entity)
                e.addChild(c)
                parts.add(c)
            }
            Load(e, parts, ICING)
        }
        Item.VASE -> {
            e.part(null, ball(0.085f, PORCELAIN, 0f, 0.01f, 0f, 1.15f))
            e.part(null, shaped(cylinder(0.09f, 0.035f), material(PORCELAIN), Vector3(0f, 0.13f, 0f), null, null))
            e.part(null, shaped(cylinder(0.02f, 0.055f), material(BLUE_GLAZE), Vector3(0f, 0.18f, 0f), null, null))
            e.part(null, shaped(cylinder(0.025f, 0.089f), material(BLUE_GLAZE), Vector3(0f, 0.01f, 0f), null, null))
            // It loses its flowers as it suffers.
            for (i in 0 until 6) {
                val a = i * PI.toFloat() / 3f
                val f = Entity()
                f.addChild(block(0.006f, 0.11f, 0.006f, Color4(0.3f, 0.65f, 0.3f, 1f), 0.035f * cos(a), 0.23f, 0.035f * sin(a)).entity)
                f.addChild(ball(0.028f, PALETTE[i % PALETTE.size], 0.055f * cos(a), 0.29f, 0.055f * sin(a)).entity)
                e.addChild(f)
                parts.add(f)
            }
            Load(e, parts, BLUE_GLAZE)
        }
        else -> null
    }
}

private val SKIN_TONE = Color4(0.95f, 0.76f, 0.62f, 1f)

/** The scraps' material: one per load colour. */
internal fun scrapMaterial(c: Color4): UnlitMaterial = material(c)
