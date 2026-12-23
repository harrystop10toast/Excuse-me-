package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Chair
import com.example.sorrysorrysorry.p3a9c1e07.game.HouseMap
import com.example.sorrysorrysorry.p3a9c1e07.game.Obstacles
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import kotlin.math.cos
import kotlin.math.sin

private fun hex(v: Long) = Color4(((v shr 16) and 255) / 255f, ((v shr 8) and 255) / 255f, (v and 255) / 255f, 1f)

private const val WALL_H = 2.7f
private const val T = 0.12f

/** Your home, early in the morning: bedroom, hallway, living room and kitchen. Level 1 happens here. */
internal class House(private val parent: Entity) {
    private val baker = Baker()
    val chairs = ChairModel()
    private val x = HouseMap.X

    private val oak = hex(0xB98552)
    private val dark = hex(0x6B4630)
    private val white = hex(0xF6F1E6)
    private val metal = hex(0xC9D0D6)
    private val navy = hex(0x31456B)

    suspend fun build() {
        floors()
        walls()
        bedroom()
        hallway()
        livingRoom()
        kitchen()
        baker.bake(parent)
    }

    /** Box by floor centre: [w] across, [h] tall, [d] deep, standing on height [y]. */
    private fun block(cx: Float, y: Float, cz: Float, w: Float, h: Float, d: Float, c: Color4) =
        baker.box(x + cx, y + h / 2f, cz, w, h, d, c, bottom = y > 1.5f)

    private fun solidAt(cx0: Float, z0: Float, cx1: Float, z1: Float, r: Float) = Obstacles.line(x + cx0, z0, x + cx1, z1, r)

    private fun floors() {
        fun planks(x0: Float, x1: Float, z0: Float, z1: Float, a: Color4, b: Color4) {
            var i = 0
            var px = x0
            while (px < x1 - 0.01f) {
                val w = minOf(0.3f, x1 - px)
                block(px + w / 2f, -0.04f, (z0 + z1) / 2f, w, 0.04f, z1 - z0, if (i % 2 == 0) a else b)
                px += w
                i++
            }
        }
        planks(-2.5f, 2.5f, -1.5f, 3f, hex(0xC69464), hex(0xBB8A5C))
        planks(-1.2f, 1.2f, -8f, -1.5f, hex(0xA97C55), hex(0x9F734E))
        planks(-4f, 4f, -14f, -8f, hex(0xD2AD80), hex(0xC8A276))
        // One ceiling over everything, with lamps.
        block(0f, WALL_H, -5.5f, 8.6f, 0.08f, 17.4f, hex(0xF3EEE4))
        for (z in listOf(0.7f, -4.8f, -11f)) {
            baker.cylinder(x, WALL_H - 0.16f, z, 0.16f, 0.32f, hex(0xFFE9A8), topRadius = 0.18f)
        }
    }

    /** A wall running across (fixed z) or along (fixed x), with an optional doorway in it. */
    private fun wallAcross(z: Float, x0: Float, x1: Float, c: Color4, gap: Boolean = false) {
        fun piece(a: Float, b: Float) {
            block((a + b) / 2f, 0f, z, b - a, WALL_H, T, c)
            block((a + b) / 2f, 0f, z, b - a, 0.12f, T + 0.04f, white) // skirting
        }
        if (!gap) return piece(x0, x1)
        piece(x0, -0.6f)
        piece(0.6f, x1)
        block(0f, 2.15f, z, 1.2f, WALL_H - 2.15f, T, c)
        for (s in listOf(-0.62f, 0.62f)) block(s, 0f, z, 0.08f, 2.15f, T + 0.08f, white)
        block(0f, 2.15f, z, 1.32f, 0.08f, T + 0.08f, white)
    }

    private fun wallAlong(px: Float, z0: Float, z1: Float, c: Color4) {
        block(px, 0f, (z0 + z1) / 2f, T, WALL_H, z1 - z0, c)
        block(px, 0f, (z0 + z1) / 2f, T + 0.04f, 0.12f, z1 - z0, white)
    }

    private fun walls() {
        val blue = hex(0x9DB8D2)
        val cream = hex(0xEADFC8)
        val sage = hex(0xB7C9A8)
        wallAcross(3f + T / 2f, -2.5f, 2.5f, blue)
        wallAlong(-2.5f - T / 2f, -1.5f, 3f, blue)
        wallAlong(2.5f + T / 2f, -1.5f, 3f, blue)
        wallAcross(-1.5f, -2.5f, 2.5f, blue, gap = true)
        wallAlong(-1.2f - T / 2f, -8f, -1.5f, cream)
        wallAlong(1.2f + T / 2f, -8f, -1.5f, cream)
        wallAcross(-8f, -4f, 4f, sage, gap = true)
        wallAlong(-4f - T / 2f, -14f, -8f, sage)
        wallAlong(4f + T / 2f, -14f, -8f, sage)
        wallAcross(-14f - T / 2f, -4f, 4f, sage)
    }

