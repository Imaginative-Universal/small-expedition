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
 * From which side the hand of light ([Guide]) comes to a thing on the mountain, and how it leans, so that no rock stands before any of it. Its fingertips are on the thing's edge,
 * in depth too: the hand leans back from there toward the player, as an arm that reaches in, and lies where the fewest climbers' faces, flags and ledges are behind it.
 * Pure; [plan] takes some milliseconds and belongs on a worker ([Way]).
 */
internal object Reach {
    /** [a], [b]: what it touches at the start and at the end. [from]: the way from the thing to the hand in the picture, radians, 0 to the right, up positive; [left]: a left hand;
     * [roll]: how far its picture is turned; [lean]: how far it leans toward the eye, radians; [pulls]: its share of the distance from the eye at each tenth of the way, 1 but where
     * rock stands before the way; [faces]: climbers it covers at the worst moment. */
    class Plan(val a: Touch, val b: Touch, val from: Float, val left: Boolean, val roll: Float, val lean: Float, /** How far round a ledge's edge it touches it from there, radians. */ val spin: Float, val pulls: FloatArray, val faces: Int, val cost: Float) {
        fun pull(go: Float): Float { val q = go.coerceIn(0f, 1f) * WAY; val i = q.toInt().coerceAtMost(WAY - 1); return pulls[i] + (pulls[i + 1] - pulls[i]) * (q - i) }
    }
    /** A thing the fingertips touch: a ball [r] round [at], or a ledge with its edge [rim] (x, z from [at], turned as the mountain is). */
    class Touch(val at: P3, private val r: Float, private val rim: FloatArray? = null) {
        val wide get() = rim != null
        /** The place on its edge that the eye sees from its middle in the direction ([c], [s]) of the picture; right and up of that are [o]'s. */
        fun edge(o: Pose, c: Float, s: Float, below: Boolean): P3 {
            val l = rim; if (l == null || l.size < 6) return at + P3((o.rx * c + o.ux * s) * r, o.uy * s * r, (o.rz * c + o.uz * s) * r)
            // Under a ledge that is higher than the eye its near edge is the upper one.
            val t = if (below) -s else s; val n = l.size / 2; var bx = 0f; var bz = 0f; var far = 0f
            for (i in 0 until n) { val j = (i + 1) % n; val u0 = l[i * 2] * o.rx + l[i * 2 + 1] * o.rz; val v0 = l[i * 2] * o.ux + l[i * 2 + 1] * o.uz; val u1 = l[j * 2] * o.rx + l[j * 2 + 1] * o.rz; val v1 = l[j * 2] * o.ux + l[j * 2 + 1] * o.uz
                // Where this piece of the edge crosses the direction.
                val d0 = u0 * t - v0 * c; val d1 = u1 * t - v1 * c; if (d0 > 0f == d1 > 0f) continue; val q = d0 / (d0 - d1); val u = u0 + (u1 - u0) * q; val v = v0 + (v1 - v0) * q; val f = u * c + v * t
                if (f > far) { far = f; bx = l[i * 2] + (l[j * 2] - l[i * 2]) * q; bz = l[i * 2 + 1] + (l[j * 2 + 1] - l[i * 2 + 1]) * q } }
            return at + P3(bx, 0f, bz)
        }
    }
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
        /** How far the place is to the side for who looks at the mountain's middle: the tangent of the angle. */
        fun aside(x: Float, y: Float, z: Float): Float { val dx = x - eye.x; val dy = y - eye.y; val dz = z - eye.z; val w = (dx * ahead.x + dy * ahead.y + dz * ahead.z).coerceAtLeast(0.05f); return abs(dx * right.x + dz * right.z) / w }
        private companion object { const val SIDE = 384; /** The tangent of half its width: 56 degrees. */ const val WIDE = 1.5f }
    }

    /** The hand's place in one moment: its origin; the picture's right and up; the ways along the hand, from its fingertips to the wrist, and across it; and the place the fingertips are at. */
    class Pose { var x = 0f; var y = 0f; var z = 0f; var yaw = 0f; var pitch = 0f; var rx = 0f; var rz = 0f; var ux = 0f; var uy = 0f; var uz = 0f; var fx = 0f; var fy = 0f; var fz = 0f
        var ax = 0f; var ay = 0f; var az = 0f; var sx = 0f; var sy = 0f; var sz = 0f; var px = 0f; var py = 0f; var pz = 0f; /** Its size there. */ var big = 1f }

    private fun face(o: Pose, x: Float, y: Float, z: Float, eye: P3): Float {
        var fx = eye.x - x; var fy = eye.y - y; var fz = eye.z - z; val d = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.05f); fx /= d; fy /= d; fz /= d; o.fx = fx; o.fy = fy; o.fz = fz
        o.yaw = atan2(fx, fz); o.pitch = -asin(fy.coerceIn(-1f, 1f)); o.rx = cos(o.yaw); o.rz = -sin(o.yaw); o.ux = fy * o.rz; o.uy = fz * o.rx - fx * o.rz; o.uz = -fy * o.rx; return d
    }
    /** Puts the hand of [flat] or pinch by [p], [go] 0..1 of the way from its first thing to its second and [arc] over it. [size]: as large as a real hand is 1; [sa], [sb]: how far each thing has moved since. */
    fun pose(o: Pose, p: Plan, flat: Boolean, go: Float, arc: Float, eye: P3, size: Float, sa: P3 = P3.ZERO, sb: P3 = P3.ZERO) {
        val c = cos(p.from); val s = sin(p.from)
        fun touch(t: Touch, by: P3): P3 { face(o, t.at.x, t.at.y, t.at.z, eye); val w = if (t.wide) p.from + p.spin else p.from; return t.edge(o, cos(w), sin(w), eye.y < t.at.y) + by }
        val a = if (go < 1f) touch(p.a, sa) else P3.ZERO; val b = if (go > 0f) touch(p.b, sb) else P3.ZERO
        val x = a.x * (1f - go) + b.x * go; val y = a.y * (1f - go) + b.y * go + arc; val z = a.z * (1f - go) + b.z * go; val d = face(o, x, y, z, eye); o.big = size * distant(d)
        // Just before the thing, so that the fingertips are not in it.
        o.px = x + o.fx * TOUCH; o.py = y + o.fy * TOUCH; o.pz = z + o.fz * TOUCH; val cl = cos(p.lean); val sl = sin(p.lean)
        o.ax = (o.rx * c + o.ux * s) * cl + o.fx * sl; o.ay = o.uy * s * cl + o.fy * sl; o.az = (o.rz * c + o.uz * s) * cl + o.fz * sl; o.sx = -o.rx * s + o.ux * c; o.sy = o.uy * c; o.sz = -o.rz * s + o.uz * c
        // From the fingertips back to the hand's origin.
        val tip = (if (flat) TIP else 0f) * o.big; o.x = o.px + o.ax * tip; o.y = o.py + o.ay * tip; o.z = o.pz + o.az * tip
    }
    /** How much larger it is [off] metres from the eye: on the mountain not at all, across the room as much as keeps its size to the eye. */
    fun distant(off: Float) = 1f + (off / FULL - 1f).coerceAtLeast(0f) * ((off - 0.95f) / 0.25f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    /** Every moment at which the hand is judged: at the start, on the way and at the end. */
    private val GOES = floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)

    /**
     * The best way for a hand that goes from [a] to [b] ([moves]) or stays at [a]. [arc]: how high it goes on its way; [things]: what is seen on the mountain now. Always an answer.
     */
    fun plan(flat: Boolean, moves: Boolean, a: Touch, b: Touch, arc: Float, eye: P3, size: Float, things: List<Thing>, front: Front): Plan {
        val bones = Guide.shape(flat); val body = if (flat) PALM_FROM else PINCH_FROM; val all = ArrayList<Plan>(); val o = Pose()
        for (d in WAYS) for (hand in 0..1) {
            val from = d * RAD; val left = hand == 1
            // A hand turned further than a wrist goes is not a hand.
            val roll = turn(from - if (left) PI.toFloat() - body else body); if (abs(roll) > MOST) continue
            for (l in LEANS) for (w in SPINS) if (w == 0f || a.wide || moves && b.wide) all += judge(Plan(a, b, from, left, roll, l, w, ONES, 0, 0f), flat, moves, arc, eye, size, things, bones, front, o)
        }
        all.sortBy { it.cost }; var best: Plan? = null
        for (p in all) {
            val was = best; if (was != null && p.cost >= was.cost) break
            val need = clear(p, flat, moves, arc, eye, size, bones, front, o); val ends = min(need[0], if (moves) need[WAY] else 1f); val cost = p.cost + OFF * (1f - ends) + (if (ends < 1f) FACE else 0f) + NEAR * (1f - need.minOrNull()!!)
            if (was == null || cost < was.cost) best = Plan(a, b, p.from, p.left, p.roll, p.lean, p.spin, need, p.faces, cost)
        }
        return best!!
    }

    private fun judge(p: Plan, flat: Boolean, moves: Boolean, arc: Float, eye: P3, size: Float, things: List<Thing>, bones: FloatArray, front: Front, o: Pose): Plan {
        var worst = 0; var cost = 0f; val s = sin(p.from); val cl = cos(p.lean); val sl = sin(p.lean); val c = cos(p.from)
        // An arm comes from below, where the player's is; level will do; from above is odd.
        cost += if (s > 0.1f) 2.5f else if (s > -0.3f) 0.5f else 0f; cost += 0.15f * abs(p.roll) + (if (p.left) 0.1f else 0f) + 0.8f * (p.lean - LEANS[0]) + 0.4f * abs(p.spin)
        for (go in GOES) {
            if (go > 0f && !moves) break
            pose(o, p, flat, go, arc * sin(PI.toFloat() * go), eye, size); val dx = o.x - eye.x; val dy = o.y - eye.y; val dz = o.z - eye.z
            // Out of the hand's own plane, away from the eye.
            val nx = (o.rx * c + o.ux * s) * sl - o.fx * cl; val ny = o.uy * s * sl - o.fy * cl; val nz = (o.rz * c + o.uz * s) * sl - o.fz * cl; val off = dx * nx + dy * ny + dz * nz; var faces = 0; var more = 0f
            // All of it is in view for who looks at the mountain's middle.
            val back = (if (flat) WRIST_PALM else WRIST_PINCH) * o.big; more += 20f * (front.aside(o.px + o.ax * back, o.py + o.ay * back, o.pz + o.az * back) - IN_VIEW).coerceAtLeast(0f)
            for (t in things) {
                val tx = t.at.x - eye.x; val ty = t.at.y - eye.y; val tz = t.at.z - eye.z; val w = tx * nx + ty * ny + tz * nz; if (w < 0.05f) continue
                val k = off / w; val ax = tx * k - dx; val ay = ty * k - dy; val az = tz * k - dz; val along = ax * o.ax + ay * o.ay + az * o.az; val side = ax * o.sx + ay * o.sy + az * o.sz
                if (along * along + side * side > REACH * REACH * o.big * o.big) continue; val near = outside(p, bones, o.big, along * c - side * s, along * s + side * c) - t.r * k
                if (t.price == FACE) { if (near < 0f) { faces++; more += FACE } else if (near < HALO) more += 1f } else if (near < 0f) more += t.price
            }
            // On the way it is seen for a moment, at both ends it stays.
            worst = max(worst, faces); cost += if (go > 0f && go < 1f) 0.3f * more else more
        }
        if (worst > 1) cost += 15f * (worst - 1)
        return Plan(p.a, p.b, p.from, p.left, p.roll, p.lean, p.spin, ONES, worst, cost)
    }
    /** Metres from the point ([u], [v]) of the picture, from the hand's origin and before it leans, to the hand's outline, negative on it. */
    fun outside(p: Plan, bones: FloatArray, big: Float, u: Float, v: Float): Float {
        // Back into the hand's own picture.
        val c = cos(p.roll); val s = sin(p.roll); val q = c * u + s * v; val x = (if (p.left) -q else q) / big; val y = (-s * u + c * v) / big; var d = 9f
        for (i in bones.indices step 6) { val ax = bones[i]; val ay = bones[i + 1]; val ex = bones[i + 2] - ax; val ey = bones[i + 3] - ay; val t = (((x - ax) * ex + (y - ay) * ey) / (ex * ex + ey * ey).coerceAtLeast(1e-9f)).coerceIn(0f, 1f)
            val px = x - ax - ex * t; val py = y - ay - ey * t; val l = sqrt(px * px + py * py) - bones[i + 4] - (bones[i + 5] - bones[i + 4]) * t; if (l < d) d = l }
        return d * big
    }

    /** How near the hand must come at each tenth of its way so that all of it is before the rock: 1, not at all, where its lean is enough. */
    private fun clear(p: Plan, flat: Boolean, moves: Boolean, arc: Float, eye: P3, size: Float, bones: FloatArray, front: Front, o: Pose): FloatArray {
        val need = FloatArray(WAY + 1) { 1f }; val c = cos(p.from); val s = sin(p.from); val cr = cos(p.roll); val sr = sin(p.roll)
        for (step in 0..WAY) {
            val go = step / WAY.toFloat(); if (step > 0 && !moves) break
            pose(o, p, flat, go, arc * sin(PI.toFloat() * go), eye, size); val tip = (if (flat) TIP else 0f) * o.big; var k = 1f
            fun look(x: Float, y: Float) { val q = if (p.left) -x else x; val u = (cr * q - sr * y) * o.big; val v = (sr * q + cr * y) * o.big; val along = c * u + s * v; val side = -s * u + c * v
                val f = front.share(o.x + o.ax * along + o.sx * side, o.y + o.ay * along + o.sy * side, o.z + o.az * along + o.sz * side)
                // The thing itself is where the fingertips are; further back there is air before the rock.
                val air = -AT_TIP + (CLEAR + AT_TIP) * ((along + tip) / FULLY).coerceIn(0f, 1f); if (f - air < 1f) k = min(k, f - air) }
            // Both sides of every bone, with the halo, and its middle.
            for (i in bones.indices step 6) { val ax = bones[i]; val ay = bones[i + 1]; val bx = bones[i + 2]; val by = bones[i + 3]; val l = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay)).coerceAtLeast(1e-4f); val nx = -(by - ay) / l; val ny = (bx - ax) / l
                val r = bones[i + 5] + 0.004f; look(bx + nx * r, by + ny * r); look(bx - nx * r, by - ny * r); look(bx + ny * r, by - nx * r); look(bx, by); look((ax + bx) / 2, (ay + by) / 2); val h = (bones[i + 4] + bones[i + 5]) / 2 + 0.004f; look((ax + bx) / 2 + nx * h, (ay + by) / 2 + ny * h); look((ax + bx) / 2 - nx * h, (ay + by) / 2 - ny * h) }
            need[step] = k.coerceAtLeast(LEAST)
        }
        // Between two of these moments it is as near as the nearer of them asks; at both ends only as near as it must be there.
        if (moves) { val own = need.copyOf(); for (i in 1 until WAY) need[i] = min(own[i], min(own[i - 1], own[i + 1])) }
        return need
    }
    private const val WAY = 10; private val ONES = FloatArray(WAY + 1) { 1f }
    private fun turn(a: Float): Float { var b = a; while (b > PI) b -= 2 * PI.toFloat(); while (b < -PI) b += 2 * PI.toFloat(); return b }

    /** So much further back it appears, metres. */ const val COME = 0.008f; const val NONE = 9f; const val FACE = 10f
    /** From the middle of the open palm to its fingertips, metres. */ const val TIP = 0.088f
    /** From the fingertips to the wrist, metres; the tangent of 33 degrees. */ private const val WRIST_PALM = 0.185f; private const val WRIST_PINCH = 0.145f; private const val IN_VIEW = 0.65f
    /** The fingertips are this far before the thing, metres. */ private const val TOUCH = 0.008f; /** The distance from the eye at which it has its own size, metres. */ private const val FULL = 0.75f
    /** The way from the fingertips to the hand in its own picture, radians: the open palm's fingers go up and to the left, the pinch's hand lies to its right. */
    private const val PALM_FROM = -0.77f; private const val PINCH_FROM = -0.12f
    private const val RAD = 0.017453293f
    /** The ways that are tried, degrees; how far a hand may be turned for one, radians; and how far it may lean, radians. */
    private val WAYS = floatArrayOf(-90f, -80f, -100f, -70f, -110f, -60f, -120f, -50f, -130f, -40f, -140f, -30f, -150f, -20f, -160f, -10f, -170f, 0f, 180f, 10f, 170f, 22f, 158f, 35f, 145f, 60f, 120f); private const val MOST = 1.75f; private val LEANS = floatArrayOf(0.55f, 0.85f, 1.1f, 1.3f); private val SPINS = floatArrayOf(0f, 0.6f, -0.6f, 1.2f, -1.2f)
    /** What it costs to come nearer on the way, and at either end, where the fingertips would leave the thing; the least share of the distance. */
    private const val NEAR = 5f; private const val OFF = 400f; private const val LEAST = 0.45f
    /** The air before the rock, as a share of the distance; at the fingertips it may be so much behind; and so far along the hand it has all of it, metres. */
    private const val CLEAR = 0.012f; private const val AT_TIP = 0.009f; private const val FULLY = 0.035f; private const val HALO = 0.008f; /** Nothing of a hand is further from its origin, metres. */ private const val REACH = 0.21f
}

