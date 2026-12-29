package com.example.sorrysorrysorry.p3a9c1e07.game

import kotlin.math.abs
import kotlin.math.sqrt

/** What you can pick up. [sign] is the shop that hands it out. */
enum class Treat(val sign: String) {
    REFILL("TOP-UP BAR"),
    SWEETS("SORRY SWEETS"),
    SNEAKERS("QUICK KICKS"),
    WRAP("PARCEL POST"),
}

/**
 * A walk-in shop. ([x], [z]) is the middle of its doorway, ([ix], [iz]) points into the shop (along
 * an axis). Inside, "u" runs along the front and "v" runs inward from the door.
 * People can't follow you in, so it's also somewhere to catch your breath.
 */
class Store(val x: Float, val z: Float, val ix: Float, val iz: Float, val treat: Treat) {
    fun wx(u: Float, v: Float) = x - iz * u + ix * v
    fun wz(u: Float, v: Float) = z + ix * u + iz * v
    fun u(px: Float, pz: Float) = (px - x) * -iz + (pz - z) * ix
    fun v(px: Float, pz: Float) = (px - x) * ix + (pz - z) * iz

    /** An axis-aligned rectangle given in (u, v). */
    class Rect(val x0: Float, val x1: Float, val z0: Float, val z1: Float)

    fun rect(u0: Float, u1: Float, v0: Float, v1: Float): Rect {
        val ax = wx(u0, v0)
        val bx = wx(u1, v1)
        val az = wz(u0, v0)
        val bz = wz(u1, v1)
        return Rect(minOf(ax, bx), maxOf(ax, bx), minOf(az, bz), maxOf(az, bz))
    }

    /** The walls and the counter: what you can't walk through. */
    val solids: List<Rect> by lazy {
        val half = WIDTH / 2f
        listOf(
            rect(-half, half, DEPTH - WALL, DEPTH),
            rect(-half, -half + WALL, 0f, DEPTH),
            rect(half - WALL, half, 0f, DEPTH),
            rect(-half, -DOOR / 2f, 0f, WALL),
            rect(DOOR / 2f, half, 0f, WALL),
            rect(-1.1f, 1.1f, DEPTH - 1.15f, DEPTH - 0.75f),
        )
    }

    companion object {
        const val WIDTH = 4.6f
        const val DEPTH = 3.6f
        const val DOOR = 1.8f
        const val WALL = 0.16f
    }
}

/** Something floating there for the taking. */
class Pickup(val x: Float, val z: Float, val treat: Treat, val store: Store?)

object Stores {
    /** In town (Levels 2, 3 and Endless): two in one building by your route, one near the bus stop. */
    private val town = listOf(
        Store(6.65f, -11f, 1f, 0f, Treat.REFILL),
        Store(6.65f, -19.5f, 1f, 0f, Treat.WRAP),
        Store(-19.5f, -66.65f, 0f, -1f, Treat.SNEAKERS),
    )

    /** Three per venue, against alternate sides, between the checkpoints. */
    private val venues = Venue.entries.flatMap { venue ->
        val extras = listOf(Treat.SWEETS, Treat.SNEAKERS, Treat.WRAP)
        val treats = listOf(extras[venue.ordinal % 3], Treat.REFILL, extras[(venue.ordinal + 1) % 3])
        listOf(0.17f, 0.48f, 0.8f).mapIndexed { i, along ->
            val side = if (i % 2 == 0) -1f else 1f
            Store(venue.x + side * (venue.halfWidth - Store.DEPTH), -venue.length * along, side, 0f, treats[i])
        }
    }

    val all: List<Store> = town + venues

    val pickups: List<Pickup> = all.map { Pickup(it.wx(0f, Store.DEPTH - 1.6f), it.wz(0f, Store.DEPTH - 1.6f), it.treat, it) } +
        // At home it's just lying around.
        Pickup(HouseMap.X - 1.7f, -0.3f, Treat.SNEAKERS, null) +
        Pickup(HouseMap.X - 2.6f, -9.3f, Treat.WRAP, null)

    /** The shop standing on (x, z), give or take [margin]. */
    fun at(x: Float, z: Float, margin: Float = 0f): Store? = all.firstOrNull {
        abs(it.x - x) < 8f && abs(it.z - z) < 8f &&
            abs(it.u(x, z)) < Store.WIDTH / 2f + margin && it.v(x, z) > -margin && it.v(x, z) < Store.DEPTH + margin
    }

    /** True where a shop has hollowed out a building: the doorway and everything inside. */
    fun open(x: Float, z: Float): Boolean = all.any {
        val u = abs(it.u(x, z))
        val v = it.v(x, z)
        (v in -1f..Store.DEPTH && u < Store.DOOR / 2f) || (v in 0f..Store.DEPTH && u < Store.WIDTH / 2f)
    }

    /** Slides a body of [radius] along walls and counters. */
    fun pushOut(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var px = x
        var pz = z
        for (s in all) {
            if (abs(s.x - px) > 8f || abs(s.z - pz) > 8f) continue
            for (r in s.solids) {
                val nx = px.coerceIn(r.x0, r.x1)
                val nz = pz.coerceIn(r.z0, r.z1)
                val dx = px - nx
                val dz = pz - nz
                val d2 = dx * dx + dz * dz
                if (d2 >= radius * radius) continue
                if (d2 > 1e-8f) {
                    val d = sqrt(d2)
                    px = nx + dx / d * radius
                    pz = nz + dz / d * radius
                } else {
                    val left = px - r.x0
                    val right = r.x1 - px
                    val back = pz - r.z0
                    val front = r.z1 - pz
                    when (minOf(minOf(left, right), minOf(back, front))) {
                        left -> px = r.x0 - radius
                        right -> px = r.x1 + radius
                        back -> pz = r.z0 - radius
                        else -> pz = r.z1 + radius
                    }
                }
            }
        }
        return px to pz
    }

    /** For everyone but you: the whole shop is solid. Out by the front or a side, never the back. */
    fun keepOut(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        val s = at(x, z, radius) ?: return x to z
        val u = s.u(x, z)
        val v = s.v(x, z)
        val half = Store.WIDTH / 2f + radius
        val front = v + radius
        val side = half - abs(u)
        val nu = if (side < front) (if (u >= 0f) half else -half) else u
        val nv = if (side < front) v else -radius
        return s.wx(nu, nv) to s.wz(nu, nv)
    }
}
