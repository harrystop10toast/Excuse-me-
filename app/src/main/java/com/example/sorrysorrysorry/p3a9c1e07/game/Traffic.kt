package com.example.sorrysorrysorry.p3a9c1e07.game

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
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
    /** A maniac: flat out, brakes for nobody. */
    var reckless = false

    val line get() = CityMap.carLanes[lane]
    // After a crash the car leaves its lane and slides, spins and hops freely.
    var wrecked = false
    var wx = 0f
    var wz = 0f
    var vx = 0f
    var vz = 0f
    var heading = 0f
    var spin = 0f
    var hop = 0f
    var hopSpeed = 0f
    var wreckTime = 0f
    /** Cars the reckless driver has ploughed into this run. */
    var hits = 0
    /** How long this car has been waiting for crossing traffic. */
    var waited = 0f

    val x get() = if (wrecked) wx else line.x + line.dx * s
    val z get() = if (wrecked) wz else line.z + line.dz * s
    val yaw get() = if (wrecked) heading else atan2(line.dx, line.dz)
    val velX get() = if (wrecked) vx else line.dx * speed
    val velZ get() = if (wrecked) vz else line.dz * speed
    val pace get() = hypot(velX, velZ)
}

/**
 * Cars that brake and honk when you step in front of them (no injuries: at worst a bumper nudge
 * that spills your boba). They queue behind each other in a lane.
 */
enum class CarEvent { HONK, NUDGE, LAUNCH, CRASH, SKID }

class CarHit(val event: CarEvent, val car: Car)

object Traffic {
    const val MAX_CARS = 10
    private const val LENGTH_HALF = 2.1f
    private const val WIDTH_HALF = 1.05f

    private const val MANIAC_SPEED = 17f
    private const val MANIAC_RUN_UP = 38f

    /** The last slot is the reckless driver. */
    val cars = Array(MAX_CARS + 1) { Car() }
    val maniac get() = cars[MAX_CARS]

    /** Sends a maniac down the road nearest you. False if you're nowhere near a road. */
    fun spawnManiac(playerX: Float, playerZ: Float): Boolean {
        if (maniac.alive) return false
        var best = -1
        var bestSide = 8f
        var bestAlong = 0f
        for ((i, l) in CityMap.carLanes.withIndex()) {
            val along = (playerX - l.x) * l.dx + (playerZ - l.z) * l.dz
            val side = abs((playerX - l.x) * -l.dz + (playerZ - l.z) * l.dx)
            if (along < 0f || along > l.length || side >= bestSide) continue
            best = i
            bestSide = side
            bestAlong = along
        }
        if (best < 0) return false
        maniac.apply {
            alive = true
            reckless = true
            lane = best
            // Always a full run-up, so you can hear it coming; it may start beyond the barrier.
            s = bestAlong - MANIAC_RUN_UP
            speed = MANIAC_SPEED
            cruise = MANIAC_SPEED
            honkCooldown = 0f
            hitCooldown = 0f
            braking = false
            wrecked = false
            hop = 0f
            hits = 0
        }
        return true
    }

