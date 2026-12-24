package com.jamesashley.expedition.kit.scene

import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Round and square solids as coloured quads with a fixed light baked into every vertex (ADR-0003), for [flat]. The same
 * pen draws into a [Solids] every frame or into a [BakeMesh] once. Everything is given in the pen's current frame
 * ([frame], [shift], [turnX]..., [push] and [pop]); the light stays fixed in the mesh's own frame. Colours are linear.
 * No call allocates; main thread only, like the meshes. Example: `pen.color(1f, 0f, 0f); pen.frame(x, y, z, 0f, 1f, 0.001f);
 * pen.ball(0f, 5f, 0f, 3f, 3f, 3f, 8, 3)` is a red ball 6 mm across, 5 mm above (x, y, z).
 */
class Pen(private val sink: (p: FloatArray, c: FloatArray) -> Unit) {
    /** Quads drawn so far, for a budget; set it back to 0 when the mesh begins anew. */
    var count = 0
    private fun out(p: FloatArray, c: FloatArray) { count++; sink(p, c) }
    private val p = FloatArray(12)
    private val c = FloatArray(12)
    private var r = 1f; private var g = 1f; private var b = 1f
    /** False: the plain colour with no light on it, for things that shine (a lantern's glass). */
    var shade = true
    /** The baked light's level: 1 the ADR's; lower for what stands in shadow. */
    var level = 1f

    // The frame: origin, three unit axes, scale; and the eye brought into it.
    private val f = FloatArray(13)
    private val stack = FloatArray(13 * DEPTH)
    private var top = 0
    private var cull = false
    private var wx = 0f; private var wy = 0f; private var wz = 0f
    private var ex = 0f; private var ey = 0f; private var ez = 0f; private var slack = 0f

    init { reset() }

    fun color(r: Float, g: Float, b: Float) { this.r = r; this.g = g; this.b = b }

    /**
     * Leaves out quads that face away from the eye, about half of every closed shape and of its upload. Only for meshes
     * rewritten every frame: a baked or settled mesh is seen from elsewhere later. Set before the frames.
     */
    fun eye(e: Vector3) { cull = true; wx = e.x; wy = e.y; wz = e.z; seen() }

    /** Back to the mesh's own frame. */
    fun reset() {
        f.fill(0f); f[3] = 1f; f[7] = 1f; f[11] = 1f; f[12] = 1f
        top = 0; seen()
    }

    /** Origin (x, y, z), z axis along the level direction ([dx], [dz]), y up, x to that direction's left, scale [s]. */
    fun frame(x: Float, y: Float, z: Float, dx: Float, dz: Float, s: Float) {
        val l = sqrt(dx * dx + dz * dz); val ux = if (l < 1e-6f) 0f else dx / l; val uz = if (l < 1e-6f) 1f else dz / l
        f[0] = x; f[1] = y; f[2] = z
        f[3] = uz; f[4] = 0f; f[5] = -ux
        f[6] = 0f; f[7] = 1f; f[8] = 0f
        f[9] = ux; f[10] = 0f; f[11] = uz
        f[12] = s; seen()
    }

    /** Origin (x, y, z), z axis along the unit vector (nx, ny, nz), x level. */
    fun aim(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, s: Float = 1f) {
        val h = sqrt(nx * nx + nz * nz)
        f[0] = x; f[1] = y; f[2] = z
        if (h > 1e-4f) { f[3] = nz / h; f[4] = 0f; f[5] = -nx / h } else { f[3] = 1f; f[4] = 0f; f[5] = 0f }
        f[9] = nx; f[10] = ny; f[11] = nz
        // y = z cross x
        f[6] = ny * f[5] - nz * f[4]; f[7] = nz * f[3] - nx * f[5]; f[8] = nx * f[4] - ny * f[3]
        f[12] = s; seen()
    }

    fun push() { check(top < DEPTH) { "pen: too many frames" }; f.copyInto(stack, top * 13); top++ }
    fun pop() { top--; stack.copyInto(f, 0, top * 13, top * 13 + 13); seen() }