/** Finds a [Reach.Plan] on a worker and keeps it while what it was asked for stays the same. Main thread. */
internal class Way {
    @Volatile var plan: Reach.Plan? = null; private set
    @Volatile var thinking = false; private set
    /** Milliseconds the last search took. */ @Volatile var took = 0f; private set
    private var act: Act? = null; private var at = P3.ZERO; private var to = P3.ZERO
    fun differs(act: Act, a: P3, b: P3) = act != this.act || a.to(at) > 0.03f || b.to(to) > 0.03f
    /** [find] must read nothing that changes. [now]: within this call, for pictures and tests. */
    fun ask(act: Act, a: P3, b: P3, now: Boolean, find: () -> Reach.Plan) {
        if (thinking) return; if (differs(act, a, b)) plan = null; this.act = act; at = a; to = b
        fun go() { val from = System.nanoTime(); plan = find(); took = (System.nanoTime() - from) / 1e6f }
        if (now) { go(); return }
        thinking = true
        Thread({ try { go(); android.util.Log.i(com.jamesashley.expedition.kit.Kit.TAG, "guide hand: way found in %.0f ms".format(took)) } catch (x: Exception) { android.util.Log.w(com.jamesashley.expedition.kit.Kit.TAG, "guide hand: no way found ($x)") } finally { thinking = false } }, "guide hand's way").also { it.isDaemon = true; it.priority = Thread.MIN_PRIORITY }.start()
    }
}
