package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Store
import com.example.sorrysorrysorry.p3a9c1e07.game.Treat
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.TextureCreateOption
import com.pico.spatial.core.ecs.resource.TextureMipmapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.math.atan2

private fun hex(v: Long) = Color4(((v shr 16) and 255) / 255f, ((v shr 8) and 255) / 255f, (v and 255) / 255f, 1f)

private val SHOP_WOOD = hex(0xA8714A)
private val SHOP_DARK = hex(0x5B3B2C)
private val SHOP_CREAMY = hex(0xF7EEDC)
private val SHOP_GOODS = listOf(hex(0xE8555A), hex(0xF2B33D), hex(0x4FA96B), hex(0x4A86D8), hex(0xB76BC4), hex(0xF08BB0))

/** A walk-in shop and everything in it, drawn into [baker]. */
internal class StoreArt(private val store: Store, private val baker: Baker) {
    /** A box [su] along the front, [sv] deep, its underside at [y]. */
    private fun box(u: Float, v: Float, y: Float, su: Float, sy: Float, sv: Float, c: Color4) {
        val alongX = abs(store.iz) > 0.5f
        baker.box(store.wx(u, v), y + sy / 2f, store.wz(u, v), if (alongX) su else sv, sy, if (alongX) sv else su, c, bottom = y > 1.4f)
    }

    private fun pot(u: Float, v: Float, y: Float, h: Float, r: Float, c: Color4, top: Float = r) =
        baker.cylinder(store.wx(u, v), y, store.wz(u, v), h, r, c, top)

    private fun ball(u: Float, v: Float, y: Float, r: Float, c: Color4) = baker.blob(store.wx(u, v), y, store.wz(u, v), r, c)

