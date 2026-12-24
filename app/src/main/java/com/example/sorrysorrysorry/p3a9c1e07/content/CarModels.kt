package com.example.sorrysorrysorry.p3a9c1e07.content

import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4

private val TYRE = Color4(0.09f, 0.09f, 0.11f, 1f)
private val RIM = Color4(0.82f, 0.85f, 0.9f, 1f)
private val CHROME = Color4(0.74f, 0.78f, 0.84f, 1f)
private val TRIM = Color4(0.16f, 0.17f, 0.21f, 1f)
private val GLASS = Color4(0.56f, 0.8f, 0.96f, 1f)
private val SHINE = Color4(0.86f, 0.95f, 1f, 1f)
private val LAMP = Color4(1f, 0.96f, 0.7f, 1f)
private val AMBER = Color4(1f, 0.62f, 0.1f, 1f)
private val TAIL = Color4(0.65f, 0.08f, 0.12f, 1f)
private val PLATE = Color4(0.97f, 0.97f, 0.92f, 1f)

private val cache = HashMap<String, Pair<MeshResource, UnlitMaterial>>()

/** Saloon, hatchback, van or taxi; front is +z. The reckless one is a low black racer. */
internal fun carModel(style: Int, paint: Color4, reckless: Boolean): Pair<MeshResource, UnlitMaterial> =
    cache.getOrPut("car-$style-$reckless-${paint.red}-${paint.green}-${paint.blue}") {
        val b = Baker()
        b.car(style, paint, reckless)
        keep(b.model("car$style${cache.size}"))
    }

