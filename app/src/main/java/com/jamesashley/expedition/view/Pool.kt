package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Body
import com.jamesashley.expedition.terrain.RockMesh
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The lantern's pool (art bible, section 3): where the look falls on the rock, the facets round that place are drawn again
 * a hair above it in the lamp's tones, which mix back to the night at the rim. A change of colour, not of light. Where the
 * look meets nothing the pool stays on the rock nearest to it. All in the mountain's frame inside; told and asked in the root's.
 */
internal class Pool(private val rock: Body, private val m: RockMesh, private val stand: Stand, private val band: ByteArray, level: Int) {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private val night = Tint().set(Sky.Night, level).rgb; private val lamp = Tint().lamp().rgb
    /** The middle of each facet and how far its corners are from it. */
    private val mid = FloatArray(m.count * 4)
    private var px = 0f; private var py = 0f; private var pz = 0f; private var known = false
    /** Full light within [r0] of the lit place, a ring of half light to [r1], none beyond: two sheets of paper with clear edges, metres. */
    private var r0 = 0.09f; private var r1 = 0.11f
    private val a = FloatArray(9); private var ex = 0f; private var ey = 0f; private var ez = 0f

    init {
        for (f in 0 until m.count) {
            val o = f * 9; for (q in 0..2) mid[f * 4 + q] = (m.pos[o + q] + m.pos[o + 3 + q] + m.pos[o + 6 + q]) / 3
            var far = 0f; for (k in 0..2) { val x = m.pos[o + k * 3] - mid[f * 4]; val y = m.pos[o + k * 3 + 1] - mid[f * 4 + 1]; val z = m.pos[o + k * 3 + 2] - mid[f * 4 + 2]; far = max(far, x * x + y * y + z * z) }
            mid[f * 4 + 3] = sqrt(far)
        }
    }

    /** How strong the lamp is, 0..1: it grows when a night has just come. */
    var power = 1f
    /** Moves the pool to where the unit line [look] from [eye] meets the rock; [wide]: half the light's angle, degrees. */
    fun aim(eyeX: Float, eyeY: Float, eyeZ: Float, lookX: Float, lookY: Float, lookZ: Float, wide: Float, dt: Float) {
        val ox = eyeX - stand.foot.x; val oy = eyeY - stand.foot.y; val oz = eyeZ - stand.foot.z
        ex = c * ox - s * oz; ey = oy; ez = s * ox + c * oz
        // The way through the rock's shape is dear: asked every third frame, glided to in between.
        if (!known || turn++ % 3 == 0) seek(P3(c * lookX - s * lookZ, lookY, s * lookX + c * lookZ), wide)
        val k = if (known) (dt / 0.06f).coerceAtMost(1f) else 1f; known = true
        px += (tx - px) * k; py += (ty - py) * k; pz += (tz - pz) * k
    }
    private var sentX = 9f; private var sentY = 9f; private var sentZ = 9f; private var sentAt = 0f; private var seen = 0f
    /** The light or the eye has moved since this last said so: half a millimetre, or a centimetre. */
    fun stirred(): Boolean {
        val e = ex + ey + ez
        if (kotlin.math.abs(px - sentX) + kotlin.math.abs(py - sentY) + kotlin.math.abs(pz - sentZ) < 0.0005f && power == sentAt && kotlin.math.abs(e - seen) < 0.01f) return false
        sentX = px; sentY = py; sentZ = pz; sentAt = power; seen = e; return true
    }
    private var turn = 0; private var tx = 0f; private var ty = 0f; private var tz = 0f
    private fun seek(look: P3, wide: Float) {
        val lx = look.x; val lz = look.z
        var t = 0.05f; var best = 9f; var at = 0.5f; var i = 0
        while (t < FAR && i++ < 60) { val d = rock.depth(ex + lx * t, ey + look.y * t, ez + lz * t); if (d < best) { best = d; at = t }; if (d < 0.002f) break; t += max(d * 0.95f, 0.004f) }
        var x = ex + lx * at; var y = ey + look.y * at; var z = ez + lz * at
        if (best > 0.004f) rock.nearest(P3(x, y, z), 2f)?.let { x = it.at.x; y = it.at.y; z = it.at.z }
        tx = x; ty = y; tz = z
        // Its edge is the rule's: as far as a ledge has light enough to walk by ([com.jamesashley.expedition.sim.Lamp]).
        val r = (at * tan(wide * WALK * 0.01745f)).coerceIn(0.075f, 0.21f); r1 = r; r0 = r * INNER
    }

