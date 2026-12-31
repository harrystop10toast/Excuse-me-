package com.example.sorrysorrysorry.p3a9c1e07.content

import com.example.sorrysorrysorry.p3a9c1e07.game.Act
import com.example.sorrysorrysorry.p3a9c1e07.game.Face
import com.example.sorrysorrysorry.p3a9c1e07.game.Kind
import com.example.sorrysorrysorry.p3a9c1e07.game.Npc
import com.example.sorrysorrysorry.p3a9c1e07.game.Role
import com.example.sorrysorrysorry.p3a9c1e07.game.Style
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val RED = Color4(0.9f, 0.15f, 0.2f, 1f)
private val BLUSH = Color4(1f, 0.5f, 0.6f, 1f)
private val HALO = Color4(0.35f, 1f, 0.45f, 1f)
private val LAVENDER = Color4(0.72f, 0.6f, 0.88f, 1f)
private val GREY_HAIR = Color4(0.85f, 0.85f, 0.88f, 1f)
private val X_AXIS = Vector3(1f, 0f, 0f)
private val IRIS = Color4(0.14f, 0.09f, 0.08f, 1f)
private val SKIN_HAND = Color4(0.95f, 0.76f, 0.62f, 1f)

/** Expressions: each list is switched on only for its faces. */
private class FaceParts {
    val neutral = ArrayList<Entity>()
    val angry = ArrayList<Entity>()
    val happy = ArrayList<Entity>()
    val blush = ArrayList<Entity>()
    val eyes = Mover()
    private var shut = false

    /** A quick blink every few seconds; [time] is offset per person so they don't blink together. */
    fun blink(time: Float, eyeY: Float) {
        val now = time % 3.7f < 0.12f
        if (now == shut) return
        shut = now
        eyes.pose(Vector3(0f, eyeY, 0f), null, Vector3(1f, if (now) 0.12f else 1f, 1f))
    }

    fun show(face: Face) {
        val cheerful = face == Face.HAPPY || face == Face.SMITTEN
        neutral.forEach { it.enabled = face == Face.NEUTRAL }
        angry.forEach { it.enabled = face == Face.ANGRY }
        // After the others: the level brows are in both the neutral and happy lists.
        happy.forEach { it.enabled = cheerful || (face == Face.NEUTRAL && it in neutral) }
        blush.forEach { it.enabled = face == Face.HAPPY || face == Face.SMITTEN }
    }
}

/**
 * A friendly face on the front (+z) of a round head of radius [front] whose centre is just above
 * [eyeY]: glossy eyes that blink, eyebrows, and a mouth that sits on the chin.
 */