    fun build(parent: Entity) {
        val (wall, trim, floor) = when (store.treat) {
            Treat.REFILL -> Triple(hex(0xF6D7B0), hex(0xC8654E), hex(0xD9A774))
            Treat.SWEETS -> Triple(hex(0xF7C6D9), hex(0xD8507F), hex(0xEFE3F0))
            Treat.SNEAKERS -> Triple(hex(0xBFE0E8), hex(0x2F7E96), hex(0x8FA3B8))
            Treat.WRAP -> Triple(hex(0xF3E3A6), hex(0xB07A2A), hex(0xBFA98A))
        }
        val half = Store.WIDTH / 2f
        val deep = Store.DEPTH
        val w = Store.WALL
        val side = (Store.WIDTH - Store.DOOR) / 2f
        // Shell.
        for (i in 0 until 8) for (j in 0 until 6) {
            val c = if ((i + j) % 2 == 0) floor else floor.adjustBrightness(0.9f)
            box(-half + Store.WIDTH / 16f + i * Store.WIDTH / 8f, deep / 12f + j * deep / 6f, 0.005f, Store.WIDTH / 8f, 0.012f, deep / 6f, c)
        }
        box(0f, deep - w / 2f, 0f, Store.WIDTH, 2.8f, w, wall)
        for (s in listOf(-1f, 1f)) {
            box(s * (half - w / 2f), deep / 2f, 0f, w, 2.8f, deep - 0.02f, wall)
            box(s * (half - side / 2f), w / 2f, 0f, side - 0.02f, 2.8f, w, wall)
            box(s * (Store.DOOR / 2f + 0.05f), -0.02f, 0f, 0.12f, 2.4f, 0.1f, trim) // door frame
            box(s * (half - side / 2f), -0.04f, 0.8f, side - 0.45f, 1.2f, 0.05f, hex(0x9FD8F0)) // window
            box(s * (half - side / 2f), -0.07f, 0.74f, side - 0.3f, 0.08f, 0.1f, trim)
            pot(s * (Store.DOOR / 2f + 0.35f), -0.25f, 0f, 0.35f, 0.14f, SHOP_DARK, 0.18f)
            ball(s * (Store.DOOR / 2f + 0.35f), -0.25f, 0.52f, 0.22f, hex(0x4FA96B))
        }
        // Outside the side walls: a painted skirting, a band and a little window each.
        for (s in listOf(-1f, 1f)) {
            box(s * (half + 0.02f), deep / 2f, 0f, 0.04f, 0.45f, deep, trim)
            box(s * (half + 0.02f), deep / 2f, 2.25f, 0.04f, 0.14f, deep, trim)
            box(s * (half + 0.015f), deep / 2f, 0.95f, 0.03f, 1f, 1.5f, SHOP_CREAMY)
            box(s * (half + 0.035f), deep / 2f, 1.03f, 0.03f, 0.84f, 1.34f, hex(0x9FD8F0))
            box(s * (half + 0.055f), deep / 2f, 1.03f, 0.02f, 0.84f, 0.07f, SHOP_CREAMY)
        }
        box(0f, w / 2f, 2.35f, Store.DOOR, 0.45f, w, wall)
        box(0f, deep / 2f, 2.8f, Store.WIDTH + 0.1f, 0.2f, deep + 0.05f, trim)
        for (i in 0 until 9) box(-half + 0.26f + i * 0.51f, -0.22f, 2.36f, 0.51f, 0.14f, 0.42f, if (i % 2 == 0) trim else SHOP_CREAMY) // awning
        // Ceiling lamps, a rug at the door and the counter.
        for (u in listOf(-1.1f, 1.1f)) {
            box(u, deep / 2f, 2.55f, 0.03f, 0.25f, 0.03f, SHOP_DARK)
            pot(u, deep / 2f, 2.38f, 0.18f, 0.2f, hex(0xFFE9A8), 0.06f)
        }
        box(0f, 0.75f, 0.02f, 1.5f, 0.01f, 0.8f, trim)
        box(0f, deep - 0.95f, 0f, 2.2f, 0.85f, 0.4f, SHOP_WOOD)
        box(0f, deep - 0.95f, 0.85f, 2.36f, 0.07f, 0.5f, SHOP_CREAMY)
        for (i in -1..1) box(i * 0.68f, deep - 1.17f, 0.15f, 0.5f, 0.55f, 0.03f, trim)
        // The till.
        box(0.85f, deep - 0.95f, 0.92f, 0.32f, 0.2f, 0.26f, SHOP_DARK)
        box(0.85f, deep - 0.99f, 1.12f, 0.26f, 0.12f, 0.05f, hex(0x9FE0B0))
        // Shelves on the back and side walls, stocked according to the trade.
        for (y in listOf(0.9f, 1.45f, 2.0f)) {
            box(0f, deep - w - 0.14f, y, Store.WIDTH - 0.5f, 0.05f, 0.26f, SHOP_WOOD)
            for (i in 0 until 11) goods(-1.9f + i * 0.38f, deep - w - 0.14f, y + 0.05f, i)
            for (s in listOf(-1f, 1f)) {
                box(s * (half - w - 0.14f), deep / 2f, y, 0.26f, 0.05f, deep - 1.3f, SHOP_WOOD)
                for (i in 0 until 6) goods(s * (half - w - 0.14f), 0.85f + i * 0.36f, y + 0.05f, i + 2)
            }
        }
        furnish(trim)
        sign(parent)
    }

    private fun goods(u: Float, v: Float, y: Float, i: Int) {
        val c = SHOP_GOODS[i % SHOP_GOODS.size]
        when (store.treat) {
            Treat.REFILL -> {
                pot(u, v, y, 0.2f, 0.065f, c, 0.085f)
                box(u + 0.02f, v, y + 0.18f, 0.015f, 0.14f, 0.015f, SHOP_CREAMY)
            }
            Treat.SWEETS -> {
                pot(u, v, y, 0.18f, 0.095f, SHOP_CREAMY)
                for (k in -1..1) ball(u + k * 0.045f, v - 0.07f, y + 0.08f + abs(k) * 0.03f, 0.038f, SHOP_GOODS[(i + k + 6) % SHOP_GOODS.size])
                pot(u, v, y + 0.18f, 0.05f, 0.075f, c)
            }
            Treat.SNEAKERS -> {
                box(u, v, y, 0.26f, 0.05f, 0.13f, SHOP_CREAMY)
                box(u - 0.03f, v, y + 0.05f, 0.2f, 0.09f, 0.12f, c)
                box(u - 0.08f, v, y + 0.14f, 0.09f, 0.05f, 0.11f, c)
            }
            Treat.WRAP -> {
                val tall = 0.16f + (i % 3) * 0.07f
                box(u, v, y, 0.27f, tall, 0.2f, hex(0xC9975A))
                box(u, v - 0.005f, y, 0.05f, tall + 0.005f, 0.2f, c)
            }
        }
    }