    /** A framed picture on a wall running along z, facing into the room ([inward] = +1 or -1). */
    private fun picture(px: Float, y: Float, z: Float, inward: Float, c: Color4) {
        block(px + inward * 0.02f, y, z, 0.03f, 0.42f, 0.56f, dark)
        block(px + inward * 0.04f, y + 0.04f, z, 0.02f, 0.34f, 0.48f, c)
        baker.blob(x + px + inward * 0.05f, y + 0.25f, z, 0.08f, white, rings = 3, sides = 6)
    }

    private fun window(px: Float, z: Float, inward: Float) {
        block(px + inward * 0.02f, 1.0f, z, 0.03f, 1.1f, 1.3f, hex(0xFFD9A0)) // sunrise
        block(px + inward * 0.04f, 1.0f, z, 0.02f, 0.5f, 1.3f, hex(0x9ED0F0))
        for (dz in listOf(-0.67f, 0f, 0.67f)) block(px + inward * 0.06f, 0.98f, z + dz, 0.04f, 1.16f, 0.06f, white)
        for (y in listOf(0.98f, 1.55f, 2.1f)) block(px + inward * 0.06f, y, z, 0.04f, 0.06f, 1.4f, white)
        for (dz in listOf(-0.86f, 0.86f)) block(px + inward * 0.1f, 0.75f, z + dz, 0.08f, 1.55f, 0.3f, hex(0xE86A6A))
    }

    private fun plant(cx: Float, z: Float) {
        baker.shadow(x + cx, z, 0.28f)
        baker.cylinder(x + cx, 0f, z, 0.34f, 0.13f, hex(0xC06A45), topRadius = 0.18f)
        for (k in 0 until 5) baker.blob(x + cx + cos(k * 1.3f) * 0.1f, 0.5f + k * 0.11f, z + sin(k * 1.3f) * 0.1f, 0.14f, if (k % 2 == 0) LEAF else hex(0x5CB56E))
        Obstacles.circle(x + cx, z, 0.22f)
    }

    private fun bedroom() {
        // Unmade bed, the reason you are late.
        block(-1.65f, 0f, 1.95f, 1.45f, 0.35f, 2.0f, oak)
        block(-1.65f, 0.35f, 1.95f, 1.38f, 0.18f, 1.92f, white)
        block(-1.65f, 0.53f, 1.6f, 1.42f, 0.09f, 1.25f, hex(0x5B7FC7))
        block(-1.3f, 0.6f, 1.3f, 0.7f, 0.08f, 0.6f, hex(0x6C90D8))
        block(-1.95f, 0.53f, 2.7f, 0.5f, 0.13f, 0.34f, white)
        block(-1.35f, 0.53f, 2.68f, 0.5f, 0.11f, 0.32f, hex(0xFFE0E6))
        block(-1.65f, 0f, 2.98f, 1.5f, 1.0f, 0.08f, dark)
        solidAt(-1.7f, 1.3f, -1.7f, 2.6f, 0.68f)
        // Nightstand with a very guilty alarm clock.
        block(-0.6f, 0f, 2.7f, 0.45f, 0.55f, 0.45f, dark)
        block(-0.6f, 0.55f, 2.7f, 0.24f, 0.18f, 0.12f, hex(0xE0483F))
        block(-0.6f, 0.59f, 2.63f, 0.18f, 0.1f, 0.02f, white)
        for (s in listOf(-0.09f, 0.09f)) baker.blob(x - 0.6f + s, 0.77f, 2.7f, 0.05f, metal, rings = 3, sides = 6)
        Obstacles.circle(x - 0.6f, 2.7f, 0.28f)
        // Wardrobe, one door open, a shirt escaping.
        block(2.15f, 0f, 2.2f, 0.65f, 2.1f, 1.4f, oak)
        for (dz in listOf(-0.35f, 0.35f)) {
            block(1.81f, 0.1f, 2.2f + dz, 0.04f, 1.9f, 0.66f, dark)
            block(1.77f, 1.0f, 2.2f + dz * 0.2f, 0.04f, 0.22f, 0.04f, metal)
        }
        block(1.75f, 0.5f, 1.75f, 0.05f, 0.5f, 0.22f, hex(0xF2C94C))
        solidAt(2.15f, 1.7f, 2.15f, 2.7f, 0.36f)
        // Desk and laptop on the right, rug, clutter.
        block(2.15f, 0.72f, -0.5f, 0.65f, 0.06f, 1.2f, oak)
        for (dz in listOf(-0.55f, 0.55f)) block(2.15f, 0f, -0.5f + dz, 0.6f, 0.72f, 0.06f, dark)
        block(2.15f, 0.78f, -0.5f, 0.3f, 0.02f, 0.42f, metal)
        block(2.34f, 0.8f, -0.5f, 0.03f, 0.3f, 0.42f, navy)
        solidAt(2.15f, -0.95f, 2.15f, -0.05f, 0.36f)
        block(0f, 0.005f, 0.7f, 2.2f, 0.012f, 1.6f, hex(0xD9677E))
        block(0f, 0.018f, 0.7f, 1.8f, 0.004f, 1.2f, hex(0xF2B5C0))
        for ((sx, sz) in listOf(0.9f to 1.9f, 1.15f to 1.75f)) block(sx, 0.01f, sz, 0.14f, 0.08f, 0.3f, hex(0xF08A24))
        window(-2.5f, 0.2f, 1f)
        picture(2.5f, 1.45f, 0.6f, -1f, hex(0x7BC47F))
        plant(-2.15f, -1.1f)
    }