    /** Moves the origin within the frame. */
    fun shift(x: Float, y: Float, z: Float) {
        val s = f[12]
        f[0] += (f[3] * x + f[6] * y + f[9] * z) * s
        f[1] += (f[4] * x + f[7] * y + f[10] * z) * s
        f[2] += (f[5] * x + f[8] * y + f[11] * z) * s
        seen()
    }
    /** Turns about the frame's own axes, radians, right-handed: turnX tips y toward z. */
    fun turnX(a: Float) = turn(6, 9, a)
    fun turnY(a: Float) = turn(9, 3, a)
    fun turnZ(a: Float) = turn(3, 6, a)
    fun scale(k: Float) { f[12] *= k; seen() }

    private fun turn(i: Int, j: Int, a: Float) {
        val co = cos(a); val si = sin(a)
        for (k in 0..2) { val u = f[i + k]; val v = f[j + k]; f[i + k] = u * co + v * si; f[j + k] = v * co - u * si }
        seen()
    }

    /** Brings a point of the mesh's frame into the current one: out[0..2]. */
    fun local(x: Float, y: Float, z: Float, to: FloatArray) {
        val dx = x - f[0]; val dy = y - f[1]; val dz = z - f[2]; val s = 1f / f[12].coerceAtLeast(1e-6f)
        to[0] = (dx * f[3] + dy * f[4] + dz * f[5]) * s
        to[1] = (dx * f[6] + dy * f[7] + dz * f[8]) * s
        to[2] = (dx * f[9] + dy * f[10] + dz * f[11]) * s
    }
    /** The other way: where a point of the current frame is in the mesh's. */
    fun world(x: Float, y: Float, z: Float, to: FloatArray) {
        val s = f[12]
        to[0] = f[0] + (f[3] * x + f[6] * y + f[9] * z) * s
        to[1] = f[1] + (f[4] * x + f[7] * y + f[10] * z) * s
        to[2] = f[2] + (f[5] * x + f[8] * y + f[11] * z) * s
    }

    private fun seen() {
        if (!cull) return
        val s = 1f / f[12].coerceAtLeast(1e-6f)
        val dx = wx - f[0]; val dy = wy - f[1]; val dz = wz - f[2]
        ex = (dx * f[3] + dy * f[4] + dz * f[5]) * s
        ey = (dx * f[6] + dy * f[7] + dz * f[8]) * s
        ez = (dx * f[9] + dy * f[10] + dz * f[11]) * s
        slack = EYE_SLACK * s
    }
    /** The plane through (x, y, z) with the normal n (any length) shows its back to both eyes. */
    private fun away(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float): Boolean {
        if (!cull) return false
        val d = (ex - x) * nx + (ey - y) * ny + (ez - z) * nz
        return d < 0f && d * d > slack * slack * (nx * nx + ny * ny + nz * nz)
    }

    /** Whether something at (x, y, z) with the normal n, both in the mesh's frame, can be seen from the eye. */
    fun faces(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float): Boolean {
        if (!cull) return true
        val d = (wx - x) * nx + (wy - y) * ny + (wz - z) * nz
        return d > 0f || d * d < EYE_SLACK * EYE_SLACK * (nx * nx + ny * ny + nz * nz)
    }

