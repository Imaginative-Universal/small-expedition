package com.jamesashley.expedition.figure

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What [Worn] looks like on one climber, fitted to the model: made with the [Rig], never changes. The belt sits on the coat over its hem, its knot to the climber's right of the buttons, where
 * no scarf hangs. The patches sit on the front of the hood, over the right eye, and not on its back: whoever waits turns the face to the player ([Cast]), so a patch behind would hardly ever be
 * seen. Example: `if (worn.belt) batch.add(rig.marks.belt, bones, Bone.Torso.ordinal * 12, 1f, 1f, 1f)`.
 */
class Marks internal constructor(flesh: List<Flesh>, headMid: Float, size: Float, toys: Toys, id: Int, /** The right mitten alone, round its own middle. */ mitten: Flesh, /** The right forearm without it. */ internal val sleeve: Flesh) {
    /** Hangs on [Bone.Torso]; and both on [Bone.Head]: the first patch, and the one that crosses it. */
    val belt: Flesh; val patch: Flesh; val cross: Flesh
    /** Both on [Bone.Torso]: a strap from his left shoulder to his right hip, sewn by himself; and a bedroll across the back, wider than who carries it. */
    val strap: Flesh; val roll: Flesh
    /** Ada's: a pencil stuck in the side of the hood, on [Bone.Head]; and the diary with its ring, on [Bone.Torso], at her left side. */
    val pencil: Flesh; val diary: Flesh
    /** Dot's small lamp, on [Bone.Torso], on the front of the coat at her left side. */
    val light: Flesh
    /** Evan's knot, on [Bone.Torso], on the front of the coat at the climber's right, where no scarf hangs. */
    val knot: Flesh
    /** By [Hand]: what is on the right wrist instead of the model's mitten, round the mitten's middle; null: the model's own. */
    private val hands = arrayOf(null, toys.hand(mitten, toys.skin, 0.80f, 1f, 1.6f), toys.hand(mitten, toys.wool, 1.22f, 1f, 4.2f), toys.hand(mitten, toys.own(id), 1.16f, -1f, 4.2f))
    internal fun of(h: Hand): Flesh? = hands[h.ordinal]

