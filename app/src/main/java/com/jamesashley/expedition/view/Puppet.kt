package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Draws with [paint], times [k] for a darker shade of the same colour, or part of the way ([snow]) to snow. */
internal fun Pen.paint(paint: Paint, k: Float = 1f, snow: Float = 0f) = color(
    (paint.r + (Paint.SNOW.r - paint.r) * snow) * k, (paint.g + (Paint.SNOW.g - paint.g) * snow) * k, (paint.b + (Paint.SNOW.b - paint.b) * snow) * k)

/**
 * One of the six (or Hob, 6) as a jointed figure, moved by code (rule 16). Set what it does with [follow] or by hand (the title),
 * then [step] once a frame and [draw]. A pose is [N] numbers in millimetres and radians, in a frame with the feet at the
 * origin, z the way they face, x to their left. Changing state blends from the pose shown to the new one.
 */
internal class Puppet(val id: Int) {
    var state = ClimberState.Tent
    var x = 0f; var y = 0f; var z = 0f
    private var tx = 0f; private var ty = 0f; private var tz = 0f
    /** The way they should face. */
    var faceX = 0f; var faceZ = 1f
    private var yaw = 0f
    var slope = 0f; var walked = 0f; var clock = 0f; var grip = 1f; var left = 1f; var cheer = 0f; var wave = 0f
    var onRope = false; var ropeT = 0.5f
    var pointing: P3? = null; var gazing: P3? = null
    /** Swells while a pinch would grab them. */
    var hover = false
    /** A gust has been announced or blows. */
    var windy = false
    /** 0 not there .. 1 full size. */
    var size = 0f
        private set
    /** Fall: has come to rest (true for one frame in [landed]). */
    var landed = false
        private set
    private var down = false

    private val p = FloatArray(N); private val from = FloatArray(N); private var blend = 1f
    private var shown = ClimberState.Tent; private var moving = 0f; private var lastWalked = 0f
    private var swell = 1f; private var pop = 0f; private var fresh = true
    private var spin = 0f; private var waveK = 0f; private var pointK = 0f; private var gazeK = 0f
    private val v = FloatArray(3)
    private val parka = Paint.parkas.getOrElse(id) { Paint.hob }
    private val build = when (id) { BRAM -> 1.08f; DOT -> 0.85f; else -> 1f }
    /** How often and how high they bob. */
    private val beat = when (id) { BRAM -> 0.5f; DOT -> 2f; else -> 1f }
    private val lift = if (id == BRAM) 1.5f else 1f

    fun follow(c: Climber) {
        state = c.state; clock = c.clock; place(c.at.x, c.at.y, c.at.z)
        faceX = c.facing.x; faceZ = c.facing.z; slope = c.slope; walked = c.walked; grip = c.grip; left = c.left
        cheer = c.cheer; wave = c.wave; onRope = c.rope >= 0; ropeT = c.ropeT; pointing = c.pointing; gazing = c.gazing
    }

    fun place(ax: Float, ay: Float, az: Float) { tx = ax; ty = ay; tz = az }

    val hanging get() = state == ClimberState.Dangle || state == ClimberState.Held