private fun buildFace(e: Entity, eyeY: Float, front: Float): FaceParts {
    val parts = FaceParts()
    val big = front / HEAD
    val centreY = eyeY + 0.04f
    /** How far forward the head's surface is at this spot. */
    fun skin(x: Float, y: Float) = sqrt((front * front - x * x - (y - centreY) * (y - centreY)).coerceAtLeast(0.01f))
    val mouthY = eyeY - 0.12f * big
    val eyeX = 0.088f * big
    val surface = skin(eyeX, eyeY)
    fun disc(parent: Entity, r: Float, tall: Float, colour: Color4, x: Float, y: Float, z: Float) =
        parent.addChild(shaped(sphere(r), material(colour), Vector3(x, y, z), null, Vector3(1f, tall, 0.35f)).entity)

    // Both eyes hang off one point at eye height, so squashing it is a blink.
    val eyes = parts.eyes
    eyes.moveTo(0f, eyeY, 0f)
    e.addChild(eyes.entity)
    for (side in listOf(-1f, 1f)) {
        val x = side * eyeX
        disc(eyes.entity, 0.047f * big, 1.2f, WHITE, x, 0f, surface - 0.006f * big)
        disc(eyes.entity, 0.033f * big, 1.3f, IRIS, x - side * 0.006f * big, -0.004f * big, surface + 0.007f * big)
        disc(eyes.entity, 0.011f * big, 1f, WHITE, x + 0.008f * big, 0.016f * big, surface + 0.02f * big)
        val browY = eyeY + 0.082f * big
        val browZ = skin(eyeX, browY) + 0.008f
        // Level brows normally; angry ones slant down toward the nose.
        val calm = shaped(box(0.07f * big, 0.018f * big, 0.02f), material(BLACK), Vector3(x, browY, browZ), Quat(Z_AXIS, -side * 0.08f), null)
        val cross = shaped(box(0.095f * big, 0.03f * big, 0.022f), material(BLACK), Vector3(x, browY - 0.012f * big, browZ + 0.012f), Quat(Z_AXIS, side * 0.45f), null)
        e.addChild(calm.entity)
        e.addChild(cross.entity)
        parts.neutral.add(calm.entity)
        parts.happy.add(calm.entity)
        parts.angry.add(cross.entity)
        val cheekY = mouthY + 0.04f * big
        val cheek = shaped(sphere(0.03f * big), material(BLUSH), Vector3(side * 0.14f * big, cheekY, skin(0.14f * big, cheekY) - 0.004f), null, Vector3(1.2f, 0.7f, 0.35f))
        e.addChild(cheek.entity)
        parts.blush.add(cheek.entity)
    }
    val lips = skin(0f, mouthY) + 0.004f
    val flat = solid(box(0.07f * big, 0.016f * big, 0.02f), BLACK, 0f, mouthY, lips).entity
    val shout = shaped(sphere(0.042f * big), material(Color4(0.75f, 0.1f, 0.15f, 1f)), Vector3(0f, mouthY - 0.01f, lips - 0.006f), null, Vector3(1f, 1f, 0.4f)).entity
    // A big "D" grin: a squashed dark sphere.
    val grin = shaped(sphere(0.045f * big), material(Color4(0.45f, 0.08f, 0.12f, 1f)), Vector3(0f, mouthY - 0.008f, lips - 0.006f), null, Vector3(1.4f, 0.65f, 0.4f)).entity
    listOf(flat, shout, grin).forEach { e.addChild(it) }
    parts.neutral.add(flat)
    parts.angry.add(shout)
    parts.happy.add(grin)
    return parts
}

/**
 * One person on the street. Origin at the feet, facing +z before [Npc.yaw] turns them.
 * Built once per pool slot; [update] mirrors the game state every frame.
 */
internal class NpcView(parent: Entity, private val kind: Kind, val voice: Entity) {
    val root = Mover()
    private val body = bodyOf(kind)
    private val height = body.height
    private val look = Entity()
    private val legs = listOf(Mover(), Mover())
    private val arms = listOf(Mover(), Mover())
    private var figure = Figure(kind, body, 0)
    private var lastX = 0f
    private var lastZ = 0f
    private var stride = 0f
    private var travelled = 0f
    private var shownYaw = 0f
    private var shownPose = Float.NaN
    private val face: FaceParts
    private val hats = ArrayList<Entity>()
    private var phone: Entity? = null
    private val halo = Mover()
    /** On the ground under them, whatever they are doing above it. */
    private val shadow = Mover().also { it.entity.addChild(softShadow(body.radius * 1.5f, body.radius * 1.5f)) }
    private val warning = Mover()
    private val heart = Mover()
    private val heldBag = Mover()
    /** Stars circling a dazed head, a jogger's headband and a tourist's camera. */
    private val stars = Mover()
    private val jogging = Entity()
    private val touring = Entity()
    private val flash = Mover()

    /** Grandma's bag when it leaves her hand to swing at your head; lives in street space. */
    val swingBag = Mover()

