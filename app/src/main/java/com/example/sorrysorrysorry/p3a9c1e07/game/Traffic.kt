package com.example.sorrysorrysorry.p3a9c1e07.game

import kotlin.math.abs
import kotlin.random.Random

/** One car, driving along a lane and wrapping round at the town edge (hidden behind the barriers). */
class Car {
    var alive = false
    var lane = 0
    /** Distance along the lane, metres. */
    var s = 0f
    var speed = 0f
    var cruise = 5f
    var colorIndex = 0
    var honkCooldown = 0f
    var hitCooldown = 0f
    /** Braking for you right now (the renderer lights the brake lights). */
    var braking = false

    val line get() = CityMap.carLanes[lane]
    val x get() = line.x + line.dx * s
    val z get() = line.z + line.dz * s
}

/**
 * Cars that brake and honk when you step in front of them (no injuries: at worst a bumper nudge
 * that spills your boba). They queue behind each other in a lane.
 */
object Traffic {
    const val MAX_CARS = 10
    private const val LENGTH_HALF = 2.1f
    private const val WIDTH_HALF = 1.05f

    val cars = Array(MAX_CARS) { Car() }

    fun reset(count: Int) {
        cars.forEachIndexed { i, car ->
            car.alive = i < count
            if (!car.alive) return@forEachIndexed
            car.lane = i % CityMap.carLanes.size
            car.s = Random.nextFloat() * car.line.length
            car.cruise = 4f + Random.nextFloat() * 2.5f
            car.speed = car.cruise
            car.colorIndex = Random.nextInt(Game.PALETTE_SIZE)
            car.honkCooldown = 0f
            car.hitCooldown = 0f
        }
    }

    /**
     * Moves the cars. Returns events: (car, true) = honked at you, (car, false) = nudged you.
     * [active] = you're playing (cars ignore you on the title screen).
     */
    fun update(dt: Float, playerX: Float, playerZ: Float, active: Boolean): List<Pair<Car, Boolean>> {
        val events = ArrayList<Pair<Car, Boolean>>()
        for (car in cars) {
            if (!car.alive) continue
            car.honkCooldown -= dt
            car.hitCooldown -= dt
            val l = car.line
            // You, measured in the car's frame: ahead along the lane, and sideways from its centre.
            val ahead = (playerX - car.x) * l.dx + (playerZ - car.z) * l.dz
            val side = abs((playerX - car.x) * -l.dz + (playerZ - car.z) * l.dx)
            var target = car.cruise
            car.braking = false
            if (active && side < WIDTH_HALF + 0.5f && ahead > 0f && ahead < 7f) {
                target = 0f
                car.braking = true
                if (car.honkCooldown <= 0f) {
                    car.honkCooldown = 3.5f
                    events.add(car to true)
                }
            }
            // Keep a gap to the car in front in the same lane.
            for (other in cars) {
                if (other === car || !other.alive || other.lane != car.lane) continue
                val gap = wrap(other.s - car.s, l.length)
                if (gap in 0.1f..6.5f) target = 0f
            }
            val rate = if (target < car.speed) 9f else 2.5f
            car.speed += (target - car.speed).coerceIn(-rate * dt, rate * dt)
            car.s = (car.s + car.speed * dt) % l.length
            if (active && car.speed > 1f && car.hitCooldown <= 0f && abs(ahead) < LENGTH_HALF + 0.3f && side < WIDTH_HALF + 0.3f) {
                car.hitCooldown = 2.5f
                car.speed = 0f
                events.add(car to false)
            }
        }
        return events
    }

    /** Keeps you outside every car, moving or parked at a crossing. */
    fun pushOut(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var px = x
        var pz = z
        for (car in cars) {
            if (!car.alive || car.speed > 1f) continue // moving cars nudge instead
            val l = car.line
            val ahead = (px - car.x) * l.dx + (pz - car.z) * l.dz
            val side = (px - car.x) * -l.dz + (pz - car.z) * l.dx
            val overAhead = LENGTH_HALF + radius - abs(ahead)
            val overSide = WIDTH_HALF + radius - abs(side)
            if (overAhead <= 0f || overSide <= 0f) continue
            if (overSide < overAhead) {
                val push = if (side >= 0f) overSide else -overSide
                px += -l.dz * push
                pz += l.dx * push
            } else {
                val push = if (ahead >= 0f) overAhead else -overAhead
                px += l.dx * push
                pz += l.dz * push
            }
        }
        return px to pz
    }

    private fun wrap(d: Float, length: Float): Float {
        var v = d % length
        if (v < 0f) v += length
        return v
    }
}
