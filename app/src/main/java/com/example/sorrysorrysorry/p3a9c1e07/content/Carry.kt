package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.CityMap
import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.example.sorrysorrysorry.p3a9c1e07.game.Npc
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val LIFT_SECONDS = 0.45f
private const val OVERHEAD = 1.92f
private const val MAX_CARRY = 12f
private const val THROW_POSE = 0.55f
private const val WATCH_SECONDS = 1.8f
private const val TILE = 1.4f
private const val TILES = 6 // each way from you
private const val BOOM = 3.1f
private const val RISE = 0.55f
private const val SKY_RADIUS = 10f
private const val SKY_SLABS = 24
private const val AHEAD = 7f // how far a throw goes when you click the person you're holding

/**
 * PC only: click someone to hoist them overhead, the view pulls back behind you, and the next click
 * throws them at that person or patch of ground.
 */
internal class Carry(street: Entity) {
    private val hero = Hero(street)
    /** Invisible slabs round you, so a click on the ground says where. */
    private val floor = Mover()
    private val tiles = HashMap<Entity, Pair<Float, Float>>()
    private val marker = Mover()
    private var fromX = 0f
    private var fromZ = 0f
    private var lift = 0f
    private var carried = 0f
    private var throwing = -1f
    private var watch = 0f
    private var yaw = 0f
    private var markerTime = 0f

    private var lookX = 0f
    private var lookZ = -1f

    /** 0 = first person, 1 = fully pulled back. */
    var view = 0f
        private set

    init {
        for (i in -TILES..TILES) for (j in -TILES..TILES) {
            val tile = Mover()
            tile.entity.components.set(
                CollisionComponent(
                    collisionShape = listOf(ShapeResource.createBox(Vector3(TILE, 0.04f, TILE))),
                    physicsMaterial = PhysicsMaterialResource(),
                ),
            )
            tile.entity.components.set(InteractableComponent())
            tile.moveTo(i * TILE, 0f, j * TILE)
            floor.entity.addChild(tile.entity)
            tiles[tile.entity] = i * TILE to j * TILE
        }
        // And an invisible wall all the way round, so a click on sky or buildings still throws that way.
        val width = 2f * PI.toFloat() * SKY_RADIUS / SKY_SLABS * 1.05f
        for (i in 0 until SKY_SLABS) {
            val a = i * 2f * PI.toFloat() / SKY_SLABS
            val x = SKY_RADIUS * sin(a)
            val z = SKY_RADIUS * cos(a)
            val slab = Mover()
            slab.entity.components.set(
                CollisionComponent(
                    collisionShape = listOf(ShapeResource.createBox(Vector3(width, 12f, 0.1f))),
                    physicsMaterial = PhysicsMaterialResource(),
                ),
            )
            slab.entity.components.set(InteractableComponent())
            slab.pose(Vector3(x, 4f, z), Quat(Y_AXIS, a), null)
            floor.entity.addChild(slab.entity)
            tiles[slab.entity] = x to z
        }
        street.addChild(floor.entity)
        floor.entity.enabled = false
        // A landing ring.
        for (i in 0 until 14) {
            val a = i * 2f * PI.toFloat() / 14f
            marker.entity.addChild(solid(sphere(0.055f), Color4(1f, 0.28f, 0.35f, 1f), 0.55f * cos(a), 0f, 0.55f * sin(a)).entity)
        }
        street.addChild(marker.entity)
        marker.entity.enabled = false
    }

    fun reset() {
        view = 0f
        watch = 0f
        throwing = -1f
        hero.hide()
        floor.entity.enabled = false
        marker.entity.enabled = false
    }

