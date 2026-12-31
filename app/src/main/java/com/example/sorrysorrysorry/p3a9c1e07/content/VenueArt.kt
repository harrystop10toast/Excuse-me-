package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Obstacles
import com.example.sorrysorrysorry.p3a9c1e07.game.Stores
import com.example.sorrysorrysorry.p3a9c1e07.game.Venue
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.yield

private fun rgb(v: Long) = Color4(((v shr 16) and 255) / 255f, ((v shr 8) and 255) / 255f, (v and 255) / 255f, 1f)

private val TRUNK = rgb(0x7A5233)
private val LEAVES = listOf(rgb(0x3FA85A), rgb(0x58BF66), rgb(0x2F8F55), rgb(0xF29BC1))
private val STONE = rgb(0xB9BCC6)
private val WATER = rgb(0x5BB6F2)
private val PAPER = rgb(0xF6F1E6)
private val METALWORK = rgb(0x2C2C38)
private val TIMBER = rgb(0xB0784A)
private val GLOW = rgb(0xFFE38A)

/** Builds one venue's scenery and hitboxes. Positions are given relative to its centre line. */
internal class VenueArt(private val venue: Venue) {
    private val baker = Baker()
    private val cx = venue.x
    private val w = venue.halfWidth
    private val len = venue.length
    private val rnd = Random(venue.ordinal * 97 + 13)

    suspend fun build(parent: Entity) {
        baker.clearShops = true
        when (venue) {
            Venue.PARK -> park()
            Venue.FAIR -> fair()
            Venue.SCHOOL -> school()
            Venue.PET_STREET -> petStreet()
            Venue.HOSPITAL -> hospital()
            Venue.OFFICE -> office()
            Venue.NIGHT_MARKET -> nightMarket()
        }
        yield()
        baker.clearShops = false
        for (store in Stores.all) if (store.x > Venue.EDGE && Venue.at(store.x) == venue) StoreArt(store, baker).build(parent)
        baker.bake(parent)
    }

    // ---------- Building blocks ----------

    private fun block(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, c: Color4, yaw: Float = 0f) =
        baker.box(cx + x, y + sy / 2f, z, sx, sy, sz, c, yaw, bottom = y > 1.4f)

    private fun post(x: Float, y: Float, z: Float, h: Float, r: Float, c: Color4, top: Float = r) =
        baker.cylinder(cx + x, y, z, h, r, c, top)

    private fun ball(x: Float, y: Float, z: Float, r: Float, c: Color4, squash: Float = 1f) = baker.blob(cx + x, y, z, r, c, squash)

    private fun solidAt(x: Float, z: Float, r: Float) = Obstacles.circle(cx + x, z, r)

    private fun shade(x: Float, z: Float, rx: Float, rz: Float = rx) = baker.shadow(cx + x, z, rx, rz)

    private fun ground(c: Color4, path: Color4? = null) {
        val mid = (Venue.BACK - len) / 2f
        block(0f, -0.06f, mid, w * 2f + 24f, 0.05f, len + Venue.BACK + 24f, c)
        if (path != null) block(0f, -0.04f, mid, 3.6f, 0.05f, len + Venue.BACK, path)
    }

    /** Calls [at] every [step] metres along the route. */
    private fun along(step: Float, from: Float = 0f, at: (Float, Int) -> Unit) {
        var z = from
        var i = 0
        while (z > -len - 1f) {
            at(z, i)
            z -= step
            i++
        }
    }

    private fun fence(c: Color4, height: Float = 0.9f) {
        for (s in listOf(-1f, 1f)) {
            along(1.1f, Venue.BACK) { z, _ -> block(s * (w + 0.1f), 0f, z, 0.1f, height, 0.1f, c) }
            block(s * (w + 0.1f), height - 0.2f, (Venue.BACK - len) / 2f, 0.06f, 0.1f, len + Venue.BACK, c)
        }
        along(0f.coerceAtLeast(1f), Venue.BACK) { _, _ -> }
        var x = -w
        while (x <= w) {
            block(x, 0f, Venue.BACK + 0.1f, 0.1f, height, 0.1f, c)
            block(x, 0f, -len - 0.1f, 0.1f, height, 0.1f, c)
            x += 1.1f
        }
    }

