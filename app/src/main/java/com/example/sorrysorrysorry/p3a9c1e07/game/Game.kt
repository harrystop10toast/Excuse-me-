package com.example.sorrysorrysorry.p3a9c1e07.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.random.Random

/** What a person is doing in the story. */
enum class Role {
    PASSERBY, // living their own life on the street
    STORMING_OFF, // just bumped; comes back as a follower after RETURN_DELAY
    FOLLOWER, // holds a grudge, walks beside you, interrupts you
    ADMIRER, // you bowed at them by accident; follows for a bit, harmless
    LEAVING, // forgiven (or done admiring): walks away happily
    OFFENDED, // pass the blame: just bumped, waiting a moment for your sorry
    CHASING, // no sorry: coming straight at you until they can blame someone else
    BRAWL, // arguing with someone who isn't you
    TIRED, // shouted out (or sitting down): a bow earns a bonus
}

/** A follower's turn cycle. */
enum class Act { ARRIVE, WAIT, WARN, ATTACK, CALM }

enum class Face { NEUTRAL, ANGRY, HAPPY, SMITTEN }

enum class Style { WALKER, PHONE, JOGGER, TOURIST }

/** One person. Pooled: [alive] = false means "waiting to be reused". Kind is fixed per pool slot. */
class Npc(val kind: Kind) {
    var alive = false
    var role = Role.PASSERBY
    var act = Act.WAIT
    var x = 0f
    var z = 0f
    /** Knockback velocity after a shove, decays quickly. */
    var vx = 0f
    var vz = 0f
    /** Facing angle around Y; 0 = looking toward +z. */
    var yaw = 0f
    var timer = 0f
    var slot = -1
    var side = 1f
    var colorIndex = 0
    var hatIndex = 0
    var onPhone = false
    var speed = 1f
    /** Passers-by walk along a pavement line: a point on it, its direction, and a sideways target. */
    var baseX = 0f
    var baseZ = 0f
    var dirX = 0f
    var dirZ = 1f
    var latTarget = 0f
    /** 1 right after a bump, fades to 0: drives the squash-and-stretch "boing". */
    var boing = 0f
    /** Grandma's handbag swing, 0..1 during her attack. */
    var swing = 0f
    var closest = 99f
    // Cart Pusher ramming: a fixed direction, and whether this charge already hit you.
    var ramX = 0f
    var ramZ = 0f
    var rammed = false
    /** Commuters come in flavours: see [Style]. */
    var style = Style.WALKER
    /** Height off the ground and vertical speed, when something has sent them flying. */
    var airY = 0f
    var airSpeed = 0f
    /** Seeing stars after a fall or a whack. */
    var dazed = 0f
    /** Telling another pedestrian what they think of them. */
    var argue = 0f
    var argueYaw = 0f
    var clashCooldown = 0f
    /** How long a stopped car has been in the way. */
    var blocked = 0f
    /** Tourists: time to the next photo, and how long the current one lasts. */
    var photoIn = 0f
    var photo = 0f
    /** Seconds until this kind next makes its noise or does its trick. */
    var habit = 0f
    /** Where you stood when their warning started: moving away from it is how you dodge. */
    var markX = 0f
    var markZ = 0f
    /** Marching band: place in the row. */
    var place = 0
    /** Pass-the-blame: heading off cross (no heart), how long the brawl chain is, and who started as your chaser. */
    var grumpy = false
    var chain = 1
    var wasChasing = false
    /** How long they'd been chasing when they stopped to do their signature move. */
    var chased = 0f
    /** Builds up from a standstill, so people don't jump to full speed. */
    var ease = 1f
    /** Steps out of your way, or (the opposite) wanders right into your line. */
    var polite = false
    var careless = false
    val airborne get() = airY > 0f || airSpeed > 0f
    /** In your hand, or flying because you (or someone you threw) sent them. */
    var held = false
    var thrown = false
    var bounced = false
    // Grandma passer-by: slow, a suspicious pause, then a sudden turn into your path.
    var turned = false
    var pause = 0f

    val walking get() = when (role) {
        Role.FOLLOWER -> act == Act.ARRIVE || act == Act.WAIT
        Role.OFFENDED, Role.BRAWL, Role.TIRED -> false
        else -> true
    }
    val face: Face
        get() = when {
            argue > 0f -> Face.ANGRY
            role == Role.ADMIRER -> Face.SMITTEN
            role == Role.LEAVING -> if (grumpy) Face.NEUTRAL else Face.HAPPY
            role == Role.OFFENDED || role == Role.CHASING || role == Role.BRAWL -> Face.ANGRY
            role == Role.STORMING_OFF -> Face.ANGRY
            role == Role.FOLLOWER -> if (act == Act.CALM) Face.NEUTRAL else Face.ANGRY
            else -> Face.NEUTRAL
        }
    val showHalo get() = (role == Role.FOLLOWER && act == Act.CALM) || role == Role.TIRED
    val showWarning get() = (role == Role.FOLLOWER && act == Act.WARN) || role == Role.OFFENDED
    val showHeart get() = role == Role.ADMIRER || (role == Role.LEAVING && !grumpy)
    val holdsGrudge get() = role == Role.STORMING_OFF || role == Role.FOLLOWER || role == Role.CHASING
}

/** What the player's body is doing this frame. Filled by the tracking code (or keyboard). */
class PlayerInput {
    /** Head position relative to where it was at the start of the run, metres (real walking). */
    var headLocalX = 0f
    var headLocalZ = 0f
    /** Head height above the floor, metres (drops when you bow or duck). */
    var headHeight = 1.6f
    /** Horizontal look direction, unit length (-z = down the street toward the bus stop). */
    var forwardX = 0f
    var forwardZ = -1f
    /** Thumbstick or arrow keys: x = strafe right, y = forward. -1..1. */
    var moveX = 0f
    var moveY = 0f
    /** Cup tilt away from the upright hold captured at the end of the countdown, degrees. */
    var cupTiltDeg = 0f
    /** Smoothed cup speed, metres per second. */
    var cupSpeed = 0f
    /** Your free hand held out in front of you (VR), or F (PC). */
    var palmOut = false
    /** Feet off the ground: clears a shopping cart. */
    var airborne = false
}

enum class Phase { TITLE, COUNTDOWN, PLAYING, WON, LOST }

/** Things that just happened, for sound (and anything else that reacts). Drained by the renderer. */
enum class Sound { BOING, SPLASH, WARN, WHOOSH, THWACK, DUCKED, RANT, FORGIVEN, FLIRT, NEAR_MISS, RETURN, WIN, LOSE, HONK, CAR_NUDGE, CHECKPOINT, CLATTER, SQUEAK, REV, LAUNCH, CRASH, SHUTTER, PALM, SKID, BARK, SIREN, DRUM, CYMBAL, SNORE }

/** [x], [z] place a sound that doesn't come from a person. */
class GameEvent(val sound: Sound, val npc: Npc?, val x: Float = 0f, val z: Float = 0f)

/**
 * Free-roaming street (see SORRY_SPEC.md, reworked with the player): walk from your front door to
 * the bus stop however you like. People live their own lives; walk into one and they stumble,
 * storm off, and come back 5 s later as a follower (max 3; a 4th bump = PUBLIC ENEMY).
 * Followers interrupt one at a time with a 1 s warning, then calm down for 3 s (green halo):
 * look at them and bow to be forgiven. Bumps and tilting spill the boba.
 */
object Game {
    const val COUNTDOWN_SECONDS = 3f
    private const val CHAIR_COST = 5
    private const val GRAB_RANGE = 7f
    private const val HOLD_HEIGHT = 0.7f
    private const val THROW_MIN = 2.5f // m/s; anything slower is setting someone down
    private const val THROW_MAX = 11f
    private const val THROW_REST = 2f
    private const val AIM_CONE = 0.71f // cos 45 degrees
    private const val AIM_RANGE = 9f
    private const val THROW_SPILL = 4f
    private const val SWAT_COST = 5
    private const val RAM_SPEED = 4.5f
    private const val RAM_SECONDS = 1.2f
    const val PALETTE_SIZE = 6
    const val HAT_COUNT = 3
    const val MAX_GRUDGES = 3

    const val CAR_NUDGE_COST = 10
    private const val CHECKPOINT_RADIUS = 2.2f

    private const val SNEAK_DROP = 0.3f
    private const val BODY_RADIUS = 0.45f // person radius + your shoulders
    private const val NEAR_MISS = 0.12f
    private const val CART_REACH = 0.45f
    private const val GRAVITY = 9.8f
    private const val PALM_SECONDS = 1.5f
    private const val PALM_RECHARGE = 5f
    private const val LAUNCH_UP = 11.5f
    private const val CHAIR_REACH = 0.52f
    private const val SPILL_PER_SECOND = 10f
    private const val DESPAWN_DISTANCE = 26f
    private const val SHAKE_SECONDS = 10f
    private const val TRICK_SECONDS = 4f

    // Grudges and the bow.
    private const val RETURN_DELAY = 5f
    private const val WARN_SECONDS = 1f
    private const val SWING_SECONDS = 0.6f
    private const val RANT_SECONDS = 3f
    private const val CALM_SECONDS = 3f
    private const val ADMIRE_SECONDS = 5f
    private const val BOW_DROP = 0.20f // spec: head drops 20 cm...
    private const val BOW_MAX_SECONDS = 2.2f // ...and returns within 2 s (a little grace)
    private const val DUCK_DROP = 0.20f

    // Pass the blame.
    private const val SORRY_SECONDS = 1.5f
    private const val SORRY_DROP = 0.08f // a quick nod is enough
    private const val CHASE_SPEED = 1.15f // you walk at 1.5
    private const val CHASE_GIVE_UP = 30f
    private const val MOVE_RANGE = 1.8f
    private const val MOVE_COOLDOWN = 4f
    private const val BRAWL_SECONDS = 4f
    private const val MAX_CHAIN = 6
    private const val FACING_DEG = 35f
    private const val FLIRT_FACING_DEG = 20f

    /** Where followers walk relative to you: (sideways, ahead). You must turn your head to face them. */
    val SLOTS = listOf(-1.15f to 0.9f, 1.15f to 0.9f, -1.3f to 2.0f)

    /** Each pool slot keeps its kind so its 3D model never changes. */
    val npcs: Array<Npc> = Kind.entries.flatMap { k -> List(k.slots) { Npc(k) } }.toTypedArray()

    /** Seconds left holding a gym shake: both hands busy. */
    var shakeHeld = 0f
        private set
    private var introduced = 0
    private var nextIntro = 4f
    /** Endless: how much faster everyone has become. */
    private var pace = 1f
    private var wasDipping = false
    /** This dip was an apology, so it isn't also a bow at a stranger. */
    private var sorryDip = false

    // Values the HUD reads. Compose state, so the panel redraws on change.
    var message by mutableStateOf("")
        private set
    var phase by mutableStateOf(Phase.COUNTDOWN)
        private set
    var grudges by mutableIntStateOf(0)
        private set
    var metresLeft by mutableIntStateOf(0)
        private set

    /** The level being played (or last played). */
    var level by mutableStateOf(Levels.byNumber(2))
        private set

    /** Index of the checkpoint you're heading for. */
    var checkpointIndex by mutableIntStateOf(0)
        private set

    val checkpoint: Checkpoint? get() = level.checkpoints.getOrNull(checkpointIndex)

    /** Stars earned on the results screen (spec: 1 finish, 2 item 50+, 3 also at most 1 follower). */
    var stars by mutableIntStateOf(0)
        private set
    var score by mutableIntStateOf(0)
        private set

    /** Paused by Esc or the Pause button. Nothing moves. */
    var paused by mutableStateOf(false)
        private set

