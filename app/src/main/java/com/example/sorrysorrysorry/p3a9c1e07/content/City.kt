package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Car
import com.example.sorrysorrysorry.p3a9c1e07.game.CityMap
import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.example.sorrysorrysorry.p3a9c1e07.game.Obstacles
import com.example.sorrysorrysorry.p3a9c1e07.game.Phase
import com.example.sorrysorrysorry.p3a9c1e07.game.Scene
import com.example.sorrysorrysorry.p3a9c1e07.game.Store
import com.example.sorrysorrysorry.p3a9c1e07.game.Stores
import com.example.sorrysorrysorry.p3a9c1e07.game.Traffic
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.yield

private val PAVEMENT = Color4(0.74f, 0.73f, 0.78f, 1f)
private val ASPHALT = Color4(0.24f, 0.24f, 0.29f, 1f)
private val DASH = Color4(1f, 0.86f, 0.3f, 1f)
private val WINDOW = Color4(0.62f, 0.84f, 0.98f, 1f)
private val ROOF = Color4(0.32f, 0.3f, 0.38f, 1f)
private val GRASS = Color4(0.42f, 0.78f, 0.45f, 1f)
private val GO = Color4(0.35f, 1f, 0.5f, 1f)
private val X_AXIS = Vector3(1f, 0f, 0f)

/**
 * The neighbourhood from [CityMap]: roads with lane markings and zebra crossings, blocks of
 * buildings, a park, trees and lamps, road-closed barriers at the edges, cars, and the green route
 * guidance (a beam over the next checkpoint and an arrow on the ground at your feet).
 */
internal class City(private val street: Entity, private val overlay: Entity) {
    private val smoke = ArrayList<List<Mover>>()
    private val carViews = ArrayList<Pair<Mover, Entity>>()
    private val carColours = IntArray(Traffic.MAX_CARS + 1) { -1 }
    private val brakeLights = ArrayList<Entity>()
    private val beacon = Mover()
    private val pin = Mover()
    private val arrow = Mover()

    private val baker = Baker()
    private val fronts = Facades(street, baker)

    suspend fun build() {
        Obstacles.clear()
        buildGround()
        yield()
        buildCrossings()
        yield()
        for ((i, lot) in CityMap.lots.withIndex()) {
            buildLot(lot, Random(i * 31 + 7))
            yield()
        }
        buildProps()
        yield()
        buildMarket()
        yield()
        buildPark(CityMap.park, Random(21))
        buildBunting()
        yield()
        baker.bake(street)
        buildBarriers()
        buildBusStop(-24.4f, -64f)
        buildCars()
        buildGuidance()
    }

    // ---------- Ground, roads, markings ----------

    private fun buildGround() {
        val w = CityMap.MAX_X - CityMap.MIN_X
        val d = CityMap.MAX_Z - CityMap.MIN_Z
        val cx = (CityMap.MIN_X + CityMap.MAX_X) / 2f
        val cz = (CityMap.MIN_Z + CityMap.MAX_Z) / 2f
        // Ground top sits at y = 0 (puddles lie on it); roads sit a hair above.
        street.addChild(solid(box(w + 20f, 0.04f, d + 20f), PAVEMENT, cx, -0.02f, cz).entity)
        val asphalt = material(ASPHALT)
        for (x in CityMap.ROADS_X) street.addChild(shaped(box(CityMap.ROAD_HALF * 2f, 0.012f, d), asphalt, Vector3(x, 0.006f, cz), null, null).entity)
        for (z in CityMap.ROADS_Z) street.addChild(shaped(box(w, 0.0121f, CityMap.ROAD_HALF * 2f), asphalt, Vector3(cx, 0.006f, z), null, null).entity)
        // Centre dashes, skipping the junctions.
        val dashZ = box(0.15f, 0.014f, 2f)
        val dashX = box(2f, 0.014f, 0.15f)
        val yellow = material(DASH)
        for (x in CityMap.ROADS_X) {
            var z = CityMap.MAX_Z - 2f
            while (z > CityMap.MIN_Z) {
                if (CityMap.ROADS_Z.none { abs(z - it) < CityMap.ROAD_HALF + 1f }) street.addChild(shaped(dashZ, yellow, Vector3(x, 0.008f, z), null, null).entity)
                z -= 4.5f
            }
        }
        for (z in CityMap.ROADS_Z) {
            var x = CityMap.MIN_X + 2f
            while (x < CityMap.MAX_X) {
                if (CityMap.ROADS_X.none { abs(x - it) < CityMap.ROAD_HALF + 1f }) street.addChild(shaped(dashX, yellow, Vector3(x, 0.008f, z), null, null).entity)
                x += 4.5f
            }
        }
    }

