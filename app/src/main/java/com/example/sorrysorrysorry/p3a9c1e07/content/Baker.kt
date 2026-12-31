package com.example.sorrysorrysorry.p3a9c1e07.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.example.sorrysorrysorry.p3a9c1e07.game.Stores
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureCreateOption
import com.pico.spatial.core.ecs.resource.TextureMipmapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.yield

private const val CELL = 30f // metres: geometry is merged per cell so off-screen blocks can be culled
private const val SWATCHES = 1024 // colours in the palette strip
private const val SWATCH_PX = 4
private val WHITE_TINT = Color4(1f, 1f, 1f, 1f)
private val GLOW_HAZE = Color4(1f, 0.74f, 0.32f, 1f)

/**
 * Welds thousands of small static shapes into one mesh per town cell, so the street can have real
 * depth without thousands of entities. All colours live in one palette strip texture and each
 * vertex points at its swatch, so one material paints everything. The material is unlit, so light
 * is faked here: each face gets a shade of its colour from the direction it faces.
 */
internal class Baker {
    var clearShops = false

    private enum class Part { LIT, SHADE, GLOW, SHADOW, HALO }

    private class Bucket(val part: Part) {
        val pos = ArrayList<Vector3>()
        val idx = ArrayList<Int>()
        val uv = ArrayList<Vector2>()
    }

    private val buckets = HashMap<Triple<Part, Int, Int>, Bucket>()
    private val swatchOf = HashMap<Color4, Int>()
    private val swatches = ArrayList<Color4>()

    private fun swatch(c: Color4): Vector2 {
        val i = swatchOf.getOrPut(c) {
            if (swatches.size < SWATCHES) swatches.add(c)
            swatches.size - 1
        }
        return Vector2((i + 0.5f) / SWATCHES, 0.5f)
    }

    // Light comes from above, a bit from the +x/+z side.
    private val lx = 0.35f
    private val ly = 0.85f
    private val lz = 0.4f

    private fun shade(c: Color4, nx: Float, ny: Float, nz: Float): Color4 {
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        val d = (nx * lx + ny * ly + nz * lz) / len
        val k = when {
            d > 0.7f -> 1f
            d > 0.3f -> 0.93f
            d > -0.15f -> 0.85f
            else -> 0.76f
        }
        return if (k == 1f) c else Color4(c.red * k, c.green * k, c.blue * k, 1f)
    }

    private fun bucket(part: Part, x: Float, z: Float): Bucket =
        buckets.getOrPut(Triple(part, floor(x / CELL).toInt(), floor(z / CELL).toInt())) { Bucket(part) }

    private var haloing = false

    /** A triangle whose front faces away from ([ox], [oy], [oz]) direction given by the normal hint. */
    fun tri(a: Vector3, b: Vector3, c: Vector3, color: Color4, hx: Float, hy: Float, hz: Float) {
        // Scenery standing where a shop goes is left out (the flat ground stays).
        if (clearShops && maxOf(a.y, b.y, c.y) > 0.05f && listOf(a, b, c).all { Stores.at(it.x, it.z, 0.25f) != null }) return
        val ux = b.x - a.x
        val uy = b.y - a.y
        val uz = b.z - a.z
        val vx = c.x - a.x
        val vy = c.y - a.y
        val vz = c.z - a.z
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val flip = nx * hx + ny * hy + nz * hz < 0f
        val glow = color in Light.glows
        val facing = (hx * lx + hy * ly + hz * lz) / sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(1e-6f)
        val part = if (haloing) Part.HALO else if (glow) Part.GLOW else if (facing > 0.3f) Part.LIT else Part.SHADE
        val bk = bucket(part, a.x, a.z)
        val uv = swatch(if (glow || haloing) color else shade(color, hx, hy, hz))
        repeat(3) { bk.uv.add(uv) }
        val s = bk.pos.size
        bk.pos.add(a)
        bk.pos.add(if (flip) c else b)
        bk.pos.add(if (flip) b else c)
        bk.idx.add(s)
        bk.idx.add(s + 1)
        bk.idx.add(s + 2)
    }

