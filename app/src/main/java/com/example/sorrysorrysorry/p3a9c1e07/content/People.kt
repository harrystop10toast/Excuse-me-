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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val RED = Color4(0.9f, 0.15f, 0.2f, 1f)
private val BLUSH = Color4(1f, 0.5f, 0.6f, 1f)
private val HALO = Color4(0.35f, 1f, 0.45f, 1f)
private val LAVENDER = Color4(0.72f, 0.6f, 0.88f, 1f)
private val GREY_HAIR = Color4(0.85f, 0.85f, 0.88f, 1f)
private val X_AXIS = Vector3(1f, 0f, 0f)

/** Expressions: each list is switched on only for its faces. */
private class FaceParts {
    val neutral = ArrayList<Entity>()
    val angry = ArrayList<Entity>()
    val happy = ArrayList<Entity>()
    val blush = ArrayList<Entity>()

    fun show(face: Face) {
        neutral.forEach { it.enabled = face == Face.NEUTRAL }
        angry.forEach { it.enabled = face == Face.ANGRY }
        happy.forEach { it.enabled = face == Face.HAPPY || face == Face.SMITTEN }
        blush.forEach { it.enabled = face == Face.HAPPY || face == Face.SMITTEN }
    }
}

/** Big googly-eyed face on the front (+z) of a body of radius [front], eyes at height [eyeY]. */
private fun buildFace(e: Entity, eyeY: Float, front: Float): FaceParts {
    val parts = FaceParts()
    val mouthY = eyeY - 0.14f
    for (side in listOf(-1f, 1f)) {
        e.addChild(solid(sphere(0.1f), WHITE, side * 0.11f, eyeY, front - 0.07f).entity)
        e.addChild(solid(sphere(0.045f), BLACK, side * 0.1f, eyeY, front + 0.02f).entity)
        // Angry brows slant down toward the nose.
        val brow = shaped(box(0.14f, 0.035f, 0.03f), material(BLACK), Vector3(side * 0.11f, eyeY + 0.13f, front - 0.0f), Quat(Z_AXIS, side * 0.45f), null)
        e.addChild(brow.entity)
        parts.angry.add(brow.entity)
        val cheek = solid(sphere(0.045f), BLUSH, side * 0.16f, mouthY + 0.03f, front - 0.04f)
        e.addChild(cheek.entity)
        parts.blush.add(cheek.entity)
    }
    val flat = solid(box(0.1f, 0.02f, 0.02f), BLACK, 0f, mouthY, front - 0.005f).entity
    val shout = solid(sphere(0.055f), Color4(0.75f, 0.1f, 0.15f, 1f), 0f, mouthY - 0.01f, front - 0.03f).entity
    // A big "D" grin: a squashed dark sphere.
    val grin = shaped(sphere(0.06f), material(Color4(0.45f, 0.08f, 0.12f, 1f)), Vector3(0f, mouthY - 0.01f, front - 0.035f), null, Vector3(1.4f, 0.6f, 0.6f)).entity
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
    private val look = Entity()
    private val height = if (kind == Kind.GRANDMA) 1.45f else 1.7f
    private val bodyMaterial = uniqueMaterial(
        when (kind) {
            Kind.GRANDMA -> LAVENDER
            Kind.DAD -> Color4(0.36f, 0.5f, 0.78f, 1f) // pyjamas
            else -> PALETTE[0]
        },
    )
    private val face: FaceParts
    private val hats = ArrayList<Entity>()
    private var phone: Entity? = null
    private val halo = Mover()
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
        val radius = if (kind == Kind.GRANDMA) 0.27f else 0.25f
        look.components.set(ModelComponent(capsule(height, radius), bodyMaterial))
        look.components.set(TransformComponent().apply { position = Vector3(0f, height / 2f, 0f) })
        root.entity.addChild(look)
        // Face and accessories are children of the root, positioned from the feet.
        val e = root.entity
        if (kind == Kind.GRANDMA) {
            face = buildFace(e, 1.15f, radius)
            // Grey hair, a bun on top, round glasses.
            e.addChild(solid(sphere(0.29f), GREY_HAIR, 0f, 1.31f, -0.06f).entity)
            e.addChild(solid(sphere(0.12f), GREY_HAIR, 0f, 1.62f, -0.08f).entity)
            for (side in listOf(-1f, 1f)) {
                e.addChild(shaped(cylinder(0.01f, 0.07f), glass(Color4(0.8f, 0.95f, 1f, 1f), 0.4f), Vector3(side * 0.11f, 1.15f, radius + 0.04f), Quat(X_AXIS, (PI / 2).toFloat()), null).entity)
            }
            e.addChild(solid(box(0.08f, 0.012f, 0.012f), BLACK, 0f, 1.16f, radius + 0.04f).entity)
            buildBag(heldBag.entity)
            e.addChild(heldBag.entity)
            buildBag(swingBag.entity)
            parent.addChild(swingBag.entity)
            swingBag.entity.enabled = false
        } else {
            face = buildFace(e, 1.4f, radius)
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
                p.addChild(solid(sphere(0.05f), bodyMaterial, 0.12f, 1.15f, radius + 0.17f).entity) // hand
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
            jogging.addChild(solid(cylinder(0.07f, radius + 0.008f), RED, 0f, 1.57f, 0f).entity)
            jogging.addChild(solid(cylinder(0.3f, radius + 0.006f), Color4(0.12f, 0.12f, 0.16f, 1f), 0f, 0.4f, 0f).entity) // shorts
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
        root.moveTo(0f, -50f, 0f)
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
            e.addChild(shaped(capsule(0.12f, 0.028f), material(Color4(0.35f, 0.24f, 0.18f, 1f)), Vector3(s * 0.055f, 1.3f, radius + 0.015f), Quat(Z_AXIS, s * 1.25f), null).entity)
        }
        val stripe = material(Color4(0.78f, 0.85f, 0.95f, 1f))
        for (y in listOf(0.55f, 0.8f, 1.05f)) e.addChild(shaped(cylinder(0.04f, radius + 0.008f), stripe, Vector3(0f, y, 0f), null, null).entity)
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
                swingBag.entity.enabled = false
                shownFlags = -2
            }
            return
        }
        if (kind == Kind.DAD && shownHat != 0) {
            hats.forEach { it.enabled = false }
            phone?.enabled = false
            shownHat = 0
        }
        if (kind == Kind.COMMUTER) {
            if (npc.colorIndex != shownColour) {
                bodyMaterial.setBaseColor(PALETTE[npc.colorIndex])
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
        val flags = (if (npc.showHalo) 1 else 0) or (if (npc.showWarning) 2 else 0) or (if (npc.showHeart) 4 else 0)
        if (flags != shownFlags) {
            halo.entity.enabled = npc.showHalo
            warning.entity.enabled = npc.showWarning
            heart.entity.enabled = npc.showHeart
            shownFlags = flags
        }

        val jog = npc.style == Style.JOGGER && npc.role == Role.PASSERBY
        val walk = time * (if (jog) 13f else 7f) + index
        val stormy = npc.role == Role.STORMING_OFF || npc.act == Act.WARN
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
        val pitch = if (npc.airborne) time * 11f + index else if (down) -(PI / 2).toFloat() * (npc.dazed / 0.5f).coerceAtMost(1f) else 0f
        val rotation = Quat(Y_AXIS, npc.yaw) * Quat(X_AXIS, pitch) * Quat(Z_AXIS, if (pitch != 0f) 0f else lean)
        // Boing: squash and stretch around the feet that settles.
        val b = npc.boing
        val s = 1f + 0.35f * b * sin(b * 18f)
        val sideScale = 1f / sqrt(s.coerceAtLeast(0.3f))
        val lift = if (npc.airborne) npc.airY + 0.4f else if (down) 0.25f else hop
        root.pose(Vector3(npc.x, lift, npc.z), rotation, Vector3(sideScale, s, sideScale))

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