    /** Zebra crossings on all four sides of the junctions you're likely to cross. */
    private fun buildCrossings() {
        val white = material(WHITE)
        val off = CityMap.ROAD_HALF + 1.4f
        val acrossXRoad = box(2.2f, 0.016f, 0.5f) // bars run with the traffic (along x)
        val acrossZRoad = box(0.5f, 0.016f, 2.2f) // bars run with the traffic (along z)
        for (rx in listOf(-30f, 0f)) for (rz in CityMap.ROADS_Z) {
            for (k in -2..2) {
                val o = k * 1.2f
                for (side in listOf(-1f, 1f)) {
                    street.addChild(shaped(acrossXRoad, white, Vector3(rx + side * off, 0.009f, rz + o), null, null).entity)
                    street.addChild(shaped(acrossZRoad, white, Vector3(rx + o, 0.009f, rz + side * off), null, null).entity)
                }
            }
        }
    }

    // ---------- Blocks ----------

    private fun buildLot(lot: CityMap.Lot, rnd: Random) {
        val outer = lot.x0 <= CityMap.MIN_X || lot.x1 >= CityMap.MAX_X || lot.z0 <= CityMap.MIN_Z || lot.z1 >= CityMap.MAX_Z
        val alongX = (lot.x1 - lot.x0) >= (lot.z1 - lot.z0)
        val length = if (alongX) lot.x1 - lot.x0 else lot.z1 - lot.z0
        val count = ceil(length / 9f).toInt().coerceAtLeast(1)
        val step = length / count
        for (i in 0 until count) {
            val gap = 0.3f
            val sx = if (alongX) step - gap else lot.x1 - lot.x0 - 0.4f
            val sz = if (alongX) lot.z1 - lot.z0 - 0.4f else step - gap
            val x = if (alongX) lot.x0 + step * (i + 0.5f) else lot.cx
            val z = if (alongX) lot.cz else lot.z0 + step * (i + 0.5f)
            val h = if (outer) 8.5f + rnd.nextFloat() * 6f else 6.5f + rnd.nextFloat() * 6.5f
            val home = lot.x0 > 0f && lot.x0 < 10f && lot.z0 > 0f && x < 14f
            val colour = if (home) 5 else rnd.nextInt(PALETTE.size)
            val shops = Stores.all.filter { abs(it.wx(0f, 1.8f) - x) < sx / 2f && abs(it.wz(0f, 1.8f) - z) < sz / 2f }
            if (shops.isNotEmpty()) buildShopBlock(x, z, sx, sz, h, PALETTE[colour], shops)
            else {
                buildBuilding(x, z, sx, sz, h, PALETTE[colour], rnd)
                decorate(lot, x, z, sx, sz, h)
            }
        }
        // Your doormat.
        if (lot.x0 > 0f && lot.x0 < 10f && lot.z0 > 0f) {
            baker.box(lot.x0 - 0.5f, 0.015f, 10.5f, 0.8f, 0.02f, 1.3f, Color4(0.8f, 0.3f, 0.35f, 1f))
        }
    }

    /** A building with walk-in shops at street level: everything around them, and the floors above. */
    private fun buildShopBlock(x: Float, z: Float, sx: Float, sz: Float, h: Float, colour: Color4, shops: List<Store>) {
        val rooms = shops.map { it.rect(-Store.WIDTH / 2f, Store.WIDTH / 2f, 0f, Store.DEPTH) }
        val xs = (listOf(x - sx / 2f, x + sx / 2f) + rooms.flatMap { listOf(it.x0, it.x1) }).map { it.coerceIn(x - sx / 2f, x + sx / 2f) }.distinct().sorted()
        val zs = (listOf(z - sz / 2f, z + sz / 2f) + rooms.flatMap { listOf(it.z0, it.z1) }).map { it.coerceIn(z - sz / 2f, z + sz / 2f) }.distinct().sorted()
        for ((x0, x1) in xs.zipWithNext()) for ((z0, z1) in zs.zipWithNext()) {
            val mx = (x0 + x1) / 2f
            val mz = (z0 + z1) / 2f
            if (rooms.any { mx > it.x0 && mx < it.x1 && mz > it.z0 && mz < it.z1 }) continue
            baker.box(mx, 1.5f, mz, x1 - x0, 3f, z1 - z0, colour.adjustBrightness(0.9f))
        }
        baker.box(x, (3f + h) / 2f, z, sx, h - 3f, sz, colour)
        baker.box(x, h + 0.15f, z, sx + 0.3f, 0.3f, sz + 0.3f, ROOF)
        // Windows upstairs.
        var y = 4.2f
        while (y < h - 1f) {
            var k = -sz / 2f + 1.4f
            while (k < sz / 2f - 1f) {
                baker.box(x - sx / 2f - 0.02f, y, z + k, 0.06f, 1.2f, 1f, Color4(0.62f, 0.82f, 0.95f, 1f))
                k += 2.6f
            }
            var j = -sx / 2f + 1.4f
            while (j < sx / 2f - 1f) {
                baker.box(x + j, y, z + sz / 2f + 0.02f, 1f, 1.2f, 0.06f, Color4(0.62f, 0.82f, 0.95f, 1f))
                j += 2.6f
            }
            y += 2.4f
        }
        for (s in shops) StoreArt(s, baker).build(street)
    }

