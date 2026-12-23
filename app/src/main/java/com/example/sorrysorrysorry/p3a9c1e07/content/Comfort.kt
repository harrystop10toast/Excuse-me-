package com.example.sorrysorrysorry.p3a9c1e07.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val RING_SEGMENTS = 24
private const val RING_DISTANCE = 0.25f // metres in front of the eyes
private const val VIGNETTE_OPEN = 0.16f // inner radius while moving: about a 65 degree window
private const val ARC_DOTS = 10

/**
 * Comfort for artificial movement (VR): a dark ring narrows your view while the stick moves or
 * turns you, and teleports blink, so your eyes never watch the world slide past. Also draws the
 * teleport arc and landing marker.
 */
internal class Comfort(rootSpace: Entity, street: Entity) {
    private val vignette = Mover()
    private val ring = Mover()
    private val blink = Mover()
    private val marker = Mover()
    private val dots = ArrayList<Mover>()
    private var strength = 0f
    private var blinkTime = 0f

    init {
        // Unit ring (inner radius 1) facing the eye; scaled down to narrow the view.
        val black = material(Color4(0.02f, 0.02f, 0.03f, 1f))
        val panel = box(2f * PI.toFloat() * 2f / RING_SEGMENTS * 1.25f, 2f, 0.01f)
        for (i in 0 until RING_SEGMENTS) {
            val a = i * 2f * PI.toFloat() / RING_SEGMENTS
            ring.entity.addChild(shaped(panel, black, Vector3(cos(a) * 2f, sin(a) * 2f, 0f), Quat(Z_AXIS, a - PI.toFloat() / 2f), null).entity)
        }
        ring.moveTo(0f, 0f, -RING_DISTANCE)
        vignette.entity.addChild(ring.entity)
        blink.entity.components.set(com.pico.spatial.core.ecs.ModelComponent(box(2f, 2f, 0.01f), black))
        blink.moveTo(0f, 0f, -0.2f)
        vignette.entity.addChild(blink.entity)
        rootSpace.addChild(vignette.entity)
        vignette.entity.enabled = false

        val green = glass(Color4(0.4f, 1f, 0.55f, 1f), 0.6f)
        marker.entity.addChild(shaped(cylinder(0.01f, 0.35f), green, Vector3(0f, 0.01f, 0f), null, null).entity)
        marker.entity.addChild(shaped(cylinder(0.02f, 0.12f), material(Color4(0.4f, 1f, 0.55f, 1f)), Vector3(0f, 0.02f, 0f), null, null).entity)
        street.addChild(marker.entity)
        marker.entity.enabled = false
        repeat(ARC_DOTS) {
            val d = solid(sphere(0.025f), Color4(0.6f, 1f, 0.7f, 1f), 0f, -50f, 0f)
            street.addChild(d.entity)
            dots.add(d)
        }
    }

    /** Starts a teleport blink. */
    fun blink() {
        blinkTime = 0.18f
    }

    /**
     * [moving] = artificial movement or turning this frame (narrows the view when [enabled]).
     * [head] and [headRotation] place the ring in front of your eyes (root space).
     */
    fun update(dt: Float, enabled: Boolean, moving: Boolean, head: Vector3, headRotation: Quat) {
        val target = if (enabled && moving) 1f else 0f
        strength += (target - strength) * (1f - exp(-(if (target > strength) 10f else 5f) * dt))
        blinkTime = (blinkTime - dt).coerceAtLeast(0f)
        val show = strength > 0.02f || blinkTime > 0f
        if (vignette.entity.enabled != show) vignette.entity.enabled = show
        if (!show) return
        vignette.pose(head, headRotation, null)
        // From well outside the view (strength 0) down to the comfortable window (strength 1).
        val r = VIGNETTE_OPEN + (1f - strength) * 0.6f
        ring.pose(Vector3(0f, 0f, -RING_DISTANCE), null, Vector3(r, r, 1f))
        blink.entity.enabled = blinkTime > 0f
    }

    /** Shows the teleport arc from [from] to [to] (street space), or hides it when [to] is null. */
    fun aim(from: Vector3?, to: Vector3?) {
        val on = from != null && to != null
        if (marker.entity.enabled != on) marker.entity.enabled = on
        if (!on) {
            dots.forEach { it.moveTo(0f, -50f, 0f) }
            return
        }
        marker.moveTo(to!!.x, 0f, to.z)
        for ((i, d) in dots.withIndex()) {
            val t = (i + 1f) / (ARC_DOTS + 1f)
            val x = from!!.x + (to.x - from.x) * t
            val z = from.z + (to.z - from.z) * t
            val y = from.y * (1f - t) + 0.9f * 4f * t * (1f - t) // a lob up and down onto the street
            d.moveTo(x, y, z)
        }
    }
}