    init {
        val radius = body.radius
        root.entity.addChild(look)
        for (limb in legs + arms) root.entity.addChild(limb.entity)
        dressUp(Figure(kind, body, 0))
        // Face and accessories are children of the root, positioned from the feet.
        val e = root.entity
        if (kind == Kind.GRANDMA) {
            face = buildFace(e, 1.15f, HEAD)
            // Grey hair, a bun on top, round glasses.
            e.addChild(solid(sphere(0.29f), GREY_HAIR, 0f, 1.31f, -0.06f).entity)
            e.addChild(solid(sphere(0.12f), GREY_HAIR, 0f, 1.62f, -0.08f).entity)
            for (side in listOf(-1f, 1f)) {
                e.addChild(shaped(cylinder(0.006f, 0.062f), glass(Color4(0.8f, 0.95f, 1f, 1f), 0.25f), Vector3(side * 0.09f, 1.15f, HEAD + 0.012f), Quat(X_AXIS, (PI / 2).toFloat()), null).entity)
            }
            e.addChild(solid(box(0.05f, 0.01f, 0.01f), BLACK, 0f, 1.16f, HEAD + 0.015f).entity)
            buildBag(heldBag.entity)
            e.addChild(heldBag.entity)
            buildBag(swingBag.entity)
            parent.addChild(swingBag.entity)
            swingBag.entity.enabled = false
        } else {
            face = buildFace(e, body.eyeY, figure.headRadius)
        }
        if (kind == Kind.COMMUTER) {
            // Hats: none, a top hat, a bobble beanie. (Dad wears a nightcap instead.)
            hats.add(Entity())
            hats.add(Entity().also { topHat ->
                val c = Color4(0.12f, 0.12f, 0.16f, 1f)
                topHat.addChild(solid(cylinder(0.02f, 0.3f), c, 0f, 1.65f, 0f).entity)
                topHat.addChild(solid(cylinder(0.32f, 0.17f), c, 0f, 1.82f, 0f).entity)
                topHat.addChild(solid(cylinder(0.05f, 0.175f), PALETTE[0], 0f, 1.71f, 0f).entity)
            })
            hats.add(Entity().also { beanie ->
                beanie.addChild(solid(sphere(0.23f), Color4(0.95f, 0.95f, 0.9f, 1f), 0f, 1.65f, 0f).entity)
                beanie.addChild(solid(sphere(0.07f), PALETTE[0], 0f, 1.89f, 0f).entity)
            })
            hats.forEach { e.addChild(it) }
            // A phone held up in front of the face: the reason they walk straight into you.
            phone = Entity().also { p ->
                p.addChild(shaped(box(0.07f, 0.13f, 0.012f), material(Color4(0.15f, 0.15f, 0.2f, 1f)), Vector3(0.12f, 1.22f, radius + 0.17f), Quat(X_AXIS, -0.6f), null).entity)
                p.addChild(shaped(box(0.06f, 0.11f, 0.004f), material(Color4(0.5f, 0.85f, 1f, 1f)), Vector3(0.12f, 1.225f, radius + 0.162f), Quat(X_AXIS, -0.6f), null).entity)
                p.addChild(solid(sphere(0.05f), SKIN_HAND, 0.12f, 1.15f, radius + 0.17f).entity) // hand
                e.addChild(p)
            }
        }

        for (i in 0 until 4) {
            val a = i * PI.toFloat() / 2f
            stars.entity.addChild(solid(sphere(0.05f), Color4(1f, 0.9f, 0.2f, 1f), 0.26f * cos(a), 0f, 0.26f * sin(a)).entity)
        }
        e.addChild(stars.entity)
        stars.entity.enabled = false
        if (kind == Kind.COMMUTER) {
            jogging.addChild(solid(cylinder(0.06f, 0.225f), RED, 0f, 1.57f, 0f).entity)
            touring.addChild(solid(box(0.18f, 0.12f, 0.09f), BLACK, 0f, 1.05f, radius + 0.06f).entity)
            touring.addChild(solid(sphere(0.04f), Color4(0.5f, 0.85f, 1f, 1f), 0f, 1.05f, radius + 0.11f).entity)
            touring.addChild(solid(cylinder(0.03f, 0.36f), Color4(0.95f, 0.9f, 0.7f, 1f), 0f, 1.63f, 0f).entity) // sun hat brim
            touring.addChild(solid(cylinder(0.14f, 0.2f), Color4(0.95f, 0.9f, 0.7f, 1f), 0f, 1.71f, 0f).entity)
            flash.entity.addChild(solid(sphere(0.12f), WHITE, 0f, 0f, 0f).entity)
            touring.addChild(flash.entity)
            e.addChild(jogging)
            e.addChild(touring)
        }
        if (kind == Kind.CART) buildCart(e)
        if (kind == Kind.DAD) buildDadBits(e, radius)
        dress(kind, e, body)

        // Their voice comes out of their mouth (spatial audio).
        voice.components.set(TransformComponent().apply { position = Vector3(0f, height - 0.3f, 0.2f) })
        e.addChild(voice)

        // Green halo: "I'm calm, apologise now".
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4f
            halo.entity.addChild(solid(sphere(0.035f), HALO, 0.22f * cos(a), 0f, 0.22f * sin(a)).entity)
        }
        e.addChild(halo.entity)
        // Red "!" warning.
        warning.entity.addChild(solid(box(0.07f, 0.22f, 0.07f), RED, 0f, 0.1f, 0f).entity)
        warning.entity.addChild(solid(sphere(0.045f), RED, 0f, -0.08f, 0f).entity)
        e.addChild(warning.entity)
        // A heart: two spheres and an upside-down cone.
        for (side in listOf(-1f, 1f)) heart.entity.addChild(solid(sphere(0.07f), BLUSH, side * 0.055f, 0.03f, 0f).entity)
        heart.entity.addChild(shaped(cone(0.14f, 0.115f), material(BLUSH), Vector3(0f, -0.06f, 0f), Quat(Z_AXIS, PI.toFloat()), null).entity)
        e.addChild(heart.entity)
        parent.addChild(e)
        parent.addChild(shadow.entity)
        root.moveTo(0f, -50f, 0f)
        shadow.moveTo(0f, -50f, 0f)
    }

    private fun dressUp(f: Figure) {
        figure = f
        look.wear(f.torso())
        val leg = f.leg()
        val arm = f.arm()
        for (limb in legs) limb.entity.wear(leg)
        for (limb in arms) limb.entity.wear(arm)
        shownPose = Float.NaN
    }

    /** Legs and arms swing with each step, wave in an argument and flail in mid-air. */
    private fun moveLimbs(npc: Npc, time: Float, index: Int) {
        val moved = abs(npc.x - lastX) + abs(npc.z - lastZ)
        lastX = npc.x
        lastZ = npc.z
        val walking = moved > 0.004f && moved < 1f
        stride += ((if (walking) 1f else 0f) - stride) * 0.25f
        // Steps follow the ground covered, so feet don't skate when slow or shuffle when fast.
        if (walking) travelled += moved
        val phase = travelled * 4.6f + index
        val swing = sin(phase) * 0.6f * stride
        val airborne = npc.airborne
        val arguing = npc.role == Role.BRAWL || npc.argue > 0f || npc.role == Role.OFFENDED
        val pose = swing + (if (airborne || arguing) time else 0f)
        if (pose == shownPose) return
        shownPose = pose
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            val kick = if (airborne) sin(time * 16f + i * 3f) else swing * side
            val sitting = npc.role == Role.TIRED && kind == Kind.GRANDMA
            legs[i].pose(Vector3(side * figure.hipX, figure.hipY, 0f), Quat(X_AXIS, if (sitting) -1.4f else kick), null)
            // How far forward the arm is held; 0 hangs down, negative is toward the front.
            val held = when {
                airborne -> -2.6f + 0.6f * sin(time * 18f + i * 3f)
                arguing -> -1.7f + 0.5f * sin(time * 15f + i * 3f)
                kind == Kind.CART || kind == Kind.STRETCHER -> -1.15f
                kind == Kind.BAND -> -0.95f
                kind == Kind.DAD && side > 0f -> -0.8f
                kind == Kind.INFLUENCER && side > 0f -> -1.5f
                else -> -swing * side * 0.9f
            }
            val out = if (kind == Kind.MIME) side * 1.55f else side * 0.14f
            arms[i].pose(Vector3(side * figure.shoulderX, figure.shoulderY - 0.02f, 0f), Quat(Z_AXIS, out) * Quat(X_AXIS, held), null)
        }
        // Sleepwalkers reach (in their costume) and the mascot has paws.
        val own = kind != Kind.SLEEPWALKER && kind != Kind.MASCOT
        for (a in arms) if (a.entity.enabled != own) a.entity.enabled = own
    }

    /** A long, low trolley pushed ahead of them: the basket is where it gets you. */
    private fun buildCart(e: Entity) {
        val wire = material(Color4(0.72f, 0.76f, 0.82f, 1f))
        val dark = material(Color4(0.15f, 0.16f, 0.2f, 1f))
        val red = material(RED)
        fun add(sx: Float, sy: Float, sz: Float, x: Float, y: Float, z: Float, m: com.pico.spatial.core.ecs.resource.UnlitMaterial) {
            e.addChild(shaped(box(sx, sy, sz), m, Vector3(x, y, z), null, null).entity)
        }
        add(0.6f, 0.03f, 0.9f, 0f, 0.48f, 0.95f, wire)
        for (s in listOf(-0.3f, 0.3f)) {
            add(0.03f, 0.03f, 0.92f, s, 0.82f, 0.96f, wire)
            add(0.03f, 0.03f, 0.92f, s, 0.64f, 0.95f, wire)
            for (k in 0..4) add(0.02f, 0.36f, 0.02f, s, 0.65f, 0.52f + k * 0.22f, wire)
            for (z in listOf(0.55f, 1.35f)) {
                add(0.03f, 0.4f, 0.03f, s * 0.9f, 0.28f, z, wire)
                e.addChild(shaped(cylinder(0.05f, 0.09f), dark, Vector3(s * 0.9f, 0.09f, z), Quat(Z_AXIS, (PI / 2).toFloat()), null).entity)
            }
        }
        for (z in listOf(0.5f, 1.4f)) {
            add(0.63f, 0.03f, 0.03f, 0f, 0.82f, z, wire)
            add(0.63f, 0.03f, 0.03f, 0f, 0.64f, z, wire)
        }
        add(0.66f, 0.06f, 0.06f, 0f, 0.95f, 0.45f, red) // handle
        // Melons and boxes piled in the basket.
        e.addChild(solid(sphere(0.17f), Color4(0.35f, 0.65f, 0.3f, 1f), -0.1f, 0.67f, 0.85f).entity)
        e.addChild(solid(sphere(0.14f), Color4(0.95f, 0.8f, 0.3f, 1f), 0.14f, 0.64f, 1.15f).entity)
        e.addChild(solid(box(0.24f, 0.34f, 0.2f), Color4(0.8f, 0.55f, 0.35f, 1f), 0.1f, 0.68f, 0.7f).entity)
        // Apron and flat cap, so you know who is coming.
        e.addChild(shaped(box(0.34f, 0.6f, 0.04f), material(Color4(0.18f, 0.45f, 0.3f, 1f)), Vector3(0f, 0.8f, 0.25f), null, null).entity)
        e.addChild(solid(cylinder(0.08f, 0.24f), Color4(0.4f, 0.3f, 0.25f, 1f), 0f, 1.66f, 0f).entity)
        e.addChild(solid(box(0.24f, 0.03f, 0.16f), Color4(0.4f, 0.3f, 0.25f, 1f), 0f, 1.63f, 0.24f).entity)
    }

    /** A nightcap, a bushy moustache, pyjama stripes and a very necessary coffee. */
    private fun buildDadBits(e: Entity, radius: Float) {
        val cap = Color4(0.82f, 0.22f, 0.28f, 1f)
        e.addChild(shaped(cone(0.42f, 0.2f), material(cap), Vector3(0.06f, 1.86f, -0.02f), Quat(Z_AXIS, -0.35f), null).entity)
        e.addChild(solid(sphere(0.06f), WHITE, 0.16f, 2.06f, -0.02f).entity)
        for (s in listOf(-1f, 1f)) {
            e.addChild(shaped(capsule(0.12f, 0.028f), material(Color4(0.35f, 0.24f, 0.18f, 1f)), Vector3(s * 0.045f, 1.32f, 0.215f), Quat(Z_AXIS, s * 1.25f), null).entity)
        }
        val stripe = material(Color4(0.78f, 0.85f, 0.95f, 1f))
        for (y in listOf(0.72f, 0.88f, 1.04f)) e.addChild(shaped(cylinder(0.04f, radius), stripe, Vector3(0f, y, 0f), null, null).entity)
        e.addChild(solid(cylinder(0.11f, 0.055f), WHITE, 0.2f, 1.0f, radius + 0.1f).entity)
        e.addChild(solid(sphere(0.06f), Color4(0.93f, 0.74f, 0.62f, 1f), 0.2f, 0.95f, radius + 0.04f).entity)
    }

    private fun buildBag(e: Entity) {
        e.addChild(solid(box(0.24f, 0.17f, 0.09f), Color4(0.8f, 0.2f, 0.3f, 1f), 0f, 0f, 0f).entity)
        e.addChild(solid(box(0.03f, 0.14f, 0.02f), Color4(0.35f, 0.15f, 0.1f, 1f), 0f, 0.14f, 0f).entity)
        e.addChild(solid(box(0.06f, 0.04f, 0.1f), Color4(1f, 0.8f, 0.3f, 1f), 0f, 0.02f, 0f).entity)
    }

    private var shownColour = -1
    private var shownHat = -1
    private var shownFace: Face? = null
    private var shownPhone: Boolean? = null
    private var shownFlags = -1

    /** Mirrors [npc] each frame. [playerX], [playerZ], [eye] are the player's head in street space. */
    fun update(npc: Npc, time: Float, index: Int, playerX: Float, playerZ: Float, eye: Float) {
        if (!npc.alive) {
            if (shownFlags != -2) {
                root.moveTo(0f, -50f, 0f) // parked underground
                shadow.moveTo(0f, -50f, 0f)
                swingBag.entity.enabled = false
                shownFlags = -2
            }
            return
        }
        if (kind == Kind.COMMUTER) {
            if (npc.colorIndex != shownColour) {
                dressUp(Figure(kind, Body(body.height, body.radius, PALETTE[npc.colorIndex]), npc.colorIndex))
                shownColour = npc.colorIndex
            }
            // Joggers and tourists wear their own headgear.
            val hat = if (npc.style == Style.JOGGER || npc.style == Style.TOURIST) 0 else npc.hatIndex
            if (hat != shownHat) {
                hats.forEachIndexed { i, h -> h.enabled = i == hat }
                shownHat = hat
            }
            jogging.enabled = npc.style == Style.JOGGER
            touring.enabled = npc.style == Style.TOURIST
            // The flash pops just as they start framing the shot.
            flash.entity.enabled = npc.photo > 1.6f && npc.photo < 1.85f
            flash.moveTo(0f, 1.05f, 0.45f)
            val phoneOut = npc.onPhone && npc.role == Role.PASSERBY
            if (phoneOut != shownPhone) {
                phone?.enabled = phoneOut
                shownPhone = phoneOut
            }
        }
        if (npc.face != shownFace) {
            face.show(npc.face)
            shownFace = npc.face
        }
        val flags = (if (npc.showHalo) 1 else 0) or (if (npc.showWarning && !npc.held) 2 else 0) or (if (npc.showHeart) 4 else 0)
        if (flags != shownFlags) {
            halo.entity.enabled = npc.showHalo
            warning.entity.enabled = npc.showWarning && !npc.held
            heart.entity.enabled = npc.showHeart
            shownFlags = flags
        }

        val jog = npc.style == Style.JOGGER && npc.role == Role.PASSERBY
        val walk = time * (if (jog) 13f else 7f) + index
        val stormy = npc.role == Role.STORMING_OFF || npc.role == Role.BRAWL || npc.role == Role.CHASING || npc.act == Act.WARN
        val hop = when {
            stormy -> 0.1f * abs(sin(time * 14f))
            jog -> 0.13f * abs(sin(walk))
            npc.walking -> 0.03f * abs(sin(walk))
            else -> 0f
        }
        // Waddle; Grandma shakes with rage while winding up.
        var lean = 0.07f * sin(walk)
        if (npc.kind == Kind.GRANDMA && npc.act == Act.WARN && npc.role == Role.FOLLOWER) lean = 0.12f * sin(time * 40f)
        // Thrown people tumble head over heels, then lie where they land until the stars stop.
        val down = !npc.airborne && npc.dazed > 0f && npc.airY == 0f && npc.role == Role.PASSERBY && npc.kind != Kind.GRANDMA
        val pitch = if (npc.held) -(PI / 2).toFloat() * (npc.airY / 1.9f).coerceIn(0f, 1f) else if (npc.airborne) time * 11f + index else if (down) -(PI / 2).toFloat() * (npc.dazed / 0.5f).coerceAtMost(1f) else 0f
        // Turn on the spot over a few frames instead of snapping round.
        val turn = atan2(sin(npc.yaw - shownYaw), cos(npc.yaw - shownYaw))
        shownYaw = if (abs(turn) > 2.8f || npc.airborne) npc.yaw else shownYaw + turn * 0.18f
        val rotation = Quat(Y_AXIS, shownYaw) * Quat(X_AXIS, pitch) * Quat(Z_AXIS, if (pitch != 0f) 0f else lean)
        // Boing: squash and stretch around the feet that settles.
        val b = npc.boing
        val sitting = npc.role == Role.TIRED && npc.kind == Kind.GRANDMA
        val s = (1f + 0.35f * b * sin(b * 18f)) * if (sitting) 0.7f else 1f
        val sideScale = 1f / sqrt(s.coerceAtLeast(0.3f))
        val lift = if (npc.held || npc.thrown) npc.airY else if (npc.airborne) npc.airY + 0.4f else if (down) 0.25f else hop
        // The mascot honks, then spins.
        val spin = if (kind == Kind.MASCOT && npc.photo > 0f && npc.photo < 1.2f) Quat(Y_AXIS, (1.2f - npc.photo) / 1.2f * 4f * PI.toFloat()) else null
        val size = when (kind) {
            Kind.MASCOT -> 2.3f
            Kind.GYM -> 1.45f
            Kind.STRETCHER -> 1.3f
            Kind.MIME -> 1.15f
            else -> 1f
        }
        // Carried flat: the middle of them, not their feet, sits over the carrier.
        val half = if (npc.held) height * 0.5f * (npc.airY / 1.9f).coerceIn(0f, 1f) else 0f
        // The higher they go, the smaller their shadow.
        val spread = size * (1f - 0.25f * lift.coerceIn(0f, 2f))
        shadow.pose(Vector3(npc.x, 0.022f, npc.z), null, Vector3(spread, 1f, spread))
        root.pose(Vector3(npc.x + sin(shownYaw) * half, lift, npc.z + cos(shownYaw) * half), if (spin != null) spin * rotation else rotation, Vector3(sideScale * size, s * size, sideScale * size))

        moveLimbs(npc, time, index)
        face.blink(time + index * 1.37f, if (kind == Kind.GRANDMA) 1.15f else body.eyeY)

        val top = height + 0.25f
        val seeingStars = npc.dazed > 0f
        if (stars.entity.enabled != seeingStars) stars.entity.enabled = seeingStars
        if (seeingStars) stars.pose(Vector3(0f, top - 0.1f, 0f), Quat(Y_AXIS, time * 6f), null)
        if (npc.showHalo) halo.pose(Vector3(0f, top, 0f), Quat(Y_AXIS, time * 2f), null)
        if (npc.showWarning) warning.moveTo(0f, top + 0.15f + 0.05f * sin(time * 12f), 0f)
        if (npc.showHeart) heart.pose(Vector3(0f, top + 0.1f + 0.06f * sin(time * 5f), 0f), Quat(Y_AXIS, sin(time * 3f) * 0.4f), Vector3(1f + 0.15f * abs(sin(time * 6f)), 1f + 0.15f * abs(sin(time * 6f)), 1f))

        if (kind == Kind.GRANDMA) updateBag(npc, time, playerX, playerZ, eye)
    }

    private fun updateBag(npc: Npc, time: Float, playerX: Float, playerZ: Float, eye: Float) {
        val swinging = npc.role == Role.FOLLOWER && npc.act == Act.ATTACK
        swingBag.entity.enabled = swinging
        heldBag.entity.enabled = !swinging
        if (npc.role == Role.FOLLOWER && npc.act == Act.WARN) {
            // Raised high and shaking: the 1 s warning.
            heldBag.pose(Vector3(0.12f + 0.04f * sin(time * 30f), 1.72f, 0.12f), Quat(Z_AXIS, 0.4f * sin(time * 25f)), null)
        } else {
            heldBag.pose(Vector3(0.34f, 0.72f + 0.02f * sin(time * 7f), 0.04f), Quat(Z_AXIS, 0f), null)
        }
        if (!swinging) return
        // A curve from her raised hand through where your head is...
        val toPlayerX = playerX - npc.x
        val toPlayerZ = playerZ - npc.z
        val len = sqrt(toPlayerX * toPlayerX + toPlayerZ * toPlayerZ).coerceAtLeast(1e-3f)
        val start = Vector3(npc.x, eye + 0.35f, npc.z)
        val target = Vector3(playerX, eye - 0.02f, playerZ)
        // ...and on past you, away from her.
        val end = Vector3(playerX + toPlayerX / len * 0.9f, eye - 0.15f, playerZ + toPlayerZ / len * 0.9f)
        val control = target * 2f - (start + end) * 0.5f
        val p = npc.swing
        val q = 1f - p
        val pos = start * (q * q) + control * (2f * p * q) + end * (p * p)
        swingBag.pose(pos, Quat(Y_AXIS, time * 18f), Vector3(1.3f, 1.3f, 1.3f))
    }
}