    private fun tree(x: Float, z: Float, leaves: Color4 = LEAVES[rnd.nextInt(3)], solid: Boolean = false) {
        shade(x, z, 1f)
        post(x, 0f, z, 1.6f, 0.17f, TRUNK)
        ball(x, 2.3f, z, 1.05f, leaves, 0.85f)
        ball(x + 0.5f, 1.95f, z + 0.3f, 0.6f, leaves)
        if (solid) solidAt(x, z, 0.3f)
    }

    private fun flowers(x: Float, z: Float) {
        block(x, 0f, z, 1.6f, 0.16f, 0.8f, TRUNK)
        for (i in 0 until 6) ball(x - 0.6f + i * 0.24f, 0.27f, z + if (i % 2 == 0) 0.18f else -0.18f, 0.1f, PALETTE[rnd.nextInt(PALETTE.size)])
        solidAt(x - 0.4f, z, 0.45f)
        solidAt(x + 0.4f, z, 0.45f)
    }

    private fun bench(x: Float, z: Float, c: Color4 = TIMBER) {
        block(x, 0.42f, z, 1.5f, 0.09f, 0.45f, c)
        block(x, 0.55f, z - 0.24f, 1.5f, 0.45f, 0.07f, c)
        for (s in listOf(-0.65f, 0.65f)) block(x + s, 0f, z, 0.08f, 0.42f, 0.4f, METALWORK)
        solidAt(x - 0.45f, z, 0.35f)
        solidAt(x + 0.45f, z, 0.35f)
    }

    private fun lamp(x: Float, z: Float, c: Color4 = GLOW) {
        post(x, 0f, z, 3f, 0.06f, METALWORK)
        ball(x, 3.15f, z, 0.22f, c)
        baker.halo(cx + x, 3.15f, z, 0.55f)
        solidAt(x, z, 0.15f)
    }

    /** A market stall with a striped awning. */
    private fun stall(x: Float, z: Float, canopy: Color4, goods: Color4) {
        shade(x, z, 1.2f, 0.7f)
        block(x, 0f, z, 1.9f, 0.9f, 0.8f, TIMBER)
        for (s in listOf(-0.9f, 0.9f)) block(x + s, 0f, z - 0.35f, 0.08f, 2.3f, 0.08f, METALWORK)
        for (k in 0 until 6) block(x - 0.9f + k * 0.36f, 2.3f, z - 0.05f, 0.36f, 0.14f, 1.2f, if (k % 2 == 0) canopy else PAPER)
        for (i in 0 until 6) ball(x - 0.7f + i * 0.28f, 1f, z + 0.05f, 0.11f, goods)
        solidAt(x - 0.55f, z, 0.5f)
        solidAt(x + 0.55f, z, 0.5f)
    }

    /** A front wall with a door, the destination of several routes. */
    private fun facade(z: Float, width: Float, height: Float, wall: Color4, trim: Color4, door: Color4) {
        block(0f, 0f, z, width, height, 0.4f, wall)
        block(0f, height, z, width + 0.4f, 0.3f, 0.7f, trim)
        block(0f, 0f, z + 0.22f, 1.6f, 2.4f, 0.08f, door)
        block(0f, 2.4f, z + 0.22f, 1.9f, 0.2f, 0.14f, trim)
        ball(0.55f, 1.15f, z + 0.32f, 0.07f, GLOW)
        for (s in listOf(-1f, 1f)) {
            block(s * width * 0.3f, 1.2f, z + 0.22f, 1.5f, 1.3f, 0.06f, trim)
            block(s * width * 0.3f, 1.3f, z + 0.25f, 1.3f, 1.1f, 0.05f, rgb(0xFFE9A8))
        }
    }

    // ---------- Level 4: park to picnic ----------