    /** [t] a steady clock; [eye] the player's, whom they look up at now and then. */
    fun step(t: Float, dt: Float, eye: Vector3) {
        val here = state != ClimberState.Tent
        if (here && size < 0.02f) { fresh = true; pop = 0f }
        size = if (here) (size + dt / APPEAR).coerceAtMost(1f) else (size - dt / APPEAR).coerceAtLeast(0f)
        pop += dt
        swell += ((if (hover) 1.22f else 1f) - swell) * (dt / 0.07f).coerceAtMost(1f)
        if (!here) return

        // Where: follow closely, but jump over long gaps (out of the tent, back on a rope).
        val gx = tx - x; val gy = ty - y; val gz = tz - z; val gap = sqrt(gx * gx + gy * gy + gz * gz)
        val before = if (fresh) 0f else gap
        if (fresh || gap > JUMP) { x = tx; y = ty; z = tz } else {
            val k = 1f - exp(-dt / if (state == ClimberState.Fall) 0.015f else 0.05f); x += gx * k; y += gy * k; z += gz * k
        }
        // Hanging, they turn to the player: a call for help should show a face.
        val want = if (hanging) atan2(eye.x - x, eye.z - z) else atan2(faceX, faceZ)
        if (fresh) yaw = want else {
            var d = (want - yaw) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU
            yaw += d * (dt / 0.12f).coerceAtMost(1f)
        }
        val pace = abs(walked - lastWalked) / dt.coerceAtLeast(1e-3f); lastWalked = walked
        moving += ((if (pace > 0.002f) 1f else 0f) - moving) * (dt / 0.10f).coerceAtMost(1f)

        landed = false
        if (state == ClimberState.Fall) {
            if (clock > 0.4f && before / dt.coerceAtLeast(1e-3f) < 0.03f) { if (!down) landed = true; down = true }
        } else down = false

        if (state != shown || fresh) { p.copyInto(from); blend = if (fresh) 1f else 0f; shown = state; if (state != ClimberState.Fall) spin = 0f }
        blend = (blend + dt / BLEND).coerceAtMost(1f)
        fresh = false

        pose(t, dt)
        turnTo(t, dt, eye)
        if (blend < 1f) { val k = smooth(blend); for (i in 0 until N) p[i] = from[i] + (p[i] - from[i]) * k }
    }

    private fun hand(right: Boolean, a: Float, b: Float, c: Float, k: Float = 1f) {
        val o = if (right) HAND_R else HAND_L
        p[o] += (a - p[o]) * k; p[o + 1] += (b - p[o + 1]) * k; p[o + 2] += (c - p[o + 2]) * k
    }
    private fun foot(right: Boolean, a: Float, b: Float, c: Float, tip: Float = 0f) {
        val o = if (right) FOOT_R else FOOT_L
        p[o] = a; p[o + 1] = b; p[o + 2] = c; p[o + 3] = tip
    }

    /** The whole pose for [state], written to [p]. */
    private fun pose(t: Float, dt: Float) {
        val own = t + id * 1.37f
        p.fill(0f)
        p[HIP] = 6.2f; p[NOD] = 0.24f; p[TALL] = 1f
        foot(false, 2.5f, 0f, 0f); foot(true, -2.5f, 0f, 0f)
        hand(false, 6.4f, 7f, 1.5f); hand(true, -6.4f, 7f, 1.5f)
        when (state) {
            ClimberState.Tent -> {}
            ClimberState.Wait -> rest(own, moving)
            ClimberState.Walk -> walk(own, 1f)
            ClimberState.Tug -> if (moving > 0.5f) walk(own, 1f) else tug(own)
            ClimberState.Crouch -> crouch(own)
            ClimberState.Dangle, ClimberState.Held -> dangle(own)
            ClimberState.Fall -> fall(own, dt)
            ClimberState.Cheer -> cheers(own)
            else -> rest(own, moving)
        }
    }

    private fun rest(t: Float, go: Float) {
        if (go > 0.5f) { walk(t, 0f); return }
        val sway = sin(t * 1.9f * beat)
        p[HIP] += (0.5f + 0.5f * sin(t * 3.8f * beat)) * 0.9f * lift
        p[ROLL] = 0.07f * sway; p[HIP_X] = 0.5f * sway
        // Thumbs in the pack's straps.
        hand(false, 4.9f, 11f, 4.2f); hand(true, -4.9f, 11f, 4.2f)
        if (id == ADA) { hand(true, -6.6f, 8f, 1f) } // the leader, one fist on the hip
        if (id == FITZ) {
            p[HIP] = 2.4f; p[LEAN] = -0.12f; p[TALL] = 0.94f
            foot(false, 2.6f, 0.4f, 7f, -0.6f + 0.25f * sin(t * 3f)); foot(true, -2.6f, 0.4f, 7f, -0.6f - 0.25f * sin(t * 3f))
            hand(false, 4f, 4.4f, 5f); hand(true, -4f, 4.4f, 5f)
        }
        if (id == DOT) { p[HOP] = max(0f, sin(t * 5.2f)) * 1.8f }
        if (id == EVAN && windy) { crouch(t); hand(false, 5.4f, 14f, 4f); hand(true, -5.4f, 14f, 4f) }
        if (cheer > 0f) cheers(t)
    }

