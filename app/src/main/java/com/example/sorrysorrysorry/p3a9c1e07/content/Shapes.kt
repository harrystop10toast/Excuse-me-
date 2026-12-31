package com.example.sorrysorrysorry.p3a9c1e07.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3

// The 6 bright colours of the game.
internal val PALETTE = listOf(
    Color4(1.0f, 0.35f, 0.35f, 1f), // red
    Color4(1.0f, 0.75f, 0.2f, 1f), // yellow
    Color4(0.3f, 0.8f, 0.45f, 1f), // green
    Color4(0.3f, 0.6f, 1.0f, 1f), // blue
    Color4(0.75f, 0.45f, 1.0f, 1f), // purple
    Color4(1.0f, 0.55f, 0.8f, 1f), // pink
)
internal val WHITE = Color4(1f, 1f, 1f, 1f)
internal val BLACK = Color4(0.05f, 0.05f, 0.08f, 1f)
internal val TEA = Color4(0.78f, 0.55f, 0.36f, 1f)
internal val Y_AXIS = Vector3(0f, 1f, 0f)
internal val Z_AXIS = Vector3(0f, 0f, 1f)

// Shared GPU resources: hundreds of shapes reuse a handful of meshes and colours, which makes the
// scene build many times faster than creating a new mesh and material for every block.
private val meshCache = HashMap<String, MeshResource>()
private val materialCache = HashMap<Color4, UnlitMaterial>()

private fun cachedMesh(key: String, make: () -> MeshResource): MeshResource = meshCache.getOrPut(key, make)

/** A shared opaque material. Never change it after creation: use [uniqueMaterial] for that. */
internal fun material(color: Color4): UnlitMaterial = materialCache.getOrPut(color) {
    uniqueMaterial(color).also { if (color !in Light.glows) Light.register(it, color, Side.FLAT) }
}

/** A material of its own, safe to recolour or reconfigure. */
internal fun uniqueMaterial(color: Color4): UnlitMaterial =
    UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColor(color) }

private val shadowMaterial by lazy { glass(Color4(0.05f, 0.04f, 0.1f, 1f), 0.26f) }

/** A flat soft oval on the ground, [rx] by [rz], for things that move. */
internal fun softShadow(rx: Float, rz: Float): Entity =
    shaped(cylinder(0.004f, 1f), shadowMaterial, Vector3(0f, 0.022f, 0f), null, Vector3(rx, 1f, rz)).entity

internal fun sphere(r: Float) = cachedMesh("s$r") { MeshResource.createSphere(r) }
internal fun cylinder(h: Float, r: Float) = cachedMesh("cy$h,$r") { MeshResource.createCylinder(h, r) }
internal fun cone(h: Float, r: Float) = cachedMesh("co$h,$r") { MeshResource.createCone(h, r) }
internal fun capsule(h: Float, r: Float) = cachedMesh("ca$h,$r") { MeshResource.createCapsule(h, r) }

internal fun glass(color: Color4, opacity: Float): UnlitMaterial =
    UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(color)
        setOpacity(opacity)
    }

/** An entity whose transform we change from code. */
internal class Mover(val entity: Entity = Entity()) {
    private val transform = TransformComponent()

    fun moveTo(x: Float, y: Float, z: Float) = pose(Vector3(x, y, z), null, null)

    fun pose(position: Vector3, rotation: Quat?, scale: Vector3?) {
        transform.position = position
        if (rotation != null) transform.quaternion = rotation
        if (scale != null) transform.scaleVector = scale
        entity.components.set(transform)
    }
}

internal fun solid(mesh: MeshResource, mat: UnlitMaterial, x: Float, y: Float, z: Float): Mover =
    Mover().also {
        it.entity.components.set(ModelComponent(mesh, mat))
        it.moveTo(x, y, z)
    }

internal fun solid(mesh: MeshResource, color: Color4, x: Float, y: Float, z: Float): Mover =
    solid(mesh, material(color), x, y, z)

internal fun box(sx: Float, sy: Float, sz: Float) = cachedMesh("b$sx,$sy,$sz") { MeshResource.createBox(Vector3(sx, sy, sz)) }

/** A solid with a fixed rotation and/or squash, for shapes the primitives don't give directly. */
internal fun shaped(mesh: MeshResource, mat: UnlitMaterial, position: Vector3, rotation: Quat?, scale: Vector3?): Mover =
    Mover().also {
        it.entity.components.set(ModelComponent(mesh, mat))
        it.pose(position, rotation, scale)
    }