    /** The STOP palm is out and working. */
    var palmActive by mutableStateOf(false)
        private set
    /** How much STOP you have left, 0..1. */
    var palmCharge = 1f
        private set

    /** Crouched low: you walk slower and the cup stays steadier. */
    var sneaking by mutableStateOf(false)
        private set
    /** In the middle of your dash (set by whatever moves you). */
    var dashing = false

    /** Shop goodies already picked up this run (indexes into [Stores.pickups]). */
    val taken = HashSet<Int>()
    /** Seconds of quick shoes left. */
    var sneakers = 0f
        private set
    /** Bubble wrap: the next bump costs nothing. */
    var wrapped by mutableStateOf(false)
        private set

    var apologies = 0
        private set
    var bumps = 0
        private set

    /** Exact boba level, 0..100. Shown only by the cup itself. */
    var boba = 100f
        private set

    /** Incremented on every splash (bump, handbag); [lastSplash] says how big. */
    var splashCount = 0
        private set
    var lastSplash = 0f
        private set

    /** True while tea is pouring out of a tilted or jerked cup. */
    var spilling = false
        private set

    /** Your position on the street (real walking + thumbstick). */
    var playerX = 0f
        private set
    var playerZ = 0f
        private set


    /** Brief 0..1 shake after a bump, read by the renderer. */
    var shake = 0f
        private set

    var countdown = COUNTDOWN_SECONDS
        private set

    /** Set when tracking should capture "centre" and "upright" (start of countdown and GO). */
    var calibrateRequested = true

    private var clock = 0f
    private var lastQuipTime = -10f
    private var maniacTimer = 0f
    private var wasOnRoad = false

    /** You, thrown about: velocity along the street, height and vertical speed. */
    private var kickX = 0f
    private var kickZ = 0f
    private var airY = 0f
    private var airSpeed = 0f
    private var bounced = false
    var flying by mutableStateOf(false)
        private set

    /** How high above the street you are; [full] is the whole cartoon arc, otherwise a gentle lift. */
    fun launchHeight(full: Boolean): Float = if (full) airY else airY * 0.18f

    /** Thrown by a car going along ([vx], [vz]): you carry on that way, up, and come down again. */
    private fun throwPlayer(vx: Float, vz: Float, awayX: Float, awayZ: Float) {
        val speed = sqrt(vx * vx + vz * vz).coerceAtLeast(1e-3f)
        val away = sqrt(awayX * awayX + awayZ * awayZ).coerceAtLeast(1e-3f)
        kickX = vx / speed * 11f + awayX / away * 2.5f
        kickZ = vz / speed * 11f + awayZ / away * 2.5f
        airSpeed = LAUNCH_UP
        bounced = false
        flying = true
    }

    /**
     * Where the thrown player moves this frame (street space). Gravity pulls you down, one small
     * bounce, then you skid to a stop. [full] is false in VR: much shorter, for comfort.
     */
    fun motion(dt: Float, full: Boolean): Pair<Float, Float> {
        if (paused) return 0f to 0f
        if (flying) {
            airSpeed -= GRAVITY * dt
            airY += airSpeed * dt
            if (airY <= 0f) {
                airY = 0f
                if (!bounced) {
                    bounced = true
                    airSpeed = -airSpeed * 0.3f
                    kickX *= 0.45f
                    kickZ *= 0.45f
                    shake = 1f
                    emit(Sound.BOING)
                } else {
                    airSpeed = 0f
                    flying = false
                }
            }
        } else {
            val grip = exp(-6f * dt)
            kickX *= grip
            kickZ *= grip
            if (abs(kickX) + abs(kickZ) < 0.05f) {
                kickX = 0f
                kickZ = 0f
            }
        }
        val scale = if (full) 1f else 0.3f
        return kickX * scale * dt to kickZ * scale * dt
    }
    private var playTime = 0f
    private var actGap = 0f
    private var bestProgress = 0f
    private var spawnTimer = 0f

    // Smoothed heading for where followers walk, so they don't jitter with every glance.
    private var headingX = 0f
    private var headingZ = -1f

    // Bow detector.
    private var standingHeight = 1.6f
    private var bowStart = -1f
    private var bowDeep = false
    private var bowStartedInAttack = false
    private var lookX = 0f
    private var lookZ = -1f
    private var bowTarget: Npc? = null
    private var relearnStanding = true

    /** Events since the last [drainEvents]. */
    private val events = ArrayList<GameEvent>()

    fun drainEvents(): List<GameEvent> = ArrayList(events).also { events.clear() }

    private fun emit(sound: Sound, npc: Npc? = null, x: Float = 0f, z: Float = 0f) {
        if (events.size < 32) events.add(GameEvent(sound, npc, x, z))
    }

    init {
        goToTitle()
    }

    /** Back to the title screen, with a fresh, lively street behind it. */
    fun goToTitle() {
        reset()
        phase = Phase.TITLE
        message = ""
    }

    /** Starts (or restarts) a level: the 3-2-1 countdown, then play. */
    fun startLevel(l: Level = level) {
        level = l
        reset()
        message = if (l.item == Item.NOTHING) "Level ${l.number}: ${l.route}" else "${l.item.label}: hold it how you like. That's \"upright\"."
        phase = Phase.COUNTDOWN
    }

    fun restart() = startLevel(level)

    /** True while carrying something that can spill. */
    val carrying: Boolean get() = level.item != Item.NOTHING

    private fun reset() {
        paused = false
        npcs.forEach { it.alive = false; it.held = false; it.thrown = false }
        held = null
        throwWait = 0f
        boba = 100f
        taken.clear()
        sneakers = 0f
        wrapped = false
        score = 0
        bumps = 0
        grudges = 0
        apologies = 0
        playerX = level.startX
        playerZ = level.startZ
        checkpointIndex = 0
        stars = 0
        Traffic.reset(level.cars)
        bestProgress = 0f
        shake = 0f
        spilling = false
        lastQuipTime = -10f
        introduced = 0
        nextIntro = 2f
        pace = 1f
        shakeHeld = 0f
        maniacTimer = 14f
        wasOnRoad = false
        palmActive = false
        palmCharge = 1f
        palmSpent = false
        kickX = 0f
        kickZ = 0f
        airY = 0f
        airSpeed = 0f
        flying = false
        Obstacles.chairs.forEach { it.reset() }
        playTime = 0f
        actGap = 3f
        spawnTimer = 0f
        bowStart = -1f
        bowTarget = null
        relearnStanding = true
        countdown = COUNTDOWN_SECONDS
        calibrateRequested = true
        // A street already full of life.
        repeat(level.population - 2) { spawn(Kind.COMMUTER, initial = true) }
        if (level.scene == Scene.HOUSE) spawnDad()
    }

    fun togglePause() {
        if (phase == Phase.PLAYING || phase == Phase.COUNTDOWN) paused = !paused
    }

    fun update(dt: Float, input: PlayerInput) {
        if (paused) return
        clock += dt
        shake = (shake - dt * 2.5f).coerceAtLeast(0f)
        for (npc in npcs) npc.boing = (npc.boing - dt * 2f).coerceAtLeast(0f)

        playerX = input.headLocalX
        playerZ = input.headLocalZ
        metresLeft = checkpoint?.let { sqrt(sq(playerX - it.x) + sq(playerZ - it.z)).toInt() } ?: 0
        for (hit in Traffic.update(dt, playerX, playerZ, phase == Phase.PLAYING)) carEvent(hit)
        carsHitPeople()

        // Followers' heading eases toward where you look.
        // (An exact about-turn would never ease round, so snap in that case.)
        val k = if (headingX * input.forwardX + headingZ * input.forwardZ < -0.9f) 1f else 1f - exp(-1.5f * dt)
        headingX += (input.forwardX - headingX) * k
        headingZ += (input.forwardZ - headingZ) * k
        val hl = sqrt(headingX * headingX + headingZ * headingZ).coerceAtLeast(1e-3f)
        headingX /= hl
        headingZ /= hl

        throwWait = (throwWait - dt).coerceAtLeast(0f)
        updateChairs(dt)
        updateSorry(input)
        updateBow(input)
        sneaking = standingHeight - input.headHeight > SNEAK_DROP
        updatePalm(dt, input)
        updateNpcs(dt, input)
        updateBrawls()
        grudges = npcs.count { it.alive && it.holdsGrudge }

        when (phase) {
            Phase.COUNTDOWN -> updateCountdown(dt)
            Phase.PLAYING -> updatePlaying(dt, input)
            Phase.WON, Phase.LOST -> updateResults()
            Phase.TITLE -> updateSpawns(dt) // the street lives behind the title screen
        }
    }

    private fun updateResults() {
        spilling = false
    }

    private fun updateCountdown(dt: Float) {
        countdown -= dt
        if (countdown > 0f) {
            message = (if (carrying) "Hold your ${level.item.label.lowercase()} steady... " else "Get ready... ") + "${countdown.toInt() + 1}"
            return
        }
        calibrateRequested = true
        phase = Phase.PLAYING
        message = level.intro
    }

    private fun updatePlaying(dt: Float, input: PlayerInput) {
        playTime += dt

        // 10 points per metre closer to the next checkpoint than you've been before.
        val progress = checkpointIndex * 1000f - metresLeft
        if (bestProgress == 0f) bestProgress = progress
        while (progress > bestProgress + 1f) {
            bestProgress += 1f
            score += 10
        }

        shakeHeld = (shakeHeld - dt).coerceAtLeast(0f)
        // Holding a shake too makes everything twice as touchy.
        val touchy = if (shakeHeld > 0f) 0.5f else 1f
        spilling = carrying && (input.cupTiltDeg > level.item.tiltLimit * touchy || (input.cupSpeed > level.item.jerkLimit * touchy && !sneaking))
        if (spilling) {
            boba = (boba - SPILL_PER_SECOND * dt).coerceAtLeast(0f)
            quip(level.item.spillLines.random())
        }
        if (boba <= 0f) {
            lose(emptied("A stranger slowly claps."))
            return
        }

        val cp = checkpoint
        if (cp != null && sq(playerX - cp.x) + sq(playerZ - cp.z) < CHECKPOINT_RADIUS * CHECKPOINT_RADIUS) {
            checkpointIndex++
            score += 100
            emit(Sound.CHECKPOINT)
            // Endless goes round and round the town.
            if (level.endless && checkpoint == null) checkpointIndex = 0
            val next = checkpoint
            if (next == null) {
                finish(cp.name)
                return
            }
            bestProgress = checkpointIndex * 1000f - 1000f
            say("${cp.name}! +100  Next: ${next.name}")
        }

        if (level.endless) {
            pace = 1f + 0.05f * (playTime / 20f).toInt()
        }
        updateSpawns(dt)
        updateScheduler(dt)
        updatePickups(dt)
        updateManiac(dt)
    }

    /** Walk up to something and it's yours. */
    private fun updatePickups(dt: Float) {
        sneakers = (sneakers - dt).coerceAtLeast(0f)
        for ((i, p) in Stores.pickups.withIndex()) {
            if (i in taken || sq(playerX - p.x) + sq(playerZ - p.z) > 0.9f * 0.9f) continue
            // No use topping up what's already full.
            if (p.treat == Treat.REFILL && (!carrying || boba >= 100f)) {
                if (carrying) quip("Top-up bar: come back when you've spilled some.")
                continue
            }
            taken.add(i)
            score += 50
            emit(Sound.CHECKPOINT)
            when (p.treat) {
                Treat.REFILL -> {
                    boba = (boba + 35f).coerceAtMost(100f)
                    say("Topped up! ${level.item.meter} +35%")
                }
                Treat.SNEAKERS -> {
                    sneakers = 15f
                    say("QUICK KICKS! You're fast for 15 seconds.")
                }
                Treat.WRAP -> {
                    wrapped = true
                    say("BUBBLE WRAP! Your next bump is free.")
                }
                Treat.SWEETS -> {
                    var soothed = 0
                    for (n in npcs) if (n.alive && (n.role == Role.OFFENDED || n.role == Role.CHASING || n.role == Role.FOLLOWER || n.role == Role.TIRED || n.role == Role.STORMING_OFF)) {
                        n.role = Role.LEAVING
                        n.grumpy = false
                        n.timer = 0f
                        soothed++
                    }
                    say(if (soothed > 0) "SWEETS ALL ROUND! $soothed forgave you." else "A bag of sorry sweets. Nobody to give them to!")
                }
            }
        }
    }