    private fun walk(t: Float, rope: Float) {
        val a = walked / STRIDE * TAU * (if (beat > 1f) 1.4f else if (beat < 1f) 0.75f else 1f) + id
        val s = sin(a); val c = cos(a); val narrow = if (rope > 0f && onRope) 1f else 0f
        val hill = if (onRope) slope.coerceIn(-1.3f, 1.3f) else 0f
        val wide = 2.5f - 1.5f * narrow
        val zl = 4f * s; val zr = -4f * s
        foot(false, wide, max(0f, c) * 3f + hill * zl, zl, -0.5f * hill + 0.5f * max(0f, -s) * max(0f, c))
        foot(true, -wide, max(0f, -c) * 3f + hill * zr, zr, -0.5f * hill + 0.5f * max(0f, s) * max(0f, -c))
        p[HIP] = 6f + abs(c) * 1.3f * lift - abs(hill) * 0.8f
        p[ROLL] = 0.13f * s * lift; p[TWIST] = -0.16f * s
        p[LEAN] = (0.12f + 0.34f * hill).coerceIn(-0.22f, 0.5f)
        if (narrow > 0f) {
            // Arms out like a tightrope walker; hand over hand where it is steep.
            val see = sin(a * 0.5f)
            hand(false, 10.5f, 14f + 4.5f * see, 1f); hand(true, -10.5f, 14f - 4.5f * see, 1f)
            val climb = smooth((hill - 0.35f) / 0.35f)
            if (climb > 0f) {
                val r1 = 7.5f + 2.2f * s; val r2 = 7.5f - 2.2f * s
                hand(false, 1.2f, hill * r1 + 4f, r1, climb); hand(true, -1.2f, hill * r2 + 4f, r2, climb)
            }
        } else { hand(false, 6.2f, 7.5f, -4f * s); hand(true, -6.2f, 7.5f, 4f * s) }
        if (id == EVAN && onRope && ropeT < 0.15f) p[NOD] = -0.55f
        if (cheer > 0f) { hand(false, 9f + sin(t * 13f), 21f, 1f); hand(true, -9f + sin(t * 13f), 21f, 1f); p[NOD] = 0.45f; p[MOUTH] = 1f }
    }

    private fun tug(t: Float) {
        val k = 0.5f + 0.5f * sin(t * 11f); val hill = slope.coerceIn(-1.5f, 1.5f)
        foot(false, 1.6f, 1f + hill * 3f, 3.4f, -0.7f); foot(true, -1.6f, 0f, -2.6f, 0f)
        p[HIP] = 5f - 0.8f * k; p[HIP_Z] = -2.5f * k; p[LEAN] = 0.1f - 0.72f * k
        val r = 7.6f - 2.4f * k
        hand(false, 0.9f, hill * r + 4.5f, r + 1f); hand(true, -0.9f, hill * r + 4.5f, r - 0.6f)
        p[NOD] = 0.3f + 0.25f * k; p[TURN] = 0.35f * sin(t * 5.5f); p[MOUTH] = 0.6f * k
    }