    /** Corner [k] of the next quad: a point and its normal (any length), both in the current frame. */
    private fun at(k: Int, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
        val s = f[12]; val o = k * 3
        p[o] = f[0] + (f[3] * x + f[6] * y + f[9] * z) * s
        p[o + 1] = f[1] + (f[4] * x + f[7] * y + f[10] * z) * s
        p[o + 2] = f[2] + (f[5] * x + f[8] * y + f[11] * z) * s
        var k1 = level
        if (shade) {
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-9f)
            val d = ((f[3] * nx + f[6] * ny + f[9] * nz) * LX + (f[4] * nx + f[7] * ny + f[10] * nz) * LY + (f[5] * nx + f[8] * ny + f[11] * nz) * LZ) / l
            k1 *= 0.08f + 0.85f * (0.7f * d + 0.3f).coerceAtLeast(0f)
        }
        c[o] = r * k1; c[o + 1] = g * k1; c[o + 2] = b * k1
    }

    /** One flat quad, corners in order, with the normal n; never left out. */
    fun quad(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float,
             nx: Float, ny: Float, nz: Float) {
        at(0, x0, y0, z0, nx, ny, nz); at(1, x1, y1, z1, nx, ny, nz); at(2, x2, y2, z2, nx, ny, nz); at(3, x3, y3, z3, nx, ny, nz)
        out(p, c)
    }

    /** A box with its middle at (x, y, z) and half sizes h, square to the frame: turn the frame for any other way. */
    fun box(x: Float, y: Float, z: Float, hx: Float, hy: Float, hz: Float) {
        for (s in -1..1 step 2) {
            val q = s.toFloat()
            if (!away(x + q * hx, y, z, q, 0f, 0f)) quad(x + q * hx, y - hy, z - hz, x + q * hx, y + hy, z - hz, x + q * hx, y + hy, z + hz, x + q * hx, y - hy, z + hz, q, 0f, 0f)
            if (!away(x, y + q * hy, z, 0f, q, 0f)) quad(x - hx, y + q * hy, z - hz, x + hx, y + q * hy, z - hz, x + hx, y + q * hy, z + hz, x - hx, y + q * hy, z + hz, 0f, q, 0f)
            if (!away(x, y, z + q * hz, 0f, 0f, q)) quad(x - hx, y - hy, z + q * hz, x + hx, y - hy, z + q * hz, x + hx, y + hy, z + q * hz, x - hx, y + hy, z + q * hz, 0f, 0f, q)
        }
    }

    // Two unit vectors across the last axis given to across().
    private var px = 0f; private var py = 0f; private var pz = 0f; private var qx = 0f; private var qy = 0f; private var qz = 0f
    private fun across(ux: Float, uy: Float, uz: Float) {
        if (abs(uy) < 0.9f) { px = -uz; py = 0f; pz = ux } else { px = 0f; py = uz; pz = -uy }
        val l = 1f / sqrt(px * px + py * py + pz * pz); px *= l; py *= l; pz *= l
        qx = uy * pz - uz * py; qy = uz * px - ux * pz; qz = ux * py - uy * px
    }

    /** A regular [sides]-gon of radius [rad] across p and q, filled with (sides - 2) / 2 quads. */
    private fun lid(x: Float, y: Float, z: Float, rad: Float, sides: Int, nx: Float, ny: Float, nz: Float) {
        if (rad <= 0f || away(x, y, z, nx, ny, nz)) return
        val co = COS[sides]; val si = SIN[sides]
        var j = 1
        while (j < sides - 1) {
            for (k in 0..3) {
                val i = if (k == 0) 0 else min(j + k - 1, sides - 1)
                val u = co[i] * rad; val v = si[i] * rad
                at(k, x + px * u + qx * v, y + py * u + qy * v, z + pz * u + qz * v, nx, ny, nz)
            }
            out(p, c); j += 2
        }
    }

    /** A round bar from a to b, [ra] and [rb] its radii, with [lids] 0 open, 1 closed at a, 2 at b, 3 both. */
    fun tube(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, ra: Float, rb: Float, sides: Int, lids: Int = 0) {
        val dx = bx - ax; val dy = by - ay; val dz = bz - az
        val l = sqrt(dx * dx + dy * dy + dz * dz)
        if (l < 1e-7f) return
        val ux = dx / l; val uy = dy / l; val uz = dz / l
        across(ux, uy, uz)
        val co = COS[sides]; val si = SIN[sides]; val cm = MCOS[sides]; val sm = MSIN[sides]
        val lean = ra - rb // the outward normal is radial * l + axis * lean
        for (i in 0 until sides) {
            val mx = px * cm[i] + qx * sm[i]; val my = py * cm[i] + qy * sm[i]; val mz = pz * cm[i] + qz * sm[i]
            if (away(ax + mx * ra, ay + my * ra, az + mz * ra, mx * l + ux * lean, my * l + uy * lean, mz * l + uz * lean)) continue
            for (k in 0..3) {
                val e = if (k < 2) i else i + 1; val far = k == 1 || k == 2; val rr = if (far) rb else ra
                val vx = px * co[e] + qx * si[e]; val vy = py * co[e] + qy * si[e]; val vz = pz * co[e] + qz * si[e]
                at(k, (if (far) bx else ax) + vx * rr, (if (far) by else ay) + vy * rr, (if (far) bz else az) + vz * rr,
                    vx * l + ux * lean, vy * l + uy * lean, vz * l + uz * lean)
            }
            out(p, c)
        }
        if (lids and 1 != 0) lid(ax, ay, az, ra, sides, -ux, -uy, -uz)
        if (lids and 2 != 0) lid(bx, by, bz, rb, sides, ux, uy, uz)
    }

    /**
     * A turned shape about the frame's z axis, moved to (x, y, z): [prof] holds [rings] pairs (z rising, radius), closed by
     * flat lids at both ends (none where the radius is 0). [sx] and [sy] squash it across. [tones]: three linear colours a
     * band (rings - 1 of them; the lids take the first and the last), or null for the current colour.
     */
    fun lathe(x: Float, y: Float, z: Float, prof: FloatArray, rings: Int, sides: Int, sx: Float = 1f, sy: Float = 1f, tones: FloatArray? = null) {
        val co = COS[sides]; val si = SIN[sides]; val cm = MCOS[sides]; val sm = MSIN[sides]
        for (j in 0 until rings - 1) {
            if (tones != null) color(tones[j * 3], tones[j * 3 + 1], tones[j * 3 + 2])
            val z0 = prof[j * 2]; val r0 = prof[j * 2 + 1]; val z1 = prof[j * 2 + 2]; val r1 = prof[j * 2 + 3]
            val dz = z1 - z0; val dr = r1 - r0
            for (i in 0 until sides) {
                if (away(x + cm[i] * r0 * sx, y + sm[i] * r0 * sy, z + z0, cm[i] * dz / sx, sm[i] * dz / sy, -dr)) continue
                for (k in 0..3) {
                    val e = if (k == 0 || k == 3) i else i + 1; val m = if (k < 2) j else j + 1
                    val za = prof[m * 2]; val ra = prof[m * 2 + 1]
                    // The slope here from the rings on both sides, or a round end's where there is none.
                    val zl = if (m > 0) prof[m * 2 - 2] else if (pole > 0f) -pole else za - ra * 0.4f; val rl = if (m > 0) prof[m * 2 - 1] else 0f
                    val zh = if (m < rings - 1) prof[m * 2 + 2] else if (pole > 0f) pole else za + ra * 0.4f; val rh = if (m < rings - 1) prof[m * 2 + 3] else 0f
                    val nr = zh - zl
                    at(k, x + co[e] * ra * sx, y + si[e] * ra * sy, z + za, co[e] * nr / sx, si[e] * nr / sy, rl - rh)
                }
                out(p, c)
            }
        }
        val l = (rings - 1) * 2
        px = sx; py = 0f; pz = 0f; qx = 0f; qy = sy; qz = 0f
        if (tones != null) color(tones[0], tones[1], tones[2])
        lid(x, y, z + prof[0], prof[1], sides, 0f, 0f, -1f)
        if (tones != null) color(tones[l / 2 * 3 - 3], tones[l / 2 * 3 - 2], tones[l / 2 * 3 - 1])
        lid(x, y, z + prof[l], prof[l + 1], sides, 0f, 0f, 1f)
    }

    /** A ball squashed to the radii r, its flat ends along z: [sides] round it, [rings] 2..5 along it. */
    fun ball(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, sides: Int, rings: Int) {
        val u = BALL[rings]
        for (j in 0 until rings) { round[j * 2] = u[j * 2] * rz; round[j * 2 + 1] = u[j * 2 + 1] }
        // Radii across are carried by sx and sy, so the slopes stay right for a flat or a long ball.
        pole = rz; lathe(x, y, z, round, rings, sides, rx, ry); pole = 0f
    }
    private val round = FloatArray(12)
    /** Half the length of the ball being drawn, for the slope at its ends; 0 for a plain lathe. */
    private var pole = 0f

    /** A flat ring across z, from [r0] to [r1], seen from both sides; [arc] of it from angle [a0]. */
    fun band(x: Float, y: Float, z: Float, r0: Float, r1: Float, seg: Int, a0: Float = 0f, arc: Float = TAU) {
        var ca = cos(a0); var sa = sin(a0)
        val cd = cos(arc / seg); val sd = sin(arc / seg)
        for (i in 0 until seg) {
            val cb = ca * cd - sa * sd; val sb = sa * cd + ca * sd
            quad(x + ca * r0, y + sa * r0, z, x + cb * r0, y + sb * r0, z, x + cb * r1, y + sb * r1, z, x + ca * r1, y + sa * r1, z, 0f, 0f, 1f)
            ca = cb; sa = sb
        }
    }

    /** A flat [sides]-gon across z, for eyes, buttons and puffs. */
    fun disc(x: Float, y: Float, z: Float, rx: Float, ry: Float, sides: Int) {
        px = rx; py = 0f; pz = 0f; qx = 0f; qy = ry; qz = 0f
        lid(x, y, z, 1f, sides, 0f, 0f, 1f)
    }

    /**
     * A cord through [count] points (three floats each, from [xyz]\[0]). Each piece turns [twist] radians, so with few
     * [sides] it looks laid from strands. [tone] picks each piece's colours from [tones] (six floats a tone: two linear
     * colours that alternate round and along the cord), -1 leaves the piece out.
     */
    fun cord(xyz: FloatArray, count: Int, rad: Float, sides: Int, twist: Float, tone: ByteArray, tones: FloatArray) {
        var ax = 0f; var ay = 0f; var az = 0f
        val cs = MCOS[sides][0]
        for (i in 0 until count) {
            // The way the cord runs here: from the point before to the point after.
            val a = (if (i == 0) 0 else i - 1) * 3; val b = (if (i == count - 1) i else i + 1) * 3
            var tx = xyz[b] - xyz[a]; var ty = xyz[b + 1] - xyz[a + 1]; var tz = xyz[b + 2] - xyz[a + 2]
            val l = sqrt(tx * tx + ty * ty + tz * tz)
            if (l < 1e-7f) { tx = 0f; ty = 1f; tz = 0f } else { tx /= l; ty /= l; tz /= l }
            // Carry the side vector along instead of making it anew, so a steep piece does not flip.
            if (i == 0) { across(tx, ty, tz); ax = px; ay = py; az = pz } else {
                val d = ax * tx + ay * ty + az * tz
                ax -= tx * d; ay -= ty * d; az -= tz * d
                val m = sqrt(ax * ax + ay * ay + az * az)
                if (m < 1e-4f) { across(tx, ty, tz); ax = px; ay = py; az = pz } else { ax /= m; ay /= m; az /= m }
            }
            val bx = ty * az - tz * ay; val by = tz * ax - tx * az; val bz = tx * ay - ty * ax
            val now = if (i and 1 == 0) ringA else ringB; val last = if (i and 1 == 0) ringB else ringA
            for (s in 0..sides) {
                val w = TAU * (s % sides) / sides + twist * i
                val co = cos(w); val si = sin(w)
                now[s * 3] = ax * co + bx * si; now[s * 3 + 1] = ay * co + by * si; now[s * 3 + 2] = az * co + bz * si
            }
            if (i == 0) continue
            val t = tone[i - 1].toInt()
            if (t < 0) continue
            val o = i * 3; val q = o - 3
            for (s in 0 until sides) {
                val u = s * 3; val v = u + 3
                val nx = last[u] + last[v] + now[u] + now[v]; val ny = last[u + 1] + last[v + 1] + now[u + 1] + now[v + 1]; val nz = last[u + 2] + last[v + 2] + now[u + 2] + now[v + 2]
                if (away((xyz[q] + xyz[o]) / 2 + nx * rad * cs / 4, (xyz[q + 1] + xyz[o + 1]) / 2 + ny * rad * cs / 4, (xyz[q + 2] + xyz[o + 2]) / 2 + nz * rad * cs / 4, nx, ny, nz)) continue
                val k = t * 6 + if ((i + s) and 1 == 0) 0 else 3
                color(tones[k], tones[k + 1], tones[k + 2])
                at(0, xyz[q] + last[u] * rad, xyz[q + 1] + last[u + 1] * rad, xyz[q + 2] + last[u + 2] * rad, last[u], last[u + 1], last[u + 2])
                at(1, xyz[o] + now[u] * rad, xyz[o + 1] + now[u + 1] * rad, xyz[o + 2] + now[u + 2] * rad, now[u], now[u + 1], now[u + 2])
                at(2, xyz[o] + now[v] * rad, xyz[o + 1] + now[v + 1] * rad, xyz[o + 2] + now[v + 2] * rad, now[v], now[v + 1], now[v + 2])
                at(3, xyz[q] + last[v] * rad, xyz[q + 1] + last[v + 1] * rad, xyz[q + 2] + last[v + 2] * rad, last[v], last[v + 1], last[v + 2])
                out(p, c)
            }
        }
    }
    private val ringA = FloatArray((MAX_SIDES + 1) * 3)
    private val ringB = FloatArray((MAX_SIDES + 1) * 3)

    companion object {
        const val MAX_SIDES = 24
        private const val DEPTH = 6
        /** How far behind a face the eye must be before the face is dropped: half the eyes' distance and a quick head. */
        private const val EYE_SLACK = 0.05f
        // ADR-0003's light, (0.45, 0.75, 0.5) made unit.
        private const val LX = 0.4466f; private const val LY = 0.7443f; private const val LZ = 0.4962f
        private fun table(half: Float, f: (Double) -> Double) = Array(MAX_SIDES + 1) { n -> FloatArray(n + 1) { i -> f(2 * PI * (i + half) / n.coerceAtLeast(1)).toFloat() } }
        private val COS = table(0f, ::cos); private val SIN = table(0f, ::sin)
        private val MCOS = table(0.5f, ::cos); private val MSIN = table(0.5f, ::sin)
        /** Unit balls of 0..5 rings as (z, radius) pairs, the end rings well in from the poles since the lids are flat. */
        private val BALL = Array(6) { n -> FloatArray(n * 2) { i ->
            val a = PI * (i / 2 + 0.7) / (n + 0.4)
            (if (i and 1 == 0) -cos(a) else sin(a)).toFloat()
        } }
    }
}