    /** Shopfronts on every wall of this building that faces a road or the market. */
    private fun decorate(lot: CityMap.Lot, x: Float, z: Float, sx: Float, sz: Float, h: Float) {
        val special = { bx: Float, bz: Float, w: Float ->
            when {
                lot.x0 > 0f && lot.x0 < 10f && lot.z0 > 0f && bx < 7f && abs(bz - 10.5f) <= w / 2f -> Shop.HOME
                lot.x0 > 0f && lot.x0 < 10f && lot.z0 < -20f && lot.z0 > -30f && bz < -23f && abs(bx - 13f) <= w / 2f -> Shop.CORNER
                else -> null
            }
        }
        val edge = 0.35f
        if (x - sx / 2f - lot.x0 < edge && lot.x0 > CityMap.MIN_X) fronts.face(x - sx / 2f, z, -1f, 0f, sz, h, special)
        if (lot.x1 - (x + sx / 2f) < edge && lot.x1 < CityMap.MAX_X) fronts.face(x + sx / 2f, z, 1f, 0f, sz, h, special)
        if (z - sz / 2f - lot.z0 < edge && lot.z0 > CityMap.MIN_Z) fronts.face(x, z - sz / 2f, 0f, -1f, sx, h, special)
        if (lot.z1 - (z + sz / 2f) < edge && lot.z1 < CityMap.MAX_Z) fronts.face(x, z + sz / 2f, 0f, 1f, sx, h, special)
    }

    private fun buildBuilding(x: Float, z: Float, sx: Float, sz: Float, h: Float, colour: Color4, rnd: Random) {
        baker.box(x, h / 2f, z, sx, h, sz, colour)
        // Roofs differ: a pitched tiled roof, a water tank or chimneys behind a parapet.
        when (rnd.nextInt(3)) {
            0 -> {
                val tile = Color4(0.62f, 0.3f, 0.24f, 1f)
                val alongX = sx >= sz
                val hx = sx / 2f + 0.25f
                val hz = sz / 2f + 0.25f
                val rise = minOf(sx, sz) * 0.28f
                fun p(a: Float, y: Float, b: Float) = if (alongX) Vector3(x + a, y, z + b) else Vector3(x + b, y, z + a)
                val l = if (alongX) hx else hz
                val w = if (alongX) hz else hx
                for (s in listOf(-1f, 1f)) {
                    baker.quad(p(-l, h, s * w), p(l, h, s * w), p(l, h + rise, 0f), p(-l, h + rise, 0f), tile, if (alongX) 0f else s, 1f, if (alongX) s else 0f)
                    baker.tri(p(s * l, h, -w), p(s * l, h, w), p(s * l, h + rise, 0f), colour, if (alongX) s else 0f, 0f, if (alongX) 0f else s)
                }
            }
            1 -> {
                baker.box(x, h + 0.15f, z, sx + 0.3f, 0.3f, sz + 0.3f, ROOF)
                baker.cylinder(x - sx * 0.2f, h + 0.9f, z, 1.3f, 0.8f, Color4(0.55f, 0.6f, 0.68f, 1f))
                baker.cylinder(x - sx * 0.2f, h + 2.2f, z, 0.6f, 0.95f, ROOF, topRadius = 0f)
                for (dx in listOf(-0.5f, 0.5f)) baker.box(x - sx * 0.2f + dx, h + 0.6f, z, 0.1f, 0.7f, 0.1f, IRON)
            }
            else -> {
                baker.box(x, h + 0.15f, z, sx + 0.3f, 0.3f, sz + 0.3f, ROOF)
                for (k in listOf(-0.28f, 0.22f)) {
                    baker.box(x + sx * k, h + 0.85f, z + sz * 0.2f, 0.6f, 1.2f, 0.6f, Color4(0.66f, 0.36f, 0.3f, 1f))
                    baker.box(x + sx * k, h + 1.52f, z + sz * 0.2f, 0.74f, 0.16f, 0.74f, ROOF)
                }
            }
        }
    }

    // ---------- The market square ----------

    private fun buildMarket() {
        val m = CityMap.market
        baker.box(m.cx, 0.008f, m.cz, m.x1 - m.x0, 0.016f, m.z1 - m.z0, Color4(0.8f, 0.68f, 0.55f, 1f))
        val rnd = Random(5)
        // Cobble seams.
        var x = m.x0 + 1f
        while (x < m.x1) {
            baker.box(x, 0.019f, m.cz, 0.05f, 0.006f, m.z1 - m.z0, Color4(0.66f, 0.55f, 0.45f, 1f))
            x += 1.4f
        }
        val canopies = listOf(PALETTE[0], PALETTE[2], PALETTE[3], PALETTE[4], PALETTE[1])
        // Three rows of stalls; the aisles at z = -11 and -19 stay clear for shoppers.
        for ((row, z) in listOf(-8.2f, -15.6f, -21.8f).withIndex()) {
            for (i in 0 until 4) {
                val sx = m.x0 + 2.2f + i * 4.2f
                if (row == 1 && i == 2) continue // where you start
                stall(sx, z, canopies[(row * 2 + i) % canopies.size], rnd)
            }
        }
    }