    private suspend fun park() {
        ground(rgb(0x6CC873), rgb(0xD9C493))
        fence(PAPER)
        along(4.5f) { z, i ->
            for (s in listOf(-1f, 1f)) tree(s * (w + 1.6f + rnd.nextFloat() * 4f), z + rnd.nextFloat() * 2f, LEAVES[if (rnd.nextInt(5) == 0) 3 else rnd.nextInt(3)])
            if (i % 2 == 1) bench(if (i % 4 == 1) -w + 1.2f else w - 1.2f, z)
        }
        yield()
        along(9f, -8f) { z, i -> flowers(if (i % 2 == 0) 2.6f else -2.6f, z) }
        tree(-1.2f, -18f, solid = true)
        // The duck pond.
        post(-3.2f, 0f, -38f, 0.18f, 2.5f, STONE)
        post(-3.2f, 0f, -38f, 0.2f, 2.2f, WATER)
        for (i in 0 until 4) {
            val x = -3.2f + cos(i * 1.7f) * 1.3f
            val z = -38f + sin(i * 1.7f) * 1.3f
            ball(x, 0.32f, z, 0.2f, GLOW, 0.7f)
            ball(x + 0.14f, 0.47f, z, 0.11f, GLOW)
            block(x + 0.26f, 0.43f, z, 0.1f, 0.05f, 0.08f, rgb(0xF2872C))
        }
        for (i in 0 until 10) solidAt(-3.2f + cos(i * 0.628f) * 1.8f, -38f + sin(i * 0.628f) * 1.8f, 0.6f)
        // The picnic: a checked blanket, a basket and hungry friends.
        for (i in 0 until 6) for (j in 0 until 4) block(-1.5f + i * 0.6f, 0.01f, -60.9f + j * 0.6f, 0.6f, 0.02f, 0.6f, if ((i + j) % 2 == 0) rgb(0xE8505B) else PAPER)
        block(0f, 0.04f, -60.2f, 0.7f, 0.4f, 0.45f, TIMBER)
        for ((i, x) in listOf(-2.2f, 2.2f, 0.9f).withIndex()) {
            val z = if (i == 2) -61.6f else -59.8f
            post(x, 0f, z, 0.8f, 0.24f, PALETTE[i + 2])
            ball(x, 1.02f, z, 0.24f, rgb(0xF2C19B))
            for (s in listOf(-0.09f, 0.09f)) ball(x + s, 1.06f, z + 0.22f, 0.035f, METALWORK)
        }
    }

    // ---------- Level 5: fair to the fountain ----------

    private suspend fun fair() {
        ground(rgb(0xD8B98A), rgb(0xE9D3AE))
        fence(PALETTE[0])
        along(7f, -2f) { z, i ->
            for (s in listOf(-1f, 1f)) {
                // Big striped tents beyond the fence.
                val x = s * (w + 3.4f)
                val c = PALETTE[(i + if (s > 0) 2 else 0) % PALETTE.size]
                post(x, 0f, z, 2f, 2.1f, PAPER)
                for (k in 0 until 8) block(x + cos(k * 0.785f) * 2.1f, 0f, z + sin(k * 0.785f) * 2.1f, 0.35f, 2f, 0.35f, c)
                post(x, 2f, z, 1.7f, 2.4f, c, 0f)
                ball(x, 3.85f, z, 0.16f, GLOW)
            }
        }
        yield()
        along(9f, -7f) { z, i ->
            val x = if (i % 2 == 0) -w + 1.5f else w - 1.5f
            stall(x, z, PALETTE[(i * 2) % PALETTE.size], PALETTE[(i + 1) % PALETTE.size])
            // A bunch of balloons tied to each stall.
            for (k in 0 until 4) {
                block(x + 1.15f, 1f, z, 0.015f, 1.5f + k * 0.12f, 0.015f, PAPER)
                ball(x + 1.15f + sin(k * 2.1f) * 0.22f, 2.6f + k * 0.18f, z + cos(k * 2.1f) * 0.22f, 0.2f, PALETTE[k + 1])
            }
        }
        // The big wheel.
        val wx = w + 8f
        for (k in 0 until 24) {
            val a = k * 2f * PI.toFloat() / 24f
            block(wx, 7f + sin(a) * 6f, -42f + cos(a) * 6f, 0.25f, 0.35f, 1.7f, PAPER)
            if (k % 3 == 0) {
                block(wx, 6.2f + sin(a) * 6f, -42f + cos(a) * 6f, 1.1f, 0.8f, 0.9f, PALETTE[(k / 3) % PALETTE.size])
                for (t in 1..5) block(wx, 7f + sin(a) * t, -42f + cos(a) * t, 0.12f, 0.12f, 0.12f, STONE)
            }
        }
        for (s in listOf(-2.4f, 2.4f)) block(wx, 0f, -42f + s, 0.5f, 7f, 0.5f, METALWORK)
        // The fountain.
        post(0f, 0f, -61.5f, 0.5f, 2f, STONE)
        post(0f, 0f, -61.5f, 0.52f, 1.75f, WATER)
        post(0f, 0.5f, -61.5f, 1.2f, 0.25f, STONE)
        post(0f, 1.6f, -61.5f, 0.2f, 0.85f, STONE)
        for (k in 0 until 10) ball(cos(k * 0.628f) * 1.1f, 1.45f + (k % 2) * 0.2f, -61.5f + sin(k * 0.628f) * 1.1f, 0.12f, WATER)
        ball(0f, 2.4f, -61.5f, 0.3f, WATER, 1.6f)
        for (i in 0 until 10) solidAt(cos(i * 0.628f) * 1.5f, -61.5f + sin(i * 0.628f) * 1.5f, 0.55f)
    }