    /** A click on a person ([npc]) or on the street ([target] is one of the tiles). */
    fun click(npc: Npc?, target: Entity) {
        val held = Game.held
        if (held == null) {
            if (npc == null || !Game.grab(npc)) return
            fromX = npc.x
            fromZ = npc.z
            lift = 0f
            carried = 0f
            throwing = -1f
            yaw = atan2(npc.x - Game.playerX, npc.z - Game.playerZ)
            Game.say("Got them! Now click where to throw.")
            return
        }
        if (lift < 1f) return
        val (x, z) = if (npc === held) {
            // Clicking who you're holding: straight ahead.
            Game.playerX + lookX * AHEAD to Game.playerZ + lookZ * AHEAD
        } else if (npc != null) {
            npc.x to npc.z
        } else {
            val (dx, dz) = tiles[target] ?: return
            Game.playerX + dx to Game.playerZ + dz
        }
        yaw = atan2(x - Game.playerX, z - Game.playerZ)
        val (tx, tz) = Game.throwTo(x, z)
        throwing = 0f
        watch = WATCH_SECONDS
        markerTime = 0.9f
        marker.pose(Vector3(tx, 0.04f, tz), null, null)
    }

    /**
     * Every frame. ([forwardX], [forwardZ]) is where you're looking, on the street; [moveX], [moveZ]
     * how far you walked.
     */
    fun update(dt: Float, time: Float, forwardX: Float, forwardZ: Float, moveX: Float, moveZ: Float, jump: Float, drink: Boolean) {
        lookX = forwardX
        lookZ = forwardZ
        val npc = Game.held
        if (npc != null) {
            carried += dt
            lift = (lift + dt / LIFT_SECONDS).coerceAtMost(1f)
            watch = WATCH_SECONDS
            if (moveX * moveX + moveZ * moveZ > 1e-5f) yaw = atan2(moveX, moveZ)
            // Up in an arc from where they stood to over your head.
            val e = lift * lift * (3f - 2f * lift)
            Game.carry(
                fromX + (Game.playerX - fromX) * e,
                fromZ + (Game.playerZ - fromZ) * e,
                OVERHEAD * e + 0.35f * sin(PI.toFloat() * e) + 0.02f,
            )
            npc.yaw = yaw + PI.toFloat() / 2f // across your shoulders, so their legs hang to one side
            if (carried > MAX_CARRY) {
                Game.release(0f, 0f)
                Game.say("They wriggled free!")
            }
        } else {
            watch -= dt
            if (moveX * moveX + moveZ * moveZ > 1e-5f && throwing < 0f) yaw = atan2(moveX, moveZ)
        }
        if (throwing >= 0f) {
            throwing += dt / THROW_POSE
            if (throwing >= 1f) throwing = -1f
        }
        val want = if (npc != null || watch > 0f) 1f else 0f
        view += (want - view) * (dt * 5f).coerceAtMost(1f)
        if (want == 0f && view < 0.03f) view = 0f

        if (view > 0.25f) {
            hero.update(dt, time, Game.playerX, Game.playerZ, yaw, if (npc != null) lift else 0f, throwing, jump, drink)
        } else {
            hero.hide()
            yaw = atan2(forwardX, forwardZ)
        }
        val aiming = npc != null
        if (floor.entity.enabled != aiming) floor.entity.enabled = aiming
        if (aiming) floor.moveTo(Game.playerX, 0f, Game.playerZ)
        markerTime -= dt
        val marked = markerTime > 0f
        if (marker.entity.enabled != marked) marker.entity.enabled = marked
    }

    /**
     * How far to push the street away and down (anchor space) so that you see yourself from behind.
     * ([ax], [az]) is the look direction in anchor space, ([sx], [sz]) the same on the street.
     */
    fun boom(ax: Float, az: Float, sx: Float, sz: Float): Vector3 {
        if (view == 0f) return Vector3(0f, 0f, 0f)
        val al = sqrt(ax * ax + az * az).coerceAtLeast(1e-3f)
        val sl = sqrt(sx * sx + sz * sz).coerceAtLeast(1e-3f)
        // Don't back the camera into a building.
        var room = BOOM
        while (room > 0.8f) {
            val x = Game.playerX - sx / sl * room
            val z = Game.playerZ - sz / sl * room
            val (px, pz) = CityMap.pushOut(x, z, 0.2f, props = false)
            if (px == x && pz == z) break
            room -= 0.3f
        }
        return Vector3(ax / al * room * view, -RISE * view, az / al * room * view)
    }
}