    /** Now and then, and often just as you step into the road, someone drives like a lunatic. */
    private fun updateManiac(dt: Float) {
        if (!level.maniacs) return
        maniacTimer -= dt
        val onRoad = CityMap.onRoad(playerX, playerZ)
        val steppedOut = onRoad && !wasOnRoad && maniacTimer < 12f && Random.nextFloat() < 0.45f
        wasOnRoad = onRoad
        if (maniacTimer > 0f && !steppedOut) return
        if (Traffic.spawnManiac(playerX, playerZ)) {
            maniacTimer = 20f + Random.nextFloat() * 15f
            emit(Sound.REV)
            say("VROOOOM! Reckless driver! GET OFF THE ROAD!")
        } else {
            maniacTimer = 2f
        }
    }

    private fun finish(place: String) {
        val bonus = if (carrying) boba.toInt() * 10 else 0
        score += bonus
        phase = Phase.WON
        emit(Sound.WIN)
        spilling = false
        // Spec stars: 1 finish; 2 item 50+ (level 1: at most 2 followers); 3 also at most 1 follower.
        val second = if (carrying) boba >= 50f else grudges <= 2
        stars = 1 + (if (second) 1 else 0) + (if (second && grudges <= level.starGrudges) 1 else 0)
        Progress.record(level.number, stars)
        message = when (grudges) {
            0 -> "$place! Nobody hates you." + if (carrying) " ${level.item.meter} ${boba.toInt()}% (+$bonus)" else ""
            1 -> "$place! One person is still glaring at you." + if (carrying) " (+$bonus)" else ""
            else -> "$place! $grudges angry people followed you all the way." + if (carrying) " (+$bonus)" else ""
        }
    }

    private fun carEvent(hit: CarHit) {
        val car = hit.car
        if (hit.event == CarEvent.HONK) {
            emit(Sound.HONK)
            if (phase == Phase.PLAYING) quip(Lines.honk.random())
            return
        }
        if (hit.event == CarEvent.SKID) {
            score += 150
            emit(Sound.SKID, x = car.x, z = car.z)
            say("SCREEEECH! You stopped a maniac with one hand. +150")
            return
        }
        if (hit.event == CarEvent.CRASH) {
            emit(Sound.CRASH, x = car.x, z = car.z)
            if (phase == Phase.PLAYING && sq(car.x - playerX) + sq(car.z - playerZ) < 900f) say("CRUNCH! " + Lines.crash.random())
            return
        }
        if (hit.event == CarEvent.LAUNCH) {
            if (carrying) splash(100f)
            emit(Sound.LAUNCH)
            throwPlayer(car.velX, car.velZ, playerX - car.x, playerZ - car.z)
            lose(Lines.launched.random())
            return
        }
        // A bumper nudge shoves you back the way the car was going.
        kickX = car.line.dx * 5f
        kickZ = car.line.dz * 5f
        emit(Sound.CAR_NUDGE)
        if (carrying) splash(CAR_NUDGE_COST.toFloat())
        say("BEEP! ${Lines.carNudge.random()}" + if (carrying) "  -$CAR_NUDGE_COST" else "")
        if (carrying && boba <= 0f) lose(emptied("All over the bonnet."))
    }

    // ---------- The STOP palm ----------

    private var palmSpent = false
    private var faceX = 0f
    private var faceZ = -1f

    /** Hold it out and whatever you face thinks twice. It tires quickly, so time it. */
    private fun updatePalm(dt: Float, input: PlayerInput) {
        faceX = input.forwardX
        faceZ = input.forwardZ
        val wanted = input.palmOut && phase == Phase.PLAYING
        if (!input.palmOut) palmSpent = false
        val on = wanted && !palmSpent && palmCharge > 0f && (palmActive || palmCharge > 0.25f)
        if (on && !palmActive) emit(Sound.PALM)
        palmActive = on
        if (on) {
            palmCharge = (palmCharge - dt / PALM_SECONDS).coerceAtLeast(0f)
            if (palmCharge == 0f) palmSpent = true
        } else {
            palmCharge = (palmCharge + dt / PALM_RECHARGE).coerceAtMost(1f)
        }
    }

    /** True if the palm is out and (x, z) is within [range] in front of you. */
    fun palmFaces(x: Float, z: Float, range: Float): Boolean {
        if (!palmActive) return false
        val dx = x - playerX
        val dz = z - playerZ
        val d = sqrt(dx * dx + dz * dz)
        return d < range && d > 0.05f && (dx * faceX + dz * faceZ) / d > 0.6f
    }

    // ---------- Chaos ----------

    /** Anything moving fast throws people the way it was going. */
    private fun carsHitPeople() {
        for (car in Traffic.cars) {
            if (!car.alive || car.pace < 3f) continue
            for (npc in npcs) {
                if (!npc.alive || npc.airborne || npc.dazed > 0f) continue
                val dx = npc.x - car.x
                val dz = npc.z - car.z
                if (dx * dx + dz * dz > 1.7f * 1.7f) continue
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                if (npc.role == Role.CHASING) blameThing(npc, "a passing car", 150)
                val power = if (car.pace > 9f) 0.6f else 0.3f
                fling(npc, car.velX * power + dx / d * 3f, car.velZ * power + dz / d * 3f, if (car.pace > 9f) 6f else 3f)
            }
        }
    }

    // ---------- Grab and throw ----------

    /** The person in your hand, if any. */
    var held: Npc? = null
        private set
    private var throwWait = 0f
    private var grabX = 0f
    private var grabZ = 0f

    /** Picks [npc] up. False if that isn't possible right now. */
    fun grab(npc: Npc): Boolean {
        if (phase != Phase.PLAYING || paused || held != null || !npc.alive || npc.airborne) return false
        if (distToPlayer(npc) > GRAB_RANGE) {
            say("Too far away to grab. Get closer!")
            return false
        }
        if (npc.kind == Kind.MASCOT || npc.kind == Kind.DAD) {
            quip(if (npc.kind == Kind.DAD) "You are not throwing your own dad." else "The Mascot is far too big to lift.")
            return false
        }
        if (throwWait > 0f) {
            quip("Your throwing arm needs a second.")
            return false
        }
        held = npc
        npc.held = true
        grabX = npc.x
        grabZ = npc.z
        npc.role = Role.OFFENDED
        npc.timer = 0f
        npc.slot = -1
        npc.vx = 0f
        npc.vz = 0f
        npc.argue = 0f
        npc.dazed = 0f
        npc.airY = HOLD_HEIGHT
        npc.boing = 1f
        emit(Sound.RETURN, npc)
        say("\"PUT ME DOWN!\" Flick to throw them at someone.")
        return true
    }

    fun carry(x: Float, z: Float, height: Float = HOLD_HEIGHT) {
        val npc = held ?: return
        npc.x = x
        npc.z = z
        npc.airY = height
        npc.yaw = atan2(playerX - x, playerZ - z)
    }

    /** Lobs whoever you hold at a spot (or the person standing by it). Returns where they're headed. */
    fun throwTo(x: Float, z: Float): Pair<Float, Float> {
        val npc = held ?: return x to z
        held = null
        npc.held = false
        throwWait = THROW_REST
        val near = npcs.filter { it !== npc && it.alive && !it.airborne && it.kind != Kind.DAD && sq(it.x - x) + sq(it.z - z) < 1.7f * 1.7f }
            .minByOrNull { sq(it.x - x) + sq(it.z - z) }
        val tx = near?.x ?: x
        val tz = near?.z ?: z
        val d = sqrt(sq(tx - npc.x) + sq(tz - npc.z))
        // Time in the air grows with distance; gravity decides the rest of the arc.
        val t = (0.4f + d * 0.055f).coerceAtMost(1.1f)
        npc.vx = (tx - npc.x) / t
        npc.vz = (tz - npc.z) / t
        npc.airSpeed = (0.5f * GRAVITY * t * t - npc.airY) / t
        npc.boing = 1f
        npc.thrown = true
        npc.bounced = false
        npc.chain = 1
        emit(Sound.WHOOSH, npc)
        say("YEET!")
        return tx to tz
    }

    /** Lets go, moving at ([vx], [vz]) metres a second. Too slow to be a throw just sets them down. */
    fun release(vx: Float, vz: Float) {
        val npc = held ?: return
        held = null
        npc.held = false
        throwWait = THROW_REST
        val speed = sqrt(vx * vx + vz * vz)
        if (speed < THROW_MIN) {
            npc.airY = 0f
            say("Set down. They're waiting for that SORRY!")
            return
        }
        val k = speed.coerceAtMost(THROW_MAX) / speed
        npc.vx = vx * k
        npc.vz = vz * k
        aim(npc)
        npc.airSpeed = 3.5f
        npc.boing = 1f
        npc.thrown = true
        npc.chain = 1
        emit(Sound.WHOOSH, npc)
        say("YEET!")
        // A big swing with a full cup in the other hand.
        if (carrying && speed > 9f) {
            splash(THROW_SPILL)
            if (boba <= 0f) lose(emptied("Threw it all away."))
        }
    }

    /** A throw that's roughly at somebody goes right at them: aiming with a mouse is fiddly. */
    private fun aim(npc: Npc) {
        val speed = sqrt(npc.vx * npc.vx + npc.vz * npc.vz)
        var best: Npc? = null
        var bestCos = AIM_CONE
        for (other in npcs) {
            if (other === npc || !other.alive || other.airborne || other.kind == Kind.DAD) continue
            // Judged from where you picked them up: that is where the swing was lined up from.
            val dx = other.x - grabX
            val dz = other.z - grabZ
            val d = sqrt(dx * dx + dz * dz)
            if (d < 0.5f || d > AIM_RANGE) continue
            val cos = (dx * npc.vx + dz * npc.vz) / (d * speed)
            if (cos > bestCos) {
                best = other
                bestCos = cos
            }
        }
        val target = best ?: return
        val dx = target.x - npc.x
        val dz = target.z - npc.z
        // Fast enough to get there while still in the air.
        npc.vx = dx / 0.6f
        npc.vz = dz / 0.6f
    }

    /** A flying person knocks over whoever they meet, and the two take it up with each other. */
    private fun updateThrown(npc: Npc) {
        if (!npc.airborne) {
            npc.thrown = false
            return
        }
        if (npc.chain >= MAX_CHAIN || npc.airY > 1.4f) return // still over people's heads
        val other = npcs.firstOrNull {
            it !== npc && it.alive && !it.held && !it.thrown && !it.airborne && it.dazed <= 0f && it.kind != Kind.DAD &&
                sq(it.x - npc.x) + sq(it.z - npc.z) < 1f
        } ?: return
        val link = npc.chain + 1
        fling(other, npc.vx * 0.7f, npc.vz * 0.7f, 3f)
        other.thrown = true
        brawl(npc, other, link)
        brawl(other, npc, link)
        npc.chain = link
        npc.vx *= 0.5f
        npc.vz *= 0.5f
        score += 50 * link
        emit(Sound.THWACK, other)
        say(if (link == 2) "STRIKE! They're blaming each other. +100" else "$link IN ONE THROW! +${50 * link}")
    }