private fun Baker.car(style: Int, paint: Color4, reckless: Boolean) {
    val dark = Color4(paint.red * 0.68f, paint.green * 0.68f, paint.blue * 0.68f, 1f)
    // The lower body: rounded nose, sloping bonnet, high tail.
    extrude(listOf(-2f to 0.42f, 1.85f to 0.42f, 2.04f to 0.58f, 2f to 0.8f, 1.7f to 0.9f, 0.9f to 0.98f, -1.85f to 0.98f, -2.02f to 0.86f), 1.86f, paint)
    box(0f, 0.4f, 0f, 1.9f, 0.14f, 3.9f, TRIM, bottom = true)

    // The cabin and its windows; the shape is what tells the styles apart.
    val (front, roofFront, roofBack, back, top) = when (style) {
        2 -> Cabin(1.15f, 0.7f, -1.85f, -1.95f, 1.95f) // van
        1 -> Cabin(0.9f, 0.3f, -1.45f, -1.95f, 1.55f) // hatchback
        else -> Cabin(0.85f, 0.25f, -0.95f, -1.45f, 1.52f) // saloon and taxi
    }
    val roof = if (reckless) 1.42f else top
    extrude(listOf(back to 0.96f, front to 0.96f, roofFront to roof, roofBack to roof), 1.62f, paint)
    // Side glass sits just proud of the cabin, then pillars over it.
    val glassTop = roof - 0.09f
    extrude(listOf(back + 0.14f to 1.04f, front - 0.14f to 1.04f, roofFront - 0.02f to glassTop, roofBack + 0.04f to glassTop), 1.645f, GLASS)
    for (s in listOf(-0.825f, 0.825f)) {
        box(s, (1.02f + glassTop) / 2f, -0.3f, 0.02f, glassTop - 1.0f, 0.1f, paint) // centre pillar
        if (style == 2) box(s, 1.45f, -1.25f, 0.025f, 0.8f, 1.15f, paint) // vans have solid backs
    }
    // Windscreen and rear window, on the slopes.
    screen(front, roofFront, roof, 1f)
    screen(back, roofBack, roof, -1f)

    for (s in listOf(-1f, 1f)) {
        val x = s * 0.935f
        // Door seams and handles.
        for (z in listOf(0.82f, -0.3f, -1.3f)) box(x, 0.72f, z, 0.012f, 0.48f, 0.018f, dark)
        for (z in listOf(0.0f, -1.0f)) box(s * 0.945f, 0.84f, z, 0.025f, 0.045f, 0.18f, CHROME)
        box(s * 0.945f, 0.6f, -0.2f, 0.02f, 0.06f, 2.2f, dark) // side moulding
        // Wing mirrors.
        box(s * 0.99f, 1.05f, front - 0.1f, 0.12f, 0.04f, 0.06f, TRIM)
        box(s * 1.08f, 1.08f, front - 0.1f, 0.1f, 0.14f, 0.11f, paint)
        // Wheels: arch, tyre, rim, spokes, hub.
        for (z in listOf(-1.3f, 1.32f)) {
            wheel(s * 0.925f, 0.36f, z, 0.03f, 0.45f, TRIM)
            wheel(s * 0.95f, 0.34f, z, 0.24f, 0.36f, TYRE)
            wheel(s * 1.078f, 0.34f, z, 0.02f, 0.23f, RIM)
            wheel(s * 1.09f, 0.34f, z, 0.012f, 0.17f, TRIM)
            box(s * 1.098f, 0.34f, z, 0.012f, 0.34f, 0.05f, RIM)
            box(s * 1.098f, 0.34f, z, 0.012f, 0.05f, 0.34f, RIM)
            wheel(s * 1.105f, 0.34f, z, 0.02f, 0.065f, CHROME)
        }
        // Headlights, indicators, tail lights.
        box(s * 0.64f, 0.72f, 2.02f, 0.42f, 0.17f, 0.05f, CHROME)
        box(s * 0.64f, 0.72f, 2.045f, 0.34f, 0.11f, 0.02f, LAMP)
        box(s * 0.86f, 0.56f, 2.04f, 0.13f, 0.07f, 0.03f, AMBER)
        box(s * 0.66f, 0.72f, -2.025f, 0.42f, 0.2f, 0.03f, TAIL)
        box(s * 0.84f, 0.72f, -2.035f, 0.08f, 0.16f, 0.03f, AMBER)
    }
    // Bumpers, grille, number plates and exhaust.
    box(0f, 0.48f, 2.02f, 1.94f, 0.17f, 0.14f, CHROME)
    box(0f, 0.5f, -2.02f, 1.94f, 0.17f, 0.12f, CHROME)
    box(0f, 0.7f, 2.03f, 0.74f, 0.2f, 0.03f, TRIM)
    for (i in 0 until 4) box(0f, 0.63f + i * 0.048f, 2.048f, 0.7f, 0.016f, 0.015f, CHROME)
    for (z in listOf(2.095f, -2.09f)) {
        box(0f, 0.49f, z, 0.44f, 0.12f, 0.012f, PLATE)
        for (i in 0 until 5) box(-0.14f + i * 0.07f, 0.49f, z + if (z > 0f) 0.008f else -0.008f, 0.035f, 0.065f, 0.004f, TRIM)
    }
    box(-0.55f, 0.34f, -2.06f, 0.14f, 0.09f, 0.14f, TRIM)
    // Wipers.
    for (s in listOf(-0.35f, 0.25f)) box(s, 1.06f, front - 0.06f, 0.5f, 0.016f, 0.016f, TRIM, yaw = 0.15f)

    if (style == 3 && !reckless) { // taxi sign and chequers
        box(0f, roof + 0.11f, -0.4f, 0.62f, 0.2f, 0.26f, LAMP)
        box(0f, roof + 0.11f, -0.265f, 0.42f, 0.08f, 0.012f, TRIM)
        for (s in listOf(-0.95f, 0.95f)) for (i in 0 until 12) box(s, 0.88f - (i % 2) * 0.07f, -1.3f + i * 0.2f, 0.012f, 0.07f, 0.2f, TRIM)
    }
    if (style == 1 && !reckless) { // roof rack with a suitcase
        for (s in listOf(-0.62f, 0.62f)) box(s, roof + 0.08f, -0.55f, 0.05f, 0.05f, 1.5f, CHROME)
        box(0.1f, roof + 0.22f, -0.6f, 0.8f, 0.24f, 0.6f, Color4(0.62f, 0.4f, 0.24f, 1f))
        for (s in listOf(-0.15f, 0.35f)) box(s, roof + 0.22f, -0.6f, 0.06f, 0.26f, 0.62f, TRIM)
    }
    if (style == 2) for (s in listOf(-0.845f, 0.845f)) box(s, 1.45f, -1.25f, 0.012f, 0.3f, 0.9f, PLATE) // the van's sign panel
    if (reckless) {
        val flame = Color4(1f, 0.45f, 0.05f, 1f)
        val hot = Color4(1f, 0.85f, 0.15f, 1f)
        for (s in listOf(-0.95f, 0.95f)) for (k in 0 until 5) {
            box(s, 0.82f - k * 0.02f, 1.55f - k * 0.45f, 0.015f, 0.26f - k * 0.045f, 0.46f, if (k % 2 == 0) flame else hot)
        }
        box(0f, 1.34f, -1.9f, 2.1f, 0.08f, 0.45f, flame, bottom = true) // spoiler
        for (s in listOf(-0.7f, 0.7f)) box(s, 1.15f, -1.9f, 0.09f, 0.34f, 0.12f, TRIM)
        box(0f, 1.02f, 1.3f, 0.6f, 0.14f, 0.6f, TRIM) // bonnet scoop
        for (s in listOf(-0.3f, 0.3f)) box(s, roof + 0.012f, -0.35f, 0.16f, 0.012f, 1.2f, hot) // racing stripes
    }
}

private data class Cabin(val front: Float, val roofFront: Float, val roofBack: Float, val back: Float, val top: Float)

/** A pane lying on a sloping end of the cabin, with a glint. [out] is +1 for the front. */
private fun Baker.screen(bottomZ: Float, topZ: Float, roof: Float, out: Float) {
    fun p(x: Float, t: Float) = at(x, 0.96f + (roof - 0.96f) * t, bottomZ + (topZ - bottomZ) * t + out * 0.012f)
    quad(p(-0.72f, 0.14f), p(0.72f, 0.14f), p(0.7f, 0.88f), p(-0.7f, 0.88f), GLASS, 0f, 0.6f, out)
    fun g(x: Float, t: Float) = at(x, 0.96f + (roof - 0.96f) * t, bottomZ + (topZ - bottomZ) * t + out * 0.02f)
    quad(g(-0.5f, 0.25f), g(-0.38f, 0.25f), g(-0.12f, 0.78f), g(-0.24f, 0.78f), SHINE, 0f, 0.6f, out)
}