    fun reset(count: Int) {
        cars.forEachIndexed { i, car ->
            car.alive = i < count && i < MAX_CARS
            car.reckless = false
            car.wrecked = false
            car.hop = 0f
            car.hits = 0
            car.waited = 0f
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
     * Moves the cars and crashes them into each other. Returns what happened.
     * [active] = you're playing (cars ignore you on the title screen).
     */
    fun update(dt: Float, playerX: Float, playerZ: Float, active: Boolean): List<CarHit> {
        val events = ArrayList<CarHit>()
        for (car in cars) {
            if (!car.alive) continue
            car.honkCooldown -= dt
            car.hitCooldown -= dt
            if (car.wrecked) {
                updateWreck(car, dt, playerX, playerZ)
                // A car still flying across the road is as bad as the one that hit it.
                if (active && car.hitCooldown <= 0f && car.pace > 6f && hypot(playerX - car.x, playerZ - car.z) < 1.9f) {
                    car.hitCooldown = 10f
                    events.add(CarHit(CarEvent.LAUNCH, car))
                }
                continue
            }
            val l = car.line
            // You, measured in the car's frame: ahead along the lane, and sideways from its centre.
            val ahead = (playerX - car.x) * l.dx + (playerZ - car.z) * l.dz
            val side = abs((playerX - car.x) * -l.dz + (playerZ - car.z) * l.dx)
            if (car.reckless) {
                if (car.honkCooldown <= 0f && ahead > -4f) {
                    car.honkCooldown = 0.55f
                    events.add(CarHit(CarEvent.HONK, car))
                }
                // A palm in time (not too late) and they stamp on the brakes and spin out short of you.
                val away = hypot(playerX - car.x, playerZ - car.z)
                if (active && ahead > 7.5f && away < 20f && Game.palmFaces(car.x, car.z, 20f)) {
                    wreck(car, car.velX * 0.25f, car.velZ * 0.25f)
                    events.add(CarHit(CarEvent.SKID, car))
                    continue
                }
                // Back up to full throttle after a shunt.
                car.speed = (car.speed + 6f * dt).coerceAtMost(MANIAC_SPEED)
                car.s += car.speed * dt
                if (car.s > l.length) car.alive = false
                if (active && car.hitCooldown <= 0f && abs(ahead) < LENGTH_HALF + 0.5f && side < WIDTH_HALF + 0.35f) {
                    car.hitCooldown = 10f
                    events.add(CarHit(CarEvent.LAUNCH, car))
                }
                continue
            }
            var target = car.cruise
            car.braking = false
            // Still braking for you once the run is over, so nobody drives through you where you landed.
            if (Game.phase != Phase.TITLE && side < WIDTH_HALF + 0.5f && ahead > 0f && ahead < 7f) {
                target = 0f
                car.braking = true
                if (car.honkCooldown <= 0f) {
                    car.honkCooldown = 3.5f
                    if (active) events.add(CarHit(CarEvent.HONK, car))
                }
            }
            if (Game.palmFaces(car.x, car.z, 9f)) {
                target = 0f
                car.braking = true
            }
            // People in the road: stop for them.
            if (Game.npcs.any { it.alive && !it.airborne && inPath(car, it.x, it.z, 6f, WIDTH_HALF + 0.3f) }) {
                target = 0f
                car.braking = true
            }
            // Keep a gap to the car in front in the same lane.
            for (other in cars) {
                if (other === car || !other.alive) continue
                if (!other.wrecked && other.lane == car.lane) {
                    val gap = wrap(other.s - car.s, l.length)
                    if (gap in 0.1f..7f) target = 0f
                } else if (inPath(car, other.x, other.z, 6.5f, 2.4f)) {
                    // Wrecks block the road. At a crossing, one of two cars goes first.
                    val bothWaiting = !other.wrecked && inPath(other, car.x, car.z, 6.5f, 2.4f)
                    if (other.wrecked || !bothWaiting || cars.indexOf(car) > cars.indexOf(other)) {
                        if (other.wrecked || car.waited < 4f) target = 0f
                    }
                }
            }
            car.waited = if (car.speed < 0.3f) car.waited + dt else if (car.speed > 2f) 0f else car.waited
            val rate = if (target < car.speed) (if (Game.palmActive) 16f else 9f) else 2.5f
            car.speed += (target - car.speed).coerceIn(-rate * dt, rate * dt)
            car.s = (car.s + car.speed * dt) % l.length
            if (active && car.speed > 1f && car.hitCooldown <= 0f && abs(ahead) < LENGTH_HALF + 0.3f && side < WIDTH_HALF + 0.3f) {
                car.hitCooldown = 2.5f
                car.speed = 0f
                events.add(CarHit(CarEvent.NUDGE, car))
            }
        }
        collide(events)
        return events
    }

    private fun inPath(car: Car, x: Float, z: Float, reach: Float, width: Float): Boolean {
        val l = car.line
        val ahead = (x - car.x) * l.dx + (z - car.z) * l.dz
        val side = abs((x - car.x) * -l.dz + (z - car.z) * l.dx)
        return ahead > 0.5f && ahead < reach && side < width
    }

    /** Each car is two circles, nose and tail. */
    private fun touching(a: Car, b: Car): Boolean {
        for (i in listOf(-1.1f, 1.1f)) for (j in listOf(-1.1f, 1.1f)) {
            val dx = a.x + sin(a.yaw) * i - b.x - sin(b.yaw) * j
            val dz = a.z + cos(a.yaw) * i - b.z - cos(b.yaw) * j
            if (dx * dx + dz * dz < 2.0f * 2.0f) return true
        }
        return false
    }

    /** The reckless driver, or anything still flying from it, wrecks what it touches. */
    private fun collide(events: MutableList<CarHit>) {
        for (a in cars) {
            if (!a.alive || !(a.reckless && !a.wrecked || a.wrecked && a.pace > 4f)) continue
            for (b in cars) {
                if (b === a || !b.alive || b.wrecked || !touching(a, b)) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d = hypot(dx, dz).coerceAtLeast(0.1f)
                // Sideways on = a T-bone: nobody drives away from that.
                val tBone = abs(sin(a.yaw - b.yaw)) > 0.5f
                val vx = a.velX
                val vz = a.velZ
                wreck(b, vx * 0.65f + dx / d * 5f, vz * 0.65f + dz / d * 5f)
                events.add(CarHit(CarEvent.CRASH, b))
                if (a.reckless && !a.wrecked) {
                    a.hits++
                    if (tBone || a.hits >= 2) wreck(a, vx * 0.45f - dx / d * 4f, vz * 0.45f - dz / d * 4f) else a.speed = 11f
                }
            }
        }
    }

    private fun wreck(car: Car, vx: Float, vz: Float) {
        val x = car.x
        val z = car.z
        val yaw = car.yaw
        car.wrecked = true
        car.wx = x
        car.wz = z
        car.heading = yaw
        car.vx = vx
        car.vz = vz
        car.spin = (if (Random.nextBoolean()) 1f else -1f) * (4f + Random.nextFloat() * 5f)
        car.hopSpeed = 4f + Random.nextFloat() * 2f
        car.wreckTime = 0f
        car.braking = true
    }

    /** Slides and spins to a stop, smokes for a while, then a tow truck (off screen) puts it back. */
    private fun updateWreck(car: Car, dt: Float, playerX: Float, playerZ: Float) {
        car.wreckTime += dt
        if (car.hop > 0f || car.hopSpeed > 0f) {
            car.hopSpeed -= 9.8f * dt
            car.hop += car.hopSpeed * dt
            if (car.hop <= 0f) {
                car.hop = 0f
                car.hopSpeed = if (car.hopSpeed < -3f) -car.hopSpeed * 0.3f else 0f
            }
        } else {
            val grip = exp(-2.2f * dt)
            car.vx *= grip
            car.vz *= grip
            car.spin *= grip
        }
        val nx = car.wx + car.vx * dt
        val nz = car.wz + car.vz * dt
        val (px, pz) = CityMap.pushOut(nx, nz, 1.2f)
        // Buildings and lamp posts stop it dead on that axis.
        if (abs(px - nx) > 0.001f) car.vx *= -0.3f
        if (abs(pz - nz) > 0.001f) car.vz *= -0.3f
        car.wx = px
        car.wz = pz
        car.heading += car.spin * dt

        if (car.wreckTime < 8f) return
        if (car.reckless) {
            car.alive = false
            return
        }
        val s = Random.nextFloat() * car.line.length
        val x = car.line.x + car.line.dx * s
        val z = car.line.z + car.line.dz * s
        if (hypot(x - playerX, z - playerZ) < 25f) return
        if (cars.any { it !== car && it.alive && hypot(x - it.x, z - it.z) < 8f }) return
        car.wrecked = false
        car.s = s
        car.speed = 0f
        car.hop = 0f
    }

    /** Keeps you outside every car, moving or parked at a crossing. */
    fun pushOut(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var px = x
        var pz = z
        for (car in cars) {
            if (!car.alive || car.pace > 1f) continue // moving cars hit instead
            val fx = sin(car.yaw)
            val fz = cos(car.yaw)
            val ahead = (px - car.x) * fx + (pz - car.z) * fz
            val side = (px - car.x) * -fz + (pz - car.z) * fx
            val overAhead = LENGTH_HALF + radius - abs(ahead)
            val overSide = WIDTH_HALF + radius - abs(side)
            if (overAhead <= 0f || overSide <= 0f) continue
            if (overSide < overAhead) {
                val push = if (side >= 0f) overSide else -overSide
                px += -fz * push
                pz += fx * push
            } else {
                val push = if (ahead >= 0f) overAhead else -overAhead
                px += fx * push
                pz += fz * push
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