    private fun hallway() {
        // Shoe rack and a row of shoes.
        block(-1.0f, 0f, -3.9f, 0.32f, 0.45f, 1.0f, dark)
        for ((i, c) in listOf(0xE0483F, 0x31456B, 0xF2C94C, 0x3E8E5A).withIndex()) block(-1.0f, 0.45f, -4.28f + i * 0.25f, 0.24f, 0.1f, 0.18f, hex(c.toLong()))
        solidAt(-1.0f, -4.3f, -1.0f, -3.5f, 0.18f)
        // Coats on hooks.
        block(1.17f, 1.6f, -3.2f, 0.04f, 0.08f, 1.0f, dark)
        for ((i, c) in listOf(0xC8392E, 0x2F7A4C, 0x6B3FB0).withIndex()) {
            block(1.09f, 0.8f, -3.55f + i * 0.35f, 0.14f, 0.82f, 0.26f, hex(c.toLong()))
        }
        picture(-1.2f, 1.45f, -5.4f, 1f, hex(0xF0AFC6))
        picture(1.2f, 1.45f, -5.9f, -1f, hex(0x8EC6E0))
        picture(-1.2f, 1.45f, -6.6f, 1f, hex(0xF2DE7E))
        plant(0.95f, -6.9f)
        block(0f, 0.005f, -4.8f, 0.9f, 0.012f, 4.4f, hex(0x8E4C5E))
    }

    private fun livingRoom() {
        // Sofa, rug and coffee table facing a TV.
        block(-2.5f, 0f, -8.55f, 2.2f, 0.42f, 0.8f, hex(0xD9822B))
        block(-2.5f, 0.42f, -8.22f, 2.2f, 0.55f, 0.24f, hex(0xC9741F))
        for (s in listOf(-1.02f, 1.02f)) block(-2.5f + s, 0.42f, -8.55f, 0.18f, 0.24f, 0.8f, hex(0xC9741F))
        for (s in listOf(-0.5f, 0.45f)) block(-2.5f + s, 0.45f, -8.45f, 0.45f, 0.34f, 0.16f, hex(0xF6E7C1))
        solidAt(-3.3f, -8.55f, -1.7f, -8.55f, 0.45f)
        block(-2.5f, 0.005f, -10.3f, 2.4f, 0.012f, 2.0f, navy)
        block(-2.5f, 0.3f, -10.2f, 1.0f, 0.07f, 0.55f, oak)
        for (s in listOf(-0.42f, 0.42f)) block(-2.5f + s, 0f, -10.2f, 0.06f, 0.3f, 0.45f, dark)
        baker.cylinder(x - 2.3f, 0.37f, -10.2f, 0.12f, 0.05f, white)
        solidAt(-2.85f, -10.2f, -2.15f, -10.2f, 0.3f)
        block(-2.5f, 0f, -13.7f, 1.7f, 0.45f, 0.45f, dark)
        block(-2.5f, 0.62f, -13.75f, 1.35f, 0.8f, 0.07f, hex(0x1F2330))
        block(-2.5f, 0.68f, -13.7f, 1.23f, 0.68f, 0.02f, hex(0x5FB0E8))
        block(-2.5f, 0.45f, -13.7f, 0.2f, 0.18f, 0.1f, hex(0x1F2330))
        solidAt(-3.2f, -13.7f, -1.8f, -13.7f, 0.26f)
        // Bookshelf.
        block(-3.82f, 0f, -12.0f, 0.34f, 1.9f, 1.2f, oak)
        val spines = listOf(0xC8392E, 0x34508C, 0x3E8E5A, 0xF2A93B, 0x7A4FC4)
        for (row in 0 until 4) for (k in 0 until 8) {
            block(-3.63f, 0.14f + row * 0.45f, -12.5f + k * 0.13f, 0.03f, 0.3f - (k % 3) * 0.04f, 0.09f, hex(spines[(k + row) % 5].toLong()))
        }
        solidAt(-3.8f, -12.5f, -3.8f, -11.5f, 0.24f)
        // The front door you need to get to.
        block(0f, 0f, -13.97f, 1.2f, 2.3f, 0.06f, white)
        block(0f, 0f, -13.93f, 1.0f, 2.18f, 0.05f, hex(0x8A4B2A))
        baker.blob(x + 0.34f, 1.05f, -13.87f, 0.05f, hex(0xF2C14E))
        block(0f, 1.55f, -13.9f, 0.5f, 0.34f, 0.02f, hex(0xFFD9A0))
        block(0f, 0.005f, -13.4f, 1.0f, 0.02f, 0.6f, hex(0x567A2C))
        // A clock that says you're very late.
        block(1.35f, 1.7f, -13.96f, 0.5f, 0.5f, 0.05f, dark)
        block(1.35f, 1.75f, -13.92f, 0.4f, 0.4f, 0.02f, white)
        block(1.35f, 1.93f, -13.9f, 0.03f, 0.16f, 0.01f, IRON)
        block(1.41f, 1.93f, -13.9f, 0.14f, 0.03f, 0.01f, hex(0xC8392E))
        plant(-3.5f, -13.4f)
        plant(3.5f, -8.5f)
    }