    private fun crouch(t: Float) {
        val fear = 1f - grip.coerceIn(0f, 1f); val creep = sin(walked / STRIDE * TAU)
        val hill = if (onRope) slope.coerceIn(-1.3f, 1.3f) else 0f; val near = if (onRope) 1f else 2.2f
        foot(false, near, hill * (2.4f + creep), 2.4f + creep); foot(true, -near, hill * (-2.8f - creep), -2.8f - creep)
        p[HIP] = 3.1f + 0.3f * sin(t * 23f) * fear; p[TALL] = 0.88f; p[LEAN] = 0.62f
        p[ROLL] = 0.10f * sin(t * 4.1f) + 0.34f * fear * sin(t * 8.7f)
        hand(false, 1f, hill * 7.5f + 2f, 7.5f); hand(true, -1f, hill * 5.4f + 2f, 5.4f)
        p[NOD] = 0.55f; p[TURN] = 0.5f * sin(t * 1.7f); p[MOUTH] = if (fear > 0.4f) 0.8f else 0f
    }

    private fun dangle(t: Float) {
        val safe = state == ClimberState.Held; val kick = if (safe) 0.35f else 1f
        val panic = if (safe) 0f else 1f - left.coerceIn(0f, 1f)
        p[HIP] = -24.5f; p[SWING] = (0.2f + 0.12f * panic) * kick * sin(t * (2.6f + 2f * panic))
        val a = t * (8f + 5f * panic)
        foot(false, 2.6f + kick, -30.5f + 1.6f * sin(a + 1f) * kick, 4.6f * sin(a) * kick, 0.7f)
        foot(true, -2.6f - kick, -30.5f + 1.6f * sin(a + 4f) * kick, -4.6f * sin(a) * kick, 0.7f)
        // Both mitts on the rope, along it whichever way the body has turned.
        val along = atan2(faceX, faceZ) - yaw
        val hx = sin(along); val hz = cos(along); val side = if (hx < 0f) -1f else 1f
        val sx = max(abs(hx) * 6.5f, 5f)
        hand(false, sx, 0f, hz * side * 6.5f); hand(true, -sx, 0f, -hz * side * 6.5f)
        val call = if (safe) 0f else smooth((sin(t * 2.3f) - 0.25f) * 3f)
        if (call > 0f) hand(true, -12f - 2f * sin(t * 16f), -7f + 3f * cos(t * 16f), 4f, call)
        p[NOD] = 0.3f; p[MOUTH] = if (safe) 0f else 0.5f + 0.5f * sin(t * 9f)
    }

    private fun fall(t: Float, dt: Float) {
        if (!down) {
            spin += dt * 9.5f; p[SPIN] = spin % TAU
            p[HIP] = 6.4f; p[LEAN] = 0.75f; p[TALL] = 0.85f; p[NOD] = -0.35f; p[MOUTH] = 1f
            foot(false, 2.8f, 8.4f, 6.8f, -0.8f); foot(true, -2.8f, 8.4f, 6.8f, -0.8f)
            hand(false, 3.6f, 10f, 8f); hand(true, -3.6f, 10f, 8f)
        } else {
            // Sits in the dust, then pats it off.
            val pat = sin(t * 15f)
            p[HIP] = 2.6f; p[LEAN] = 0.1f; p[ROLL] = 0.08f * pat
            foot(false, 3.2f, 0.4f, 6.6f, -0.8f); foot(true, -3.2f, 0.4f, 6.6f, -0.8f)
            hand(false, 5.6f, 7f + 2f * pat, 4.4f); hand(true, -5.6f, 7f - 2f * pat, 4.4f)
            p[NOD] = 0.1f; p[TURN] = 0.6f * sin(t * 6f)
        }
    }

    private fun cheers(t: Float) {
        val hop = abs(sin(t * 5.4f)); val high = if (id == DOT) 15f else 7.5f * (if (id == BRAM) 0.6f else 1f)
        p[HOP] = hop * high; p[HIP] = 5.4f + hop * 1.4f; p[ROLL] = 0.16f * sin(t * 5.4f); p[LEAN] = -0.08f
        foot(false, 3f + hop, 0.4f * hop, -1.6f * hop, 0.6f * hop); foot(true, -3f - hop, 0.4f * hop, -1.6f * hop, 0.6f * hop)
        val w = sin(t * 15f)
        hand(false, 9.4f + 1.4f * w, 20f + 2f * hop, 1f); hand(true, -9.4f + 1.4f * w, 20f + 2f * hop, 1f)
        p[NOD] = 0.42f; p[MOUTH] = 1f
    }