    private fun stall(x: Float, z: Float, canopy: Color4, rnd: Random) {
        baker.shadow(x, z, 1.4f, 0.8f)
        baker.box(x, 0.45f, z, 2.2f, 0.9f, 0.8f, WOOD)
        baker.box(x, 0.93f, z, 2.35f, 0.07f, 0.95f, Color4(0.78f, 0.56f, 0.36f, 1f))
        for (dx in listOf(-1.1f, 1.1f)) for (dz in listOf(-0.45f, 0.45f)) baker.box(x + dx, 1.2f, z + dz, 0.07f, 2.4f, 0.07f, IRON)
        for (k in 0 until 7) {
            val c = if (k % 2 == 0) canopy else CREAM
            val x0 = x - 1.25f + k * 0.357f
            val x1 = x0 + 0.357f
            for (s in listOf(-1f, 1f)) {
                baker.quad(Vector3(x0, 2.75f, z), Vector3(x1, 2.75f, z), Vector3(x1, 2.35f, z + s * 0.75f), Vector3(x0, 2.35f, z + s * 0.75f), c, 0f, 1f, s * 0.4f)
                baker.quad(Vector3(x0, 2.73f, z), Vector3(x0, 2.33f, z + s * 0.75f), Vector3(x1, 2.33f, z + s * 0.75f), Vector3(x1, 2.73f, z), c, 0f, -1f, 0f)
                baker.tri(Vector3(x0, 2.35f, z + s * 0.75f), Vector3(x1, 2.35f, z + s * 0.75f), Vector3((x0 + x1) / 2f, 2.16f, z + s * 0.75f), c, 0f, 0f, s)
            }
        }
        val produce = listOf(Color4(0.94f, 0.45f, 0.05f, 1f), Color4(0.83f, 0.18f, 0.18f, 1f), Color4(0.55f, 0.76f, 0.29f, 1f), Color4(0.98f, 0.82f, 0.2f, 1f), Color4(0.55f, 0.25f, 0.6f, 1f))
        for (heap in 0 until 4) {
            val hx = x - 0.8f + heap * 0.53f
            val c = produce[rnd.nextInt(produce.size)]
            for (k in 0 until 6) baker.blob(hx + (k % 3 - 1) * 0.13f, 1.04f + (k / 3) * 0.1f, z + (k / 3) * 0.12f - 0.1f, 0.085f, c, rings = 3, sides = 6)
        }
        baker.box(x + 1.45f, 0.22f, z + 0.1f, 0.5f, 0.44f, 0.5f, WOOD, rnd.nextFloat())
        Obstacles.line(x - 0.85f, z, x + 0.85f, z, 0.5f)
        Obstacles.circle(x + 1.45f, z + 0.1f, 0.32f)
    }

