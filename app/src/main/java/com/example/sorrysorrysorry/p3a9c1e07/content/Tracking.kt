package com.example.sorrysorrysorry.p3a9c1e07.content

import android.util.Log
import com.example.sorrysorrysorry.p3a9c1e07.game.KeyInput
import com.example.sorrysorrysorry.p3a9c1e07.game.PlayerInput
import com.example.sorrysorrysorry.p3a9c1e07.game.Settings
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.controller.ControllerTrackingProvider
import com.pico.spatial.tracking.hand.HandJoint
import com.pico.spatial.tracking.hand.HandTrackingProvider
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.sqrt

private const val TAG = "SorryTracking"
const val STANDING_EYE = 1.6f
private const val CROUCH_MIN = 0.8f
private const val GRAVITY = 9.8f
private const val JUMP_SPEED = 3.0f // about a 45 cm hop

/**
 * Reads the body and turns it into [PlayerInput]. The same game runs in both modes; only the source
 * of each signal differs ([Settings.isPc]):
 *
 * | signal        | VR (your body)                          | PC (stand-ins)                     |
 * |---------------|-----------------------------------------|------------------------------------|
 * | head height   | real head (bow, duck, sit, jump)        | fixed 1.6 m, lowered by B/Shift    |
 * | look          | real head                               | emulator mouse look                |
 * | cup           | right controller, else right palm       | in front of you, Z/C tilt          |
 * | travel        | real walking + teleport/smooth + snap   | WASD                               |
 *
 * Poses arrive in Stage space and are converted into [root]'s space.
 */
class Tracking(private val root: Entity) {
    private val hmd = HMDTrackingProvider()
    private val controllers = ControllerTrackingProvider()
    private val hands = HandTrackingProvider()

    val input = PlayerInput()

    /** Head position in root space, or null until the first pose arrives. */
    var head: Vector3? = null
        private set
    /** Head orientation in root space. */
    var headRotation = Quat()
        private set
    /** Head position at calibration: the "you" spot the street is built around. */
    var home: Vector3? = null
        private set

    /** Floor height in root space, estimated at calibration. */
    var floorY = 0f
        private set

    /** How far the virtual ground has been raised (+) or lowered (-) to keep you on it. */
    var groundOffset = 0f
        private set

    /** Height of the current jump above the ground, metres (0 when standing). */
    var jumpY = 0f
        private set

    /** How far PC keys/buttons have lowered your view, metres. */
    var crouch = 0f
        private set

    /** Horizontal look direction in root space (unit length). */
    var headForward = Vector3(0f, 0f, -1f)
        private set

    /** Cup pose in root space when a hand or controller holds it, else null. */
    var cupPosition: Vector3? = null
        private set
    /** Cup rotation relative to the calibrated upright hold. */
    var cupRelativeRotation: Quat = Quat()
        private set

    /** Where your raised STOP hand is (VR), root space. */
    var palmPosition: Vector3? = null
        private set

    /** Which source holds the cup, for the HUD's status line. */
    var cupSource = "keys"
        private set

    /** VR travel controls this frame. */
    var turnStick = 0f
        private set
    var aimStick = 0f
        private set
    /** Left-hand pinch strength (hands-only teleport), 0..1. */
    var leftPinch = 0f
        private set

    private var standingEye = STANDING_EYE
    private var aboveTime = 0f
    private var fallSpeed = 0f
    private var jumpSpeed = 0f

    // Controller state, written on the tracking thread and read each frame.
    @Volatile private var confirmPressed = false
    @Volatile private var pausePressed = false
    @Volatile private var leftX = 0f
    @Volatile private var leftY = 0f
    @Volatile private var rightX = 0f
    private var aWasDown = false
    private var bWasDown = false
    private var xWasDown = false
    private var triggerWasDown = false

    // A = confirm (restart on the results screen), B = dash, X = pause, trigger = jump, left stick = travel,
    // right stick = snap turn. Bowing and ducking are never buttons in VR: you do them.
    private val actionListener = ControllerTrackingProvider.ControllerActionListener { data ->
        val a = data.right?.aButtonPressed == true
        val x = data.left?.xButtonPressed == true
        val trigger = data.right?.triggerPressed == true || data.left?.triggerPressed == true
        val b = data.right?.bButtonPressed == true
        if (b && !bWasDown) KeyInput.requestDash()
        bWasDown = b
        if (a && !aWasDown) confirmPressed = true
        if (x && !xWasDown) pausePressed = true
        if (trigger && !triggerWasDown) KeyInput.requestJump()
        leftX = data.left?.thumbstickValue?.x ?: 0f
        leftY = data.left?.thumbstickValue?.y ?: 0f
        rightX = data.right?.thumbstickValue?.x ?: 0f
        aWasDown = a
        xWasDown = x
        triggerWasDown = trigger
    }