    /** What catches their eye turns the head; waving and pointing take the right arm. */
    private fun turnTo(t: Float, dt: Float, eye: Vector3) {
        val calm = state == ClimberState.Wait || state == ClimberState.Cheer
        waveK += ((if (wave > 0f && !hanging && state != ClimberState.Fall) 1f else 0f) - waveK) * (dt / 0.09f).coerceAtMost(1f)
        val to = if (calm) pointing else null
        pointK += ((if (to != null) 1f else 0f) - pointK) * (dt / 0.12f).coerceAtMost(1f)
        val look = gazing
        // Left alone on a ledge, each looks up at the giant from time to time, at their own pace.
        val idle = state == ClimberState.Wait && sin(t * (0.55f + id * 0.07f) + id * 2.1f) > 0.1f
        if (look != null && state != ClimberState.Fall) { sight(look.x, look.y, look.z); gazeK += (1f - gazeK) * (dt / 0.10f).coerceAtMost(1f); p[MOUTH] = max(p[MOUTH], 0.45f * gazeK) }
        else if (wave > 0f || idle || state == ClimberState.Held) { sight(eye.x, eye.y, eye.z); gazeK += (1f - gazeK) * (dt / 0.18f).coerceAtMost(1f) }
        else gazeK += (0f - gazeK) * (dt / 0.18f).coerceAtMost(1f)
        if (look == null && to != null && !(wave > 0f)) { sight(to.x, to.y, to.z); gazeK = max(gazeK, pointK) }
        p[TURN] += (seenYaw - p[TURN]) * gazeK; p[NOD] += (seenNod - p[NOD]) * gazeK
        if (id == FITZ && look == null && (state == ClimberState.Wait || state == ClimberState.Walk)) {
            val back = smooth(1f - abs((t % 4f) - 0.6f) / 0.6f * 1.4f + 0.4f); p[TURN] += (2.3f - p[TURN]) * back; p[TWIST] += 0.4f * back
        }
        if (waveK > 0.01f) {
            hand(true, -12f + 2.6f * sin(t * 13f), 21f, 2.5f, waveK); p[ROLL] += 0.12f * waveK; p[MOUTH] = max(p[MOUTH], 0.7f * waveK)
            p[TWIST] += (seenYaw * 0.5f).coerceIn(-0.6f, 0.6f) * waveK
        }
        if (to != null) { aimAt(to.x, to.y, to.z); reachX = v[0]; reachY = v[1]; reachZ = v[2] }
        if (pointK > 0.01f) {
            // The shoulder the arm grows from, 13 mm toward the place: longer than an arm, as in a poster.
            val right = reachX < 0.15f // the arm on that side, or the big head hides it
            hand(right, (if (right) -4f else 4f) + reachX * 13f, 14f + reachY * 13f, reachZ * 13f, pointK)
            p[TWIST] += (atan2(reachX, reachZ) * 0.4f).coerceIn(-0.7f, 0.7f) * pointK; p[LEAN] += 0.14f * pointK
        }
    }
    private var seenYaw = 0f; private var seenNod = 0f; private var reachX = 0f; private var reachY = 0f; private var reachZ = 1f