    private fun fling(npc: Npc, vx: Float, vz: Float, up: Float) {
        npc.vx = vx
        npc.vz = vz
        npc.airSpeed = up
        npc.argue = 0f
        npc.photo = 0f
        npc.boing = 1f
        emit(Sound.BOING, npc)
    }

    /** Two people walked into each other. What happens depends on who they are. */
    private fun clash(a: Npc, b: Npc, nx: Float, nz: Float) {
        a.clashCooldown = 7f
        b.clashCooldown = 7f
        val near = distToPlayer(a) < 9f && phase == Phase.PLAYING
        val cart = if (a.kind == Kind.CART) a else if (b.kind == Kind.CART) b else null
        val grandma = if (a.kind == Kind.GRANDMA) a else if (b.kind == Kind.GRANDMA) b else null
        fun awayFrom(one: Npc) = if (one === a) nx to nz else -nx to -nz
        if (cart != null) {
            val other = if (cart === a) b else a
            val (x, z) = awayFrom(cart)
            fling(other, x * 3.5f, z * 3.5f, 3.5f)
            if (near) quip("The Cart Pusher ploughs through. Somebody is airborne.")
        } else if (grandma != null) {
            val other = if (grandma === a) b else a
            val (x, z) = awayFrom(grandma)
            other.vx = x * 3f
            other.vz = z * 3f
            other.dazed = 2f
            other.boing = 1f
            argueWith(grandma, other, 1.8f)
            emit(Sound.THWACK, grandma)
            if (near) quip("Grandma handbags a stranger. She shows no mercy.")
        } else {
            for (one in listOf(a, b)) {
                val (x, z) = awayFrom(one)
                one.vx = -x * 1.8f
                one.vz = -z * 1.8f
                one.boing = 1f
                // Joggers bounce off and keep going; everyone else stops to discuss it.
                if (one.style != Style.JOGGER) argueWith(one, if (one === a) b else a, 2.2f)
            }
            emit(Sound.BOING, a)
            emit(Sound.RANT, b)
            if (near) quip(Lines.clash.random())
        }
    }

    private fun argueWith(one: Npc, other: Npc, seconds: Float) {
        one.argue = seconds
        one.argueYaw = atan2(other.x - one.x, other.z - one.z)
    }

    /** Flying, seeing stars or arguing: busy with that instead of their usual business. */
    private fun updateMishap(npc: Npc, dt: Float): Boolean {
        if (npc.airborne) {
            npc.airSpeed -= GRAVITY * dt
            npc.airY += npc.airSpeed * dt
            if (npc.airY <= 0f && npc.thrown && !npc.bounced && npc.airSpeed < -4f) {
                // Thrown hard, they bounce once before they stay down.
                npc.bounced = true
                npc.airY = 0.01f
                npc.airSpeed *= -0.3f
                npc.boing = 1f
                emit(Sound.THWACK, npc)
                return true
            }
            if (npc.airY <= 0f) {
                npc.airY = 0f
                npc.airSpeed = 0f
                npc.vx *= 0.3f
                npc.vz *= 0.3f
                npc.dazed = 2.5f
                npc.boing = 1f
            }
            return true
        }
        if (npc.dazed > 0f) {
            npc.dazed -= dt
            return true
        }
        if (npc.argue > 0f) {
            npc.argue -= dt
            npc.yaw = npc.argueYaw
            return true
        }
        return false
    }

    // ---------- The street's population ----------

    private fun spawnDad() {
        val dad = npcs.first { it.kind == Kind.DAD }
        if (dad.alive) return
        dad.alive = true
        dad.role = Role.PASSERBY
        dad.act = Act.WAIT
        dad.x = HouseMap.X
        dad.z = -5f
        dad.baseX = dad.x
        dad.baseZ = dad.z
        dad.vx = 0f
        dad.vz = 0f
        dad.boing = 0f
        dad.slot = -1
        dad.pause = 3f
        dad.speed = level.walkSpeed
        dad.onPhone = false
        dad.yaw = 0f
    }

    /** Shuffles about, stops to yawn, then drifts off again, quite often straight at you. */
    private fun updateDad(npc: Npc, dt: Float) {
        if (npc.pause > 0f) {
            npc.pause -= dt
            npc.yaw += kotlin.math.sin(clock * 3f) * dt * 0.8f
            if (npc.pause <= 0f) {
                val (tx, tz) = if (Random.nextFloat() < 0.45f) playerX to playerZ else HouseMap.dadSpots.random()
                npc.baseX = tx
                npc.baseZ = tz
                npc.timer = 0f
            }
        } else {
            npc.timer += dt
            val there = approach(npc, npc.baseX, npc.baseZ, npc.speed, dt)
            npc.yaw = atan2(npc.baseX - npc.x, npc.baseZ - npc.z)
            // Give up on a spot behind a wall after a while.
            if (there || npc.timer > 6f) {
                npc.pause = 1.4f + Random.nextFloat()
                if (phase == Phase.PLAYING && Random.nextFloat() < 0.5f) quip(Lines.yawn.random())
            }
        }
        if (phase == Phase.PLAYING && distToPlayer(npc) < BODY_RADIUS) bump(npc)
    }

    private fun updateSpawns(dt: Float) {
        if (level.scene == Scene.HOUSE) return spawnDad()
        spawnTimer -= dt
        if (spawnTimer > 0f) return
        spawnTimer = if (level.number == 1) 0.8f else 0.25f
        // Each new person is introduced alone, ahead of you.
        val newcomer = level.cast.getOrNull(introduced)
        if (newcomer != null && playTime > nextIntro) {
            if (spawn(newcomer, ahead = 9f)) {
                introduced++
                nextIntro = playTime + if (level.cast.size > 4 || level.endless) 3f else 6f
                say(newcomer.intro)
            }
            return
        }
        val passers = npcs.count { it.alive && it.role == Role.PASSERBY }
        if (passers >= level.population) return
        // Mostly commuters, with whoever has been introduced mixed in.
        val known = level.cast.take(introduced)
        spawn(if (known.isNotEmpty() && Random.nextFloat() < 0.55f) known.random() else Kind.COMMUTER)
    }

    /** A marching band comes as a whole row with one gap; everyone else comes alone. */
    private fun spawn(kind: Kind, initial: Boolean = false, ahead: Float? = null): Boolean {
        if (kind != Kind.BAND) return spawnPasserby(initial, kind, ahead) != null
        if (npcs.any { it.kind == Kind.BAND && it.alive }) return false
        val lead = spawnPasserby(initial, kind, ahead) ?: return false
        val gap = 1 + Random.nextInt(4)
        lead.latTarget = 0f
        for (place in 1..5) {
            if (place == gap) continue
            val n = npcs.firstOrNull { !it.alive && it.kind == Kind.BAND } ?: break
            copyWalk(lead, n)
            // Rows alternate left and right of the leader.
            val off = (if (place % 2 == 1) 1f else -1f) * ((place + 1) / 2) * 0.95f
            n.x = lead.x - lead.dirZ * off
            n.z = lead.z + lead.dirX * off
            n.baseX = lead.baseX - lead.dirZ * off
            n.baseZ = lead.baseZ + lead.dirX * off
            n.place = place
        }
        emit(Sound.DRUM, lead)
        return true
    }

    private fun copyWalk(from: Npc, to: Npc) {
        ready(to)
        to.dirX = from.dirX
        to.dirZ = from.dirZ
        to.latTarget = 0f
        to.speed = from.speed
        to.yaw = from.yaw
        to.colorIndex = from.colorIndex
    }

    /** A fresh, living passer-by with nothing left over from last time. */
    private fun ready(npc: Npc) {
        npc.alive = true
        npc.role = Role.PASSERBY
        npc.act = Act.WAIT
        npc.vx = 0f
        npc.vz = 0f
        npc.boing = 0f
        npc.swing = 0f
        npc.slot = -1
        npc.turned = false
        npc.pause = 0f
        npc.closest = 99f
        npc.airY = 0f
        npc.airSpeed = 0f
        npc.dazed = 0f
        npc.argue = 0f
        npc.clashCooldown = 2f
        npc.blocked = 0f
        npc.photo = 0f
        npc.photoIn = 2f + Random.nextFloat() * 4f
        npc.habit = 1f + Random.nextFloat() * 2f
        npc.place = 0
        npc.ease = 1f
        npc.timer = 0f
        npc.grumpy = false
        npc.chain = 1
        npc.wasChasing = false
    }

    /**
     * Someone walking along a pavement near you: [initial] = anywhere around you at the start,
     * [ahead] = that far away along a nearby pavement (Grandma's entrance), else just out of the way.
     */
    private fun spawnPasserby(initial: Boolean, kind: Kind, ahead: Float?): Npc? {
        val npc = npcs.firstOrNull { !it.alive && it.kind == kind } ?: return null
        // A pavement within reach of you, and a spot along it.
        val lines = if (level.venue != null) Venue.walkLines else CityMap.walkLines
        val near = lines.filter { lineDistance(it) < 16f }
        var line = near.randomOrNull() ?: return null
        fun alongOf(l: CityMap.Line) = (playerX - l.x) * l.dx + (playerZ - l.z) * l.dz
        val t: Float
        if (ahead != null) {
            // Introductions happen where you're looking: take the spot most in front of you.
            var best = -2f
            var bestT = 0f
            for (l in near) for (s in listOf(-1f, 1f)) {
                val tt = (alongOf(l) + s * ahead).coerceIn(1f, l.length - 1f)
                val dx = l.x + l.dx * tt - playerX
                val dz = l.z + l.dz * tt - playerZ
                val d = sqrt(dx * dx + dz * dz)
                if (d < 4f || d > 14f) continue
                val facing = (dx * headingX + dz * headingZ) / d
                if (facing > best) {
                    best = facing
                    line = l
                    bestT = tt
                }
            }
            if (best < 0.3f) return null
            t = bestT
        } else {
            val dist = if (initial) 4f + Random.nextFloat() * 14f else 9f + Random.nextFloat() * 10f
            // Mostly where you're heading: that's where the crowd needs to be.
            val forward = if (headingX * line.dx + headingZ * line.dz >= 0f) 1f else -1f
            t = (alongOf(line) + forward * if (Random.nextFloat() < 0.85f) dist else -dist).coerceIn(1f, line.length - 1f)
        }
        val along = alongOf(line)
        val x = line.x + line.dx * t
        val z = line.z + line.dz * t
        if (sq(x - playerX) + sq(z - playerZ) < 9f) return null // never pop up right next to you
        if (Stores.at(x, z, 0.8f) != null) return null
        ready(npc)
        npc.baseX = line.x
        npc.baseZ = line.z
        // Mostly walking toward you, so the street is busy where you are.
        val toward = if (t < along) 1f else -1f
        val sign = if (Random.nextFloat() < 0.7f) toward else -toward
        npc.dirX = line.dx * sign
        npc.dirZ = line.dz * sign
        npc.latTarget = (Random.nextFloat() * 2f - 1f) * 1.1f
        npc.polite = Random.nextFloat() < 0.5f - 0.45f * level.toughness
        npc.careless = !npc.polite && Random.nextFloat() < 0.3f + 0.45f * level.toughness
        npc.x = x
        npc.z = z
        npc.speed = level.walkSpeed * pace * kind.speed * if (kind == Kind.COMMUTER) 0.8f + Random.nextFloat() * 0.5f else 1f
        npc.style = if (kind == Kind.INFLUENCER) Style.TOURIST else if (kind != Kind.COMMUTER) Style.WALKER else when (Random.nextInt(10)) {
            in 0..3 -> Style.PHONE
            4, 5 -> Style.JOGGER
            6, 7 -> Style.TOURIST
            else -> Style.WALKER
        }
        if (npc.style == Style.JOGGER) npc.speed *= 2.2f
        npc.onPhone = npc.style == Style.PHONE
        npc.colorIndex = Random.nextInt(PALETTE_SIZE)
        npc.hatIndex = Random.nextInt(HAT_COUNT)
        npc.yaw = baseYaw(npc)
        return npc
    }

