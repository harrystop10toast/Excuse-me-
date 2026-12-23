package com.example.sorrysorrysorry.p3a9c1e07.game

/**
 * The inside of your home (Level 1). It lives far off to the east of the town so both can share the
 * same coordinates, hitboxes and checkpoints. Walkable space is a few overlapping rectangles
 * (rooms and doorways); everything outside them is wall.
 */
object HouseMap {
    /** Everything east of this is indoors. */
    const val EDGE = 150f
    const val X = 200f

    class Room(val x0: Float, val x1: Float, val z0: Float, val z1: Float)

    val bedroom = Room(X - 2.5f, X + 2.5f, -1.5f, 3f)
    val hall = Room(X - 1.2f, X + 1.2f, -8f, -1.5f)
    val living = Room(X - 4f, X + 4f, -14f, -8f)
    private val doorways = listOf(Room(X - 0.6f, X + 0.6f, -2.4f, -0.8f), Room(X - 0.6f, X + 0.6f, -8.9f, -7.1f))
    private val walkable = listOf(bedroom, hall, living) + doorways

    /** Spots Sleepy Dad shuffles between. */
    val dadSpots = listOf(X to -5f, X + 0.3f to -9.4f, X - 1.5f to -12.2f, X to 0.3f, X + 2f to -13f)

    private fun clampToRooms(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var bestX = x
        var bestZ = z
        var best = Float.MAX_VALUE
        for (r in walkable) {
            val cx = x.coerceIn(r.x0 + radius, r.x1 - radius)
            val cz = z.coerceIn(r.z0 + radius, r.z1 - radius)
            val d = (cx - x) * (cx - x) + (cz - z) * (cz - z)
            if (d == 0f) return x to z
            if (d < best) {
                best = d
                bestX = cx
                bestZ = cz
            }
        }
        return bestX to bestZ
    }

    fun pushOut(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        // Never wider than a doorway can take.
        val r = radius.coerceAtMost(0.35f)
        val (ax, az) = clampToRooms(x, z, r)
        val (bx, bz) = Obstacles.pushOut(ax, az, r)
        return clampToRooms(bx, bz, r)
    }
}