    fun quad(a: Vector3, b: Vector3, c: Vector3, d: Vector3, color: Color4, hx: Float, hy: Float, hz: Float) {
        tri(a, b, c, color, hx, hy, hz)
        tri(a, c, d, color, hx, hy, hz)
    }

    /**
     * A box centred on (cx, cy, cz), turned [yaw] about the vertical. [back] = false leaves out the
     * face at local -z (the side stuck to a wall).
     */
    fun box(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, color: Color4, yaw: Float = 0f, back: Boolean = true, bottom: Boolean = false) {
        val ax = cos(yaw)
        val az = -sin(yaw)
        val bx = sin(yaw)
        val bz = cos(yaw)
        fun p(u: Float, v: Float, w: Float) = Vector3(cx + ax * u * sx / 2f + bx * w * sz / 2f, cy + v * sy / 2f, cz + az * u * sx / 2f + bz * w * sz / 2f)
        quad(p(-1f, -1f, 1f), p(1f, -1f, 1f), p(1f, 1f, 1f), p(-1f, 1f, 1f), color, bx, 0f, bz)
        if (back) quad(p(-1f, -1f, -1f), p(1f, -1f, -1f), p(1f, 1f, -1f), p(-1f, 1f, -1f), color, -bx, 0f, -bz)
        quad(p(1f, -1f, -1f), p(1f, -1f, 1f), p(1f, 1f, 1f), p(1f, 1f, -1f), color, ax, 0f, az)
        quad(p(-1f, -1f, -1f), p(-1f, -1f, 1f), p(-1f, 1f, 1f), p(-1f, 1f, -1f), color, -ax, 0f, -az)
        quad(p(-1f, 1f, -1f), p(1f, 1f, -1f), p(1f, 1f, 1f), p(-1f, 1f, 1f), color, 0f, 1f, 0f)
        if (bottom) quad(p(-1f, -1f, -1f), p(1f, -1f, -1f), p(1f, -1f, 1f), p(-1f, -1f, 1f), color, 0f, -1f, 0f)
    }

    /** An upright cylinder (or cone when [topRadius] is 0), standing on y = [baseY]. */
    fun cylinder(cx: Float, baseY: Float, cz: Float, h: Float, r: Float, color: Color4, topRadius: Float = r, sides: Int = 10) {
        val top = Vector3(cx, baseY + h, cz)
        for (i in 0 until sides) {
            val a0 = 2f * PI.toFloat() * i / sides
            val a1 = 2f * PI.toFloat() * (i + 1) / sides
            val mx = cos((a0 + a1) / 2f)
            val mz = sin((a0 + a1) / 2f)
            val b0 = Vector3(cx + cos(a0) * r, baseY, cz + sin(a0) * r)
            val b1 = Vector3(cx + cos(a1) * r, baseY, cz + sin(a1) * r)
            if (topRadius <= 0f) {
                tri(b0, b1, top, color, mx, r / h, mz)
            } else {
                val t0 = Vector3(cx + cos(a0) * topRadius, baseY + h, cz + sin(a0) * topRadius)
                val t1 = Vector3(cx + cos(a1) * topRadius, baseY + h, cz + sin(a1) * topRadius)
                quad(b0, b1, t1, t0, color, mx, (r - topRadius) / h, mz)
                tri(top, t0, t1, color, 0f, 1f, 0f)
            }
        }
    }

    /** A low-poly ball: bushes, tree crowns, fruit. */
    fun blob(cx: Float, cy: Float, cz: Float, r: Float, color: Color4, squash: Float = 1f, rings: Int = 4, sides: Int = 7) {
        fun p(i: Int, j: Int): Vector3 {
            val t = PI.toFloat() * i / rings
            val a = 2f * PI.toFloat() * j / sides
            return Vector3(cx + sin(t) * cos(a) * r, cy + cos(t) * r * squash, cz + sin(t) * sin(a) * r)
        }
        for (i in 0 until rings) {
            val t = PI.toFloat() * (i + 0.5f) / rings
            for (j in 0 until sides) {
                val a = 2f * PI.toFloat() * (j + 0.5f) / sides
                val hx = sin(t) * cos(a)
                val hy = cos(t)
                val hz = sin(t) * sin(a)
                if (i > 0) tri(p(i, j), p(i + 1, j), p(i, j + 1), color, hx, hy, hz)
                if (i < rings - 1) tri(p(i, j + 1), p(i + 1, j), p(i + 1, j + 1), color, hx, hy, hz)
            }
        }
    }

