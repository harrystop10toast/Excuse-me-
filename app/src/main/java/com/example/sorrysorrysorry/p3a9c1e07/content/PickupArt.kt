package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Game
import com.example.sorrysorrysorry.p3a9c1e07.game.Stores
import com.example.sorrysorrysorry.p3a9c1e07.game.Treat
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.sin

/** The things on offer, bobbing and turning, with a gold marker over each shop roof so you can find them. */
internal class PickupArt(street: Entity) {
    private val items = ArrayList<Mover>()
    private val markers = ArrayList<Mover>()

    init {
        val gold = Color4(1f, 0.82f, 0.2f, 1f)
        for (p in Stores.pickups) {
            val item = Mover()
            build(item.entity, p.treat)
            street.addChild(item.entity)
            items.add(item)
            val marker = Mover()
            marker.entity.addChild(solid(sphere(0.2f), gold, 0f, 0f, 0f).entity)
            marker.entity.addChild(solid(box(0.1f, 0.62f, 0.1f), gold, 0f, 0f, 0f).entity)
            marker.entity.addChild(solid(box(0.62f, 0.1f, 0.1f), gold, 0f, 0f, 0f).entity)
            street.addChild(marker.entity)
            markers.add(marker)
        }
    }

    private fun build(e: Entity, treat: Treat) {
        fun add(m: Mover) = e.addChild(m.entity)
        when (treat) {
            Treat.REFILL -> {
                add(solid(cylinder(0.26f, 0.09f), Color4(0.86f, 0.66f, 0.46f, 1f), 0f, 0f, 0f))
                add(solid(cylinder(0.04f, 0.105f), Color4(0.95f, 0.45f, 0.65f, 1f), 0f, 0.15f, 0f))
                add(solid(box(0.025f, 0.22f, 0.025f), Color4(0.25f, 0.55f, 0.9f, 1f), 0.03f, 0.24f, 0f))
            }
            Treat.SWEETS -> {
                add(solid(sphere(0.11f), Color4(0.92f, 0.25f, 0.5f, 1f), 0f, 0f, 0f))
                for (s in listOf(-1f, 1f)) add(solid(sphere(0.06f), Color4(1f, 0.85f, 0.9f, 1f), s * 0.15f, 0f, 0f))
            }
            Treat.SNEAKERS -> {
                add(solid(box(0.3f, 0.05f, 0.13f), WHITE, 0f, -0.06f, 0f))
                add(solid(box(0.24f, 0.09f, 0.12f), Color4(0.9f, 0.22f, 0.25f, 1f), -0.02f, 0.01f, 0f))
                add(solid(box(0.11f, 0.08f, 0.11f), Color4(0.9f, 0.22f, 0.25f, 1f), -0.08f, 0.09f, 0f))
            }
            Treat.WRAP -> for (i in -1..1) for (j in -1..1) {
                add(solid(sphere(0.055f), Color4(0.75f, 0.9f, 1f, 1f), i * 0.09f, j * 0.09f, 0f))
            }
        }
    }

    fun update(time: Float) {
        for ((i, p) in Stores.pickups.withIndex()) {
            val there = i !in Game.taken
            val item = items[i]
            val marker = markers[i]
            if (item.entity.enabled != there) item.entity.enabled = there
            if (marker.entity.enabled != (there && p.store != null)) marker.entity.enabled = there && p.store != null
            if (!there) continue
            val bob = sin(time * 3f + i) * 0.06f
            val turn = Quat(Y_AXIS, time * 1.8f + i)
            item.pose(Vector3(p.x, 1.2f + bob, p.z), turn, null)
            if (p.store != null) marker.pose(Vector3(p.x, 3.9f + bob * 2f, p.z), turn, null)
        }
    }
}