    /** 1 in the middle of the pool .. 0 outside it, for a place in the root's frame. */
    fun lit(x: Float, y: Float, z: Float): Float {
        val dx = x - stand.foot.x; val dz = z - stand.foot.z
        return at(c * dx - s * dz, y - stand.foot.y, s * dx + c * dz)
    }
    private fun at(x: Float, y: Float, z: Float): Float { val d = sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz)); return power * (1f - smooth((d - r0 * power) / ((r1 - r0) * power).coerceAtLeast(1e-3f))) }
    private fun far(x: Float, y: Float, z: Float) = sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz))

    fun draw(to: Slim, fade: Float) {
        if (fade < 0.999f || power < 0.05f) return; val r1 = r1 * power
        // Lifted toward the eye, all by the same way: facets that meet still meet, and no night shows between them.
        var ux = ex - px; var uy = ey - py; var uz = ez - pz; val ul = UP / sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.05f); ux *= ul; uy *= ul; uz *= ul
        for (f in 0 until m.count) {
            val o = f * 4; val x = mid[o] - px; val y = mid[o + 1] - py; val z = mid[o + 2] - pz; val far = r1 + mid[o + 3]
            if (x * x + y * y + z * z > far * far) continue
            val nx = m.normal[f * 3]; val ny = m.normal[f * 3 + 1]; val nz = m.normal[f * 3 + 2]
            if ((ex - mid[o]) * nx + (ey - mid[o + 1]) * ny + (ez - mid[o + 2]) * nz < -0.04f) continue
            for (k in 0..2) { a[k * 3] = m.pos[f * 9 + k * 3] + ux; a[k * 3 + 1] = m.pos[f * 9 + k * 3 + 1] + uy; a[k * 3 + 2] = m.pos[f * 9 + k * 3 + 2] + uz }
            split(to, (m.paint[f] * 4 + band[f]) * 3, Tint.open(m.shade[f * 3]), a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], 0)
        }
    }

    /** Cuts the longest side until none is over 3 cm, so that the pool's rim is round. */
    private fun split(to: Slim, tone: Int, open: Float, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, deep: Int) {
        val ab = (bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az); val bc = (cx - bx) * (cx - bx) + (cy - by) * (cy - by) + (cz - bz) * (cz - bz); val ca = (ax - cx) * (ax - cx) + (ay - cy) * (ay - cy) + (az - cz) * (az - cz)
        if (deep < 5 && max(ab, max(bc, ca)) > SIDE * SIDE) {
            if (ab >= bc && ab >= ca) { val x = (ax + bx) / 2; val y = (ay + by) / 2; val z = (az + bz) / 2; split(to, tone, open, ax, ay, az, x, y, z, cx, cy, cz, deep + 1); split(to, tone, open, x, y, z, bx, by, bz, cx, cy, cz, deep + 1) }
            else if (bc >= ca) { val x = (cx + bx) / 2; val y = (cy + by) / 2; val z = (cz + bz) / 2; split(to, tone, open, ax, ay, az, bx, by, bz, x, y, z, deep + 1); split(to, tone, open, ax, ay, az, x, y, z, cx, cy, cz, deep + 1) }
            else { val x = (ax + cx) / 2; val y = (ay + cy) / 2; val z = (az + cz) / 2; split(to, tone, open, ax, ay, az, bx, by, bz, x, y, z, deep + 1); split(to, tone, open, x, y, z, bx, by, bz, cx, cy, cz, deep + 1) }
            return
        }
        if (to.full) return
        one[0] = ax; one[1] = ay; one[2] = az; one[3] = far(ax, ay, az); one[4] = bx; one[5] = by; one[6] = bz; one[7] = far(bx, by, bz); one[8] = cx; one[9] = cy; one[10] = cz; one[11] = far(cx, cy, cz)
        // Under [Thrift] one bright sheet as far as the light counts, and no ring.
        val i = (if (Thrift.on) r1 else r0) * power; val o = r1 * power
        emit(to, two, cut(one, 3, i, true, two), tone, open, 1f)
        if (Thrift.on) return
        val n = cut(one, 3, i, false, two); if (n > 2) emit(to, tri, cut(two, n, o, true, tri), tone, open, RIM)
    }
    /** Corners as x, y, z and how far from the pool's middle. */
    private val one = FloatArray(12); private val two = FloatArray(32); private val tri = FloatArray(32)
    /** What of the [n]-sided [from] is nearer than [limit], or farther, into [into]. */
    private fun cut(from: FloatArray, n: Int, limit: Float, near: Boolean, into: FloatArray): Int {
        var c = 0
        for (k in 0 until n) {
            val a = k * 4; val b = (k + 1) % n * 4; val da = from[a + 3]; val db = from[b + 3]
            if ((da <= limit) == near) { for (q in 0..3) into[c * 4 + q] = from[a + q]; c++ }
            if ((da <= limit) != (db <= limit)) { val u = (limit - da) / (db - da); for (q in 0..3) into[c * 4 + q] = from[a + q] + (from[b + q] - from[a + q]) * u; c++ }
        }
        return c
    }
    private fun emit(to: Slim, p: FloatArray, n: Int, tone: Int, open: Float, l: Float) {
        var k = 1
        while (k < n - 1) {
            if (to.full) return
            to.color((night[tone] + (lamp[tone] - night[tone]) * l) * open, (night[tone + 1] + (lamp[tone + 1] - night[tone + 1]) * l) * open, (night[tone + 2] + (lamp[tone + 2] - night[tone + 2]) * l) * open)
            put(to, 0, p, 0); put(to, 1, p, k); put(to, 2, p, k + 1); put(to, 3, p, min(k + 2, n - 1)); to.done(); k += 2
        }
    }
    private fun put(to: Slim, k: Int, p: FloatArray, i: Int) { val x = p[i * 4]; val y = p[i * 4 + 1]; val z = p[i * 4 + 2]; to.point(k, stand.foot.x + c * x + s * z, stand.foot.y + y, stand.foot.z - s * x + c * z) }

    private companion object { const val FAR = 2.5f; const val UP = 0.0010f; const val SIDE = 0.03f
        /** The rule's light ends at 1.6 of its width and is enough at 0.4 of its strength; the bright sheet's share of that, and how bright the ring round it is. */
        const val WALK = 1.36f; const val INNER = 0.86f; const val RIM = 0.38f }
}