    /** A flat round soft shadow on the ground. */
    fun shadow(cx: Float, cz: Float, rx: Float, rz: Float = rx) {
        val c = Vector3(cx, 0.015f, cz)
        for (i in 0 until 12) {
            val a0 = 2f * PI.toFloat() * i / 12
            val a1 = 2f * PI.toFloat() * (i + 1) / 12
            val bk = bucket(Part.SHADOW, cx, cz)
            val s = bk.pos.size
            bk.pos.add(c)
            bk.pos.add(Vector3(cx + cos(a1) * rx, 0.015f, cz + sin(a1) * rz))
            bk.pos.add(Vector3(cx + cos(a0) * rx, 0.015f, cz + sin(a0) * rz))
            bk.idx.add(s)
            bk.idx.add(s + 1)
            bk.idx.add(s + 2)
        }
    }

    /** The soft light round a lamp or lantern, with a pool on the ground under it if [pool]. Shows from dusk. */
    fun halo(cx: Float, cy: Float, cz: Float, r: Float, pool: Boolean = true) {
        haloing = true
        blob(cx, cy, cz, r, GLOW_HAZE, rings = 4, sides = 8)
        if (pool) for (i in 0 until 12) {
            val a0 = 2f * PI.toFloat() * i / 12
            val a1 = 2f * PI.toFloat() * (i + 1) / 12
            fun p(a: Float) = Vector3(cx + cos(a) * r * 2.4f, 0.03f, cz + sin(a) * r * 2.4f)
            tri(Vector3(cx, 0.03f, cz), p(a0), p(a1), GLOW_HAZE, 0f, 1f, 0f)
        }
        haloing = false
    }

    /**
     * A side outline in (z, y), going round a convex shape, pushed out [width] wide along x: car
     * bodies with sloping bonnets and windscreens.
     */
    fun extrude(outline: List<Pair<Float, Float>>, width: Float, color: Color4) {
        val half = width / 2f
        val cz = outline.map { it.first }.average().toFloat()
        val cy = outline.map { it.second }.average().toFloat()
        fun p(side: Float, i: Int) = Vector3(side * half, outline[i].second, outline[i].first)
        for (i in 1 until outline.size - 1) for (side in listOf(-1f, 1f)) {
            tri(p(side, 0), p(side, i), p(side, i + 1), color, side, 0f, 0f)
        }
        for (i in outline.indices) {
            val j = (i + 1) % outline.size
            var nz = outline[j].second - outline[i].second
            var ny = -(outline[j].first - outline[i].first)
            if (nz * ((outline[i].first + outline[j].first) / 2f - cz) + ny * ((outline[i].second + outline[j].second) / 2f - cy) < 0f) {
                nz = -nz
                ny = -ny
            }
            quad(p(-1f, i), p(1f, i), p(1f, j), p(-1f, j), color, 0f, ny, nz)
        }
    }

    /** A disc-shaped thing lying on its side along x (wheels, hubcaps), centred on (cx, cy, cz). */
    fun wheel(cx: Float, cy: Float, cz: Float, width: Float, r: Float, color: Color4, sides: Int = 14) {
        val half = width / 2f
        fun p(side: Float, a: Float) = Vector3(cx + side * half, cy + sin(a) * r, cz + cos(a) * r)
        for (i in 0 until sides) {
            val a0 = 2f * PI.toFloat() * i / sides
            val a1 = 2f * PI.toFloat() * (i + 1) / sides
            val m = (a0 + a1) / 2f
            quad(p(-1f, a0), p(1f, a0), p(1f, a1), p(-1f, a1), color, 0f, sin(m), cos(m))
            for (side in listOf(-1f, 1f)) tri(Vector3(cx + side * half, cy, cz), p(side, a0), p(side, a1), color, side, 0f, 0f)
        }
    }