    // ---------- Level 6: school gate to library ----------

    private suspend fun school() {
        ground(rgb(0x8F93A1), rgb(0xA6AAB6))
        fence(METALWORK, 1.4f)
        // The school building down one side.
        along(6f) { z, i ->
            val x = -w - 2.6f
            block(x, 0f, z, 3f, 5.5f, 5.8f, rgb(0xC8654E))
            block(x, 5.5f, z, 3.4f, 0.4f, 6f, PAPER)
            for (row in 0..1) for (col in listOf(-1.5f, 1.5f)) block(x + 1.52f, 1f + row * 2.3f, z + col, 0.08f, 1.3f, 1.5f, if ((i + row) % 3 == 0) GLOW else WATER)
            tree(w + 2f + rnd.nextFloat() * 3f, z)
        }
        yield()
        // Lockers, hopscotch and hoops.
        along(12f, -10f) { z, _ ->
            for (k in 0 until 4) block(w - 0.35f, 0f, z - k * 0.62f, 0.5f, 1.7f, 0.6f, PALETTE[(k + 2) % PALETTE.size])
            for (k in 0 until 4) solidAt(w - 0.35f, z - k * 0.62f, 0.35f)
        }
        for (i in 0 until 8) block(if (i % 3 == 2) -3.3f else -2.9f, 0.02f, -17f - i * 0.65f, 0.6f, 0.01f, 0.6f, PALETTE[i % PALETTE.size])
        for (z in listOf(-40f, -50f)) {
            post(2.8f, 0f, z, 2.9f, 0.09f, METALWORK)
            block(2.8f, 2.7f, z, 1.3f, 0.85f, 0.08f, PAPER)
            post(2.8f, 2.7f, z + 0.35f, 0.04f, 0.28f, rgb(0xF2872C))
            solidAt(2.8f, z, 0.2f)
        }
        for ((x, z) in listOf(-2f to -30f, 1.5f to -56f)) bench(x, z)
        // The library: steps, columns and a great many books.
        val lz = -len + 0.2f
        facade(lz, w * 2f, 4.6f, rgb(0xE8DCC3), rgb(0x8C7356), rgb(0x6B3F2A))
        for (s in listOf(-3.6f, -1.4f, 1.4f, 3.6f)) post(s, 0f, lz + 1f, 3.9f, 0.24f, PAPER)
        block(0f, 3.9f, lz + 0.8f, 8.4f, 0.5f, 0.9f, PAPER)
        for (i in 0 until 14) block(-2.6f + i * 0.4f, 3.98f, lz + 1.3f, 0.3f, 0.34f, 0.06f, PALETTE[i % PALETTE.size])
        solidAt(-3.6f, lz + 1f, 0.3f)
        solidAt(3.6f, lz + 1f, 0.3f)
    }

    // ---------- Level 7: pet shop to flat ----------

