package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Sky
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4

/** Which part of the light falls on a surface: the lit side, the shaded side, or a bit of each. */
internal enum class Side { LIT, SHADE, FLAT }

private fun tint(r: Float, g: Float, b: Float) = Color4(r, g, b, 1f)

/** How each time of day colours lit and shaded faces. Warm light, cool shadows. */
private class Mood(val lit: Color4, val shade: Color4, val flat: Color4, val halos: Boolean)

private val MOODS = mapOf(
    Sky.DAY to Mood(tint(1f, 1f, 1f), tint(1f, 1f, 1f), tint(1f, 1f, 1f), false),
    Sky.MORNING to Mood(tint(1f, 0.92f, 0.86f), tint(0.8f, 0.78f, 0.96f), tint(0.97f, 0.9f, 0.9f), false),
    Sky.GOLDEN to Mood(tint(1f, 0.89f, 0.68f), tint(0.82f, 0.7f, 0.76f), tint(1f, 0.86f, 0.73f), false),
    Sky.SUNSET to Mood(tint(1f, 0.74f, 0.55f), tint(0.68f, 0.5f, 0.74f), tint(0.95f, 0.71f, 0.66f), true),
    // Not too dark: you still have to see who is coming.
    Sky.NIGHT to Mood(tint(0.92f, 0.93f, 1f), tint(0.76f, 0.79f, 1f), tint(0.78f, 0.8f, 1f), true),
)

/**
 * The time of day. Every material is unlit, so changing the light means multiplying base colours.
 * Things that give off light ([glows]) are left alone, which is what makes them glow at dusk.
 */
internal object Light {
    private class Lit(val material: UnlitMaterial, val base: Color4, val side: Side)

    private val surfaces = ArrayList<Lit>()
    private val halos = ArrayList<Entity>()
    private var shown = Sky.DAY

    /** Lamps, lanterns, lit windows, the sun and stars, and the green route markers. */
    val glows: Set<Color4> = setOf(
        rgb(0xFFE38A), rgb(0xFFE9A8), rgb(0xFF6B4A),
        Color4(1f, 0.93f, 0.66f, 1f), Color4(1f, 0.78f, 0.35f, 1f),
        Color4(1f, 0.97f, 0.8f, 1f), Color4(1f, 0.86f, 0.25f, 1f), Color4(1f, 0.72f, 0.2f, 1f),
        Color4(0.35f, 1f, 0.5f, 1f),
    )

    private fun rgb(v: Long) = Color4(((v shr 16) and 255) / 255f, ((v shr 8) and 255) / 255f, (v and 255) / 255f, 1f)

    /** [material] currently shows [base] in daylight; keep it matching the time of day. */
    fun register(material: UnlitMaterial, base: Color4, side: Side) {
        val surface = Lit(material, base, side)
        surfaces.add(surface)
        if (shown != Sky.DAY) paint(surface)
    }

    /** A soft glow that only shows from dusk. */
    fun halo(entity: Entity) {
        halos.add(entity)
        entity.enabled = MOODS.getValue(shown).halos
    }

    fun set(time: Sky) {
        if (time == shown) return
        shown = time
        surfaces.forEach(::paint)
        halos.forEach { it.enabled = MOODS.getValue(time).halos }
    }

    private fun paint(s: Lit) {
        val mood = MOODS.getValue(shown)
        val t = when (s.side) {
            Side.LIT -> mood.lit
            Side.SHADE -> mood.shade
            Side.FLAT -> mood.flat
        }
        s.material.setBaseColor(Color4(s.base.red * t.red, s.base.green * t.green, s.base.blue * t.blue, s.base.alpha))
    }
}