/**
 * A mesh of [Pen] solids rewritten when wanted: up to [cap] quads, 176 bytes each. Between [Dyn.begin] and [send], draw
 * with [pen]; quads past [cap] are dropped and counted in [lost]. Use the [flat] material.
 */
class Solids(cap: Int, centre: Vector3, half: Vector3, name: String) : Dyn(cap, 1, centre, half, name) {
    val pen = Pen(::add)
    /** Quads that did not fit, since the start. */
    var lost = 0
        private set
    /** Bytes the last [send] uploaded; 0 if it was refused or had nothing to do. */
    var sent = 0
        private set
    // Dyn uploads the most of the last four counts and, the first four times, everything: the same sum, for the log.
    private val past = IntArray(4)
    private var at = 0
    private var first = 4

    /** `Dyn.end`, and what it cost in [sent]. False: refused, send again next frame. */
    fun send(): Boolean {
        var used = n
        for (h in past) used = maxOf(used, h)
        val bytes = (if (used > 0 && first > 0) cap else used) * 4 * STRIDE * 4
        val ok = end()
        sent = if (ok) bytes else 0
        if (ok && used > 0) { past[at] = n; at = (at + 1) and 3; if (first > 0) first-- }
        return ok
    }

    private fun add(p: FloatArray, c: FloatArray) {
        if (n >= cap) { lost++; return }
        var o = n * 4 * STRIDE
        for (k in 0..3) {
            val i = k * 3
            buf[o] = p[i]; buf[o + 1] = p[i + 1]; buf[o + 2] = p[i + 2]
            buf[o + 3] = c[i]; buf[o + 4] = c[i + 1]; buf[o + 5] = c[i + 2]; buf[o + 6] = 1f
            o += STRIDE
        }
        n++
    }
}