    private suspend fun petStreet() {
        ground(rgb(0x55555F), rgb(0xBDBAC6))
        val walls = listOf(rgb(0xE59A8A), rgb(0x8FBFA0), rgb(0xE8C66A), rgb(0x9AA8D8), rgb(0xC79BC9))
        along(5f) { z, i ->
            for (s in listOf(-1f, 1f)) {
                val x = s * (w + 1.6f)
                val wall = walls[(i + if (s > 0) 2 else 0) % walls.size]
                val h = 4.5f + rnd.nextFloat() * 2.5f
                block(x, 0f, z, 3f, h, 4.9f, wall)
                block(x, h, z, 3.3f, 0.25f, 5f, METALWORK)
                val face = s * (w + 0.08f)
                block(face, 0.7f, z + 0.6f, 0.06f, 1.5f, 2.6f, WATER) // shop window
                block(face, 0f, z - 1.6f, 0.06f, 2.2f, 0.9f, TIMBER) // door
                block(s * (w - 0.25f), 2.4f, z, 0.7f, 0.12f, 4.4f, PALETTE[(i + 1) % PALETTE.size]) // awning
                for (k in listOf(-1f, 1f)) block(face, 3.2f, z + k, 0.06f, 0.9f, 0.9f, GLOW)
                // Fish and paws in the pet shop's window.
                if (i % 3 == 0) for (k in 0 until 4) ball(s * (w + 0.02f), 1.1f + (k % 2) * 0.5f, z - 0.4f + k * 0.55f, 0.13f, rgb(0xF2872C), 0.7f)
            }
        }
        yield()
        along(8f, -9f) { z, i ->
            val x = if (i % 2 == 0) -w + 0.8f else w - 0.8f
            when (i % 4) {
                0 -> flowers(x, z)
                1 -> { // bike rack
                    for (k in 0 until 3) {
                        for (f in listOf(-0.45f, 0.45f)) post(x + f, 0f, z - k * 0.5f, 0.62f, 0.05f, METALWORK)
                        block(x, 0.5f, z - k * 0.5f, 1f, 0.06f, 0.06f, PALETTE[k])
                    }
                    solidAt(x, z - 0.5f, 0.75f)
                }
                2 -> stall(x, z, PALETTE[5], PALETTE[0])
                else -> { // post box
                    block(x, 0f, z, 0.55f, 1.2f, 0.45f, rgb(0xD8323E))
                    block(x, 1.2f, z, 0.62f, 0.14f, 0.52f, METALWORK)
                    solidAt(x, z, 0.4f)
                }
            }
            lamp(if (i % 2 == 0) w - 0.3f else -w + 0.3f, z - 3f)
        }
        facade(-len + 0.2f, w * 2f, 5f, rgb(0x7FA7D9), PAPER, rgb(0xC9404E))
    }

    // ---------- Level 8: hospital ----------

    private suspend fun hospital() {
        interior(rgb(0xDDE6E8), rgb(0xCBD8DC), rgb(0xF4F8F8), rgb(0x3FA7A0))
        yield()
        along(6f, -4f) { z, i ->
            for (s in listOf(-1f, 1f)) {
                val x = s * (w - 0.08f)
                block(x, 0f, z, 0.1f, 2.3f, 1.2f, rgb(0x7FC3C0)) // ward doors
                ball(s * (w - 0.18f), 1.1f, z + 0.4f, 0.06f, METALWORK)
                block(x, 2.45f, z, 0.1f, 0.35f, 0.5f, PAPER)
            }
            val s = if (i % 2 == 0) -1f else 1f
            when (i % 3) {
                0 -> { // a spare bed parked in the corridor
                    block(s * (w - 0.7f), 0.55f, z - 3f, 1f, 0.25f, 2f, PAPER)
                    block(s * (w - 0.7f), 0.8f, z - 3.6f, 0.8f, 0.18f, 0.5f, rgb(0x9FD0F0))
                    for (dx in listOf(-0.4f, 0.4f)) for (dz in listOf(-0.9f, 0.9f)) block(s * (w - 0.7f) + dx, 0f, z - 3f + dz, 0.08f, 0.55f, 0.08f, STONE)
                    solidAt(s * (w - 0.7f), z - 2.4f, 0.6f)
                    solidAt(s * (w - 0.7f), z - 3.6f, 0.6f)
                }
                1 -> bench(s * (w - 1f), z - 3f, rgb(0x3FA7A0))
                else -> { // drip stand and plant
                    post(s * (w - 0.5f), 0f, z - 3f, 0.4f, 0.25f, rgb(0xC0704A))
                    ball(s * (w - 0.5f), 0.8f, z - 3f, 0.4f, LEAVES[1])
                    solidAt(s * (w - 0.5f), z - 3f, 0.3f)
                }
            }
        }
        // Reception desk and the red cross at Ward 8.
        block(-3.2f, 0f, -22f, 2.4f, 1.05f, 0.7f, PAPER)
        block(-3.2f, 1.05f, -22f, 2.6f, 0.08f, 0.85f, rgb(0x3FA7A0))
        solidAt(-3.9f, -22f, 0.6f)
        solidAt(-2.6f, -22f, 0.6f)
        val end = -len + 0.15f
        block(0f, 0f, end + 0.1f, 2.4f, 2.4f, 0.1f, rgb(0x7FC3C0))
        block(0f, 2.55f, end + 0.2f, 0.25f, 0.8f, 0.06f, rgb(0xD8323E))
        block(0f, 2.83f, end + 0.22f, 0.8f, 0.25f, 0.06f, rgb(0xD8323E))
    }

