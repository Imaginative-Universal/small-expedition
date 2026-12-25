package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.P3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * From which side the hand of light ([Guide]) comes to a place on the mountain, and how near to the eye it must be drawn so that no rock stands before any of it. Only its
 * fingertips touch the place; the rest lies where the fewest climbers' faces, flags and ledges are behind it. Drawn nearer it is smaller by as much, so the eye sees it
 * in the same place and size. Pure; [plan] takes some milliseconds and belongs on a worker.
 */
internal object Reach {
    /** [from]: the way from the place to the hand in the picture, radians, 0 to the right, up positive; [left]: a left hand; [roll]: how far its picture is turned;
     * [gap]: metres between the place and the fingertips; [pull]: the hand's share of the distance from the eye; [faces]: climbers it covers at the worst moment. */
    class Plan(val from: Float, val left: Boolean, val roll: Float, val gap: Float, val pull: Float, val faces: Int, val cost: Float)
    /** Something that is better not covered: its middle, its radius and how bad it is; [FACE] for a climber. */
    class Thing(val at: P3, val r: Float, val price: Float)
    /**
     * What of a mountain stands first before [eye], from the triangles that are drawn of it ([pos], in its own frame, turned by [yaw] on [foot]): trees, ledges and icicles
     * too. A small picture of depths, made once for a search; asking it costs next to nothing.
     */
    class Front(pos: FloatArray, foot: P3, yaw: Float, private val eye: P3) {
        private val ahead: P3; private val right: P3; private val up: P3; private val near = FloatArray(SIDE * SIDE)
        init {
            val d = P3(foot.x - eye.x, foot.y + 0.25f - eye.y, foot.z - eye.z); ahead = d * (1f / sqrt(d.x * d.x + d.y * d.y + d.z * d.z).coerceAtLeast(0.05f)); val l = 1f / sqrt(ahead.x * ahead.x + ahead.z * ahead.z).coerceAtLeast(1e-3f)
            right = P3(-ahead.z * l, 0f, ahead.x * l); up = P3(-right.z * ahead.y, right.z * ahead.x - right.x * ahead.z, right.x * ahead.y)
            val c = cos(yaw); val s = sin(yaw); val v = FloatArray(9); var i = 0
            while (i + 8 < pos.size) { var good = true
                for (k in 0..2) { val x = pos[i + k * 3]; val z = pos[i + k * 3 + 2]; val wx = foot.x + c * x + s * z - eye.x; val wy = foot.y + pos[i + k * 3 + 1] - eye.y; val wz = foot.z - s * x + c * z - eye.z
                    val w = wx * ahead.x + wy * ahead.y + wz * ahead.z; if (w < 0.05f) { good = false; break }; val q = 1f / w
                    v[k * 3] = ((wx * right.x + wz * right.z) * q / WIDE + 1f) * SIDE / 2; v[k * 3 + 1] = ((wx * up.x + wy * up.y + wz * up.z) * q / WIDE + 1f) * SIDE / 2; v[k * 3 + 2] = q }
                if (good) fill(v); i += 9 }
        }
        private fun fill(v: FloatArray) {
            val x0 = max(0, min(v[0], min(v[3], v[6])).toInt()); val x1 = min(SIDE - 1, max(v[0], max(v[3], v[6])).toInt()); val y0 = max(0, min(v[1], min(v[4], v[7])).toInt()); val y1 = min(SIDE - 1, max(v[1], max(v[4], v[7])).toInt()); if (x0 > x1 || y0 > y1) return
            val ax = v[3] - v[0]; val ay = v[4] - v[1]; val bx = v[6] - v[0]; val by = v[7] - v[1]; val area = ax * by - ay * bx; val most = max(v[2], max(v[5], v[8]))
            // Smaller than a point of the picture, or seen from its edge: its corners are enough.
            if (abs(area) < 0.5f) { for (k in 0..2) { val x = v[k * 3].toInt(); val y = v[k * 3 + 1].toInt(); if (x in 0 until SIDE && y in 0 until SIDE && v[k * 3 + 2] > near[y * SIDE + x]) near[y * SIDE + x] = v[k * 3 + 2] }; return }
            val inv = 1f / area; val px = ((v[5] - v[2]) * by - (v[8] - v[2]) * ay) * inv; val py = ((v[8] - v[2]) * ax - (v[5] - v[2]) * bx) * inv
            for (y in y0..y1) for (x in x0..x1) { val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]; val a = (dx * by - dy * bx) * inv; val b = (dy * ax - dx * ay) * inv; if (a < 0f || b < 0f || a + b > 1f) continue
                val q = min(most, v[2] + px * dx + py * dy); val o = y * SIDE + x; if (q > near[o]) near[o] = q }
        }
        /** The nearest thing drawn round the place ([x], [y], [z]) as the eye sees it, as a share of its distance: under 1 it is before it; [NONE] without any. */
        fun share(x: Float, y: Float, z: Float): Float {
            val dx = x - eye.x; val dy = y - eye.y; val dz = z - eye.z; val w = dx * ahead.x + dy * ahead.y + dz * ahead.z; if (w < 0.05f) return NONE
            val u = (((dx * right.x + dz * right.z) / w / WIDE + 1f) * SIDE / 2).toInt(); val v = (((dx * up.x + dy * up.y + dz * up.z) / w / WIDE + 1f) * SIDE / 2).toInt(); var q = 0f
            for (j in max(0, v - 1)..min(SIDE - 1, v + 1)) for (i in max(0, u - 1)..min(SIDE - 1, u + 1)) q = max(q, near[j * SIDE + i])
            return if (q <= 0f) NONE else 1f / q / w
        }
        private companion object { const val SIDE = 384; /** The tangent of half its width: 56 degrees. */ const val WIDE = 1.5f }
    }

    /** The hand's place in one moment: its origin, and the picture's right and up, metres. */
    class Pose { var x = 0f; var y = 0f; var z = 0f; var yaw = 0f; var pitch = 0f; var rx = 0f; var rz = 0f; var ux = 0f; var uy = 0f; var uz = 0f; /** The place the fingertips touch, before the pull. */ var px = 0f; var py = 0f; var pz = 0f }

    /** Puts the hand of [flat] or pinch by [p]: [at] is the place it touches, [rim] and [low] how far that reaches from its middle to the side and down in the picture; [big]: its size. */
    fun pose(o: Pose, p: Plan, flat: Boolean, at: P3, rim: Float, low: Float, eye: P3, big: Float) {
        var fx = eye.x - at.x; var fy = eye.y - at.y; var fz = eye.z - at.z; val l = 1f / sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.05f); fx *= l; fy *= l; fz *= l
        o.yaw = atan2(fx, fz); o.pitch = -asin(fy.coerceIn(-1f, 1f)); o.rx = cos(o.yaw); o.rz = -sin(o.yaw); o.ux = fy * o.rz; o.uy = fz * o.rx - fx * o.rz; o.uz = -fy * o.rx
        val c = cos(p.from); val s = sin(p.from); val a = c * (rim + p.gap); val b = s * ((if (s < 0f) low else 0.012f) + p.gap)
        o.px = at.x + o.rx * a + o.ux * b; o.py = at.y + o.uy * b; o.pz = at.z + o.rz * a + o.uz * b
        // From the fingertips back to the hand's origin.
        val tip = if (flat) TIP else 0f; val u = a + c * tip * big; val v = b + s * tip * big
        o.x = at.x + o.rx * u + o.ux * v; o.y = at.y + o.uy * v; o.z = at.z + o.rz * u + o.uz * v
    }
    /** A point of the hand's own picture, metres, as it lies in the player's: to the right. */
    private fun across(p: Plan, x: Float, y: Float): Float { val q = if (p.left) -x else x; return cos(p.roll) * q - sin(p.roll) * y }
    private fun above(p: Plan, x: Float, y: Float): Float { val q = if (p.left) -x else x; return sin(p.roll) * q + cos(p.roll) * y }

    /** Every moment at which the hand is judged: at the start, on the way and at the end. */
    private val GOES = floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)
    /** The way from [at] to [to], [go] 0..1. */
    fun along(at: P3, to: P3, go: Float, arc: Float) = P3(at.x + (to.x - at.x) * go, at.y + (to.y - at.y) * go + arc, at.z + (to.z - at.z) * go)

    /**
     * The best way for a hand that goes from [at] to [to] ([moves]) or stays at [at]. [ledge]: [at] is one's middle, [ledgeTo]: the end is; [rim], [low], [rimTo], [lowTo] as for [pose];
     * [things]: what is seen on the mountain now. Always an answer.
     */
    fun plan(flat: Boolean, moves: Boolean, at: P3, to: P3, rim: Float, low: Float, rimTo: Float, lowTo: Float, gaps: FloatArray, /** How high it goes on its way. */ arc: Float, eye: P3, big: Float, things: List<Thing>, front: Front): Plan {
        val bones = Guide.shape(flat); val body = if (flat) PALM_FROM else PINCH_FROM; val all = ArrayList<Plan>()
        for (d in WAYS) for (hand in 0..1) {
            val from = d * RAD; val left = hand == 1
            // A hand turned further than a wrist goes is not a hand.
            val roll = turn(from - if (left) PI.toFloat() - body else body); if (abs(roll) > MOST) continue
            for (g in gaps) all += judge(Plan(from, left, roll, g, 1f, 0, 0f), flat, moves, at, to, rim, low, rimTo, lowTo, arc, eye, big, things, bones)
        }
        all.sortBy { it.cost }; var best: Plan? = null; val o = Pose()
        for (p in all) {
            val b = best; if (b != null && p.cost >= b.cost) break
            val pull = pull(p, flat, moves, at, to, rim, low, rimTo, lowTo, arc, eye, big, bones, front, o); val cost = p.cost + NEAR * (1f - pull) + if (pull < LEAST) 20f else 0f
            if (b == null || cost < b.cost) best = Plan(p.from, p.left, p.roll, p.gap, pull, p.faces, cost)
        }
        return best!!
    }

    private fun judge(p: Plan, flat: Boolean, moves: Boolean, at: P3, to: P3, rim: Float, low: Float, rimTo: Float, lowTo: Float, arc: Float, eye: P3, big: Float, things: List<Thing>, bones: FloatArray): Plan {
        val o = Pose(); var worst = 0; var cost = 0f; val s = sin(p.from)
        // An arm comes from below, where the player's is; level will do; from above is odd.
        cost += if (s > 0.1f) 2.5f else if (s > -0.3f) 0.5f else 0f; cost += 12f * p.gap + 0.15f * abs(p.roll) + if (p.left) 0.1f else 0f
        for (go in GOES) {
            if (go > 0f && !moves) break
            pose(o, p, flat, along(at, to, go, arc * sin(PI.toFloat() * go)), rim + (rimTo - rim) * go, low + (lowTo - low) * go, eye, big); val dx = o.x - eye.x; val dy = o.y - eye.y; val dz = o.z - eye.z
            // Out of the picture plane, away from the eye.
            val nx = -sin(o.yaw) * cos(o.pitch); val ny = sin(o.pitch); val nz = -cos(o.yaw) * cos(o.pitch); val off = dx * nx + dy * ny + dz * nz; var faces = 0; var more = 0f
            for (t in things) {
                val tx = t.at.x - eye.x; val ty = t.at.y - eye.y; val tz = t.at.z - eye.z; val w = tx * nx + ty * ny + tz * nz; if (w < 0.05f) continue
                val k = off / w; val ax = tx * k - dx; val ay = ty * k - dy; val az = tz * k - dz; val u = ax * o.rx + az * o.rz; val v = ax * o.ux + ay * o.uy + az * o.uz
                if (u * u + v * v > REACH * REACH * big * big) continue; val near = outside(p, bones, big, u, v) - t.r * k
                if (t.price == FACE) { if (near < 0f) { faces++; more += FACE } else if (near < HALO) more += 1f } else if (near < 0f) more += t.price
            }
            // On the way it is seen for a moment, at both ends it stays.
            worst = max(worst, faces); cost += if (go > 0f && go < 1f) 0.3f * more else more
        }
        if (worst > 1) cost += 15f * (worst - 1)
        return Plan(p.from, p.left, p.roll, p.gap, 1f, worst, cost)
    }
    /** Metres from the point ([u], [v]) of the picture to the hand's outline, negative on it. */
    fun outside(p: Plan, bones: FloatArray, big: Float, u: Float, v: Float): Float {
        // Back into the hand's own picture.
        val c = cos(p.roll); val s = sin(p.roll); val q = c * u + s * v; val x = (if (p.left) -q else q) / big; val y = (-s * u + c * v) / big; var d = 9f
        for (i in bones.indices step 6) { val ax = bones[i]; val ay = bones[i + 1]; val ex = bones[i + 2] - ax; val ey = bones[i + 3] - ay; val t = (((x - ax) * ex + (y - ay) * ey) / (ex * ex + ey * ey).coerceAtLeast(1e-9f)).coerceIn(0f, 1f)
            val px = x - ax - ex * t; val py = y - ay - ey * t; val l = sqrt(px * px + py * py) - bones[i + 4] - (bones[i + 5] - bones[i + 4]) * t; if (l < d) d = l }
        return d * big
    }

    /** How near the hand must come so that all of it is before the rock. */
    private fun pull(p: Plan, flat: Boolean, moves: Boolean, at: P3, to: P3, rim: Float, low: Float, rimTo: Float, lowTo: Float, arc: Float, eye: P3, big: Float, bones: FloatArray, front: Front, o: Pose): Float {
        var k = 1f - LIFT
        for (step in -1..WAY) {
            // Before the first step: where it appears, a little further out.
            val go = step.coerceAtLeast(0) / WAY.toFloat(); val out = if (step < 0) COME else 0f; if (go > 0f && !moves) break
            pose(o, p, flat, along(at, to, go, arc * sin(PI.toFloat() * go)), rim + (rimTo - rim) * go, low + (lowTo - low) * go, eye, big)
            fun look(x: Float, y: Float) { val u = across(p, x, y) * big + cos(p.from) * out; val v = above(p, x, y) * big + sin(p.from) * out
                val s = front.share(o.x + o.rx * u + o.ux * v, o.y + o.uy * v, o.z + o.rz * u + o.uz * v); if (s < NONE) k = min(k, s - CLEAR) }
            // Both sides of every bone, with the halo, and its middle.
            for (i in bones.indices step 6) { val ax = bones[i]; val ay = bones[i + 1]; val bx = bones[i + 2]; val by = bones[i + 3]; val l = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay)).coerceAtLeast(1e-4f); val nx = -(by - ay) / l; val ny = (bx - ax) / l
                val r = bones[i + 5] + 0.012f; look(bx + nx * r, by + ny * r); look(bx - nx * r, by - ny * r); look(bx + ny * r, by - nx * r); look(bx, by); look((ax + bx) / 2, (ay + by) / 2); val h = (bones[i + 4] + bones[i + 5]) / 2 + 0.012f; look((ax + bx) / 2 + nx * h, (ay + by) / 2 + ny * h); look((ax + bx) / 2 - nx * h, (ay + by) / 2 - ny * h) }
        }
        return k.coerceAtLeast(LEAST - 0.05f)
    }
    private const val WAY = 10
    private fun turn(a: Float): Float { var b = a; while (b > PI) b -= 2 * PI.toFloat(); while (b < -PI) b += 2 * PI.toFloat(); return b }

    /** So much further out it appears, metres. */ const val COME = 0.02f; const val NONE = 9f; const val FACE = 10f
    /** From the middle of the open palm to its fingertips, metres. */ const val TIP = 0.088f
    /** The way from the fingertips to the hand in its own picture, radians: the open palm's fingers go up and to the left, the pinch's hand lies to its right. */
    private const val PALM_FROM = -0.77f; private const val PINCH_FROM = -0.12f
    private const val RAD = 0.017453293f
    /** The ways that are tried, degrees; how far a hand may be turned for one, radians. */
    private val WAYS = floatArrayOf(-90f, -70f, -110f, -50f, -130f, -30f, -150f, -12f, -168f, 10f, 170f, 35f, 145f, 60f, 120f); private const val MOST = 1.75f
    /** What it costs to come all the way to the eye; the least share of the distance; what it is always nearer by; and the air before the rock, as a share of the distance. */
    private const val NEAR = 5f; private const val LEAST = 0.50f; private const val LIFT = 0.05f; private const val CLEAR = 0.028f; private const val HALO = 0.012f; /** Nothing of a hand is further from its origin, metres. */ private const val REACH = 0.21f
}
