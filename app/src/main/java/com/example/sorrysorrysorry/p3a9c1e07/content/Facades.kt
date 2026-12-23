package com.example.sorrysorrysorry.p3a9c1e07.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.sorrysorrysorry.p3a9c1e07.game.Chair
import com.example.sorrysorrysorry.p3a9c1e07.game.Obstacles
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureCreateOption
import com.pico.spatial.core.ecs.resource.TextureMipmapMode
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private fun rgb(hex: Long) = Color4(((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, 1f)

internal val CREAM = rgb(0xF4EBD6)
internal val WOOD = rgb(0x8A5A32)
internal val DARK = rgb(0x3B2F3F)
internal val GLASS_BLUE = rgb(0x8EC6E0)
internal val LEAF = rgb(0x3F9A55)
internal val IRON = rgb(0x2E3238)

/** Muted paint for the homes above the shops, so neighbours don't look like copies. */
private val WALLS = longArrayOf(0xB8584A, 0xD8A257, 0xEADFC4, 0x8FA98A, 0x6F8FB0, 0xC9A23F, 0xD99AA6, 0x4F8F8C, 0x9B8576, 0xA9779F).map { rgb(it) }
private val BLOOM = longArrayOf(0xF06292, 0xFFD54F, 0xBA68C8, 0xEF5350, 0xFFFFFF).map { rgb(it) }

internal enum class Shop(val sign: String, val body: Long, val trim: Long) {
    BOBA("BOBA BUBBLE", 0xF1D9C4, 0xC94F72),
    BAKERY("CRUMBS BAKERY", 0xEBD3A6, 0x9E5526),
    FLOWERS("PETAL POWER", 0xCFE0C3, 0x2F7A4C),
    BOOKS("PAGE TURNER", 0x3E5C85, 0x27395A),
    PIZZA("SLICE OF LIFE", 0xB5483A, 0x7C2A22),
    PHARMACY("FEEL BETTER", 0xDCEDEA, 0x1F8B7D),
    TOYS("WOBBLE TOYS", 0xF2DE7E, 0x6B3FB0),
    BARBER("SNIP SNIP", 0xD8D5E4, 0x285F9E),
    CAFE("CAFE NOODLE", 0x4F6B52, 0x2E4433),
    FRUIT("BERRY NICE", 0xE9E2C8, 0x567A2C),
    MUSIC("OFF KEY RECORDS", 0x4A3D55, 0xD9822B),
    CLOTHES("SOCKS & SUCH", 0xE7C9CF, 0x7A3050),
    CORNER("CORNER SHOP", 0xF3E3C0, 0xC8392E),
    HOME("No. 7", 0xF0AFC6, 0x8E3F60),
}

/** Local coordinates on a wall: [u] along it, y up, [d] out of it. */
internal class Wall(private val b: Baker, val cx: Float, val cz: Float, val nx: Float, val nz: Float) {
    private val tx = nz
    private val tz = -nx
    val yaw = atan2(nx, nz)

    fun x(u: Float, d: Float) = cx + tx * u + nx * d
    fun z(u: Float, d: Float) = cz + tz * u + nz * d
    fun p(u: Float, y: Float, d: Float) = Vector3(x(u, d), y, z(u, d))

    /** A box [su] wide, [sy] tall, standing [sd] out from depth [d] (the face against the wall is left out). */
    fun box(u: Float, y: Float, d: Float, su: Float, sy: Float, sd: Float, c: Color4) {
        b.box(x(u, d + sd / 2f), y, z(u, d + sd / 2f), su, sy, sd, c, yaw, back = false, bottom = y > 2.2f)
    }

    fun blob(u: Float, y: Float, d: Float, r: Float, c: Color4) = b.blob(x(u, d), y, z(u, d), r, c, rings = 3, sides = 6)

    /** A flat disc facing out (pizzas, clocks, records). */
    fun disc(u: Float, y: Float, d: Float, r: Float, c: Color4, sides: Int = 12) {
        val centre = p(u, y, d)
        for (i in 0 until sides) {
            val a0 = 6.2832f * i / sides
            val a1 = 6.2832f * (i + 1) / sides
            b.tri(centre, p(u + cos(a0) * r, y + sin(a0) * r, d), p(u + cos(a1) * r, y + sin(a1) * r, d), c, nx, 0f, nz)
        }
    }

    fun quad(a: Vector3, bb: Vector3, c: Vector3, dd: Vector3, col: Color4, up: Float) = b.quad(a, bb, c, dd, col, nx * (1f - up), up, nz * (1f - up))
    fun tri(a: Vector3, bb: Vector3, c: Vector3, col: Color4) = b.tri(a, bb, c, col, nx, 0f, nz)
}

/** Builds the fronts of buildings: a shop at street level and homes above, all real geometry. */
internal class Facades(private val street: Entity, private val baker: Baker) {
    private val signs = HashMap<Shop, UnlitMaterial>()
    private val planes = HashMap<Float, MeshResource>()
    private val deck = ArrayList<Shop>()
    private val rnd = Random(99)
    val chairs = ChairModel()

    private val placed = ArrayList<Triple<Float, Float, Shop>>()

    /** Shops come out of a shuffled deck, skipping any that already stands within a few doors. */
    private fun nextShop(x: Float, z: Float): Shop {
        if (deck.size < 4) deck.addAll(0, Shop.entries.filter { it != Shop.CORNER && it != Shop.HOME }.shuffled(rnd))
        val nearby = placed.filter { (it.first - x) * (it.first - x) + (it.second - z) * (it.second - z) < 144f }.map { it.third }.toSet()
        val i = deck.indexOfLast { it !in nearby }.takeIf { it >= 0 } ?: deck.lastIndex
        return deck.removeAt(i)
    }

    /**
     * Decorates one wall: ([cx], [cz]) its middle on the ground, ([nx], [nz]) outward, [width] along it.
     * [special] may claim a bay (by its centre and width) for the home or the corner shop.
     */
    fun face(cx: Float, cz: Float, nx: Float, nz: Float, width: Float, height: Float, special: (Float, Float, Float) -> Shop?) {
        val wall = Wall(baker, cx, cz, nx, nz)
        // Bays of uneven width.
        val count = Math.round(width / 4.2f).coerceAtLeast(1)
        val weights = FloatArray(count) { 0.8f + rnd.nextFloat() * 0.4f }
        val scale = width / weights.sum()
        var start = -width / 2f
        for (i in 0 until count) {
            val w = weights[i] * scale
            val u = start + w / 2f
            start += w
            val shop = special(wall.x(u, 0f), wall.z(u, 0f), w) ?: nextShop(wall.x(u, 0f), wall.z(u, 0f))
            placed.add(Triple(wall.x(u, 0f), wall.z(u, 0f), shop))
            shopfront(wall, u, w, shop)
            upper(wall, u, w, height, if (shop == Shop.HOME) rgb(0xF0AFC6) else WALLS[rnd.nextInt(WALLS.size)], rnd.nextInt(3))
        }
        wall.box(0f, 3.2f, 0f, width, 0.16f, 0.3f, CREAM) // ledge
        wall.box(0f, height - 0.12f, 0f, width, 0.24f, 0.32f, CREAM) // cornice
        wall.box(0f, 0.12f, 0f, width, 0.24f, 0.1f, rgb(0x8E5A4A)) // footing
    }

    // ---------- Street level ----------

    private fun shopfront(w: Wall, u: Float, width: Float, shop: Shop) {
        val body = rgb(shop.body)
        val trim = rgb(shop.trim)
        w.box(u, 1.6f, 0f, width, 3.2f, 0.03f, body)
        w.box(u - width / 2f + 0.09f, 1.6f, 0f, 0.18f, 3.2f, 0.2f, trim)
        w.box(u + width / 2f - 0.09f, 1.6f, 0f, 0.18f, 3.2f, 0.2f, trim)
        // Sign board with a gold rim; only the lettering is painted.
        w.box(u, 2.94f, 0f, width - 0.3f, 0.46f, 0.14f, rgb(0xF2C14E))
        w.box(u, 2.94f, 0.14f, width - 0.38f, 0.38f, 0.015f, trim)
        sign(w, u, shop, (width - 0.5f).coerceAtMost(2.6f))
        if (shop == Shop.HOME) {
            home(w, u, width)
            return
        }
        val doorU = u + width / 2f - 0.72f
        door(w, doorU, trim)
        val winLeft = u - width / 2f + 0.3f
        val winRight = doorU - 0.62f
        window(w, (winLeft + winRight) / 2f, winRight - winLeft, shop, trim)
        awning(w, u, width - 0.36f, trim)
        when (shop) {
            Shop.CAFE, Shop.BOBA, Shop.PIZZA -> tables(w, u, width, trim)
            Shop.FRUIT -> crates(w, u, width)
            Shop.FLOWERS -> buckets(w, u, width)
            else -> if (rnd.nextInt(3) == 0) planter(w, u - width / 2f + 0.4f) else if (rnd.nextInt(3) == 0) bench(w, (winLeft + winRight) / 2f)
        }
    }

    private fun door(w: Wall, u: Float, trim: Color4) {
        w.box(u - 0.48f, 1.2f, 0f, 0.1f, 2.4f, 0.16f, CREAM)
        w.box(u + 0.48f, 1.2f, 0f, 0.1f, 2.4f, 0.16f, CREAM)
        w.box(u, 2.4f, 0f, 1.06f, 0.1f, 0.18f, CREAM)
        w.box(u, 1.16f, 0.03f, 0.86f, 2.32f, 0.03f, trim)
        w.box(u, 1.62f, 0.06f, 0.56f, 0.9f, 0.015f, GLASS_BLUE)
        w.box(u, 0.6f, 0.06f, 0.56f, 0.6f, 0.02f, CREAM)
        w.blob(u - 0.28f, 1.1f, 0.12f, 0.05f, rgb(0xF2C14E))
        w.box(u, 0.04f, 0f, 1.1f, 0.08f, 0.42f, rgb(0xA8A2AD)) // step
    }

    private fun window(w: Wall, u: Float, width: Float, shop: Shop, trim: Color4) {
        val half = width / 2f
        w.box(u, 1.35f, 0.03f, width, 1.55f, 0.015f, GLASS_BLUE) // the room behind
        w.box(u - half - 0.05f, 1.35f, 0f, 0.12f, 1.75f, 0.24f, trim)
        w.box(u + half + 0.05f, 1.35f, 0f, 0.12f, 1.75f, 0.24f, trim)
        w.box(u, 2.18f, 0f, width + 0.22f, 0.12f, 0.26f, trim)
        w.box(u, 0.53f, 0f, width + 0.3f, 0.1f, 0.34f, CREAM) // sill
        w.box(u, 0.28f, 0f, width + 0.1f, 0.4f, 0.14f, trim)
        w.box(u, 1.35f, 0.22f, 0.05f, 1.55f, 0.02f, CREAM) // mullion
        display(w, u, width, shop)
    }

    /** The goods, sitting on the sill in front of the glass. */
    private fun display(w: Wall, u: Float, width: Float, shop: Shop) {
        val n = ((width - 0.2f) / 0.38f).toInt().coerceIn(2, 5)
        val step = width / n
        w.box(u, 1.38f, 0.045f, width - 0.1f, 0.05f, 0.17f, WOOD) // shelf
        for (i in 0 until n) {
            val x = u - width / 2f + step * (i + 0.5f)
            val tone = BLOOM[(i + shop.ordinal) % 4]
            for (row in 0 until 2) {
                val y = if (row == 0) 0.58f else 1.41f
                when (shop) {
                    Shop.BOBA -> {
                        w.box(x, y + 0.14f, 0.07f, 0.14f, 0.28f, 0.12f, if ((i + row) % 2 == 0) rgb(0xC98F5F) else rgb(0xF29BB4))
                        w.box(x, y + 0.3f, 0.07f, 0.17f, 0.04f, 0.14f, rgb(shop.trim))
                        w.box(x + 0.03f, y + 0.4f, 0.12f, 0.025f, 0.18f, 0.025f, rgb(0x4C83C9))
                    }
                    Shop.BAKERY, Shop.CAFE -> {
                        w.box(x, y + 0.06f, 0.06f, 0.26f, 0.12f, 0.14f, rgb(0xD9974C))
                        w.blob(x, y + 0.14f, 0.13f, 0.08f, if (row == 0) rgb(0xE7B36A) else rgb(0xF48FB1))
                    }
                    Shop.FLOWERS, Shop.FRUIT -> {
                        w.box(x, y + 0.08f, 0.07f, 0.14f, 0.16f, 0.12f, rgb(0xC96B45))
                        w.blob(x, y + 0.24f, 0.13f, 0.09f, LEAF)
                        w.blob(x + 0.04f, y + 0.34f, 0.15f, 0.055f, tone)
                    }
                    Shop.BOOKS, Shop.MUSIC -> for (k in 0 until 4) {
                        w.box(x - 0.12f + k * 0.08f, y + 0.16f + (k % 2) * 0.02f, 0.06f, 0.06f, 0.3f + (k % 3) * 0.03f, 0.14f, BLOOM[(k + i + row) % 4])
                    }
                    Shop.PIZZA -> {
                        w.disc(x, y + 0.18f, 0.12f, 0.17f, rgb(0xE0A050))
                        w.disc(x, y + 0.18f, 0.125f, 0.13f, rgb(0xFFD45A))
                        for (k in 0 until 3) w.disc(x + cos(k * 2.1f) * 0.07f, y + 0.18f + sin(k * 2.1f) * 0.07f, 0.13f, 0.028f, rgb(0xC8392E), 8)
                    }
                    Shop.PHARMACY, Shop.BARBER -> {
                        w.box(x, y + 0.12f, 0.07f, 0.12f, 0.24f, 0.1f, CREAM)
                        w.box(x, y + 0.27f, 0.08f, 0.06f, 0.06f, 0.06f, rgb(shop.trim))
                        w.box(x, y + 0.12f, 0.17f, 0.1f, 0.08f, 0.01f, tone)
                    }
                    Shop.TOYS -> if ((i + row) % 2 == 0) {
                        w.blob(x, y + 0.12f, 0.13f, 0.11f, rgb(0xC98F5F))
                        w.blob(x, y + 0.29f, 0.13f, 0.08f, rgb(0xC98F5F))
                        w.blob(x - 0.06f, y + 0.37f, 0.13f, 0.035f, WOOD)
                        w.blob(x + 0.06f, y + 0.37f, 0.13f, 0.035f, WOOD)
                    } else {
                        w.box(x, y + 0.11f, 0.06f, 0.2f, 0.2f, 0.16f, tone)
                    }
                    else -> { // clothes, corner shop
                        w.box(x, y + 0.2f, 0.07f, 0.2f, 0.34f, 0.08f, tone)
                        w.box(x, y + 0.4f, 0.08f, 0.1f, 0.06f, 0.06f, CREAM)
                    }
                }
            }
        }
    }

    private fun awning(w: Wall, u: Float, width: Float, trim: Color4) {
        val strips = (width / 0.32f).toInt().coerceAtLeast(4)
        val sw = width / strips
        for (i in 0 until strips) {
            val c = if (i % 2 == 0) trim else CREAM
            val a = u - width / 2f + i * sw
            val z = a + sw
            w.quad(w.p(a, 2.68f, 0.05f), w.p(z, 2.68f, 0.05f), w.p(z, 2.36f, 0.68f), w.p(a, 2.36f, 0.68f), c, 0.85f)
            // Underside, so it isn't see-through from the pavement.
            w.quad(w.p(a, 2.66f, 0.05f), w.p(a, 2.34f, 0.68f), w.p(z, 2.34f, 0.68f), w.p(z, 2.66f, 0.05f), c, -0.8f)
            w.quad(w.p(a, 2.36f, 0.68f), w.p(z, 2.36f, 0.68f), w.p(z, 2.26f, 0.68f), w.p(a, 2.26f, 0.68f), c, 0f)
            w.tri(w.p(a, 2.26f, 0.68f), w.p(z, 2.26f, 0.68f), w.p((a + z) / 2f, 2.14f, 0.68f), c)
        }
    }

    // ---------- Pavement furniture (with hitboxes) ----------

    private fun tables(w: Wall, u: Float, width: Float, trim: Color4) {
        val n = if (width > 4f) 2 else 1
        for (i in 0 until n) {
            val tu = if (n == 1) u - 0.5f else u - width / 4f + i * width / 2f - 0.3f
            val x = w.x(tu, 0.62f)
            val z = w.z(tu, 0.62f)
            baker.shadow(x, z, 0.42f)
            baker.cylinder(x, 0f, z, 0.04f, 0.2f, IRON)
            baker.cylinder(x, 0.04f, z, 0.68f, 0.035f, IRON)
            baker.cylinder(x, 0.72f, z, 0.05f, 0.34f, CREAM, sides = 14)
            baker.cylinder(x + 0.1f, 0.77f, z + 0.05f, 0.12f, 0.045f, trim)
            baker.cylinder(x - 0.09f, 0.77f, z - 0.07f, 0.03f, 0.11f, rgb(0xFFFFFF))
            Obstacles.circle(x, z, 0.34f)
            if (rnd.nextBoolean()) { // parasol
                baker.cylinder(x, 0.77f, z, 1.45f, 0.022f, IRON)
                baker.cylinder(x, 2.0f, z, 0.3f, 0.78f, trim, topRadius = 0f, sides = 8)
            }
            // A chair either side, turned to the table.
            for (s in listOf(-1f, 1f)) {
                val cu = tu + s * 0.62f
                val yaw = atan2(x - w.x(cu, 0.62f), z - w.z(cu, 0.62f))
                chairs.place(street, Chair(w.x(cu, 0.62f), w.z(cu, 0.62f), yaw).also { Obstacles.chairs.add(it) })
            }
        }
    }

    private fun crates(w: Wall, u: Float, width: Float) {
        for (i in 0 until 3) {
            val cu = u - width / 2f + 0.55f + i * 0.72f
            val x = w.x(cu, 0.42f)
            val z = w.z(cu, 0.42f)
            baker.shadow(x, z, 0.44f, 0.44f)
            baker.box(x, 0.2f, z, 0.62f, 0.4f, 0.5f, WOOD, w.yaw)
            baker.box(x, 0.46f, z, 0.66f, 0.12f, 0.54f, rgb(0xB58253), w.yaw)
            val fruit = longArrayOf(0xEF6C00, 0xD32F2F, 0x8BC34A)[i]
            for (k in 0 until 7) {
                baker.blob(w.x(cu - 0.2f + (k % 4) * 0.13f, 0.34f + (k / 4) * 0.15f), 0.58f, w.z(cu - 0.2f + (k % 4) * 0.13f, 0.34f + (k / 4) * 0.15f), 0.08f, rgb(fruit), rings = 3, sides = 6)
            }
            Obstacles.circle(x, z, 0.34f)
        }
    }

    private fun buckets(w: Wall, u: Float, width: Float) {
        for (i in 0 until 4) {
            val cu = u - width / 2f + 0.45f + i * 0.46f
            val x = w.x(cu, 0.38f)
            val z = w.z(cu, 0.38f)
            val h = 0.26f + (i % 2) * 0.14f
            baker.shadow(x, z, 0.24f)
            baker.cylinder(x, 0f, z, h, 0.13f, rgb(0x8E9AA6), topRadius = 0.17f)
            baker.blob(x, h + 0.16f, z, 0.18f, LEAF)
            for (k in 0 until 5) baker.blob(x + cos(k * 1.26f) * 0.13f, h + 0.28f + (k % 2) * 0.05f, z + sin(k * 1.26f) * 0.13f, 0.055f, BLOOM[(i + k) % 5], rings = 3, sides = 5)
            Obstacles.circle(x, z, 0.19f)
        }
    }

    private fun planter(w: Wall, u: Float) {
        val x = w.x(u, 0.38f)
        val z = w.z(u, 0.38f)
        baker.shadow(x, z, 0.36f)
        baker.cylinder(x, 0f, z, 0.45f, 0.2f, rgb(0xB86B45), topRadius = 0.27f)
        baker.blob(x, 0.72f, z, 0.32f, LEAF)
        baker.blob(x + 0.08f, 1.02f, z, 0.2f, rgb(0x55B06A))
        for (k in 0 until 4) baker.blob(x + cos(k * 1.6f) * 0.27f, 0.82f + (k % 2) * 0.12f, z + sin(k * 1.6f) * 0.27f, 0.05f, BLOOM[k], rings = 3, sides = 5)
        Obstacles.circle(x, z, 0.3f)
    }

    private fun bench(w: Wall, u: Float) {
        for (s in listOf(-0.65f, 0.65f)) {
            w.box(u + s, 0.22f, 0.3f, 0.08f, 0.44f, 0.4f, IRON)
            w.box(u + s, 0.72f, 0.3f, 0.08f, 0.6f, 0.07f, IRON)
        }
        for (k in 0 until 3) w.box(u, 0.47f, 0.32f + k * 0.14f, 1.5f, 0.05f, 0.11f, WOOD)
        for (k in 0 until 2) w.box(u, 0.72f + k * 0.18f, 0.34f, 1.5f, 0.12f, 0.04f, WOOD)
        baker.shadow(w.x(u, 0.5f), w.z(u, 0.5f), 0.45f)
        Obstacles.line(w.x(u - 0.65f, 0.48f), w.z(u - 0.65f, 0.48f), w.x(u + 0.65f, 0.48f), w.z(u + 0.65f, 0.48f), 0.26f)
    }

    private fun home(w: Wall, u: Float, width: Float) {
        door(w, u + width / 2f - 0.85f, rgb(0x8A4B2A))
        val wu = u - width / 4f
        w.box(wu, 1.45f, 0.03f, 1.5f, 1.2f, 0.015f, GLASS_BLUE)
        w.box(wu - 0.62f, 1.45f, 0.05f, 0.24f, 1.2f, 0.02f, rgb(0xE86A8E))
        w.box(wu + 0.62f, 1.45f, 0.05f, 0.24f, 1.2f, 0.02f, rgb(0xE86A8E))
        for (s in listOf(-0.78f, 0f, 0.78f)) w.box(wu + s, 1.45f, 0f, 0.08f, 1.3f, 0.16f, CREAM)
        w.box(wu, 2.1f, 0f, 1.7f, 0.1f, 0.18f, CREAM)
        flowerBox(w, wu, 0.82f, 1.6f)
        // Mailbox.
        w.box(u + width / 2f - 1.75f, 0.55f, 0.35f, 0.07f, 1.1f, 0.07f, IRON)
        w.box(u + width / 2f - 1.75f, 1.2f, 0.26f, 0.3f, 0.24f, 0.26f, rgb(0xC8392E))
        Obstacles.circle(w.x(u + width / 2f - 1.75f, 0.4f), w.z(u + width / 2f - 1.75f, 0.4f), 0.14f)
    }

    private fun flowerBox(w: Wall, u: Float, y: Float, width: Float) {
        w.box(u, y, 0f, width, 0.16f, 0.26f, WOOD)
        val n = (width / 0.22f).toInt()
        for (k in 0 until n) {
            val x = u - width / 2f + (k + 0.5f) * width / n
            w.blob(x, y + 0.14f, 0.16f, 0.09f, LEAF)
            w.blob(x, y + 0.22f, 0.21f, 0.045f, BLOOM[(k * 3) % 5])
        }
    }

    // ---------- Upstairs ----------

    private fun upper(w: Wall, u: Float, width: Float, height: Float, paint: Color4, style: Int) {
        val top = height - 3.2f
        w.box(u, 3.2f + top / 2f, 0f, width, top, 0.02f, paint)
        // Each bay gets its own texture: planks, brick courses or corner stones.
        when (style) {
            0 -> {
                var y = 3.55f
                while (y < height - 0.3f) {
                    w.box(u, y, 0f, width, 0.03f, 0.04f, paint.adjustBrightness(0.82f))
                    y += 0.34f
                }
            }
            1 -> {
                var y = 3.5f
                var k = 0
                while (y < height - 0.45f) {
                    val bw = if (k % 2 == 0) 0.34f else 0.22f
                    w.box(u - width / 2f + bw / 2f, y, 0f, bw, 0.24f, 0.07f, CREAM)
                    w.box(u + width / 2f - bw / 2f, y, 0f, bw, 0.24f, 0.07f, CREAM)
                    y += 0.3f
                    k++
                }
            }
        }
        val floors = (top / 2.9f).toInt().coerceIn(1, 4)
        val per = if (width > 3.6f) 2 else 1
        val shutter = paint.adjustBrightness(0.6f)
        val arched = rnd.nextBoolean()
        for (f in 0 until floors) {
            val y = 3.2f + 1.55f + f * (top - 0.3f) / floors
            for (i in 0 until per) {
                val x = u + (i - (per - 1) / 2f) * (width / per)
                w.box(x, y, 0.02f, 0.82f, 1.3f, 0.03f, if (rnd.nextInt(5) == 0) rgb(0xFFE29A) else GLASS_BLUE)
                for (s in listOf(-0.44f, 0.44f)) w.box(x + s, y, 0.02f, 0.09f, 1.38f, 0.1f, CREAM)
                w.box(x, y + 0.69f, 0.02f, 0.98f, 0.1f, 0.12f, CREAM)
                w.box(x, y - 0.7f, 0.02f, 1.06f, 0.1f, 0.18f, CREAM)
                w.box(x, y, 0.05f, 0.05f, 1.3f, 0.04f, CREAM)
                w.box(x, y + 0.1f, 0.05f, 0.82f, 0.05f, 0.04f, CREAM)
                if (arched) w.disc(x, y + 0.74f, 0.06f, 0.28f, CREAM)
                if (style != 1) for (s in listOf(-0.64f, 0.64f)) w.box(x + s, y, 0.02f, 0.26f, 1.34f, 0.07f, shutter)
                when (rnd.nextInt(9)) {
                    0, 1 -> flowerBox(w, x, y - 0.86f, 0.96f)
                    2 -> if (f == 0) balcony(w, x, y - 0.75f)
                    3 -> { // a cat watching the chaos
                        w.blob(x - 0.14f, y - 0.5f, 0.14f, 0.15f, DARK)
                        w.blob(x - 0.14f, y - 0.29f, 0.16f, 0.1f, DARK)
                        for (s in listOf(-0.07f, 0.07f)) w.box(x - 0.14f + s, y - 0.18f, 0.14f, 0.05f, 0.09f, 0.04f, DARK)
                        for (s in listOf(-0.04f, 0.04f)) w.blob(x - 0.14f + s, y - 0.27f, 0.26f, 0.018f, rgb(0xFFE066))
                    }
                    4 -> w.box(x, y - 0.9f, 0.02f, 0.5f, 0.3f, 0.3f, rgb(0xD5D8DC)) // air conditioner
                }
            }
        }
    }

    private fun balcony(w: Wall, u: Float, y: Float) {
        w.box(u, y, 0f, 1.3f, 0.1f, 0.6f, rgb(0xC9C2BD))
        for (k in 0..6) w.box(u - 0.62f + k * 0.207f, y + 0.3f, 0.55f, 0.03f, 0.5f, 0.03f, IRON)
        w.box(u, y + 0.57f, 0.54f, 1.3f, 0.05f, 0.05f, IRON)
        w.blob(u + 0.4f, y + 0.25f, 0.3f, 0.17f, LEAF)
    }

    // ---------- Lettering ----------

    private fun sign(w: Wall, u: Float, shop: Shop, width: Float) {
        val mat = signs.getOrPut(shop) {
            val m = UnlitMaterial.create(BlendingMode.MASKED)
            m.setBaseColor(Color4(1f, 1f, 1f, 1f))
            m.setBaseColorTexture(TextureResource.create(letters(shop.sign), TextureCreateOption().apply { mipmapMode = TextureMipmapMode.GENERATE_ALL }))
            m.setOpacityThreshold(0.4f)
            m
        }
        val h = 0.34f
        val wide = width.coerceAtLeast(1.2f)
        val e = Mover()
        e.entity.components.set(ModelComponent(planes.getOrPut(wide) { MeshResource.createPlane(wide, h) }, mat))
        e.pose(w.p(u, 2.94f, 0.17f), Quat(Y_AXIS, w.yaw), null)
        street.addChild(e.entity)
    }

    private fun letters(text: String): Bitmap {
        val bmp = Bitmap.createBitmap(640, 84, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(255, 248, 232)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 66f
        val wide = paint.measureText(text)
        if (wide > 620f) paint.textSize = 66f * 620f / wide
        Canvas(bmp).drawText(text, 320f, 65f, paint)
        return bmp
    }
}

/** A café chair: its own entity (it can be knocked about). Meshes shared between all chairs. */
internal class ChairModel {
    private val seat by lazy { box(0.4f, 0.05f, 0.4f) }
    private val leg by lazy { box(0.04f, 0.45f, 0.04f) }
    private val post by lazy { box(0.04f, 0.45f, 0.04f) }
    private val rail by lazy { box(0.4f, 0.16f, 0.035f) }
    val views = ArrayList<Pair<Chair, Mover>>()

    fun place(parent: Entity, chair: Chair) {
        val m = Mover()
        val wood = material(rgb(0xC4844A))
        val dark = material(IRON)
        m.entity.addChild(shaped(seat, wood, Vector3(0f, 0.47f, 0f), null, null).entity)
        for (sx in listOf(-0.17f, 0.17f)) for (sz in listOf(-0.17f, 0.17f)) m.entity.addChild(shaped(leg, dark, Vector3(sx, 0.225f, sz), null, null).entity)
        for (sx in listOf(-0.17f, 0.17f)) m.entity.addChild(shaped(post, dark, Vector3(sx, 0.7f, -0.17f), null, null).entity)
        m.entity.addChild(shaped(rail, wood, Vector3(0f, 0.85f, -0.17f), null, null).entity)
        m.pose(Vector3(chair.x, 0f, chair.z), Quat(Y_AXIS, chair.yaw), null)
        parent.addChild(m.entity)
        views.add(chair to m)
    }

    fun update() {
        for ((c, m) in views) m.pose(Vector3(c.x, 0f, c.z), Quat(Y_AXIS, c.yaw), null)
    }
}