    /** Floor tiles, walls, ceiling and ceiling lights for the indoor venues. */
    private fun interior(tileA: Color4, tileB: Color4, wall: Color4, stripe: Color4) {
        along(1.2f, Venue.BACK) { z, i ->
            var x = -w
            var j = 0
            while (x < w - 0.01f) {
                val s = minOf(1.2f, w - x)
                block(x + s / 2f, -0.05f, z - 0.6f, s, 0.05f, 1.2f, if ((i + j) % 2 == 0) tileA else tileB)
                x += s
                j++
            }
        }
        val mid = (Venue.BACK - len) / 2f
        val full = len + Venue.BACK
        for (s in listOf(-1f, 1f)) {
            block(s * (w + 0.1f), 0f, mid, 0.2f, 3.2f, full, wall)
            block(s * (w - 0.02f), 0.9f, mid, 0.04f, 0.16f, full, stripe)
        }
        block(0f, 0f, Venue.BACK + 0.1f, w * 2f, 3.2f, 0.2f, wall)
        block(0f, 0f, -len - 0.1f, w * 2f, 3.2f, 0.2f, wall)
        block(0f, 3.2f, mid, w * 2f + 0.4f, 0.1f, full + 0.4f, PAPER)
        along(5f, -1f) { z, _ -> block(0f, 3.14f, z, 1.6f, 0.06f, 0.5f, GLOW) }
    }

    // ---------- Level 9: the office party ----------

    private suspend fun office() {
        interior(rgb(0x6F7FA3), rgb(0x687798), rgb(0xE9E2D4), rgb(0xE0A458))
        yield()
        // The bakery counter where you start.
        block(-3.6f, 0f, 1f, 2f, 1f, 0.7f, TIMBER)
        for (i in 0 until 4) ball(-4.3f + i * 0.45f, 1.15f, 1f, 0.18f, rgb(0xD99A52), 0.6f)
        solidAt(-3.6f, 1f, 0.9f)
        along(7f, -8f) { z, i ->
            for (s in listOf(-1f, 1f)) {
                if ((i + if (s > 0) 1 else 0) % 2 == 0) { // a desk with a screen
                    val x = s * (w - 1.2f)
                    block(x, 0.72f, z, 1.7f, 0.07f, 0.9f, TIMBER)
                    for (d in listOf(-0.75f, 0.75f)) block(x + d, 0f, z, 0.08f, 0.72f, 0.8f, METALWORK)
                    block(x, 0.8f, z - 0.2f, 0.7f, 0.45f, 0.05f, METALWORK)
                    block(x, 0.83f, z - 0.17f, 0.62f, 0.38f, 0.02f, WATER)
                    solidAt(x - 0.45f, z, 0.55f)
                    solidAt(x + 0.45f, z, 0.55f)
                } else { // a partition and a plant
                    block(s * (w - 0.9f), 0f, z, 1.6f, 1.4f, 0.1f, rgb(0x9AB3A0))
                    post(s * (w - 0.4f), 0f, z + 0.7f, 0.4f, 0.22f, rgb(0xC0704A))
                    ball(s * (w - 0.4f), 0.75f, z + 0.7f, 0.35f, LEAVES[0])
                    solidAt(s * (w - 0.9f), z, 0.7f)
                }
            }
        }
        // Water cooler.
        block(3f, 0f, -48f, 0.5f, 1f, 0.5f, PAPER)
        post(3f, 1f, -48f, 0.5f, 0.2f, WATER)
        solidAt(3f, -48f, 0.35f)
        // The party: a long table, bunting and balloons.
        val pz = -len + 1.6f
        block(0f, 0f, pz, 3.6f, 0.78f, 1f, PAPER)
        for (i in 0 until 7) ball(-1.5f + i * 0.5f, 0.9f, pz, 0.12f, PALETTE[i % PALETTE.size])
        for (i in -1..1) solidAt(i * 1.2f, pz, 0.6f)
        for (i in 0 until 16) block(-w + 0.5f + i * 0.8f, 2.55f - 0.18f * sin(i * PI.toFloat() / 15f), pz, 0.3f, 0.34f, 0.04f, PALETTE[i % PALETTE.size])
        for (s in listOf(-1f, 1f)) for (k in 0 until 4) ball(s * (2.4f + k * 0.35f), 1.9f + (k % 2) * 0.4f, pz - 0.5f, 0.26f, PALETTE[(k + 1) % PALETTE.size])
    }