    /** How far you are from a pavement line (sideways), or far away if beyond its ends. */
    private fun lineDistance(l: CityMap.Line): Float {
        val along = (playerX - l.x) * l.dx + (playerZ - l.z) * l.dz
        if (along < 0f || along > l.length) return 99f
        return abs((playerX - l.x) * -l.dz + (playerZ - l.z) * l.dx)
    }

    private fun updateNpcs(dt: Float, input: PlayerInput) {
        for (npc in npcs) {
            if (!npc.alive || npc.held) continue
            npc.clashCooldown -= dt
            if (npc.thrown) updateThrown(npc)
            // Knockback from a shove slides them, whatever they were doing.
            npc.x += npc.vx * dt
            npc.z += npc.vz * dt
            if (!npc.airborne) {
                val damp = exp(-4f * dt)
                npc.vx *= damp
                npc.vz *= damp
            }
            if (!updateMishap(npc, dt)) when (npc.role) {
                Role.PASSERBY -> updatePasserby(npc, dt, input)
                Role.STORMING_OFF -> updateStormingOff(npc, dt)
                Role.FOLLOWER -> updateFollower(npc, dt, input)
                Role.ADMIRER -> updateAdmirer(npc, dt)
                Role.OFFENDED -> updateOffended(npc, dt)
                Role.CHASING -> updateChaser(npc, dt)
                Role.BRAWL -> endBrawl(npc)
                Role.TIRED -> {
                    npc.timer += dt
                    facePlayer(npc)
                    if (npc.timer > if (npc.kind == Kind.GRANDMA) 6f else 3f) leaveGrumpy(npc)
                }
                Role.LEAVING -> {
                    // Dad lives here: once forgiven he goes back to shuffling about.
                    if (npc.kind == Kind.DAD) {
                        npc.timer += dt
                        if (npc.timer > 2.5f) {
                            npc.role = Role.PASSERBY
                            npc.pause = 1f
                        }
                    }
                    walkAwayFromPlayer(npc, 1.4f, dt)
                    if (distToPlayer(npc) > 18f) npc.alive = false
                }
            }
            // Nobody walks through buildings or out of town.
            val width = (npc.kind.radius * 0.7f).coerceIn(0.3f, 0.7f)
            var (bx, bz) = CityMap.pushOut(npc.x, npc.z, width, props = npc.airY < 1f)
            if (!npc.airborne) {
                for (c in Obstacles.chairs) {
                    val d = sqrt(sq(bx - c.x) + sq(bz - c.z))
                    val min = width + 0.25f
                    if (d >= min || d < 1e-3f) continue
                    bx = c.x + (bx - c.x) / d * min
                    bz = c.z + (bz - c.z) / d * min
                }
                // Carts and stretchers stick out in front: keep that end out of things too.
                if (npc.kind == Kind.CART || npc.kind == Kind.STRETCHER) {
                    val fx = kotlin.math.sin(npc.yaw) * 0.9f
                    val fz = kotlin.math.cos(npc.yaw) * 0.9f
                    val (nx, nz) = CityMap.pushOut(bx + fx, bz + fz, 0.35f)
                    bx += nx - (bx + fx)
                    bz += nz - (bz + fz)
                }
            }
            var (px, pz) = if (npc.airborne) bx to bz else Traffic.pushOut(bx, bz, width)
            val (sx, sz) = Stores.keepOut(px, pz, width)
            val atShop = sx != px || sz != pz
            px = sx
            pz = sz
            if (npc.role == Role.PASSERBY) {
                stepAround(npc, px - npc.x, pz - npc.z)
                // A parked bonnet is too long to step round: give up and go back the other way.
                npc.blocked = if (px != bx || pz != bz || atShop) npc.blocked + dt else (npc.blocked - dt).coerceAtLeast(0f)
                if (npc.blocked > 1f) {
                    npc.blocked = 0f
                    npc.dirX = -npc.dirX
                    npc.dirZ = -npc.dirZ
                    npc.latTarget = -npc.latTarget
                }
            }
            val hitCar = px != bx || pz != bz
            npc.x = px
            npc.z = pz
            if (npc.role == Role.CHASING && hitCar && npc.timer > 1f) blameThing(npc, "a parked car", 150)
        }
        separate()
    }

    private fun updatePasserby(npc: Npc, dt: Float, input: PlayerInput) {
        if (npc.kind == Kind.DAD) return updateDad(npc, dt)
        val d = distToPlayer(npc)
        // Anyone who has gone past and is well behind you is recycled to the front.
        val behind = (npc.x - playerX) * headingX + (npc.z - playerZ) * headingZ < -9f
        if (d > DESPAWN_DISTANCE || (behind && phase == Phase.PLAYING)) {
            npc.alive = false
            return
        }
        // Sideways on their pavement: perpendicular to the way they walk.
        val sideX = -npc.dirZ
        val sideZ = npc.dirX
        val lat = (npc.x - npc.baseX) * sideX + (npc.z - npc.baseZ) * sideZ
        val playerLat = (playerX - npc.baseX) * sideX + (playerZ - npc.baseZ) * sideZ
        val playerAhead = (playerX - npc.x) * npc.dirX + (playerZ - npc.z) * npc.dirZ
        var speed = npc.speed
        habits(npc, dt, d)
        if (npc.style == Style.TOURIST) {
            if (npc.photo > 0f) {
                npc.photo -= dt
                npc.ease = 0f
                // Framing the shot: they step backwards without looking.
                if (npc.photo < 0.8f) {
                    npc.x -= npc.dirX * 0.9f * dt
                    npc.z -= npc.dirZ * 0.9f * dt
                }
                if (phase == Phase.PLAYING && d < BODY_RADIUS) bump(npc)
                return
            }
            npc.photoIn -= dt
            if (npc.photoIn <= 0f) {
                npc.photoIn = 4f + Random.nextFloat() * 4f
                npc.photo = 2.2f
                emit(Sound.SHUTTER, npc)
                return
            }
        }
        if (npc.kind == Kind.GRANDMA && !npc.turned && d < 3.6f && playerAhead > 0f) {
            // The tell: she stops and looks around... then darts into your path.
            npc.pause += dt
            npc.yaw = baseYaw(npc) + 0.6f * kotlin.math.sin(npc.pause * 14f)
            npc.ease = 0.3f
            if (npc.pause < 0.7f) return
            npc.turned = true
            npc.latTarget = playerLat
            npc.speed = 1.0f
            speed = 1.0f
        }
        // People paying attention step aside when you're in their way. Phone zombies and Grandma don't.
        val close = playerAhead > 0f && playerAhead < 3f
        if (npc.polite && !npc.onPhone && (npc.kind == Kind.COMMUTER || npc.kind == Kind.SKATER) && close && abs(playerLat - lat) < 0.8f) {
            npc.latTarget = playerLat + if (lat >= playerLat) 1.1f else -1.1f
        }
        // The careless ones drift into your line as they get near, then commit: step aside late.
        if (npc.careless && playerAhead > 2.5f && playerAhead < 7f && abs(playerLat - lat) < 3f) npc.latTarget = playerLat
        // People looking where they're going steer round things before they reach them.
        if (!npc.careless && !npc.onPhone && !npc.turned && npc.kind != Kind.BAND) lookAhead(npc, lat)
        npc.ease = (npc.ease + dt * 1.5f).coerceAtMost(1f)
        speed *= npc.ease
        // Drift toward their sideways target (Grandma's is wherever you were standing).
        val dl = npc.latTarget - lat
        val rate = if (npc.turned) 2.4f else if (npc.careless) 0.5f + 0.7f * level.toughness else if (close && npc.polite) 1.2f else 0.4f
        val step = sign(dl) * minOf(abs(dl), rate * dt)
        npc.x += npc.dirX * speed * dt + sideX * step
        npc.z += npc.dirZ * speed * dt + sideZ * step
        npc.yaw = baseYaw(npc)
        if (!npc.turned && npc.kind != Kind.BAND && Random.nextFloat() < dt * 0.15f) npc.latTarget = (Random.nextFloat() * 2f - 1f) * 1.1f

        if (phase != Phase.PLAYING) return
        // Mid-dash you barge through: they spin out of the way. A mascot is too big to shift.
        if (dashing && d < reach(npc) + 0.2f && npc.kind != Kind.DAD && npc.kind != Kind.MASCOT) {
            val away = d.coerceAtLeast(0.1f)
            fling(npc, (npc.x - playerX) / away * 4f, (npc.z - playerZ) / away * 4f, 3f)
            score += 20
            emit(Sound.BOING, npc)
            quip("WHOOSH! Coming through!")
            return
        }
        // A raised palm holds people off: they stop short instead of walking into you.
        if (palmFaces(npc.x, npc.z, 1.6f)) {
            npc.vx = (npc.x - playerX) / d.coerceAtLeast(0.1f) * 2f
            npc.vz = (npc.z - playerZ) / d.coerceAtLeast(0.1f) * 2f
            npc.closest = 99f
            return
        }
        if (d < reach(npc) || (npc.kind == Kind.CART && !input.airborne && cartDistance(npc) < CART_REACH) ||
            (npc.kind == Kind.DOG && !input.airborne && leashDistance(npc) < 0.3f)
        ) {
            bump(npc)
            return
        }
        // Near miss: they came very close and are now moving away.
        if (d < npc.closest) npc.closest = d
        if (npc.closest < reach(npc) + NEAR_MISS && d > reach(npc) + 0.4f) {
            npc.closest = 99f
            score += 50
            emit(Sound.NEAR_MISS, npc)
            say("${Lines.nearMiss.random()}  +50")
        }
    }

    private fun lookAhead(npc: Npc, lat: Float) {
        val sideX = -npc.dirZ
        val sideZ = npc.dirX
        val ax = npc.x + npc.dirX * 1.1f
        val az = npc.z + npc.dirZ * 1.1f
        val (ox, oz) = Obstacles.pushOut(ax, az, 0.35f)
        val pushed = (ox - ax) * sideX + (oz - az) * sideZ
        if (sq(ox - ax) + sq(oz - az) > 1e-4f) {
            npc.latTarget = (lat + (if (pushed >= 0f) 0.9f else -0.9f)).coerceIn(-1.1f, 1.1f)
            return
        }
        for (other in npcs) {
            if (other === npc || !other.alive || other.airborne) continue
            val ahead = (other.x - npc.x) * npc.dirX + (other.z - npc.z) * npc.dirZ
            val off = (other.x - npc.x) * sideX + (other.z - npc.z) * sideZ
            if (ahead < 0.2f || ahead > 1.6f || abs(off) > 0.7f) continue
            // Dead ahead: both keep to their own right.
            npc.latTarget = (lat + if (off > 0.15f) -0.8f else 0.8f).coerceIn(-1.1f, 1.1f)
            return
        }
    }

    /** How close counts as a bump: their width plus yours (long loads and spread balloons are wider). */
    private fun reach(npc: Npc): Float {
        val balloons = if (level.item == Item.BALLOONS && sneaking) 0.3f else 0f
        val spinning = if (npc.kind == Kind.MASCOT && npc.photo > 0f) 0.3f else 0f
        return npc.kind.radius + level.item.width + balloons + spinning
    }