    /** The unit way from the chest to a place, in the figure's frame, in [v]. */
    private fun aimAt(ax: Float, ay: Float, az: Float) {
        val dx = ax - x; val dy = ay - y - 0.017f; val dz = az - z
        val s = sin(yaw); val c = cos(yaw); val l = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        v[0] = (dx * c - dz * s) * l; v[1] = dy * l; v[2] = (dx * s + dz * c) * l
    }
    private fun sight(ax: Float, ay: Float, az: Float) {
        aimAt(ax, ay, az)
        seenYaw = atan2(v[0], v[2]).coerceIn(-1.4f, 1.4f)
        seenNod = atan2(v[1], sqrt(v[0] * v[0] + v[2] * v[2])).coerceIn(-0.6f, 1.05f)
    }

    /** The waist, for the line that joins them: metres. */
    fun waist(to: FloatArray, o: Int) { to[o] = x; to[o + 1] = y + (if (hanging) -0.022f else 0.010f * build); to[o + 2] = z }

    /** [k] 0..1 scales everything in and out; [big] is for the title. */
    fun draw(pen: Pen, t: Float, eye: Vector3, k: Float, big: Float = 1f) {
        val grown = size * (1f + 0.25f * sin(PI.toFloat() * (pop / 0.35f).coerceAtMost(1f)) * (if (state == ClimberState.Tent) 0f else 1f))
        val s = 0.001f * build * swell * grown * k * big
        if (s < 2e-5f) return
        pen.reset()
        // On a rope the boots stand on its top, not in its middle.
        val up = if (onRope && !hanging && state != ClimberState.Fall) ROPE_R else 0f
        pen.frame(x, y + up, z, sin(yaw), cos(yaw), s)
        pen.shift(0f, p[HOP], 0f)
        if (p[SPIN] != 0f) { pen.shift(0f, 10f, 0f); pen.turnX(p[SPIN]); pen.shift(0f, -10f, 0f) }
        if (p[SWING] != 0f) pen.turnZ(p[SWING])

        near = (eye.x - x) * (eye.x - x) + (eye.y - y) * (eye.y - y) + (eye.z - z) * (eye.z - z) < NEAR * NEAR
        // The trunk, and from it the places where arms and legs grow.
        pen.push()
        pen.shift(p[HIP_X], p[HIP], p[HIP_Z]); pen.turnY(p[TWIST]); pen.turnX(p[LEAN]); pen.turnZ(p[ROLL])
        val tall = p[TALL]
        trunk(pen, tall)
        pen.world(4.0f, 7.6f * tall, 0f, v); val lx = v[0]; val ly = v[1]; val lz = v[2]
        pen.world(-4.0f, 7.6f * tall, 0f, v); val rx = v[0]; val ry = v[1]; val rz = v[2]
        pen.world(2.3f, 0.2f, 0f, v); val ax = v[0]; val ay = v[1]; val az = v[2]
        pen.world(-2.3f, 0.2f, 0f, v); val bx = v[0]; val by = v[1]; val bz = v[2]
        pen.shift(0f, 8.6f * tall + 5.4f, 0.4f); pen.turnZ(-p[ROLL] * 0.6f); pen.turnY(p[TURN] - p[TWIST]); pen.turnX(-p[NOD] - p[LEAN] * 0.75f)
        head(pen, t)
        pen.pop()
        arm(pen, lx, ly, lz, HAND_L, 1f); arm(pen, rx, ry, rz, HAND_R, -1f)
        leg(pen, ax, ay, az, FOOT_L); leg(pen, bx, by, bz, FOOT_R)
    }