    /** Everything so far as one mesh, for things that move: share it between as many entities as you like. */
    fun model(name: String): Pair<MeshResource, UnlitMaterial> {
        val pos = ArrayList<Vector3>()
        val idx = ArrayList<Int>()
        val uv = ArrayList<Vector2>()
        for (b in buckets.values) {
            if (b.part == Part.SHADOW || b.part == Part.HALO) continue
            val start = pos.size
            pos.addAll(b.pos)
            uv.addAll(b.uv)
            for (i in b.idx) idx.add(i + start)
        }
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var maxZ = -Float.MAX_VALUE
        for (p in pos) {
            minX = min(minX, p.x); maxX = max(maxX, p.x)
            minY = min(minY, p.y); maxY = max(maxY, p.y)
            minZ = min(minZ, p.z); maxZ = max(maxZ, p.z)
        }
        val bounds = BoundingBox(
            center = Vector3((minX + maxX) / 2f, (minY + maxY) / 2f, (minZ + maxZ) / 2f),
            halfExtent = Vector3((maxX - minX) / 2f, (maxY - minY) / 2f, (maxZ - minZ) / 2f),
        )
        val material = paletteMaterial()
        Light.register(material, WHITE_TINT, Side.FLAT)
        val mesh = MeshResource.createWithMeshModel(MeshModel(positions = pos, triangleIndices = idx, uv0 = uv), bounds, name)
        buckets.clear()
        return mesh to material
    }

    /** Turns every bucket into one mesh entity under [parent]. */
    suspend fun bake(parent: Entity) {
        var n = 0
        val lit = paletteMaterial().also { Light.register(it, WHITE_TINT, Side.LIT) }
        val shaded = paletteMaterial().also { Light.register(it, WHITE_TINT, Side.SHADE) }
        val glowing = paletteMaterial()
        val haze = glass(GLOW_HAZE, 0.16f)
        val shade = glass(Color4(0.05f, 0.04f, 0.1f, 1f), 0.22f)
        for (b in buckets.values) {
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE
            for (p in b.pos) {
                minX = min(minX, p.x); maxX = max(maxX, p.x)
                minY = min(minY, p.y); maxY = max(maxY, p.y)
                minZ = min(minZ, p.z); maxZ = max(maxZ, p.z)
            }
            val bounds = BoundingBox(
                center = Vector3((minX + maxX) / 2f, (minY + maxY) / 2f, (minZ + maxZ) / 2f),
                halfExtent = Vector3((maxX - minX) / 2f, (maxY - minY) / 2f, (maxZ - minZ) / 2f),
            )
            val model = MeshModel(positions = b.pos, triangleIndices = b.idx, uv0 = if (b.part == Part.SHADOW || b.part == Part.HALO) null else b.uv)
            val e = Entity()
            e.components.set(ModelComponent(MeshResource.createWithMeshModel(model, bounds, "town${n++}"), when (b.part) {
                Part.LIT -> lit
                Part.SHADE -> shaded
                Part.GLOW -> glowing
                Part.SHADOW -> shade
                Part.HALO -> haze
            }))
            if (b.part == Part.HALO) Light.halo(e)
            parent.addChild(e)
            yield()
        }
        buckets.clear()
    }

    /** One column of pixels per colour. It's the same all the way up, so it can't be read upside down. */
    private fun paletteMaterial(): UnlitMaterial {
        val bmp = Bitmap.createBitmap(SWATCHES * SWATCH_PX, SWATCH_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()
        swatches.forEachIndexed { i, c ->
            paint.color = android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
            canvas.drawRect((i * SWATCH_PX).toFloat(), 0f, ((i + 1) * SWATCH_PX).toFloat(), SWATCH_PX.toFloat(), paint)
        }
        return UnlitMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(1f, 1f, 1f, 1f))
            setBaseColorTexture(TextureResource.create(bmp, TextureCreateOption().apply { mipmapMode = TextureMipmapMode.NONE }))
        }
    }
}