    /** The little things each kind does while walking: zigzags, noises, spins. */
    private fun habits(npc: Npc, dt: Float, distance: Float) {
        npc.habit -= dt
        if (npc.kind == Kind.MASCOT && npc.photo > 0f) npc.photo -= dt
        if (npc.habit > 0f) return
        npc.habit = 2.5f + Random.nextFloat() * 2f
        val near = distance < 10f
        when (npc.kind) {
            Kind.KID -> {
                npc.habit = 0.9f
                npc.latTarget = if (npc.latTarget > 0f) -1.1f else 1.1f
            }
            Kind.DOG -> if (near) emit(Sound.BARK, npc)
            Kind.SKATER -> if (near) {
                emit(Sound.RANT, npc)
                if (phase == Phase.PLAYING) quip("\"COMING THROUGH!\"")
            }
            Kind.SLEEPWALKER -> {
                npc.latTarget = (Random.nextFloat() * 2f - 1f) * 1.1f
                if (near) emit(Sound.SNORE, npc)
            }
            Kind.STRETCHER -> if (near) emit(Sound.SIREN, npc)
            Kind.BAND -> if (near && npc.place == 0) emit(Sound.DRUM, npc)
            Kind.MASCOT -> if (near) {
                emit(Sound.HONK, npc)
                npc.photo = 1.8f
                if (phase == Phase.PLAYING) say("HONK! The mascot is about to SPIN. Give it room!")
            }
            else -> {}
        }
    }

    /** How far you are from the leash between a walker and their dog, stretched out to one side. */
    private fun leashDistance(npc: Npc): Float {
        val fx = kotlin.math.sin(npc.yaw)
        val fz = kotlin.math.cos(npc.yaw)
        // The dog trots ahead and to their right.
        val ex = fx * 0.8f - fz * 1.1f
        val ez = fz * 0.8f + fx * 1.1f
        val t = (((playerX - npc.x) * ex + (playerZ - npc.z) * ez) / (ex * ex + ez * ez)).coerceIn(0.2f, 1f)
        return sqrt(sq(playerX - npc.x - ex * t) + sq(playerZ - npc.z - ez * t))
    }

    private fun baseYaw(npc: Npc) = kotlin.math.atan2(npc.dirX, npc.dirZ)

    private fun updateStormingOff(npc: Npc, dt: Float) {
        npc.timer += dt
        if (npc.timer > 0.6f) walkAwayFromPlayer(npc, 1.6f, dt)
        if (npc.timer < RETURN_DELAY || phase != Phase.PLAYING) return
        // Back for revenge.
        val taken = npcs.filter { it.alive && it.role == Role.FOLLOWER }.map { it.slot }
        val slot = SLOTS.indices.firstOrNull { it !in taken } ?: return
        npc.role = Role.FOLLOWER
        npc.act = Act.ARRIVE
        npc.slot = slot
        npc.side = sign(SLOTS[slot].first)
        npc.timer = 0f
        emit(Sound.RETURN, npc)
        say(npc.kind.comesBack)
    }