    private fun trunk(pen: Pen, tall: Float) {
        pen.push(); pen.turnX(-PI.toFloat() / 2) // the lathe's axis upright
        body[6] = 8.8f * tall; body[4] = 5f * tall
        tones(0, parka, 0.5f); tones(1, parka, 1f); tones(2, parka, 1f)
        pen.lathe(0f, 0f, 0f, body, 4, if (near) 9 else 7, 1f, 0.88f, tone)
        pen.pop()
        val heavy = if (id == BRAM) 1.5f else 1f
        pen.paint(Paint.INK)
        val back = -4.4f - 2f * heavy
        pen.box(0f, 3.6f * heavy + 0.4f, back, 3.3f * (0.6f + 0.4f * heavy), 3.7f * heavy, 2f * heavy)
        pen.paint(Paint.CANVAS)
        if (id == BRAM) {
            pen.tube(-5.4f, 12.6f, back, 5.4f, 12.6f, back, 1.9f, 1.9f, 7, 3)
            pen.paint(Paint.BRASS); pen.ball(5.4f, 4f, back, 1.4f, 2.4f, 2.2f, 6, 2) // the pan
        } else pen.tube(-4.2f, -0.9f, back + 0.4f, 4.2f, -0.9f, back + 0.4f, 1.5f, 1.5f, 6, 3)
        if (id == ADA) {
            // An ice axe across the pack.
            pen.tube(-4.6f, -1f, back - 2.4f, 3.6f, 11f, back - 2.4f, 0.6f, 0.6f, 4)
            pen.paint(Paint.BRASS); pen.tube(0.6f, 12.8f, back - 2.4f, 6.4f, 8.6f, back - 2.4f, 0.9f, 0.4f, 4, 3)
        }
        if (id == FITZ) {
            pen.paint(Paint.BRASS)
            pen.tube(-5.2f, 7.6f, back, -5.2f, 8.8f, back, 1.9f, 0.7f, 6, 2); pen.tube(-5.2f, 2.6f, back, -5.2f, 3.6f, back, 1.9f, 1.9f, 6, 1)
            pen.shade = false; pen.paint(Paint.YELLOW); pen.tube(-5.2f, 3.6f, back, -5.2f, 7.6f, back, 1.5f, 1.5f, 6); pen.shade = true
        }
    }

    private fun head(pen: Pen, t: Float) {
        for (i in 0..2) tones(i, parka, 1f)
        tones(3, Paint.SNOW, 1f); tones(4, Paint.SNOW, 0.8f); tones(5, Paint.CANVAS, 1f)
        pen.lathe(0f, 0f, 0f, HOOD, 7, if (near) 11 else 8, 1f, 1f, tone)
        if (id == CORA || id == DOT) { pen.paint(Paint.SNOW); val r = if (id == DOT) 3f else 2.4f; pen.ball(0f, 8.2f, -1.6f, r, r, r, 7, 3) }
        if (id == EVAN) {
            // Goggles pushed up on the hood.
            pen.push(); pen.turnX(-0.98f)
            pen.paint(Paint.INK); pen.box(0f, 0f, 7.7f, 5.2f, 1.7f, 0.5f)
            pen.paint(Paint.BRASS); pen.disc(2.4f, 0f, 8.35f, 1.8f, 1.4f, 6); pen.disc(-2.4f, 0f, 8.35f, 1.8f, 1.4f, 6)
            pen.pop()
        }
        // The face, only when it can be seen.
        pen.world(0f, 0f, 0f, v); val ox = v[0]; val oy = v[1]; val oz = v[2]
        pen.world(0f, 0f, 1f, v)
        if (!pen.faces(ox, oy, oz, v[0] - ox, v[1] - oy, v[2] - oz)) return
        val blink = (t * 0.31f + id * 0.37f) % 1f
        val lid = if (blink < 0.035f || hanging && p[MOUTH] > 0.9f) 0.2f else 1f
        val wide = if (p[MOUTH] > 0.4f) 1.15f else 1f
        pen.paint(Paint.INK)
        pen.disc(2.15f, 0.5f, 6.95f, 0.95f * wide, 1.3f * wide * lid, 6); pen.disc(-2.15f, 0.5f, 6.95f, 0.95f * wide, 1.3f * wide * lid, 6)
        if (p[MOUTH] > 0.15f) pen.disc(0f, -2f, 6.95f, 0.75f + 0.45f * p[MOUTH], 1.25f * p[MOUTH], 6)
        else pen.disc(0f, -1.7f, 6.95f, 0.85f, 0.28f, 4)
        pen.paint(Paint.ROSE)
        pen.disc(3.65f, -1.5f, 6.55f, 0.9f, 0.65f, 4); pen.disc(-3.65f, -1.5f, 6.55f, 0.9f, 0.65f, 4)
    }