    init {
        // The coat just over its hem: how wide and how deep.
        var rx = 0f; var rz = 0f; for (f in flesh) if (f.name == "torso") for (k in f.pts.indices step 3) if (f.pts[k + 1] in 0f..0.5f) { rx = max(rx, abs(f.pts[k])); rz = max(rz, abs(f.pts[k + 2])) }
        belt = toys.belt(rx, rz, size, orange)
        var tall = 0f; for (f in flesh) if (f.name == "torso") for (k in f.pts.indices step 3) tall = max(tall, f.pts[k + 1])
        val at0 = FloatArray(ENDS * 3); val side = FloatArray(ENDS * 3); val w = 2.4f * size; val y1 = tall * 0.86f; val y0 = 1.6f * size; val x0 = rx * 0.62f; val l0 = sqrt(4f * x0 * x0 + (y1 - y0) * (y1 - y0)); val sx = (y1 - y0) / l0; val sy = 2f * x0 / l0
        for (i in 0 until ENDS) { val u = i / (ENDS - 1f); val x = -x0 + 2f * x0 * u; val y = y0 + (y1 - y0) * u; at0[i * 3] = x; at0[i * 3 + 1] = y; at0[i * 3 + 2] = max(front(flesh, x, y, 1f), max(front(flesh, x - sx * w, y + sy * w, 1f), front(flesh, x + sx * w, y - sy * w, 1f))) + 0.35f * size; side[i * 3] = -sx; side[i * 3 + 1] = sy }
        strap = toys.strap(at0, side, w).let { Flesh(Bone.Torso.ordinal, it.name, it.pts, it.idx, it.plane, it.rgb, it.shines, it.least) }
        roll = toys.carried(size, tall * 0.62f, -(max(front(flesh, 0f, tall * 0.62f, -1f), 0f) + 4.0f * size))
        // Evan has his goggles over the brow: with him it is the temple, below their strap.
        val at = if (goggles(flesh)) TEMPLE else BROW; val l = sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]); val n = FloatArray(3) { at[it] / l }; val far = hit(flesh, headMid, n) - 0.3f * size
        val k = max(1f, size) // its rim is as thin as may be: on Dot it is as big as on the others
        patch = sewn(toys.patch, n, far, headMid, k, at[3]); cross = sewn(toys.patch, n, far + 0.8f * k, headMid, k, at[3] + 1.5708f)
        val e = EAR; val el = sqrt(e[0] * e[0] + e[1] * e[1] + e[2] * e[2]); val q = FloatArray(3) { e[it] / el }; pencil = sewn(toys.pencil, q, hit(flesh, headMid, q) + 0.6f * size, headMid, size, e[3])
        val dx = rx * 0.58f; val dy = 5.0f * size; diary = toys.diary(size, dx, dy, front(flesh, dx, dy, 1f) + 1.0f * size)
        light = toys.lit(size, rx * 0.60f, 6.2f * size, front(flesh, rx * 0.60f, 6.2f * size, 1f) + 2.4f * size)
        val kx = -rx * 0.50f; val ky = tall * 0.60f; knot = toys.knotted(size, kx, ky, max(front(flesh, kx, ky, 1f), max(front(flesh, kx, ky + 2.5f * size, 1f), front(flesh, kx, ky - 3.5f * size, 1f))) + 0.9f * size)
    }
    private fun goggles(flesh: List<Flesh>) = flesh.any { it.name == "head.goggles" }

    /** How far to the front ([way] 1) or to the back (-1) the coat reaches at ([x], [y]), mm; 0 where there is none. */
    private fun front(flesh: List<Flesh>, x: Float, y: Float, way: Float): Float {
        var far = 0f
        for (f in flesh) if (f.name == "torso") for (q in 0 until f.faces) for (h in 1..2) {
            val a = f.idx[q * 4] * 3; val b = f.idx[q * 4 + h] * 3; val c = f.idx[q * 4 + h + 1] * 3; val p = f.pts; val ux = p[b] - p[a]; val uy = p[b + 1] - p[a + 1]; val vx = p[c] - p[a]; val vy = p[c + 1] - p[a + 1]; val det = ux * vy - uy * vx; if (abs(det) < 1e-5f) continue
            val s = ((x - p[a]) * vy - (y - p[a + 1]) * vx) / det; val t = (ux * (y - p[a + 1]) - uy * (x - p[a])) / det; if (s < -0.01f || t < -0.01f || s + t > 1.01f) continue; far = max(far, way * (p[a + 2] + s * (p[b + 2] - p[a + 2]) + t * (p[c + 2] - p[a + 2]))) }
        return far
    }
    /** How far from the middle of the head the hood ends toward [n], mm. */
    private fun hit(flesh: List<Flesh>, y: Float, n: FloatArray): Float {
        var far = 0f
        for (f in flesh) if (f.bone == Bone.Head.ordinal && !f.skin) for (q in 0 until f.faces) for (h in 1..2) {
            val a = f.idx[q * 4] * 3; val b = f.idx[q * 4 + h] * 3; val c = f.idx[q * 4 + h + 1] * 3; val p = f.pts
            val ux = p[b] - p[a]; val uy = p[b + 1] - p[a + 1]; val uz = p[b + 2] - p[a + 2]; val vx = p[c] - p[a]; val vy = p[c + 1] - p[a + 1]; val vz = p[c + 2] - p[a + 2]
            val hx = n[1] * vz - n[2] * vy; val hy = n[2] * vx - n[0] * vz; val hz = n[0] * vy - n[1] * vx; val det = ux * hx + uy * hy + uz * hz; if (abs(det) < 1e-5f) continue
            val sx = -p[a]; val sy = y - p[a + 1]; val sz = -p[a + 2]; val u = (sx * hx + sy * hy + sz * hz) / det; if (u < 0f || u > 1f) continue
            val qx = sy * uz - sz * uy; val qy = sz * ux - sx * uz; val qz = sx * uy - sy * ux; val w = (n[0] * qx + n[1] * qy + n[2] * qz) / det; if (w < 0f || u + w > 1f) continue
            far = max(far, (vx * qx + vy * qy + vz * qz) / det) }
        return far
    }
    /** [f], which looks to +z, turned by [roll] and laid on the hood [far] out from the middle of the head toward [n]. */
    private fun sewn(f: Flesh, n: FloatArray, far: Float, y: Float, k: Float, roll: Float): Flesh {
        val h = sqrt(n[0] * n[0] + n[2] * n[2]); val ax = n[2] / h; val az = -n[0] / h; val bx = n[1] * az; val by = n[2] * ax - n[0] * az; val bz = -n[1] * ax; val c = cos(roll); val s = sin(roll)
        fun turn(v: FloatArray, o: Int, to: FloatArray) { val u = v[o] * c - v[o + 1] * s; val w = v[o] * s + v[o + 1] * c; val z = v[o + 2]; to[0] = ax * u + bx * w + n[0] * z; to[1] = by * w + n[1] * z; to[2] = az * u + bz * w + n[2] * z }
        val pts = FloatArray(f.pts.size); val plane = FloatArray(f.plane.size); val t = FloatArray(3); val mx = n[0] * far; val my = y + n[1] * far; val mz = n[2] * far
        for (i in pts.indices step 3) { turn(f.pts, i, t); pts[i] = t[0] * k + mx; pts[i + 1] = t[1] * k + my; pts[i + 2] = t[2] * k + mz }
        for (i in plane.indices step 4) { turn(f.plane, i, t); for (q in 0..2) plane[i + q] = t[q]; plane[i + 3] = f.plane[i + 3] * k + t[0] * mx + t[1] * my + t[2] * mz }
        return Flesh(Bone.Head.ordinal, f.name, pts, f.idx, plane, f.rgb, f.shines, f.least)
    }

    companion object {
        /** Corners along the strap. */ private const val ENDS = 5
        /** The belt: gray with an orange knot (false) or all of it as orange as the ropes. Gray until the owner has seen both: orange is for ropes that can be used (art bible, section 3). Read when a [Rig] is made. */
        @Volatile var orange = false
        /** Where on the hood, from the middle of the head: to the climber's right, up, to the front; and how it is turned, radians. */
        private val EAR = floatArrayOf(0.80f, 0.62f, 0.22f, -0.55f)
        private val BROW = floatArrayOf(-0.42f, 0.73f, 0.54f, 0.6f); private val TEMPLE = floatArrayOf(-0.70f, 0.28f, 0.66f, 0.9f)
    }
}