    private fun walkAwayFromPlayer(npc: Npc, speed: Float, dt: Float) {
        val dx = npc.x - playerX
        val dz = npc.z - playerZ
        val d = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f)
        npc.x += dx / d * speed * dt
        npc.z += dz / d * speed * dt
        npc.yaw = atan2(dx, dz)
    }

    /** A spot beside you, turned with your (smoothed) heading. */
    private fun besideYou(sideways: Float, ahead: Float): Pair<Float, Float> {
        val rx = -headingZ
        val rz = headingX
        return (playerX + rx * sideways + headingX * ahead) to (playerZ + rz * sideways + headingZ * ahead)
    }

    private fun updateFollower(npc: Npc, dt: Float, input: PlayerInput) {
        val (slotX, slotZ) = SLOTS[npc.slot].let { besideYou(it.first, it.second) }
        val catchUp = if (distToPlayer(npc) > 6f) 4f else 2.4f
        npc.timer += dt
        val attack = npc.kind.attack
        when (npc.act) {
            Act.ARRIVE -> if (approach(npc, slotX, slotZ, catchUp, dt)) setAct(npc, Act.WAIT)
            Act.WAIT -> approach(npc, slotX, slotZ, catchUp, dt)
            Act.WARN -> {
                val (tx, tz) = when (attack) {
                    Attack.BAG, Attack.POLE, Attack.CYMBAL -> besideYou(npc.side * 0.8f, 0.6f)
                    Attack.RAM -> besideYou(npc.side * 2.6f, 0.4f)
                    Attack.BLOCK -> besideYou(0f, 1.2f)
                    Attack.HUG -> besideYou(npc.side * 1.2f, 2.2f)
                    else -> besideYou(npc.side * 1.0f, 0.9f)
                }
                approach(npc, tx, tz, 2.5f, dt)
                if (npc.timer >= WARN_SECONDS) begin(npc)
            }
            Act.ATTACK -> attack(npc, dt, input)
            Act.CALM -> {
                approach(npc, slotX, slotZ, catchUp, dt)
                if (npc.timer >= CALM_SECONDS) {
                    setAct(npc, Act.WAIT)
                    if (phase == Phase.PLAYING) say(Lines.missedWindow.random())
                }
            }
        }
        if (!(attack == Attack.RAM && npc.act == Act.ATTACK)) facePlayer(npc)
    }

    /** The warning is over: here it comes. */
    private fun begin(npc: Npc) {
        setAct(npc, Act.ATTACK)
        npc.rammed = false
        when (npc.kind.attack) {
            Attack.RAM -> {
                // Lock the charge at where you are now; moving (or jumping) after this dodges it.
                val dx = playerX - npc.x
                val dz = playerZ - npc.z
                val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f)
                npc.ramX = dx / len
                npc.ramZ = dz / len
                npc.yaw = atan2(npc.ramX, npc.ramZ)
                emit(if (npc.kind == Kind.CART) Sound.SQUEAK else Sound.RANT, npc)
                say("CHARGE! MOVE!")
            }
            Attack.BAG, Attack.POLE -> {
                emit(Sound.WHOOSH, npc)
                say("WHOOSH!")
            }
            Attack.MUM -> {
                over(npc)
                val mum = npcs.first { it.kind == Kind.MUM }
                if (!mum.alive) {
                    ready(mum)
                    val (x, z) = besideYou(-npc.side * 3.5f, 2f)
                    mum.x = x
                    mum.z = z
                    mum.role = Role.FOLLOWER
                    mum.slot = 2
                    begin(mum)
                }
            }
            Attack.SHAKE -> {
                shakeHeld = SHAKE_SECONDS
                emit(Sound.RANT, npc)
                say("\"HOLD THIS.\" Both hands full for ten seconds!")
            }
            Attack.CYMBAL -> emit(Sound.DRUM, npc)
            Attack.LUNGE -> {
                emit(Sound.BARK, npc)
                say("BISCUIT, NO!")
            }
            Attack.RANT, Attack.ARM, Attack.RING -> {
                emit(if (npc.kind.attack == Attack.ARM) Sound.SNORE else Sound.RANT, npc)
                if (npc.kind.attack == Attack.RANT) say(Lines.rant.random())
            }
            else -> emit(Sound.RANT, npc)
        }
    }

    private fun attack(npc: Npc, dt: Float, input: PlayerInput) {
        when (npc.kind.attack) {
            Attack.RAM -> {
                if (!npc.rammed && palmFaces(npc.x, npc.z, 2.2f)) {
                    blocked(npc, "Stopped dead at your palm.")
                    return
                }
                npc.x += npc.ramX * RAM_SPEED * dt
                npc.z += npc.ramZ * RAM_SPEED * dt
                if (!npc.rammed && !input.airborne && distToPlayer(npc) < 0.5f + CART_REACH && (npc.kind != Kind.CART || cartDistance(npc) < CART_REACH)) {
                    npc.rammed = true
                    hit(npc, level.item.bumpCost, "CRASH! \"Coming through!\"")
                }
                if (npc.timer >= RAM_SECONDS) {
                    if (!npc.rammed) dodged(npc)
                    over(npc)
                }
            }
            Attack.BAG, Attack.POLE -> {
                val (tx, tz) = besideYou(npc.side * 0.8f, 0.6f)
                approach(npc, tx, tz, 2.5f, dt)
                val before = npc.swing
                npc.swing = (npc.timer / SWING_SECONDS).coerceAtMost(1f)
                // It crosses your head halfway through the swing.
                if (before < 0.5f && npc.swing >= 0.5f) swingReachesHead(npc, input)
                if (npc.swing >= 1f) {
                    npc.swing = 0f
                    over(npc)
                }
            }
            Attack.CYMBAL -> if (npc.timer >= 0.9f) {
                emit(Sound.CYMBAL, npc)
                if (movedSince(npc) > 0.25f || standingHeight - input.headHeight >= DUCK_DROP) dodged(npc)
                else hit(npc, level.item.bumpCost, "CRAAASH! Your ears are ringing.")
                over(npc)
            }
            Attack.LUNGE -> if (npc.timer >= 0.8f) {
                if (palmFaces(npc.x, npc.z, 4f)) blocked(npc, "Biscuit SITS. Good dog.")
                else {
                    if (movedSince(npc) > 0.45f) dodged(npc) else hit(npc, level.item.bumpCost, "Biscuit jumped at your ${level.item.label.lowercase()}!")
                    over(npc)
                }
            }
            Attack.HUG -> {
                if (palmFaces(npc.x, npc.z, 2.5f)) {
                    blocked(npc, "The mascot respects your boundaries.")
                    return
                }
                approach(npc, playerX, playerZ, 0.85f, dt)
                if (distToPlayer(npc) < npc.kind.radius + 0.15f) {
                    hit(npc, level.item.bumpCost, "HUGGED. So soft. So much damage.")
                    over(npc)
                } else if (npc.timer >= TRICK_SECONDS) {
                    dodged(npc)
                    over(npc)
                }
            }
            Attack.CIRCLE -> {
                val a = npc.timer * 3.2f
                approach(npc, npc.markX + kotlin.math.sin(a) * 1.3f, npc.markZ + kotlin.math.cos(a) * 1.3f, 6f, dt)
                if (!npc.rammed && npc.timer > 0.8f && movedSince(npc) > 0.6f) {
                    npc.rammed = true
                    hit(npc, level.item.bumpCost, "You stepped into the skater's orbit!")
                }
                if (npc.timer >= TRICK_SECONDS) {
                    if (!npc.rammed) dodged(npc)
                    over(npc)
                }
            }
            Attack.BLOCK -> {
                // Mirrors you: always square in front of where you're heading.
                val (tx, tz) = besideYou(0f, 1.0f)
                approach(npc, tx, tz, 3.5f, dt)
                if (npc.timer >= TRICK_SECONDS) over(npc)
            }
            else -> {
                val (tx, tz) = besideYou(npc.side * 1.0f, 0.9f)
                approach(npc, tx, tz, 2.5f, dt)
                if (npc.timer >= if (npc.kind.attack == Attack.SHAKE) 1.5f else if (npc.kind.attack == Attack.RANT) RANT_SECONDS else TRICK_SECONDS) over(npc)
            }
        }
    }

    private fun movedSince(npc: Npc) = sqrt(sq(playerX - npc.markX) + sq(playerZ - npc.markZ))

    private fun over(npc: Npc) {
        // Mum only visits once.
        if (npc.kind == Kind.MUM) {
            npc.role = Role.LEAVING
            npc.timer = 0f
            return
        }
        if (level.blame) {
            // Move done: the chase is back on.
            npc.role = Role.CHASING
            npc.timer = npc.chased
            npc.photo = MOVE_COOLDOWN
            npc.swing = 0f
            return
        }
        setAct(npc, Act.CALM)
        calmLine(npc)
    }

    private fun dodged(npc: Npc) {
        if (phase != Phase.PLAYING) return
        score += 50
        emit(Sound.DUCKED, npc)
    }

    private fun blocked(npc: Npc, line: String) {
        score += 50
        emit(Sound.DUCKED, npc)
        over(npc)
        say(if (level.blame) line else "$line Now look and BOW!")
    }

    private fun hit(npc: Npc, cost: Int, line: String) {
        if (phase != Phase.PLAYING) return
        if (carrying) splash(cost.toFloat())
        emit(Sound.THWACK, npc)
        say(line)
        if (carrying && boba <= 0f) lose(emptied("Ambushed by the ${npc.kind.label}."))
    }

    private fun calmLine(npc: Npc) {
        if (phase != Phase.PLAYING) return
        // Don't wipe out the line about what just hit you.
        say(if (clock - lastQuipTime < 0.1f) "$message Now BOW!" else "${npc.kind.label} is out of steam. Look and BOW!")
    }

    // ---------- Pass the blame ----------

    /** A quick dip of the head (B on PC) the moment after a bump. */
    private fun updateSorry(input: PlayerInput) {
        val dipping = standingHeight - input.headHeight > SORRY_DROP
        val started = dipping && !wasDipping
        wasDipping = dipping
        if (!dipping && bowStart < 0f) sorryDip = false
        if (!started || phase != Phase.PLAYING) return
        val waiting = npcs.filter { it.alive && !it.held && !it.thrown && it.role == Role.OFFENDED }
        if (waiting.isEmpty()) return
        sorryDip = true
        for (npc in waiting) {
            leaveGrumpy(npc)
            apologies++
            score += 50
            emit(Sound.FORGIVEN, npc)
        }
        say("\"SORRY!\"  \"...Hmph. Fine.\"  +50")
    }

    private fun leaveGrumpy(npc: Npc) {
        npc.role = Role.LEAVING
        npc.grumpy = true
        npc.timer = 0f
    }

    private fun updateOffended(npc: Npc, dt: Float) {
        npc.timer += dt
        facePlayer(npc)
        if (npc.timer < SORRY_SECONDS) return
        if (phase != Phase.PLAYING) return leaveGrumpy(npc)
        if (grudges >= MAX_GRUDGES) {
            lose("PUBLIC ENEMY! Four chasers is three too many.")
            return
        }
        npc.role = Role.CHASING
        npc.timer = 0f
        npc.habit = 2f
        npc.photo = 2f // seconds to their next swat
        emit(Sound.RETURN, npc)
        say("\"Not even SORRY?!\" Lead them into someone else!")
    }

    /** They come straight at you and don't look where they're going. That's your way out. */
    private fun updateChaser(npc: Npc, dt: Float) {
        npc.timer += dt
        val d = distToPlayer(npc)
        if (d > 0.8f) approach(npc, playerX, playerZ, if (d > 7f) 2.4f else CHASE_SPEED * pace, dt)
        facePlayer(npc)
        if (phase != Phase.PLAYING) return
        npc.habit -= dt
        if (npc.habit <= 0f) {
            npc.habit = 2.5f + Random.nextFloat() * 2f
            emit(Sound.RANT, npc)
        }
        npc.photo -= dt
        // Characters with a signature move use it when they catch you; the rest just swat.
        val hasMove = npc.kind != Kind.DAD && npc.kind.attack != Attack.RANT
        if (hasMove && npc.photo <= 0f && d < MOVE_RANGE && !indoors() && npcs.none { it.alive && it.role == Role.FOLLOWER }) return startMove(npc)
        if (!hasMove && !dashing && npc.photo <= 0f && d < 1f && !indoors()) {
            npc.photo = 3f
            if (carrying) splash(SWAT_COST.toFloat())
            emit(Sound.THWACK, npc)
            say("SWAT! Get them off your back!")
            if (carrying && boba <= 0f) return lose(emptied("Chased to the last drop."))
        }
        if (npc.timer > CHASE_GIVE_UP) {
            leaveGrumpy(npc)
            say("\"You're not worth it.\" They give up.")
            return
        }
        if (npc.timer < 1f) return // a moment to react before anything can save you
        val victim = npcs.firstOrNull {
            it !== npc && it.alive && !it.airborne && it.kind != Kind.DAD && (it.role == Role.PASSERBY || it.role == Role.CHASING) &&
                sq(it.x - npc.x) + sq(it.z - npc.z) < 0.8f * 0.8f
        }
        if (victim != null) return blamePerson(npc, victim)
        // Grandma can't pass a seat.
        if (npc.kind == Kind.GRANDMA && seatNear(npc.x, npc.z)) {
            npc.role = Role.TIRED
            npc.timer = 0f
            score += 150
            emit(Sound.FORGIVEN, npc)
            say("Grandma spots a seat and SITS. +150  Bow for a bonus.")
            return
        }
        val (ox, oz) = Obstacles.pushOut(npc.x, npc.z, 0.35f)
        if (sq(ox - npc.x) + sq(oz - npc.z) > 0.0004f) blameThing(npc, "the street furniture", 50)
    }

    /** Inside a shop: nobody can get at you. */
    private fun indoors() = Stores.at(playerX, playerZ) != null

    private fun startMove(npc: Npc) {
        npc.chased = npc.timer
        npc.role = Role.FOLLOWER
        npc.slot = 0
        npc.side = if (Random.nextBoolean()) 1f else -1f
        npc.markX = playerX
        npc.markZ = playerZ
        setAct(npc, Act.WARN)
        emit(Sound.WARN, npc)
        say(npc.kind.warn)
    }

    private fun seatNear(x: Float, z: Float) = CityMap.benches.any { sq(it.first - x) + sq(it.second - z) < 1.8f * 1.8f } ||
        Obstacles.chairs.any { sq(it.x - x) + sq(it.z - z) < 1.2f * 1.2f }

    private fun brawl(npc: Npc, facing: Npc, chain: Int) {
        npc.wasChasing = npc.role == Role.CHASING
        npc.role = Role.BRAWL
        npc.chain = chain
        npc.timer = 0f
        argueWith(npc, facing, BRAWL_SECONDS)
    }

    private fun blamePerson(chaser: Npc, victim: Npc) {
        brawl(victim, chaser, 2)
        brawl(chaser, victim, 2)
        score += 150
        emit(Sound.BOING, chaser)
        emit(Sound.RANT, victim)
        say("\"YOU bumped me!\" They blame each other. +150")
    }

    private fun blameThing(npc: Npc, what: String, points: Int) {
        npc.wasChasing = true
        npc.role = Role.BRAWL
        npc.chain = 1
        npc.argueYaw = npc.yaw + 3.14f
        npc.argue = 2.5f
        npc.boing = 1f
        score += points
        emit(Sound.RANT, npc)
        say("They're shouting at $what now. +$points")
    }

    /** Anyone who wanders into an argument joins it: the chain pays more each time. */
    private fun updateBrawls() {
        if (!level.blame || phase != Phase.PLAYING) return
        for (one in npcs) {
            if (!one.alive || one.role != Role.BRAWL || one.argue <= 0f || one.chain < 2 || one.chain >= MAX_CHAIN) continue
            val next = npcs.firstOrNull {
                it.alive && !it.airborne && it.dazed <= 0f && it.kind != Kind.DAD && it.role == Role.PASSERBY &&
                    sq(it.x - one.x) + sq(it.z - one.z) < 1.3f * 1.3f
            } ?: continue
            val chain = npcs.filter { it.alive && it.role == Role.BRAWL }.maxOf { it.chain } + 1
            brawl(next, one, chain)
            for (other in npcs) if (other.alive && other.role == Role.BRAWL) other.chain = chain
            score += 100 * (chain - 1)
            emit(Sound.BOING, next)
            say("x$chain STREET BRAWL!  +${100 * (chain - 1)}")
            return
        }
    }

    /** The argument is over (they've stopped shouting). Your old chaser is worn out. */
    private fun endBrawl(npc: Npc) {
        if (!npc.wasChasing) return leaveGrumpy(npc)
        npc.role = Role.TIRED
        npc.timer = 0f
    }

    private fun updateAdmirer(npc: Npc, dt: Float) {
        npc.timer += dt
        val (tx, tz) = besideYou(npc.side * 1.0f, 1.8f)
        approach(npc, tx, tz, 2.4f, dt)
        facePlayer(npc)
        if (npc.timer >= ADMIRE_SECONDS) {
            npc.role = Role.LEAVING
            if (phase == Phase.PLAYING) say(Lines.admirerLeaves.random())
        }
    }

    /** One follower at a time gets to interrupt you. */
    private fun updateScheduler(dt: Float) {
        val busy = npcs.any { it.alive && it.role == Role.FOLLOWER && (it.act == Act.WARN || it.act == Act.ATTACK) }
        if (busy) return
        actGap -= dt
        if (actGap > 0f) return
        val ready = npcs.filter { it.alive && !it.airborne && it.dazed <= 0f && it.role == Role.FOLLOWER && it.act == Act.WAIT && it.timer > 1.5f }
        val next = ready.maxByOrNull { it.timer } ?: return
        if (next.kind == Kind.DAD) {
            // No attack: the tutorial follower just wants to hear it.
            setAct(next, Act.CALM)
            actGap = 2f
            say("Dad: \"I'm waiting for an apology.\" Look at him and BOW.")
            return
        }
        setAct(next, Act.WARN)
        next.markX = playerX
        next.markZ = playerZ
        emit(Sound.WARN, next)
        actGap = 2.5f + Random.nextFloat() * 1.5f
        say(next.kind.warn)
    }

    private fun setAct(npc: Npc, act: Act) {
        npc.act = act
        npc.timer = 0f
    }

    /** Moves toward a spot; true when there. */
    /** Something in the way (a tree, a table): aim to pass beside it instead of walking into it forever. */
    private fun stepAround(npc: Npc, pushX: Float, pushZ: Float) {
        if (pushX * pushX + pushZ * pushZ < 1e-7f) return
        val sideX = -npc.dirZ
        val sideZ = npc.dirX
        val lat = (npc.x - npc.baseX) * sideX + (npc.z - npc.baseZ) * sideZ
        val pushed = pushX * sideX + pushZ * sideZ
        // Dead-centre hits have no sideways push, so head back toward the middle of the pavement.
        val way = if (abs(pushed) > 1e-4f) sign(pushed) else if (lat > 0f) -1f else 1f
        npc.latTarget = (lat + way * 0.9f).coerceIn(-1.1f, 1.1f)
    }

    private fun approach(npc: Npc, tx: Float, tz: Float, speed: Float, dt: Float): Boolean {
        val dx = tx - npc.x
        val dz = tz - npc.z
        val d = sqrt(dx * dx + dz * dz)
        if (d < 0.05f) return true
        val step = minOf(d, speed * dt)
        npc.x += dx / d * step
        npc.z += dz / d * step
        return false
    }

    private fun facePlayer(npc: Npc) {
        npc.yaw = atan2(playerX - npc.x, playerZ - npc.z)
    }

    /** People don't walk through each other. */
    private fun separate() {
        for (i in npcs.indices) {
            val a = npcs[i]
            if (!a.alive) continue
            for (j in i + 1 until npcs.size) {
                val b = npcs[j]
                if (!b.alive) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d2 = dx * dx + dz * dz
                val big = if (a.kind == Kind.MASCOT) a else if (b.kind == Kind.MASCOT) b else null
                if (big != null && d2 < 1.6f * 1.6f && d2 > 1e-6f && !a.airborne && !b.airborne) {
                    val small = if (big === a) b else a
                    if (small.kind != Kind.MASCOT && small.kind != Kind.DAD && small.role == Role.PASSERBY) {
                        val d = sqrt(d2)
                        fling(small, (small.x - big.x) / d * 4f, (small.z - big.z) / d * 4f, 4f)
                        continue
                    }
                }
                val apart = ((a.kind.radius + b.kind.radius) * 0.67f).coerceAtLeast(0.6f)
                if (d2 > apart * apart || d2 < 1e-6f || a.airborne || b.airborne) continue
                val d = sqrt(d2)
                val strangers = a.role == Role.PASSERBY && b.role == Role.PASSERBY && a.kind != Kind.DAD && b.kind != Kind.DAD
                if (strangers && a.clashCooldown <= 0f && b.clashCooldown <= 0f && a.dazed <= 0f && b.dazed <= 0f) clash(a, b, dx / d, dz / d)
                val push = (apart - d) * 0.5f
                a.x -= dx / d * push
                a.z -= dz / d * push
                b.x += dx / d * push
                b.z += dz / d * push
            }
        }
    }

    private fun distToPlayer(npc: Npc) = sqrt(sq(npc.x - playerX) + sq(npc.z - playerZ))

    private fun sq(v: Float) = v * v

    private fun emptied(tail: String) = "${level.item.gone} $tail"

    /** How far you are from the basket of this person's cart. */
    private fun cartDistance(npc: Npc): Float {
        val fx = kotlin.math.sin(npc.yaw)
        val fz = kotlin.math.cos(npc.yaw)
        val along = ((playerX - npc.x) * fx + (playerZ - npc.z) * fz).coerceIn(0.5f, 1.4f)
        return sqrt(sq(playerX - npc.x - fx * along) + sq(playerZ - npc.z - fz * along))
    }

    /** Café chairs skid when you walk into them, and it costs you a little. */
    private fun updateChairs(dt: Float) {
        for (c in Obstacles.chairs) {
            c.cooldown -= dt
            val dx = c.x - playerX
            val dz = c.z - playerZ
            val d2 = dx * dx + dz * dz
            if (phase == Phase.PLAYING && !dashing && d2 < CHAIR_REACH * CHAIR_REACH) {
                val d = sqrt(d2).coerceAtLeast(1e-3f)
                c.vx = dx / d * 2.4f
                c.vz = dz / d * 2.4f
                c.spin = (Random.nextFloat() - 0.5f) * 8f
                if (c.cooldown <= 0f) {
                    c.cooldown = 2.5f
                    emit(Sound.CLATTER)
                    if (carrying) splash(CHAIR_COST.toFloat())
                    say("CLATTER! " + Lines.chair.random() + if (carrying) "  -$CHAIR_COST" else "")
                    if (carrying && boba <= 0f) lose(emptied("Defeated by a chair."))
                }
            }
            if (abs(c.vx) + abs(c.vz) < 0.05f) continue
            val (x, z) = CityMap.pushOut(c.x + c.vx * dt, c.z + c.vz * dt, 0.2f)
            c.x = x
            c.z = z
            c.yaw += c.spin * dt
            val damp = exp(-4f * dt)
            c.vx *= damp
            c.vz *= damp
            c.spin *= damp
        }
    }

    // ---------- Bumps, handbags ----------

    private fun bump(npc: Npc) {
        // Shove them away from you: they stumble.
        val dx = npc.x - playerX
        val dz = npc.z - playerZ
        val d = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f)
        npc.vx = dx / d * 2.6f
        npc.vz = dz / d * 2.6f
        npc.boing = 1f
        if (wrapped) {
            wrapped = false
            fling(npc, npc.vx, npc.vz, 3f)
            emit(Sound.BOING, npc)
            say("POP! The bubble wrap took that one.")
            return
        }
        bumps++
        if (carrying) splash(level.item.bumpCost.toFloat())
        emit(Sound.BOING, npc)
        if (grudges >= MAX_GRUDGES) {
            npc.role = Role.STORMING_OFF
            npc.timer = 0f // won't come back: followers only return while playing
            lose("PUBLIC ENEMY! Four grudges is three too many.")
            return
        }
        npc.role = if (level.blame) Role.OFFENDED else Role.STORMING_OFF
        npc.timer = 0f
        say("BOING! " + npc.kind.bumps.random() + if (level.blame) "  SAY SORRY!" else "")
        if (carrying && boba <= 0f) lose(emptied("Everyone is looking at you."))
    }

    private fun splash(amount: Float) {
        emit(Sound.SPLASH)
        boba = (boba - amount).coerceAtLeast(0f)
        lastSplash = amount
        splashCount++
        shake = 1f
    }

    private fun swingReachesHead(npc: Npc, input: PlayerInput) {
        if (phase != Phase.PLAYING) return
        if (palmFaces(npc.x, npc.z, 3f)) {
            score += 50
            emit(Sound.DUCKED, npc)
            say("Blocked with your palm! +50")
            return
        }
        if (standingHeight - input.headHeight >= DUCK_DROP) {
            score += 50
            emit(Sound.DUCKED, npc)
            say("Whoosh! Ducked it. +50")
            return
        }
        hit(npc, level.item.bumpCost, if (npc.kind == Kind.GRANDMA) "THWACK! ${Lines.handbagHit.random()}" else "BONK! IV pole to the head.")
    }

    // ---------- The bow ----------

    /**
     * Head drops [BOW_DROP] below your standing height and comes back within [BOW_MAX_SECONDS].
     * Whoever you were looking at when the dip began is the one you bowed to.
     */
    private fun updateBow(input: PlayerInput) {
        if (relearnStanding) {
            standingHeight = input.headHeight
            relearnStanding = false
        }
        val drop = standingHeight - input.headHeight
        if (bowStart < 0f) {
            if (drop < 0.06f) {
                // Standing: follow the head slowly (people shift, sit down...), remember where you look.
                standingHeight += (input.headHeight - standingHeight) * 0.05f
                lookX = input.forwardX
                lookZ = input.forwardZ
            } else {
                bowStart = clock
                bowDeep = false
                bowStartedInAttack = npcs.any { it.alive && it.role == Role.FOLLOWER && it.act == Act.ATTACK }
                bowTarget = pickBowTarget()
            }
            return
        }
        if (drop >= BOW_DROP) bowDeep = true
        val held = clock - bowStart
        if (drop < 0.06f) {
            if (bowDeep && held <= BOW_MAX_SECONDS) bowed(bowTarget)
            bowStart = -1f
            bowTarget = null
        } else if (held > 12f) {
            // Stayed down: probably sat down. Accept the new height.
            standingHeight = input.headHeight
            bowStart = -1f
            bowTarget = null
        }
    }

    private fun angleTo(npc: Npc): Float {
        val dx = npc.x - playerX
        val dz = npc.z - playerZ
        val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f)
        val dot = (dx * lookX + dz * lookZ) / len
        return Math.toDegrees(acos(dot.coerceIn(-1f, 1f).toDouble())).toFloat()
    }

    /** A follower you are facing, or else a stranger right in front of you. */
    private fun pickBowTarget(): Npc? {
        npcs.filter { it.alive && ((!level.blame && it.role == Role.FOLLOWER && it.act != Act.ARRIVE) || it.role == Role.TIRED) && angleTo(it) < FACING_DEG }
            .minByOrNull { angleTo(it) }?.let { return it }
        return npcs.filter { it.alive && it.role == Role.PASSERBY && distToPlayer(it) < 5f && angleTo(it) < FLIRT_FACING_DEG }
            .minByOrNull { angleTo(it) }
    }

    private fun bowed(target: Npc?) {
        if (phase != Phase.PLAYING) return
        when {
            target == null || !target.alive -> if (!bowStartedInAttack && !level.blame) say(Lines.bowAtNothing.random())
            target.role == Role.TIRED -> forgive(target)
            target.role == Role.FOLLOWER && target.act == Act.CALM -> forgive(target)
            target.role == Role.FOLLOWER -> say(if (target.act == Act.WAIT) Lines.tooEarly.random() else "Not now! Wait for the green halo.")
            target.role == Role.PASSERBY -> if (!sorryDip) flirt(target)
            else -> say(Lines.bowAtNothing.random())
        }
    }

    private fun forgive(npc: Npc) {
        npc.role = Role.LEAVING
        npc.timer = 0f
        apologies++
        score += 200
        emit(Sound.FORGIVEN, npc)
        say(npc.kind.forgives.random() + "  +200")
    }

    private fun flirt(npc: Npc) {
        npc.role = Role.ADMIRER
        npc.timer = 0f
        val left = npcs.count { it.alive && it.role == Role.FOLLOWER && it.side < 0f }
        val right = npcs.count { it.alive && it.role == Role.FOLLOWER && it.side > 0f }
        npc.side = if (left <= right) -1f else 1f
        emit(Sound.FLIRT, npc)
        say(Lines.flirt.random())
    }

    private fun lose(text: String) {
        if (level.endless) Progress.recordEndless(score)
        emit(Sound.LOSE)
        phase = Phase.LOST
        spilling = false
        message = text
    }

    fun say(text: String) {
        message = text
        lastQuipTime = clock
    }

    /** Shows a line without spamming it every frame. */
    private fun quip(text: String) {
        if (clock - lastQuipTime > 2.5f) say(text)
    }
}