    // ---------- Level 10: night market to Grandma's house ----------

    private suspend fun nightMarket() {
        ground(rgb(0x3D3550), rgb(0x6A5A72))
        fence(rgb(0x5A3B55))
        // Dark houses with lit windows all round.
        along(6f) { z, i ->
            for (s in listOf(-1f, 1f)) {
                val x = s * (w + 3f)
                val h = 3.5f + rnd.nextFloat() * 3f
                block(x, 0f, z, 3f, h, 5.6f, if (i % 2 == 0) rgb(0x2B2A4A) else rgb(0x3A2C4C))
                block(x, h, z, 3.4f, 0.3f, 5.8f, METALWORK)
                for (k in listOf(-1.4f, 1.2f)) if (rnd.nextInt(3) > 0) block(s * (w + 1.46f), 1.2f + rnd.nextInt(2) * 1.5f, z + k, 0.06f, 0.8f, 0.8f, GLOW)
            }
        }
        yield()
        along(7.5f, -6f) { z, i ->
            stall(if (i % 2 == 0) -w + 1.4f else w - 1.4f, z, PALETTE[i % PALETTE.size], PALETTE[(i + 3) % PALETTE.size])
            // Strings of lanterns across the street.
            var x = -w
            var k = 0
            while (x <= w) {
                val y = 3.3f - 0.35f * sin((x + w) / (2f * w) * PI.toFloat())
                ball(x, y, z - 3.5f, 0.2f, if (k % 2 == 0) rgb(0xFF6B4A) else GLOW, 1.25f)
                baker.halo(cx + x, y, z - 3.5f, 0.42f, pool = k % 3 == 1)
                block(x, y + 0.34f, z - 3.5f, 1.2f, 0.02f, 0.02f, METALWORK)
                x += 1.2f
                k++
            }
        }
        // The old gate.
        for (s in listOf(-3.6f, 3.6f)) {
            block(s, 0f, -68f, 0.6f, 3.8f, 0.6f, rgb(0xB5303C))
            solidAt(s, -68f, 0.5f)
        }
        block(0f, 3.8f, -68f, 8.8f, 0.45f, 0.8f, rgb(0xB5303C))
        block(0f, 4.25f, -68f, 9.6f, 0.2f, 1f, METALWORK)
        // Grandma's cottage: warm windows, a chimney and roses.
        val end = -len + 0.3f
        facade(end, 8f, 3.2f, rgb(0xF0C9A8), rgb(0x8A4B3A), rgb(0x4F8A5B))
        for (i in 0 until 7) block(0f, 3.5f + i * 0.28f, end, 8.4f - i * 1.15f, 0.28f, 0.9f, rgb(0x9C3F38))
        block(2.4f, 3.5f, end, 0.6f, 1.9f, 0.6f, rgb(0x7A4A40))
        for (i in 0 until 3) ball(2.4f + i * 0.25f, 5.8f + i * 0.45f, end, 0.2f + i * 0.08f, STONE)
        for (s in listOf(-1f, 1f)) flowers(s * 2.4f, end + 1.1f)
        for (s in listOf(-1.3f, 1.3f)) lamp(s, end + 1f)
    }

    @Suppress("unused")
    private fun point(x: Float, y: Float, z: Float) = Vector3(cx + x, y, z)
}