    private var retryTimer = 0f
    private var logTimer = 0f
    private var uprightInverse: Quat? = null
    private var lastCup: Vector3? = null

    fun start() {
        hmd.start()
        controllers.addControllerActionListener(actionListener)
        controllers.start()
        hands.start()
    }

    fun stop() {
        hmd.stop()
        controllers.removeControllerActionListener(actionListener)
        controllers.stop()
        hands.stop()
    }

    /** True once after A is pressed. */
    fun consumeConfirm(): Boolean = confirmPressed.also { confirmPressed = false }

    /** True once after X is pressed. */
    fun consumePause(): Boolean = pausePressed.also { pausePressed = false }

    val headTracked: Boolean get() = hmd.supportState == DataProvider.SupportState.SUPPORTED && head != null

    /** Call once per frame. [calibrate] = capture "centre" and "upright" now. */
    fun update(dt: Float, calibrate: Boolean) {
        val pc = Settings.isPc
        // A provider whose start failed (no controller yet, permission just granted) is retried.
        retryTimer -= dt
        if (retryTimer <= 0f) {
            retryTimer = 2f
            for (p in listOf(hmd, controllers, hands)) {
                if (p.state != DataProvider.State.STARTED && p.state != DataProvider.State.PENDING) p.start()
            }
        }
        head = readHead()
        val h = head
        if (h != null && (calibrate || home == null)) {
            home = h
            // Stage origin is normally on the floor; if the head reads low, treat origin as eye level.
            floorY = if (h.y > 0.9f) 0f else h.y - STANDING_EYE
            standingEye = h.y - floorY
            groundOffset = 0f
        }
        readForward()?.let { headForward = it }

        // Height: your real head in VR; a fixed standing height in PC, lowered by keys.
        val eye = updateGround(dt, (h?.y?.minus(floorY)) ?: STANDING_EYE, pc)
        crouch += ((if (pc) KeyInput.crouchTarget else 0f) - crouch) * (1f - exp(-12f * dt))
        input.headHeight = eye - crouch
        input.airborne = jumpY > 0.12f || eye - standingEye > 0.12f
        input.forwardX = headForward.x
        input.forwardZ = headForward.z

        // Cup: in your hand in VR; in front of you with Z/C tilt on PC.
        val held = if (pc) null else readCup()
        cupPosition = held?.first
        val rot = held?.second
        if (rot != null) {
            if (calibrate || uprightInverse == null) uprightInverse = rot.conjugate()
            cupRelativeRotation = (rot * uprightInverse!!).normalize()
            input.cupTiltDeg = tiltDegrees(cupRelativeRotation)
        } else {
            val keyTilt = if (pc) KeyInput.tiltDeg else 0f
            uprightInverse = null
            cupSource = if (pc) "keys" else "none (hold up your right hand)"
            cupRelativeRotation = Quat(Vector3(0f, 0f, 1f), Math.toRadians(-keyTilt.toDouble()).toFloat())
            input.cupTiltDeg = kotlin.math.abs(keyTilt)
        }
        // Smoothed speed so a single noisy frame is not a "jerk".
        val pos = cupPosition
        val speed = if (pos != null && lastCup != null && dt > 0f) (pos - lastCup!!).length() / dt else 0f
        input.cupSpeed += (speed - input.cupSpeed) * (1f - exp(-8f * dt))
        lastCup = pos

        val hm = home
        input.headLocalX = if (h != null && hm != null) h.x - hm.x else 0f
        input.headLocalZ = if (h != null && hm != null) h.z - hm.z else 0f

        input.palmOut = if (pc) KeyInput.palmWanted else readPalm(h)

        // Travel: WASD on PC; the left stick (with a dead zone) in VR.
        if (pc) {
            input.moveX = KeyInput.moveX
            input.moveY = KeyInput.moveY
            turnStick = 0f
            aimStick = 0f
            leftPinch = 0f
        } else {
            val lx = leftX
            val ly = leftY
            val live = lx * lx + ly * ly > 0.04f
            input.moveX = if (live) lx else 0f
            input.moveY = if (live) ly else 0f
            aimStick = ly
            turnStick = rightX
            leftPinch = hands.latestData?.leftPinch?.let { if (it.isReady) it.pinchValue else 0f } ?: 0f
        }

        logTimer -= dt
        if (logTimer <= 0f) {
            logTimer = 3f
            Log.i(TAG, "mode=${if (pc) "PC" else "VR"} head=$h cup=$cupSource hmd=${hmd.supportState} ctrl=${controllers.supportState} hand=${hands.supportState}")
        }
    }