/** Everything people say. Keep it silly, never cruel. */
private object Lines {
    val yawn = listOf("Dad: \"Yaaaaawn...\"", "Dad is looking for the coffee.", "Dad: \"Is it Saturday?\"")
    val launched = listOf(
        "LAUNCHED! A reckless driver sent you to low orbit.",
        "YEET! You and your shopping are now airborne.",
        "You flew. The driver didn't even look up from their phone.",
    )
    val crash = listOf("That'll buff out.", "Somebody's insurance just cried.", "Parallel parking, advanced level.")
    val clash = listOf("\"YOU bumped ME!\"", "Two strangers are having words.", "\"Eyes! Use them!\"", "Not your fault, for once.")
    val chair = listOf("The waiter stares.", "\"I was GOING to sit there.\"", "A café gasps.", "The chair did nothing wrong.")

    val nearMiss = listOf("Ooh, close!", "Smooth.", "Excuse me, coming through!", "Like a ninja with boba.", "Nobody saw that.")
    val rant = listOf(
        "\"...AND ANOTHER THING!\"",
        "\"I have NEVER been so bumped in my LIFE!\"",
        "\"I'm writing a strongly worded letter!\"",
    )
    val handbagHit = listOf("\"Respect your elders!\"", "\"That's for my hip!\"", "\"Manners, dear!\"")
    val missedWindow = listOf("Too slow. The grudge deepens.", "Missed your chance to apologise.", "They're getting angry again...")
    val flirt = listOf(
        "\"Oh! Are you... bowing at me? How forward!\"",
        "\"Oh my. Is this how young people flirt now?\"",
        "\"A bow? For ME? I'll walk with you a while.\"",
    )
    val admirerLeaves = listOf("Your admirer waves goodbye.", "\"Call me!\" Your admirer wanders off.")
    val bowAtNothing = listOf(
        "You bow at nothing. A pigeon is confused.",
        "A very polite bow. To no one.",
        "You bow at the air. The air accepts.",
    )
    val honk = listOf("HONK! A driver shakes a fist.", "BEEEP! \"Get out of the road!\"", "Honk honk. You are blocking traffic.")
    val carNudge = listOf("A car bumper nudges you.", "\"I barely touched you!\"", "The driver mouths SORRY. Ironic.")
    val tooEarly = listOf("Too early! Wait for the green halo.", "They're still fuming. Wait for the halo.")
}