    /** A walk-through park: paths, a duck pond, benches, flower beds, a swing and a picnic. */
    private fun buildPark(lot: CityMap.Lot, rnd: Random) {
        baker.box(lot.cx, 0.012f, lot.cz, lot.x1 - lot.x0, 0.024f, lot.z1 - lot.z0, GRASS)
        val sand = Color4(0.87f, 0.77f, 0.58f, 1f)
        baker.box(lot.cx, 0.028f, lot.cz, 2.6f, 0.01f, lot.z1 - lot.z0, sand)
        // White picket fence with a gate at each end of the path.
        val white = Color4(0.95f, 0.95f, 0.92f, 1f)
        fun picket(x0: Float, z0: Float, x1: Float, z1: Float) {
            val len = sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0))
            val n = (len / 0.45f).toInt()
            for (i in 0..n) baker.box(x0 + (x1 - x0) * i / n, 0.36f, z0 + (z1 - z0) * i / n, 0.09f, 0.72f, 0.09f, white)
            baker.box((x0 + x1) / 2f, 0.52f, (z0 + z1) / 2f, if (z0 == z1) len else 0.05f, 0.07f, if (z0 == z1) 0.05f else len, white)
            Obstacles.line(x0, z0, x1, z1, 0.14f)
        }
        for (z in listOf(lot.z0, lot.z1)) {
            picket(lot.x0, z, lot.cx - 1.8f, z)
            picket(lot.cx + 1.8f, z, lot.x1, z)
            // Gate arch.
            val green = Color4(0.2f, 0.45f, 0.3f, 1f)
            for (s in listOf(-1.8f, 1.8f)) baker.box(lot.cx + s, 1.25f, z, 0.16f, 2.5f, 0.16f, green)
            baker.box(lot.cx, 2.55f, z, 3.8f, 0.22f, 0.18f, green, bottom = true)
            for (k in -3..3) baker.blob(lot.cx + k * 0.5f, 2.74f, z, 0.17f, if (k % 2 == 0) Color4(0.95f, 0.5f, 0.65f, 1f) else LEAF)
        }
        picket(lot.x0, lot.z0, lot.x0, lot.z1)
        picket(lot.x1, lot.z0, lot.x1, lot.z1)
        // Duck pond with a stone rim and three ducks.
        val px = lot.cx - 4f
        val pz = lot.cz - 1f
        baker.cylinder(px, 0f, pz, 0.14f, 2.4f, Color4(0.72f, 0.72f, 0.76f, 1f), sides = 18)
        baker.cylinder(px, 0.02f, pz, 0.13f, 2.15f, Color4(0.36f, 0.66f, 0.92f, 1f), sides = 18)
        for ((dx, dz) in listOf(-0.7f to 0.3f, 0.4f to -0.8f, 0.9f to 0.6f)) {
            val yellow = Color4(1f, 0.85f, 0.25f, 1f)
            baker.blob(px + dx, 0.24f, pz + dz, 0.2f, yellow, squash = 0.7f)
            baker.blob(px + dx + 0.16f, 0.42f, pz + dz, 0.11f, yellow)
            baker.box(px + dx + 0.3f, 0.4f, pz + dz, 0.1f, 0.04f, 0.08f, Color4(0.95f, 0.5f, 0.1f, 1f))
        }
        Obstacles.circle(px, pz, 2.4f)
        // Benches along the path.
        for (z in listOf(lot.z0 + 3.5f, lot.cz + 0.5f, lot.z1 - 3.5f)) {
            val bx = lot.cx + 1.9f
            baker.box(bx, 0.46f, z, 0.45f, 0.07f, 1.5f, WOOD)
            baker.box(bx + 0.22f, 0.8f, z, 0.08f, 0.4f, 1.5f, WOOD)
            for (s in listOf(-0.65f, 0.65f)) baker.box(bx, 0.22f, z + s, 0.4f, 0.44f, 0.08f, IRON)
            baker.shadow(bx, z, 0.45f, 0.9f)
            Obstacles.line(bx + 0.05f, z - 0.65f, bx + 0.05f, z + 0.65f, 0.28f)
        }
        // Swing set.
        val sx = lot.cx + 5.2f
        val sz = lot.cz - 3f
        val red = Color4(0.9f, 0.28f, 0.25f, 1f)
        for (dx in listOf(-1.5f, 1.5f)) {
            baker.box(sx + dx, 1.2f, sz, 0.12f, 2.4f, 0.12f, red)
            Obstacles.circle(sx + dx, sz, 0.14f)
        }
        baker.box(sx, 2.42f, sz, 3.2f, 0.12f, 0.12f, red, bottom = true)
        for (dx in listOf(-0.6f, 0.6f)) {
            for (s in listOf(-0.2f, 0.2f)) baker.box(sx + dx + s, 1.45f, sz, 0.02f, 1.9f, 0.02f, IRON)
            baker.box(sx + dx, 0.5f, sz, 0.45f, 0.06f, 0.22f, WOOD)
        }
        // Picnic blanket somebody abandoned.
        for (i in 0 until 6) for (j in 0 until 4) {
            baker.box(lot.cx + 3.6f + i * 0.35f, 0.035f, lot.cz + 3.4f + j * 0.35f, 0.35f, 0.012f, 0.35f, if ((i + j) % 2 == 0) red else white)
        }
        baker.box(lot.cx + 4.4f, 0.17f, lot.cz + 4f, 0.45f, 0.26f, 0.32f, WOOD)
        baker.blob(lot.cx + 5f, 0.14f, lot.cz + 3.7f, 0.1f, red)
        // Flower beds and trees.
        val blooms = listOf(Color4(0.95f, 0.4f, 0.55f, 1f), Color4(1f, 0.83f, 0.3f, 1f), Color4(0.73f, 0.45f, 0.85f, 1f))
        for ((k, z) in listOf(lot.z0 + 6f, lot.z1 - 6f).withIndex()) {
            val bx = lot.cx - 2.4f
            baker.box(bx, 0.08f, z, 1.0f, 0.16f, 2.2f, Color4(0.5f, 0.33f, 0.2f, 1f))
            for (i in 0 until 14) baker.blob(bx - 0.3f + (i % 3) * 0.3f, 0.26f, z - 0.9f + (i / 3) * 0.42f, 0.1f, blooms[(i + k) % 3], rings = 3, sides = 6)
            Obstacles.line(bx, z - 0.8f, bx, z + 0.8f, 0.55f)
        }
        for ((dx, dz) in listOf(-7f to -6f, -6.5f to 5.5f, 6.5f to 6f, 6.8f to -6.8f, 4.5f to 0.5f, -3.5f to 7f)) {
            buildTree(lot.cx + dx, lot.cz + dz, rnd)
        }
    }

    /** Strings of flags and glowing lanterns over the market, for the evening. */
    private fun buildBunting() {
        val m = CityMap.market
        val flags = listOf(PALETTE[0], PALETTE[1], PALETTE[2], PALETTE[3], PALETTE[4])
        for (x in listOf(m.x0 + 0.2f, m.x1 - 0.2f)) for (z in listOf(m.z0 + 0.2f, m.z1 - 0.2f)) {
            baker.box(x, 2f, z, 0.14f, 4f, 0.14f, IRON)
            Obstacles.circle(x, z, 0.14f)
        }
        for (z in listOf(m.z0 + 0.2f, m.cz, m.z1 - 0.2f)) {
            var x = m.x0 + 0.5f
            var i = 0
            while (x < m.x1 - 0.3f) {
                val sag = 0.5f * sin((x - m.x0) / (m.x1 - m.x0) * PI.toFloat())
                val y = 3.95f - sag
                baker.box(x, y, z, 0.62f, 0.03f, 0.03f, IRON, bottom = true)
                if (i % 4 == 2) {
                    baker.blob(x, y - 0.3f, z, 0.17f, Color4(1f, 0.78f, 0.35f, 1f), squash = 1.25f)
                    baker.halo(x, y - 0.3f, z, 0.36f, pool = false)
                    baker.box(x, y - 0.08f, z, 0.06f, 0.1f, 0.06f, IRON, bottom = true)
                } else {
                    val c = flags[i % flags.size]
                    val a = Vector3(x - 0.2f, y, z)
                    val b = Vector3(x + 0.2f, y, z)
                    val tip = Vector3(x, y - 0.42f, z)
                    baker.tri(a, b, tip, c, 0f, 0f, 1f)
                    baker.tri(a, tip, b, c, 0f, 0f, -1f)
                }
                x += 0.62f
                i++
            }
        }
    }

    // ---------- Street furniture ----------

    private fun buildProps() {
        val rnd = Random(11)
        var lamp = false
        for (x in CityMap.ROADS_X) for (s in listOf(-1f, 1f)) {
            var z = CityMap.MAX_Z - 3f
            while (z > CityMap.MIN_Z + 2f) {
                if (CityMap.ROADS_Z.none { abs(z - it) < CityMap.CORRIDOR_HALF + 1f }) {
                    if (lamp) buildLamp(x + s * 3.75f, z) else buildTree(x + s * 3.75f, z, rnd)
                    lamp = !lamp
                    if (rnd.nextInt(3) == 0 && z - 4f > CityMap.MIN_Z + 2f && CityMap.ROADS_Z.none { abs(z - 4f - it) < CityMap.CORRIDOR_HALF + 1f }) {
                        buildClutter(x + s * 3.75f, z - 4f, rnd.nextInt(3))
                    }
                }
                z -= 12f
            }
        }
        for (z in CityMap.ROADS_Z) for (s in listOf(-1f, 1f)) {
            var x = CityMap.MIN_X + 3f
            while (x < CityMap.MAX_X - 2f) {
                if (CityMap.ROADS_X.none { abs(x - it) < CityMap.CORRIDOR_HALF + 1f }) {
                    if (lamp) buildLamp(x, z + s * 3.75f) else buildTree(x, z + s * 3.75f, rnd)
                    lamp = !lamp
                }
                x += 12f
            }
        }
    }

    private fun buildTree(x: Float, z: Float, rnd: Random) {
        val trunk = Color4(0.5f, 0.32f, 0.2f, 1f)
        val r = 0.55f + rnd.nextFloat() * 0.25f
        baker.shadow(x, z, r * 1.1f)
        baker.box(x, 0.06f, z, 0.7f, 0.12f, 0.7f, Color4(0.45f, 0.42f, 0.45f, 1f))
        baker.cylinder(x, 0f, z, 1.6f, 0.11f, trunk, topRadius = 0.07f)
        val crown = if (rnd.nextInt(5) == 0) Color4(0.95f, 0.66f, 0.75f, 1f) else Color4(0.25f, 0.62f, 0.33f, 1f)
        baker.blob(x, 1.55f + r, z, r, crown, rings = 6, sides = 9)
        baker.blob(x + r * 0.6f, 1.35f + r, z + r * 0.2f, r * 0.6f, crown.adjustBrightness(1.12f), rings = 4)
        baker.blob(x - r * 0.55f, 1.45f + r, z - r * 0.3f, r * 0.65f, crown.adjustBrightness(0.9f), rings = 4)
        Obstacles.circle(x, z, 0.24f)
    }

    private fun buildLamp(x: Float, z: Float) {
        baker.shadow(x, z, 0.25f)
        baker.cylinder(x, 0f, z, 0.3f, 0.14f, IRON, topRadius = 0.09f)
        baker.cylinder(x, 0.3f, z, 2.9f, 0.05f, IRON)
        baker.cylinder(x, 3.2f, z, 0.28f, 0.11f, Color4(1f, 0.93f, 0.66f, 1f), topRadius = 0.17f, sides = 8)
        baker.halo(x, 3.34f, z, 0.5f)
        baker.cylinder(x, 3.48f, z, 0.14f, 0.24f, IRON, topRadius = 0f, sides = 8)
        Obstacles.circle(x, z, 0.14f)
    }

    /** A postbox, bin or fire hydrant now and then, so the kerb isn't just trees and lamps. */
    private fun buildClutter(x: Float, z: Float, kind: Int) {
        baker.shadow(x, z, 0.3f)
        when (kind % 3) {
            0 -> {
                baker.cylinder(x, 0f, z, 0.8f, 0.22f, Color4(0.2f, 0.5f, 0.35f, 1f), topRadius = 0.25f)
                baker.cylinder(x, 0.8f, z, 0.08f, 0.27f, IRON)
            }
            1 -> {
                baker.cylinder(x, 0f, z, 0.5f, 0.13f, Color4(0.85f, 0.2f, 0.18f, 1f))
                baker.blob(x, 0.52f, z, 0.14f, Color4(0.85f, 0.2f, 0.18f, 1f))
                baker.box(x, 0.3f, z, 0.4f, 0.1f, 0.1f, Color4(0.85f, 0.2f, 0.18f, 1f))
            }
            else -> {
                baker.cylinder(x, 0f, z, 0.95f, 0.2f, Color4(0.2f, 0.35f, 0.75f, 1f))
                baker.blob(x, 0.95f, z, 0.2f, Color4(0.2f, 0.35f, 0.75f, 1f), squash = 0.6f)
                baker.box(x, 0.8f, z, 0.24f, 0.05f, 0.44f, IRON)
            }
        }
        Obstacles.circle(x, z, 0.27f)
    }

    /** Red-and-white "road closed" barriers where roads meet the town edge. */
    private fun buildBarriers() {
        val red = material(Color4(0.95f, 0.25f, 0.25f, 1f))
        val white = material(WHITE)
        val across = CityMap.ROAD_HALF * 2f
        fun barrier(x: Float, z: Float, rotate: Boolean) {
            val b = Mover()
            for (i in 0 until 6) b.entity.addChild(shaped(box(across / 6f, 0.25f, 0.12f), if (i % 2 == 0) red else white, Vector3(-across / 2f + across / 12f + i * across / 6f, 0.9f, 0f), null, null).entity)
            for (s in listOf(-1f, 1f)) b.entity.addChild(shaped(box(0.12f, 0.9f, 0.12f), white, Vector3(s * across / 2f, 0.45f, 0f), null, null).entity)
            b.pose(Vector3(x, 0f, z), if (rotate) Quat(Y_AXIS, (PI / 2).toFloat()) else null, null)
            street.addChild(b.entity)
        }
        for (x in CityMap.ROADS_X) {
            barrier(x, CityMap.MAX_Z - 0.5f, false)
            barrier(x, CityMap.MIN_Z + 0.5f, false)
        }
        for (z in CityMap.ROADS_Z) {
            barrier(CityMap.MIN_X + 0.5f, z, true)
            barrier(CityMap.MAX_X - 0.5f, z, true)
        }
    }

    private fun buildBusStop(x: Float, z: Float) {
        val blue = Color4(0.2f, 0.45f, 0.95f, 1f)
        val e = Mover()
        e.entity.addChild(solid(cylinder(2.6f, 0.05f), Color4(0.75f, 0.75f, 0.8f, 1f), -1.4f, 1.3f, 1.6f).entity)
        e.entity.addChild(shaped(cylinder(0.05f, 0.32f), material(blue), Vector3(-1.4f, 2.7f, 1.6f), Quat(Z_AXIS, (PI / 2).toFloat()), null).entity)
        e.entity.addChild(shaped(box(0.05f, 2.1f, 2.4f), glass(Color4(0.7f, 0.9f, 1f, 1f), 0.35f), Vector3(0.6f, 1.05f, 0f), null, null).entity)
        e.entity.addChild(solid(box(1.2f, 0.1f, 2.6f), blue, 0.1f, 2.15f, 0f).entity)
        e.entity.addChild(solid(box(0.45f, 0.08f, 1.8f), Color4(0.95f, 0.75f, 0.2f, 1f), 0.3f, 0.45f, 0f).entity)
        e.moveTo(x, 0f, z)
        street.addChild(e.entity)
        Obstacles.line(x + 0.6f, z - 1.1f, x + 0.6f, z + 1.1f, 0.15f)
        Obstacles.circle(x - 1.4f, z + 1.6f, 0.1f)
    }

    // ---------- Cars ----------

    private fun buildCars() {
        val brake = material(Color4(1f, 0.15f, 0.2f, 1f))
        repeat(Traffic.MAX_CARS + 1) { index ->
            val reckless = index == Traffic.MAX_CARS
            val car = Mover()
            val e = car.entity
            val body = Entity()
            body.wear(carModel(index % 4, if (reckless) Color4(0.15f, 0.13f, 0.19f, 1f) else PALETTE[0], reckless))
            e.addChild(body)
            for (sx in listOf(-0.64f, 0.64f)) {
                val b = shaped(box(0.36f, 0.17f, 0.02f), brake, Vector3(sx, 0.72f, -2.055f), null, null).entity
                e.addChild(b)
                brakeLights.add(b)
            }
            val puffs = List(4) { k ->
                shaped(sphere(0.28f), glass(Color4(0.35f, 0.35f, 0.4f, 1f), 0.6f), Vector3(0f, 1.6f, 1.2f), null, null).also {
                    it.entity.enabled = false
                    e.addChild(it.entity)
                }
            }
            smoke.add(puffs)
            e.addChild(softShadow(1.25f, 2.4f))
            car.moveTo(0f, -50f, 0f)
            street.addChild(e)
            carViews.add(car to body)
        }
    }

    // ---------- Route guidance ----------

    private fun buildGuidance() {
        // A tall translucent beam and a ring on the ground: visible from anywhere in town.
        beacon.entity.addChild(shaped(cylinder(16f, 0.6f), glass(GO, 0.45f), Vector3(0f, 8f, 0f), null, null).entity)
        beacon.entity.addChild(shaped(cylinder(16f, 0.25f), material(GO), Vector3(0f, 8f, 0f), null, null).entity)
        beacon.entity.addChild(shaped(cylinder(0.02f, 1.8f), glass(GO, 0.45f), Vector3(0f, 0.012f, 0f), null, null).entity)
        pin.entity.addChild(solid(sphere(0.55f), GO, 0f, 0.7f, 0f).entity)
        pin.entity.addChild(shaped(cone(0.9f, 0.48f), material(GO), Vector3(0f, 0f, 0f), Quat(Z_AXIS, PI.toFloat()), null).entity)
        beacon.entity.addChild(pin.entity)
        overlay.addChild(beacon.entity)
        // A flat arrow on the ground (points along +z before turning).
        val green = material(GO)
        arrow.entity.addChild(shaped(box(0.14f, 0.012f, 0.55f), green, Vector3(0f, 0f, -0.1f), null, null).entity)
        arrow.entity.addChild(shaped(cone(0.35f, 0.24f), green, Vector3(0f, 0f, 0.3f), Quat(X_AXIS, (PI / 2).toFloat()), Vector3(1f, 1f, 0.15f)).entity)
        overlay.addChild(arrow.entity)
    }

    fun update(time: Float) {
        updateCars(time)
        fronts.chairs.update()
        val cp = Game.checkpoint
        val showRoute = cp != null && (Game.phase == Phase.PLAYING || Game.phase == Phase.COUNTDOWN)
        if (beacon.entity.enabled != showRoute) beacon.entity.enabled = showRoute
        if (cp == null || !showRoute) {
            if (arrow.entity.enabled) arrow.entity.enabled = false
            return
        }
        val indoors = Game.level.scene == Scene.HOUSE
        // Indoors the beam has to fit under the ceiling.
        beacon.pose(Vector3(cp.x, 0f, cp.z), null, if (indoors) Vector3(0.45f, 0.16f, 0.45f) else Vector3(1f, 1f, 1f))
        if (pin.entity.enabled == indoors) pin.entity.enabled = !indoors
        pin.pose(Vector3(0f, 3.4f + 0.3f * sin(time * 2.5f), 0f), Quat(Y_AXIS, time * 1.5f), null)
        // The ground arrow sits a step ahead of you, pointing at the checkpoint, nudging forward.
        val dx = cp.x - Game.playerX
        val dz = cp.z - Game.playerZ
        val d = sqrt(dx * dx + dz * dz)
        val show = d > if (indoors) 1.6f else 3f
        if (arrow.entity.enabled != show) arrow.entity.enabled = show
        if (!show) return
        val nudge = (if (indoors) 1.1f else 1.8f) + 0.15f * sin(time * 5f)
        arrow.pose(Vector3(Game.playerX + dx / d * nudge, 0.03f, Game.playerZ + dz / d * nudge), Quat(Y_AXIS, atan2(dx, dz)), if (indoors) Vector3(0.8f, 1f, 0.8f) else Vector3(1.6f, 1f, 1.6f))
    }

    private fun updateCars(time: Float) {
        for ((i, car) in Traffic.cars.withIndex()) {
            val (view, body) = carViews[i]
            if (!car.alive) {
                view.moveTo(0f, -50f, 0f)
                continue
            }
            if (!car.reckless && carColours[i] != car.colorIndex) {
                body.wear(carModel(i % 4, if (i % 4 == 3) Color4(1f, 0.8f, 0.15f, 1f) else PALETTE[car.colorIndex], false))
                carColours[i] = car.colorIndex
            }
            val bounce = if (!car.wrecked && car.speed > 0.5f) 0.015f * sin(car.s * 6f) else 0f
            // Wrecks roll while airborne and settle crooked.
            val roll = if (!car.wrecked) 0f else if (car.hop > 0f) car.hop * 0.5f else 0.09f
            view.pose(Vector3(car.x, bounce + car.hop, car.z), Quat(Y_AXIS, car.yaw) * Quat(Z_AXIS, roll), null)
            for ((k, puff) in smoke[i].withIndex()) {
                if (puff.entity.enabled != car.wrecked) puff.entity.enabled = car.wrecked
                if (!car.wrecked) continue
                val rise = (time * 0.7f + k * 0.25f) % 1f
                val size = 0.4f + rise * 1.3f
                puff.pose(Vector3(0.3f * sin(k * 2f), 1.3f + rise * 2.2f, 1.2f), null, Vector3(size, size, size))
            }
            val on = car.braking || car.speed < 0.5f
            brakeLights[i * 2].enabled = on
            brakeLights[i * 2 + 1].enabled = on
        }
    }

    @Suppress("unused")
    private fun carOf(i: Int): Car = Traffic.cars[i]
}