/** The commuter's rant: a big speech bubble of cartoon swearing that blocks one side of your view. */
internal class RantBubble(parent: Entity) {
    val mover = Mover()

    init {
        val e = mover.entity
        e.addChild(shaped(sphere(0.5f), material(WHITE), Vector3(0f, 0f, 0f), null, Vector3(1f, 0.62f, 0.06f)).entity)
        e.addChild(shaped(cone(0.22f, 0.08f), material(WHITE), Vector3(0.18f, -0.33f, 0f), Quat(Z_AXIS, 2.6f), null).entity)
        // "#@!%" as chunky symbols.
        val ink = listOf(BLACK, RED, BLACK, RED)
        for (i in 0 until 4) {
            val x = -0.27f + i * 0.18f
            e.addChild(shaped(box(0.045f, 0.2f, 0.02f), material(ink[i]), Vector3(x - 0.03f, 0f, 0.04f), Quat(Z_AXIS, 0.3f), null).entity)
            e.addChild(shaped(box(0.045f, 0.2f, 0.02f), material(ink[i]), Vector3(x + 0.03f, 0f, 0.04f), Quat(Z_AXIS, 0.3f), null).entity)
            e.addChild(shaped(box(0.15f, 0.04f, 0.02f), material(ink[i]), Vector3(x, 0.04f, 0.045f), null, null).entity)
            e.addChild(shaped(box(0.15f, 0.04f, 0.02f), material(ink[i]), Vector3(x, -0.04f, 0.045f), null, null).entity)
        }
        parent.addChild(e)
        e.enabled = false
    }
}
