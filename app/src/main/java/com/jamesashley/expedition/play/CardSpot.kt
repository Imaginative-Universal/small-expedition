package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A mountain as one eye sees it: how far away the nearest drawn rock, snow or cloud is in each direction. Made from the triangles
 * that are drawn ([pos], nine numbers each, in the mountain's frame, its foot at [foot], turned [yaw]), so it knows ledges, trimming and
 * cloud too. [posts], in the room's frame: where flags, climbers and tents stand up from the rock. Some milliseconds to make: never
 * on the main thread every frame. No SDK; any thread.
 */
internal class Sight(pos: FloatArray, foot: P3, yaw: Float, val eye: P3, posts: List<P3> = emptyList()) {
    /** The way to the foot, level: radians, 0 is -z, positive to the left. */
    val ahead = atan2(-(foot.x - eye.x), -(foot.z - eye.z))
    private val rx = cos(ahead); private val rz = -sin(ahead); private val fx = -sin(ahead); private val fz = -cos(ahead)
    private val far = FloatArray(ACROSS * UP) { NONE }

    init {
        val c = cos(yaw); val s = sin(yaw); val u = FloatArray(3); val v = FloatArray(3); val w = FloatArray(3)
        var i = 0
        while (i + 8 < pos.size) {
            var gone = false
            for (k in 0..2) {
                val x = pos[i + k * 3]; val z = pos[i + k * 3 + 2]
                val dx = foot.x + c * x + s * z - eye.x; val dz = foot.z - s * x + c * z - eye.z
                w[k] = dx * fx + dz * fz; if (w[k] < 0.05f) gone = true
                u[k] = ((dx * rx + dz * rz) / w[k] + WIDE) / CELL; v[k] = ((foot.y + pos[i + k * 3 + 1] - eye.y) / w[k] + LOW) / CELL
            }
            if (!gone) fill(u, v, w)
            i += 9
        }
        for (p in posts) {
            val dx = p.x - eye.x; val dz = p.z - eye.z; val n = dx * fx + dz * fz - POST; if (n < 0.05f) continue
            val a = dx * rx + dz * rz; val b = p.y - eye.y; w.fill(n)
            for (half in 0..1) {
                u[0] = ((a - POST) / n + WIDE) / CELL; v[0] = (b / n + LOW) / CELL; u[1] = ((a + POST) / n + WIDE) / CELL; v[1] = ((b + TALL) / n + LOW) / CELL
                u[2] = if (half == 0) u[1] else u[0]; v[2] = if (half == 0) v[0] else v[1]; fill(u, v, w)
            }
        }
    }

    /** One triangle, its rim half a cell wider than it is; the nearest corner stands for all of it, so the answer errs to the near side. */
    private fun fill(u: FloatArray, v: FloatArray, w: FloatArray) {
        val i0 = max(0, (min(u[0], min(u[1], u[2])) - 0.5f).toInt()); val i1 = min(ACROSS - 1, (max(u[0], max(u[1], u[2])) + 0.5f).toInt())
        val j0 = max(0, (min(v[0], min(v[1], v[2])) - 0.5f).toInt()); val j1 = min(UP - 1, (max(v[0], max(v[1], v[2])) + 0.5f).toInt())
        val near = min(w[0], min(w[1], w[2])); val turn = if ((u[1] - u[0]) * (v[2] - v[0]) - (u[2] - u[0]) * (v[1] - v[0]) < 0f) -1f else 1f
        for (j in j0..j1) for (i in i0..i1) {
            val o = j * ACROSS + i; if (far[o] <= near) continue
            var within = true
            for (k in 0..2) { val n = (k + 1) % 3; val ex = u[n] - u[k]; val ey = v[n] - v[k]
                if (turn * (ex * (j + 0.5f - v[k]) - ey * (i + 0.5f - u[k])) < -0.75f * hypot(ex, ey)) { within = false; break } }
            if (within) far[o] = near
        }
    }

    /** How much further than the point [x], [y], [z] the first drawn thing in its direction is, metres: negative before it, [NONE] when there is nothing. */
    fun behind(x: Float, y: Float, z: Float): Float {
        val dx = x - eye.x; val dz = z - eye.z; val w = dx * fx + dz * fz; if (w < 0.05f) return NONE
        val i = (((dx * rx + dz * rz) / w + WIDE) / CELL).toInt(); val j = (((y - eye.y) / w + LOW) / CELL).toInt()
        if (i !in 0 until ACROSS || j !in 0 until UP) return NONE
        val d = far[j * ACROSS + i]; return if (d == NONE) NONE else d - w
    }

    companion object {
        const val NONE = 1e6f
        /** What stands on a ledge: so far to each side and toward the eye, and so high, metres (a flag's pole is 0.08). */
        private const val POST = 0.045f; private const val TALL = 0.10f
        /** The picture's half width, how far it goes down, and its cells: tangents of the angles from the level way ahead. */
        private const val WIDE = 2.2f; private const val LOW = 2.4f; private const val CELL = 0.025f
        private const val ACROSS = 176; private const val UP = 140
    }
}

/**
 * Where a card may stand beside a mountain: nearer to the eye than anything drawn behind it, not over what must be seen ([keep]), the
 * whole of it within [TURN] of what the player looks at, and as far beside the mountain's outline as that leaves room for; if there is
 * no such place beside it, below, in front of the foot. No SDK.
 */
internal object CardSpot {
    /** A ball that no card may cover. */
    class Ball(val at: P3, val r: Float)
    /** The card's middle; [turn]: from the point looked at to its furthest corner, radians; [over]: how much of it has rock behind it, 0..1; [covers]: balls of `keep` it hides. */
    class Spot(val at: P3, val turn: Float, val over: Float, val covers: Int, val cost: Float)

    /** The most a player should have to turn from the summit to the far corner of the card, radians. */
    const val TURN = 0.96f
    /** How much nearer than the rock a card stands, metres. */
    const val NEARER = 0.03f
    /** From the eye to a card's middle, level: a seated arm reaches all of it. And its middle under the eye. */
    private val AWAY = floatArrayOf(0.38f, 0.42f, 0.46f, 0.50f, 0.54f, 0.58f); private const val HIGH = -0.06f; private const val DEEP = 0.42f

    /** For a card [w] x [h] metres; [look]: what the player looks at; [side]: 1 rather to the left, -1 rather to the right. */
    fun find(sight: Sight, w: Float, h: Float, look: P3, keep: List<Ball>, side: Float, away: FloatArray = AWAY): Spot? {
        val e = sight.eye; val mid = atan2(-(look.x - e.x), -(look.z - e.z)); var best: Spot? = null
        for (d in away) for (i in -STEPS..STEPS) {
            val a = mid + i * STEP
            var y = -HIGH
            while (y >= -DEEP - 0.001f) {
                val cost0 = 0.6f * abs(-y - 0.12f) + 0.6f * abs(d - 0.46f) + if (i * side < 0f) 0.10f else 0f
                if (best == null || cost0 < best.cost) judge(sight, P3(e.x - sin(a) * d, e.y + y, e.z - cos(a) * d), w, h, look, keep, cost0, best?.cost ?: 1e9f)?.let { best = it }
                y -= 0.04f
            }
        }
        return best
    }

    private fun judge(sight: Sight, c: P3, w: Float, h: Float, look: P3, keep: List<Ball>, cost0: Float, limit: Float): Spot? {
        val e = sight.eye; val a = atan2(e.x - c.x, e.z - c.z); val rx = cos(a); val rz = -sin(a); val nx = sin(a); val nz = cos(a)
        // The far corner first: it costs least to know.
        val lx = look.x - e.x; val ly = look.y - e.y; val lz = look.z - e.z; val ll = hypot(hypot(lx, ly), lz); var turn = 0f
        for (k in 0..3) { val u = if (k < 2) -w / 2 else w / 2; val v = if (k % 2 == 0) -h / 2 else h / 2; val x = c.x + rx * u - e.x; val y = c.y + v - e.y; val z = c.z + rz * u - e.z
            turn = max(turn, acos(((x * lx + y * ly + z * lz) / (ll * hypot(hypot(x, y), z))).coerceIn(-1f, 1f))) }
        var cost = cost0 + 0.7f * turn + 30f * max(0f, turn - TURN); if (cost >= limit) return null
        var covers = 0
        for (b in keep) {
            val x = b.at.x - e.x; val y = b.at.y - e.y; val z = b.at.z - e.z; val toward = x * nx + z * nz; if (toward > -0.02f) continue
            val t = ((c.x - e.x) * nx + (c.z - e.z) * nz) / toward; if (t <= 0f) continue
            val u = (e.x + x * t - c.x) * rx + (e.z + z * t - c.z) * rz; val v = e.y + y * t - c.y; val r = b.r * min(t, 1.5f)
            if (abs(u) < w / 2 + r && abs(v) < h / 2 + r) covers++
        }
        cost += 20f * covers; if (cost >= limit) return null
        var over = 0; val n = (w / GRAIN).toInt() + 1; val m = (h / GRAIN).toInt() + 1
        for (j in 0..m) for (i in 0..n) {
            val u = (w + 2 * RIM) * (i.toFloat() / n - 0.5f); val v = (h + 2 * RIM) * (j.toFloat() / m - 0.5f)
            val b = sight.behind(c.x + rx * u, c.y + v, c.z + rz * u); if (b < NEARER) return null
            if (b < 1f) over++
        }
        val share = over.toFloat() / ((n + 1) * (m + 1)); cost += 0.8f * share
        return if (cost < limit) Spot(c, turn, share, covers, cost) else null
    }
    private const val STEPS = 26; private const val STEP = (PI / 90).toFloat()
    /** How finely a card is looked at, and how far round it, metres. */
    private const val GRAIN = 0.02f; private const val RIM = 0.01f
}