    private fun furnish(trim: Color4) {
        val deep = Store.DEPTH
        when (store.treat) {
            Treat.REFILL -> {
                for (u in listOf(-1.5f, 1.55f)) {
                    pot(u, 1.0f, 0f, 0.7f, 0.04f, SHOP_DARK)
                    pot(u, 1.0f, 0.7f, 0.08f, 0.2f, trim)
                }
                pot(-0.75f, deep - 0.95f, 0.92f, 0.3f, 0.14f, hex(0xC9CDD6), 0.11f) // urn
                ball(-0.75f, deep - 0.95f, 1.26f, 0.05f, SHOP_DARK)
            }
            Treat.SWEETS -> {
                for (u in listOf(-1.55f, 1.55f)) {
                    pot(u, 0.9f, 0f, 1.2f, 0.03f, SHOP_CREAMY)
                    ball(u, 0.9f, 1.3f, 0.2f, trim) // giant lollipop
                    ball(u, 0.86f, 1.3f, 0.12f, SHOP_CREAMY)
                    ball(u, 0.82f, 1.3f, 0.06f, trim)
                }
                pot(-0.75f, deep - 0.95f, 0.92f, 0.08f, 0.2f, trim)
                for (k in 0 until 5) ball(-0.83f + k * 0.04f, deep - 0.95f, 1.03f + (k % 2) * 0.05f, 0.055f, SHOP_GOODS[k])
            }
            Treat.SNEAKERS -> {
                box(-1.45f, 1.2f, 0.32f, 0.55f, 0.1f, 1.1f, trim) // try-on bench
                for (v in listOf(0.75f, 1.65f)) box(-1.45f, v, 0f, 0.45f, 0.32f, 0.08f, SHOP_DARK)
                box(1.9f, 1.3f, 0.1f, 0.06f, 1.6f, 0.7f, hex(0xDDF4FF)) // mirror
                box(1.93f, 1.3f, 0.05f, 0.05f, 1.72f, 0.82f, trim)
            }
            Treat.WRAP -> {
                for ((i, at) in listOf(-1.5f to 0.9f, -1.62f to 1.5f, 1.55f to 1.1f).withIndex()) {
                    box(at.first, at.second, 0f, 0.55f, 0.45f, 0.5f, hex(0xC9975A))
                    box(at.first, at.second, 0.45f, 0.09f, 0.008f, 0.5f, trim)
                    if (i == 0) box(at.first, at.second, 0.46f, 0.38f, 0.32f, 0.36f, hex(0xB98449))
                }
                box(-0.75f, deep - 0.95f, 0.92f, 0.34f, 0.08f, 0.28f, hex(0x8A93A6)) // scales
                pot(-0.75f, deep - 0.95f, 1.0f, 0.03f, 0.17f, SHOP_CREAMY)
            }
        }
    }

    private fun sign(parent: Entity) {
        val mat = signs.getOrPut(store.treat) {
            val m = UnlitMaterial.create(BlendingMode.MASKED)
            m.setBaseColor(Color4(1f, 1f, 1f, 1f))
            m.setBaseColorTexture(TextureResource.create(letters(store.treat.sign), TextureCreateOption().apply { mipmapMode = TextureMipmapMode.GENERATE_ALL }))
            m.setOpacityThreshold(0.4f)
            m
        }
        box(0f, -0.06f, 2.6f, 3.2f, 0.46f, 0.08f, SHOP_DARK)
        val e = Mover()
        e.entity.components.set(ModelComponent(plane, mat))
        e.pose(Vector3(store.wx(0f, -0.11f), 2.83f, store.wz(0f, -0.11f)), Quat(Y_AXIS, atan2(-store.ix, -store.iz)), null)
        parent.addChild(e.entity)
    }

    private companion object {
        val signs = HashMap<Treat, UnlitMaterial>()
        val plane: MeshResource by lazy { MeshResource.createPlane(3f, 0.39f) }
    }
}