    private fun kitchen() {
        // Counter with sink and stove, fridge, and a breakfast table whose chairs you can knock.
        block(3.7f, 0f, -11.3f, 0.6f, 0.9f, 3.0f, white)
        block(3.68f, 0.9f, -11.3f, 0.66f, 0.05f, 3.06f, hex(0x6E7078))
        for (k in 0 until 4) {
            block(3.39f, 0.08f, -12.45f + k * 0.76f, 0.03f, 0.74f, 0.68f, hex(0x7FB3A6))
            block(3.36f, 0.68f, -12.45f + k * 0.76f, 0.03f, 0.04f, 0.22f, metal)
        }
        block(3.65f, 0.95f, -10.4f, 0.4f, 0.015f, 0.6f, metal)
        baker.cylinder(x + 3.85f, 0.95f, -10.4f, 0.26f, 0.025f, metal)
        for (dz in listOf(-0.18f, 0.18f)) baker.cylinder(x + 3.65f, 0.955f, -12.0f + dz, 0.02f, 0.12f, IRON)
        baker.cylinder(x + 3.65f, 0.975f, -11.82f, 0.1f, 0.14f, hex(0xC8392E))
        block(3.85f, 1.6f, -11.3f, 0.3f, 0.65f, 2.6f, hex(0x7FB3A6))
        solidAt(3.7f, -12.7f, 3.7f, -9.9f, 0.34f)
        block(3.62f, 0f, -13.55f, 0.72f, 1.85f, 0.7f, metal)
        block(3.24f, 0.9f, -13.35f, 0.04f, 0.6f, 0.05f, IRON)
        block(3.245f, 1.45f, -13.65f, 0.02f, 0.2f, 0.2f, hex(0xF2C94C))
        Obstacles.circle(x + 3.62f, -13.55f, 0.45f)
        val tx = 1.55f
        val tz = -11.1f
        baker.shadow(x + tx, tz, 0.7f)
        baker.cylinder(x + tx, 0f, tz, 0.72f, 0.08f, dark)
        baker.cylinder(x + tx, 0.72f, tz, 0.06f, 0.55f, oak, sides = 16)
        baker.cylinder(x + tx - 0.2f, 0.78f, tz + 0.1f, 0.03f, 0.16f, white)
        baker.cylinder(x + tx + 0.18f, 0.78f, tz - 0.14f, 0.16f, 0.06f, hex(0x34508C))
        block(tx + 0.1f, 0.78f, tz + 0.2f, 0.18f, 0.03f, 0.14f, hex(0xD9974C))
        Obstacles.circle(x + tx, tz, 0.55f)
        for ((dx, dz, yaw) in listOf(Triple(0f, 0.85f, 3.14f), Triple(0f, -0.85f, 0f), Triple(-0.85f, 0f, 1.57f), Triple(0.85f, 0f, -1.57f))) {
            chairs.place(parent, Chair(x + tx + dx, tz + dz, yaw).also { Obstacles.chairs.add(it) })
        }
    }
}
