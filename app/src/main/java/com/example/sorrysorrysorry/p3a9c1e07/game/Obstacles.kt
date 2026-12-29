package com.example.sorrysorrysorry.p3a9c1e07.game

import kotlin.math.sqrt

/** A café chair: not a wall. Walk into it and it skids away (and you spill). */
class Chair(val homeX: Float, val homeZ: Float, val homeYaw: Float) {
    var x = homeX
    var z = homeZ
    var yaw = homeYaw
    var vx = 0f
    var vz = 0f
    var spin = 0f
    /** Seconds until it can cost you boba again. */
    var cooldown = 0f

    fun reset() {
        x = homeX
        z = homeZ
        yaw = homeYaw
        vx = 0f
        vz = 0f
        spin = 0f
        cooldown = 0f
    }
}

/**
 * Hitboxes for street furniture (tables, planters, trees, lamps, stalls...), filled in by the town
 * builder and respected by you, the people and teleporting.
 */
object Obstacles {
    private class Circle(val x: Float, val z: Float, val r: Float)

    private const val CELL = 3f
    private val grid = HashMap<Long, ArrayList<Circle>>()
    val chairs = ArrayList<Chair>()

    fun clear() {
        grid.clear()
        chairs.clear()
    }

    private fun key(i: Int, j: Int) = (i.toLong() shl 32) or (j.toLong() and 0xffffffffL)

    fun circle(x: Float, z: Float, r: Float) {
        if (Stores.at(x, z, 0.25f) != null) return // the scenery there makes way for a shop
        grid.getOrPut(key(Math.floorDiv(x.toInt(), CELL.toInt()), Math.floorDiv(z.toInt(), CELL.toInt()))) { ArrayList() }
            .add(Circle(x, z, r))
    }

    /** A long thing (bench, stall) as a row of circles. */
    fun line(x0: Float, z0: Float, x1: Float, z1: Float, r: Float) {
        val dx = x1 - x0
        val dz = z1 - z0
        val n = (sqrt(dx * dx + dz * dz) / r).toInt() + 1
        for (i in 0..n) circle(x0 + dx * i / n, z0 + dz * i / n, r)
    }

    /** Moves a body of [radius] out of any furniture. */
    fun pushOut(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var px = x
        var pz = z
        val ci = Math.floorDiv(x.toInt(), CELL.toInt())
        val cj = Math.floorDiv(z.toInt(), CELL.toInt())
        for (i in ci - 1..ci + 1) for (j in cj - 1..cj + 1) {
            for (c in grid[key(i, j)] ?: continue) {
                val dx = px - c.x
                val dz = pz - c.z
                val min = c.r + radius
                val d2 = dx * dx + dz * dz
                if (d2 >= min * min || d2 < 1e-6f) continue
                val d = sqrt(d2)
                px = c.x + dx / d * min
                pz = c.z + dz / d * min
            }
        }
        return px to pz
    }
}
