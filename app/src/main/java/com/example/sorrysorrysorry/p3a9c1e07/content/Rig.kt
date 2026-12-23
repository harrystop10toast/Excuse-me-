package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.CityMap
import com.example.sorrysorrysorry.p3a9c1e07.game.Traffic
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * Where the street sits relative to you. Locomotion never moves the camera: it moves and turns the
 * street around you (street point p appears at rotation * p + offset, in the anchor's space).
 * Real walking needs nothing; thumbstick/WASD walking, teleports and snap turns change this.
 */
internal class Rig {
    var yaw = 0f
        private set
    var offset = Vector3(0f, 0f, 0f)
        private set
    val rotation: Quat get() = Quat(Y_AXIS, yaw)

    /** Puts you at ([x], [z]) on the street, facing -z (or +z when [faceSouth]). */
    fun reset(x: Float = 0f, z: Float = 0f, faceSouth: Boolean = false) {
        yaw = if (faceSouth) PI.toFloat() else 0f
        val r = rotation.rotateVector(Vector3(x, 0f, z))
        offset = Vector3(-r.x, 0f, -r.z)
    }

    /** Anchor-space position → street space. */
    fun toStreet(p: Vector3): Vector3 = rotation.conjugate().rotateVector(p - offset)

    /** Anchor-space direction → street space. */
    fun dirToStreet(d: Vector3): Vector3 = rotation.conjugate().rotateVector(d)

    /** Moves you by [d] in street space (the street slides the other way). */
    fun move(d: Vector3) {
        offset = offset - rotation.rotateVector(Vector3(d.x, 0f, d.z))
    }

    /** Turns the street around you by [delta] radians, keeping you on the same spot. */
    fun turn(delta: Float, headLocal: Vector3) {
        val here = toStreet(flat(headLocal))
        yaw = ((yaw + delta) % (2f * PI.toFloat()))
        val r = rotation.rotateVector(here)
        offset = Vector3(headLocal.x - r.x, 0f, headLocal.z - r.z)
    }

    /** Pushes you out of buildings and back inside the town if walking or teleporting took you there. */
    fun keepInside(headLocal: Vector3, props: Boolean = true) {
        val p = toStreet(flat(headLocal))
        val (bx, bz) = CityMap.pushOut(p.x, p.z, 0.3f, props)
        val (x, z) = if (props) Traffic.pushOut(bx, bz, 0.3f) else bx to bz
        if (x != p.x || z != p.z) move(Vector3(x - p.x, 0f, z - p.z))
    }

    /** Where a teleport aimed along [forward] from [from] would land (street space). */
    fun teleportTarget(from: Vector3, forward: Vector3, distance: Float): Vector3 {
        val len = sqrt(forward.x * forward.x + forward.z * forward.z).coerceAtLeast(1e-4f)
        val (x, z) = CityMap.pushOut(from.x + forward.x / len * distance, from.z + forward.z / len * distance, 0.3f)
        return Vector3(x, 0f, z)
    }

    private fun flat(v: Vector3) = Vector3(v.x, 0f, v.z)
}