    /** From the shoulder (mesh frame) to the mitt, with the elbow out to [side] and back. */
    private fun arm(pen: Pen, sx: Float, sy: Float, sz: Float, o: Int, side: Float) {
        pen.local(sx, sy, sz, v)
        val ax = v[0]; val ay = v[1]; val az = v[2]; val hx = p[o]; val hy = p[o + 1]; val hz = p[o + 2]
        val dx = hx - ax; val dy = hy - ay; val dz = hz - az; val l = sqrt(dx * dx + dy * dy + dz * dz)
        val bend = ((12f - l) * 0.45f).coerceIn(0.3f, 3.2f)
        val ex = (ax + hx) / 2 + side * bend * 0.8f; val ey = (ay + hy) / 2 - bend * 0.55f; val ez = (az + hz) / 2 - bend * 0.3f
        pen.paint(parka, 0.86f)
        pen.tube(ax, ay, az, ex, ey, ez, 2.2f, 1.95f, if (near) 5 else 4); pen.tube(ex, ey, ez, hx, hy, hz, 1.95f, 1.75f, if (near) 5 else 4)
        pen.paint(Paint.INK); pen.ball(hx, hy, hz, 2.05f, 2.05f, 2.05f, 6, 2)
    }

    private fun leg(pen: Pen, sx: Float, sy: Float, sz: Float, o: Int) {
        pen.local(sx, sy, sz, v)
        val fx = p[o]; val fy = p[o + 1]; val fz = p[o + 2]
        pen.paint(Paint.STONE); pen.tube(v[0], v[1], v[2], fx, fy + 2f, fz, 2.1f, 1.8f, 5)
        pen.push(); pen.shift(fx, fy + 1.7f, fz); pen.turnX(p[o + 3])
        pen.paint(Paint.INK); pen.ball(0f, 0f, 0.7f, 2.2f, 1.7f, 3.3f, 6, 2)
        pen.pop()
    }

    /** Fewer sides beyond arm's reach, where they do not show: it keeps the wind's streaks and ropes within the upload. */
    private var near = true
    private val tone = FloatArray(18)
    private fun tones(i: Int, c: Paint, k: Float) { tone[i * 3] = c.r * k; tone[i * 3 + 1] = c.g * k; tone[i * 3 + 2] = c.b * k }
    private val body = floatArrayOf(-1.4f, 5.9f, 0.4f, 5.7f, 5f, 4.9f, 8.8f, 3.0f)

    companion object {
        const val ADA = 0; const val BRAM = 1; const val CORA = 2; const val DOT = 3; const val EVAN = 4; const val FITZ = 5
        const val ROPE_R = 0.002f
        /** Metres walked in two steps. */
        private const val STRIDE = 0.024f
        private const val APPEAR = 0.25f; private const val BLEND = 0.16f; private const val JUMP = 0.12f; private const val NEAR = 0.9f
        /** The hood from the back to the fur round the face, then the face. */
        private val HOOD = floatArrayOf(-7.6f, 1.7f, -5f, 5.9f, 0.4f, 7.7f, 3.6f, 7.0f, 4.9f, 6.7f, 5.3f, 5.4f, 6.8f, 3.4f)

        // The pose's numbers.
        private const val HIP = 0; private const val HIP_X = 1; private const val HIP_Z = 2; private const val LEAN = 3; private const val ROLL = 4
        private const val TWIST = 5; private const val TALL = 6; private const val HAND_L = 7; private const val HAND_R = 10
        private const val FOOT_L = 13; private const val FOOT_R = 17; private const val TURN = 21; private const val NOD = 22
        private const val HOP = 23; private const val SPIN = 24; private const val SWING = 25; private const val MOUTH = 26
        private const val N = 27
    }
}