    /** Pose of the right hand or controller in root space, for aiming a teleport. */
    fun aimPose(): Vector3? = cupPosition

    /**
     * Keeps your feet on the street whatever the camera does. In VR, rising well above standing
     * height for a moment becomes a jump that lands, and sinking below a deep crouch pushes the
     * ground down with you, so you never go through it. On PC the camera height means nothing (the
     * emulator's Q/E fly it): you always stand at 1.6 m. Space/trigger adds a jump on top.
     * Returns eye height above the street.
     */
    private fun updateGround(dt: Float, rawEye: Float, pc: Boolean): Float {
        var eye = rawEye - groundOffset
        if (pc) {
            standingEye = STANDING_EYE
            groundOffset = rawEye - STANDING_EYE
            eye = STANDING_EYE
        }
        if (eye < CROUCH_MIN) {
            groundOffset = rawEye - CROUCH_MIN
            eye = CROUCH_MIN
        }
        if (eye > standingEye + 0.12f) {
            aboveTime += dt
            if (aboveTime > 0.35f) {
                // Gravity: fall back to standing height.
                fallSpeed += GRAVITY * dt
                val fall = minOf(fallSpeed * dt, eye - standingEye)
                groundOffset += fall
                eye -= fall
            }
        } else {
            aboveTime = 0f
            fallSpeed = 0f
        }
        if (KeyInput.consumeJump() && jumpY == 0f) jumpSpeed = JUMP_SPEED
        if (jumpY > 0f || jumpSpeed > 0f) {
            jumpY += jumpSpeed * dt
            jumpSpeed -= GRAVITY * dt
            if (jumpY <= 0f) {
                jumpY = 0f
                jumpSpeed = 0f
            }
        }
        return eye + jumpY
    }

    private fun readForward(): Vector3? {
        if (hmd.supportState != DataProvider.SupportState.SUPPORTED) return null
        val pose = hmd.latestData?.hmdPose ?: return null
        val r = root.convertRotationFrom(pose.rotation, null)
        headRotation = r
        val f = r.rotateVector(Vector3(0f, 0f, -1f))
        val len = sqrt(f.x * f.x + f.z * f.z)
        // Looking straight down has no useful heading; keep the previous one.
        if (len < 0.2f) return null
        return Vector3(f.x / len, 0f, f.z / len)
    }

    private fun readHead(): Vector3? {
        if (hmd.supportState != DataProvider.SupportState.SUPPORTED) return null
        val pose = hmd.latestData?.hmdPose ?: return null
        val p = pose.position
        // The first frames can report an all-zero pose before tracking settles.
        if (p.x == 0f && p.y == 0f && p.z == 0f) return null
        return root.convertPositionFrom(p, null)
    }

    /**
     * VR STOP: your free (left) hand or controller raised to about shoulder height and pushed out
     * the way you're looking. Sets [palmPosition] so a hand can be drawn there.
     */
    private fun readPalm(head: Vector3?): Boolean {
        palmPosition = null
        if (head == null) return false
        val controller = if (controllers.supportState == DataProvider.SupportState.SUPPORTED) controllers.latestData?.left?.position else null
        val hand = controller ?: if (hands.supportState == DataProvider.SupportState.SUPPORTED) hands.latestData?.left?.get(HandJoint.Index.PALM)?.position else null
        val p = root.convertPositionFrom(hand ?: return false, null)
        val ahead = (p.x - head.x) * headForward.x + (p.z - head.z) * headForward.z
        if (ahead < 0.35f || head.y - p.y > 0.45f) return false
        palmPosition = p
        return true
    }

    /** Right controller first, then the right palm. Returns (position, rotation) in root space. */
    private fun readCup(): Pair<Vector3, Quat>? {
        if (controllers.supportState == DataProvider.SupportState.SUPPORTED) {
            controllers.latestData?.right?.let {
                cupSource = "controller"
                return root.convertPositionFrom(it.position, null) to root.convertRotationFrom(it.rotation, null)
            }
        }
        if (hands.supportState == DataProvider.SupportState.SUPPORTED) {
            hands.latestData?.right?.let { hand ->
                val palm = hand.get(HandJoint.Index.PALM)
                cupSource = "hand"
                return root.convertPositionFrom(palm.position, null) to root.convertRotationFrom(palm.rotation, null)
            }
        }
        return null
    }

    /** Angle between world up and the cup's up axis. */
    private fun tiltDegrees(q: Quat): Float {
        val up = q.rotateVector(Vector3(0f, 1f, 0f))
        val len = sqrt(up.x * up.x + up.y * up.y + up.z * up.z).coerceAtLeast(1e-5f)
        return Math.toDegrees(acos((up.y / len).coerceIn(-1f, 1f).toDouble())).toFloat()
    }
}
