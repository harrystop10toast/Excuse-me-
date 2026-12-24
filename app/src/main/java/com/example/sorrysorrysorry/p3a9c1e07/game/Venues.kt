package com.example.sorrysorrysorry.p3a9c1e07.game

/**
 * The places for Levels 4 to 10. Each is a long walkable strip running toward -z, far east of the
 * town (and of your house) so they all share one coordinate space. The art is in content/VenueArt.
 */
enum class Venue(
    /** How far the route runs, metres. */
    val length: Float,
    val halfWidth: Float,
    val indoors: Boolean = false,
) {
    PARK(62f, 7f),
    FAIR(64f, 7f),
    SCHOOL(68f, 7f),
    PET_STREET(68f, 6f),
    HOSPITAL(72f, 5.5f, indoors = true),
    OFFICE(76f, 6.5f, indoors = true),
    NIGHT_MARKET(84f, 7f),
    ;

    /** Centre line of this venue. */
    val x: Float get() = FIRST_X + ordinal * SPACING

    companion object {
        const val FIRST_X = 320f
        const val SPACING = 100f
        /** Everything east of this belongs to a venue. */
        const val EDGE = FIRST_X - SPACING / 2f
        /** Room behind your starting spot. */
        const val BACK = 4f

        fun at(x: Float): Venue = entries[((x - FIRST_X) / SPACING + 0.5f).toInt().coerceIn(0, entries.lastIndex)]

        /** Lanes people walk along. */
        val walkLines: List<CityMap.Line> = entries.flatMap { v ->
            listOf(-0.8f, -0.48f, -0.16f, 0.16f, 0.48f, 0.8f).map { f -> CityMap.Line(v.x + f * v.halfWidth, BACK, 0f, -1f, v.length + BACK) }
        }

        fun pushOut(x: Float, z: Float, radius: Float, props: Boolean): Pair<Float, Float> {
            val v = at(x)
            val (ox, oz) = if (props) Obstacles.pushOut(x, z, radius) else x to z
            return ox.coerceIn(v.x - v.halfWidth + radius, v.x + v.halfWidth - radius) to
                oz.coerceIn(-v.length + radius, BACK - radius)
        }
    }
}
