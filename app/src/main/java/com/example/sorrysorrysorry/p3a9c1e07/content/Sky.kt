package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Sky as Time
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val DOME = 80f // big enough to sit beyond the whole town
private const val K = DOME / 34f // everything was designed at 34 m; scale it with the dome

/** Seen from inside: render only the back faces. */
private val DAY = listOf(
    Color4(0.33f, 0.62f, 0.98f, 1f), Color4(0.47f, 0.73f, 1f, 1f), Color4(0.66f, 0.84f, 1f, 1f),
    Color4(0.86f, 0.92f, 1f, 1f), Color4(1f, 0.9f, 0.78f, 1f),
)
private val MORNING = listOf(
    Color4(0.45f, 0.6f, 0.93f, 1f), Color4(0.62f, 0.72f, 0.96f, 1f), Color4(0.82f, 0.8f, 0.95f, 1f),
    Color4(1f, 0.82f, 0.85f, 1f), Color4(1f, 0.86f, 0.7f, 1f),
)
private val GOLDEN = listOf(
    Color4(0.36f, 0.52f, 0.86f, 1f), Color4(0.55f, 0.66f, 0.9f, 1f), Color4(0.82f, 0.78f, 0.8f, 1f),
    Color4(1f, 0.82f, 0.58f, 1f), Color4(1f, 0.85f, 0.45f, 1f),
)
private val SUNSET = listOf(
    Color4(0.33f, 0.28f, 0.6f, 1f), Color4(0.58f, 0.36f, 0.66f, 1f), Color4(0.91f, 0.46f, 0.55f, 1f),
    Color4(1f, 0.6f, 0.4f, 1f), Color4(1f, 0.8f, 0.42f, 1f),
)

private val NIGHT = listOf(
    Color4(0.05f, 0.07f, 0.2f, 1f), Color4(0.09f, 0.11f, 0.29f, 1f), Color4(0.15f, 0.16f, 0.38f, 1f),
    Color4(0.24f, 0.22f, 0.46f, 1f), Color4(0.42f, 0.3f, 0.5f, 1f),
)

private fun inside(color: Color4): UnlitMaterial = uniqueMaterial(color).apply { setCullingMode(MaterialCullingMode.FRONT) }

/**
 * A cartoon sky: banded gradient dome, drifting clouds, a smiling sun and rolling hills.
 * It follows the head sideways (never rotates), so the sky always feels infinitely far.
 */
internal class Sky(parent: Entity) {
    private val root = Mover()
    private val clouds = Mover()
    private val stars = Entity()
    private val sun = Mover()
    private val themed = ArrayList<UnlitMaterial>() // the dome, then the bands top to bottom
    private val sunPos = Vector3(11f * K, 17f * K, -22f * K)

