package com.example.sorrysorrysorry.p3a9c1e07.game

import kotlin.math.abs

/**
 * The neighbourhood: a 3 x 3 grid of two-lane roads with pavements, blocks of buildings between
 * them, and a boundary all round. Pure data shared by the game logic, locomotion and the renderer.
 *
 * Roads running along z sit at x = [ROADS_X]; roads running along x sit at z = [ROADS_Z].
 * A road corridor is asphalt ([ROAD_HALF] each side of the centre) plus pavement out to [CORRIDOR_HALF].
 */
object CityMap {
    const val MIN_X = -45f
    const val MAX_X = 45f
    const val MIN_Z = -75f
    const val MAX_Z = 15f
    const val ROAD_HALF = 3.5f
    const val CORRIDOR_HALF = 6.5f
    /** Pedestrians walk along lines this far from a road's centre (the middle of the pavement). */
    const val WALK_OFFSET = 5f
    /** Cars drive this far from a road's centre (keep right). */
    const val LANE_OFFSET = 1.75f

    val ROADS_X = listOf(-30f, 0f, 30f)
    val ROADS_Z = listOf(0f, -30f, -60f)

    /** A block of buildings: you can't walk into it. */
    class Lot(val x0: Float, val x1: Float, val z0: Float, val z1: Float) {
        val cx get() = (x0 + x1) / 2f
        val cz get() = (z0 + z1) / 2f
    }

    /** A straight walking (or driving) line: from (x, z) along (dx, dz), [length] metres. */
    class Line(val x: Float, val z: Float, val dx: Float, val dz: Float, val length: Float)

    /** The market square: an open block you can walk into. */
    /** Where a tired chaser (a Grandma, mostly) can't help sitting down: the park benches. */
    val benches: List<Pair<Float, Float>>
        get() = listOf(park.z0 + 3.5f, park.cz + 0.5f, park.z1 - 3.5f).map { park.cx + 1.9f to it }

    val market = Lot(-23.5f, -6.5f, -23.5f, -6.5f)

    /** The park: another open block, fenced, with a gate at each end. */
    val park = Lot(-23.5f, -6.5f, -53.5f, -36.5f)

    /** Blocks of buildings. */
    val lots: List<Lot> = run {
        val xs = gaps(ROADS_X.sorted(), MIN_X, MAX_X)
        val zs = gaps(ROADS_Z.sorted(), MIN_Z, MAX_Z)
        xs.flatMap { (x0, x1) -> zs.map { (z0, z1) -> Lot(x0, x1, z0, z1) } }
            .filterNot { it.cx == -15f && (it.cz == -15f || it.cz == -45f) }
    }

    /** Pavement lines either side of every road, the full width of the town, plus market aisles. */
    val walkLines: List<Line> =
        listOf(Line(-23f, -11f, 1f, 0f, 16f), Line(-23f, -19f, 1f, 0f, 16f)) +
        ROADS_X.flatMap { x -> listOf(-1f, 1f).map { s -> Line(x + s * WALK_OFFSET, MAX_Z, 0f, -1f, MAX_Z - MIN_Z) } } +
            ROADS_Z.flatMap { z -> listOf(-1f, 1f).map { s -> Line(MIN_X, z + s * WALK_OFFSET, 1f, 0f, MAX_X - MIN_X) } }

    /** Car lanes: one each way per road, keeping right. */
    val carLanes: List<Line> =
        ROADS_X.flatMap { x -> listOf(Line(x + LANE_OFFSET, MAX_Z, 0f, -1f, MAX_Z - MIN_Z), Line(x - LANE_OFFSET, MIN_Z, 0f, 1f, MAX_Z - MIN_Z)) } +
            ROADS_Z.flatMap { z -> listOf(Line(MIN_X, z + LANE_OFFSET, 1f, 0f, MAX_X - MIN_X), Line(MAX_X, z - LANE_OFFSET, -1f, 0f, MAX_X - MIN_X)) }

    private fun gaps(roads: List<Float>, min: Float, max: Float): List<Pair<Float, Float>> {
        val edges = ArrayList<Pair<Float, Float>>()
        var start = min
        for (r in roads) {
            edges.add(start to r - CORRIDOR_HALF)
            start = r + CORRIDOR_HALF
        }
        edges.add(start to max)
        return edges
    }

    /**
     * Moves a point of [radius] out of any building block and back inside the town boundary.
     * Returns the corrected (x, z).
     */
    fun pushOut(x: Float, z: Float, radius: Float, props: Boolean = true): Pair<Float, Float> {
        if (x > Venue.EDGE) {
            val (vx, vz) = Venue.pushOut(x, z, radius, props)
            return Stores.pushOut(vx, vz, radius)
        }
        if (x > HouseMap.EDGE) return HouseMap.pushOut(x, z, radius)
        val (ox, oz) = if (props) Obstacles.pushOut(x, z, radius) else x to z
        var px = ox.coerceIn(MIN_X + radius, MAX_X - radius)
        var pz = oz.coerceIn(MIN_Z + radius, MAX_Z - radius)
        // A shop's doorway and inside are cut out of its building.
        if (!Stores.open(px, pz)) for (lot in lots) {
            val x0 = lot.x0 - radius
            val x1 = lot.x1 + radius
            val z0 = lot.z0 - radius
            val z1 = lot.z1 + radius
            if (px <= x0 || px >= x1 || pz <= z0 || pz >= z1) continue
            // Leave by the nearest side.
            val left = px - x0
            val right = x1 - px
            val back = pz - z0
            val front = z1 - pz
            when (minOf(minOf(left, right), minOf(back, front))) {
                left -> px = x0
                right -> px = x1
                back -> pz = z0
                else -> pz = z1
            }
        }
        return Stores.pushOut(px, pz, radius)
    }

    /** True if (x, z) is on asphalt (where cars drive). */
    fun onRoad(x: Float, z: Float): Boolean =
        ROADS_X.any { abs(x - it) < ROAD_HALF } || ROADS_Z.any { abs(z - it) < ROAD_HALF }
}