    init {
        val e = root.entity
        // Gradient from deep blue overhead to a warm glow at the horizon, in flat bands (on purpose: it's a cartoon).
        val domeMat = inside(DAY[0])
        themed.add(domeMat)
        e.addChild(Mover().also {
            it.entity.components.set(ModelComponent(sphere(DOME), domeMat))
        }.entity)
        // Open rings of panels (a cylinder's lid would cover the sky), tallest farthest out, so each
        // nearer, shorter ring paints the next band down toward the horizon.
        val bands = listOf(
            12f * K to Color4(0.47f, 0.73f, 1f, 1f),
            6f * K to Color4(0.66f, 0.84f, 1f, 1f),
            3f * K to Color4(0.86f, 0.92f, 1f, 1f),
            1.3f * K to Color4(1f, 0.9f, 0.78f, 1f),
        )
        val segments = 24
        for ((i, band) in bands.withIndex()) {
            val (top, colour) = band
            val r = DOME - 1f - i * 0.5f
            val width = 2f * PI.toFloat() * r / segments * 1.06f
            val mat = uniqueMaterial(colour)
            themed.add(mat)
            val panel = box(width, top + 2f, 0.2f)
            for (k in 0 until segments) {
                val a = k * 2f * PI.toFloat() / segments
                e.addChild(shaped(panel, mat, Vector3(cos(a) * r, (top - 2f) / 2f, sin(a) * r), Quat(Y_AXIS, PI.toFloat() / 2f - a), null).entity)
            }
        }

        // Rolling hills peeking over the rooftops.
        val rnd = Random(3)
        val hillColours = listOf(Color4(0.42f, 0.78f, 0.45f, 1f), Color4(0.32f, 0.68f, 0.4f, 1f), Color4(0.5f, 0.84f, 0.5f, 1f))
        for (i in 0 until 14) {
            val a = i * 2f * PI.toFloat() / 14f + rnd.nextFloat() * 0.2f
            val size = (6f + rnd.nextFloat() * 4f) * K
            val dist = DOME - 8f * K
            e.addChild(solid(sphere(size), hillColours[i % 3], cos(a) * dist, -size * 0.45f, sin(a) * dist).entity)
        }

        // Fluffy clouds: clusters of white blobs on a slowly turning ring.
        for (i in 0 until 9) {
            val a = i * 2f * PI.toFloat() / 9f + rnd.nextFloat() * 0.4f
            val dist = (18f + rnd.nextFloat() * 6f) * K
            val cloud = Mover()
            val puffs = 3 + rnd.nextInt(3)
            for (p in 0 until puffs) {
                val r = (1.2f + rnd.nextFloat() * 0.9f) * K
                cloud.entity.addChild(solid(sphere(r), Color4(1f, 1f, 1f, 1f), (p - puffs / 2f) * 1.5f * K, rnd.nextFloat() * 0.6f * K, rnd.nextFloat() * 0.8f * K).entity)
            }
            cloud.pose(Vector3(cos(a) * dist, (10f + rnd.nextFloat() * 6f) * K, sin(a) * dist), Quat(Y_AXIS, -a + (PI / 2).toFloat()), Vector3(1f, 0.7f, 1f))
            clouds.entity.addChild(cloud.entity)
        }
        e.addChild(clouds.entity)

        // Stars, only out at night.
        val star = sphere(0.22f)
        val starMat = material(Color4(1f, 0.97f, 0.8f, 1f))
        for (i in 0 until 90) {
            val a = rnd.nextFloat() * 2f * PI.toFloat()
            val up = 0.2f + rnd.nextFloat() * 1.1f
            val dist = DOME - 6f
            stars.addChild(solid(star, starMat, cos(a) * cos(up) * dist, sin(up) * dist, sin(a) * cos(up) * dist).entity)
        }
        stars.enabled = false
        e.addChild(stars)

        // A big smiling sun. It always turns to look at you.
        val gold = Color4(1f, 0.86f, 0.25f, 1f)
        sun.entity.addChild(solid(sphere(2.4f), gold, 0f, 0f, 0f).entity)
        for (i in 0 until 10) {
            val a = i * 2f * PI.toFloat() / 10f
            sun.entity.addChild(shaped(cone(1.2f, 0.45f), material(Color4(1f, 0.72f, 0.2f, 1f)), Vector3(cos(a) * 3.1f, sin(a) * 3.1f, -0.3f), Quat(Z_AXIS, a - (PI / 2).toFloat()), null).entity)
        }
        for (side in listOf(-1f, 1f)) {
            sun.entity.addChild(solid(sphere(0.3f), BLACK, side * 0.8f, 0.55f, 2.2f).entity)
            sun.entity.addChild(solid(sphere(0.35f), Color4(1f, 0.55f, 0.5f, 1f), side * 1.35f, -0.25f, 1.95f).entity)
        }
        sun.entity.addChild(shaped(sphere(0.6f), material(Color4(0.55f, 0.2f, 0.1f, 1f)), Vector3(0f, -0.55f, 2.05f), null, Vector3(1.3f, 0.5f, 0.5f)).entity)
        sun.entity.components.set(com.pico.spatial.core.ecs.TransformComponent().apply { scaleVector = Vector3(K, K, K) })
        e.addChild(sun.entity)
        parent.addChild(e)
    }

    private var shown = Time.DAY

    /** Day, evening, or night with stars. */
    fun setTime(time: Time) {
        if (time == shown) return
        shown = time
        val colours = when (time) {
            Time.MORNING -> MORNING
            Time.DAY -> DAY
            Time.GOLDEN -> GOLDEN
            Time.SUNSET -> SUNSET
            Time.NIGHT -> NIGHT
        }
        themed.forEachIndexed { i, m -> m.setBaseColor(colours[i]) }
        stars.enabled = time == Time.NIGHT
        clouds.entity.enabled = time != Time.NIGHT
        sun.entity.enabled = time != Time.NIGHT
    }

    fun setVisible(visible: Boolean) {
        if (root.entity.enabled != visible) root.entity.enabled = visible
    }

    /** [head] in the parent's space. */
    fun update(time: Float, head: Vector3) {
        root.moveTo(head.x, 0f, head.z)
        clouds.pose(Vector3(0f, 0f, 0f), Quat(Y_AXIS, time * 0.01f), null)
        // Face the viewer: turn the sun's +z toward the centre of the sky.
        val len = sqrt(sunPos.x * sunPos.x + sunPos.y * sunPos.y + sunPos.z * sunPos.z)
        val dx = -sunPos.x / len
        val dy = -(sunPos.y - head.y) / len
        val dz = -sunPos.z / len
        val bob = 0.3f * sin(time * 0.8f)
        sun.pose(Vector3(sunPos.x, sunPos.y + bob * K, sunPos.z), Quat(Y_AXIS, atan2(dx, dz)) * Quat(Vector3(1f, 0f, 0f), -asin(dy.coerceIn(-1f, 1f))), Vector3(K, K, K))
    }
}
