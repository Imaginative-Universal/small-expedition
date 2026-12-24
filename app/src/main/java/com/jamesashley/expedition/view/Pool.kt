package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Dyn
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Body
import com.jamesashley.expedition.terrain.RockMesh
import com.pico.spatial.core.math.Vector3
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Triangles with a colour at each corner, rewritten every frame. */
internal class Patch(cap: Int, centre: Vector3, half: Vector3, name: String) : Dyn(cap, 1, centre, half, name) {
    /** Corner [k] of the triangle being written; the third is written twice. */
    fun corner(k: Int, x: Float, y: Float, z: Float) { put(n * 4 + k, x, y, z); if (k == 2) { put(n * 4 + 3, x, y, z); n++ } }
    /** Corner [k] of 0..3 of a quad; [done] ends it. */
    fun point(k: Int, x: Float, y: Float, z: Float) = put(n * 4 + k, x, y, z)
    fun done() { n++ }
}

/**
 * The lantern's pool (art bible, section 3): where the look falls on the rock, the facets round that place are drawn again
 * a hair above it in the lamp's tones, which mix back to the night at the rim. A change of colour, not of light. Where the
 * look meets nothing the pool stays on the rock nearest to it. All in the mountain's frame inside; told and asked in the root's.
 */
internal class Pool(private val rock: Body, private val m: RockMesh, private val stand: Stand, private val band: ByteArray) {
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private val night = Tint().set(Sky.Night).rgb; private val lamp = Tint().lamp().rgb
    /** The middle of each facet and how far its corners are from it. */
    private val mid = FloatArray(m.count * 4)
    private var px = 0f; private var py = 0f; private var pz = 0f; private var known = false
    /** Full light within [r0] of the lit place, none beyond [r1], metres. */
    private var r0 = 0.07f; private var r1 = 0.10f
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
    fun aim(eye: P3, look: P3, wide: Float, dt: Float) {
        val ox = eye.x - stand.foot.x; val oy = eye.y - stand.foot.y; val oz = eye.z - stand.foot.z
        ex = c * ox - s * oz; ey = oy; ez = s * ox + c * oz
        // The way through the rock's shape is dear: asked every third frame, glided to in between.
        if (!known || turn++ % 3 == 0) seek(P3(c * look.x - s * look.z, look.y, s * look.x + c * look.z), wide)
        val k = if (known) (dt / 0.06f).coerceAtMost(1f) else 1f; known = true
        px += (tx - px) * k; py += (ty - py) * k; pz += (tz - pz) * k
    }
    private var turn = 0; private var tx = 0f; private var ty = 0f; private var tz = 0f
    private fun seek(look: P3, wide: Float) {
        val lx = look.x; val lz = look.z
        var t = 0.05f; var best = 9f; var at = 0.5f; var i = 0
        while (t < FAR && i++ < 60) { val d = rock.depth(ex + lx * t, ey + look.y * t, ez + lz * t); if (d < best) { best = d; at = t }; if (d < 0.002f) break; t += max(d * 0.95f, 0.004f) }
        var x = ex + lx * at; var y = ey + look.y * at; var z = ez + lz * at
        if (best > 0.004f) rock.nearest(P3(x, y, z), 2f)?.let { x = it.at.x; y = it.at.y; z = it.at.z }
        tx = x; ty = y; tz = z
        // As wide as the rule's cone at that distance, near the bible's 7 and 10 cm.
        val r = (at * tan(wide * 0.01745f)).coerceIn(0.06f, 0.12f); r1 = r + 0.015f; r0 = r - 0.015f
    }

    /** 1 in the middle of the pool .. 0 outside it, for a place in the root's frame. */
    fun lit(x: Float, y: Float, z: Float): Float {
        val dx = x - stand.foot.x; val dz = z - stand.foot.z
        return at(c * dx - s * dz, y - stand.foot.y, s * dx + c * dz)
    }
    private fun at(x: Float, y: Float, z: Float): Float { val d = sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz)); return power * (1f - smooth((d - r0) / (r1 - r0))) }

    fun draw(to: Patch, fade: Float) {
        if (fade < 0.999f) return
        for (f in 0 until m.count) {
            val o = f * 4; val x = mid[o] - px; val y = mid[o + 1] - py; val z = mid[o + 2] - pz; val far = r1 + mid[o + 3]
            if (x * x + y * y + z * z > far * far) continue
            val nx = m.normal[f * 3]; val ny = m.normal[f * 3 + 1]; val nz = m.normal[f * 3 + 2]
            if ((ex - mid[o]) * nx + (ey - mid[o + 1]) * ny + (ez - mid[o + 2]) * nz < -0.04f) continue
            for (k in 0..2) { a[k * 3] = m.pos[f * 9 + k * 3] + nx * UP; a[k * 3 + 1] = m.pos[f * 9 + k * 3 + 1] + ny * UP; a[k * 3 + 2] = m.pos[f * 9 + k * 3 + 2] + nz * UP }
            split(to, (m.paint[f] * 4 + band[f]) * 3, Tint.open(m.shade[f * 3]), a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], 0)
        }
    }

    /** Cuts the longest side until none is over 3 cm, so that the pool's rim is round. */
    private fun split(to: Patch, tone: Int, open: Float, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, deep: Int) {
        val ab = (bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az); val bc = (cx - bx) * (cx - bx) + (cy - by) * (cy - by) + (cz - bz) * (cz - bz); val ca = (ax - cx) * (ax - cx) + (ay - cy) * (ay - cy) + (az - cz) * (az - cz)
        if (deep < 5 && max(ab, max(bc, ca)) > SIDE * SIDE) {
            if (ab >= bc && ab >= ca) { val x = (ax + bx) / 2; val y = (ay + by) / 2; val z = (az + bz) / 2; split(to, tone, open, ax, ay, az, x, y, z, cx, cy, cz, deep + 1); split(to, tone, open, x, y, z, bx, by, bz, cx, cy, cz, deep + 1) }
            else if (bc >= ca) { val x = (cx + bx) / 2; val y = (cy + by) / 2; val z = (cz + bz) / 2; split(to, tone, open, ax, ay, az, bx, by, bz, x, y, z, deep + 1); split(to, tone, open, ax, ay, az, x, y, z, cx, cy, cz, deep + 1) }
            else { val x = (ax + cx) / 2; val y = (ay + cy) / 2; val z = (az + cz) / 2; split(to, tone, open, ax, ay, az, bx, by, bz, x, y, z, deep + 1); split(to, tone, open, x, y, z, bx, by, bz, cx, cy, cz, deep + 1) }
            return
        }
        val la = at(ax, ay, az); val lb = at(bx, by, bz); val lc = at(cx, cy, cz)
        if (la + lb + lc < 0.01f || to.full) return
        put(to, 0, tone, open, la, ax, ay, az); put(to, 1, tone, open, lb, bx, by, bz); put(to, 2, tone, open, lc, cx, cy, cz)
    }
    private fun put(to: Patch, k: Int, tone: Int, open: Float, l: Float, x: Float, y: Float, z: Float) {
        to.color((night[tone] + (lamp[tone] - night[tone]) * l) * open, (night[tone + 1] + (lamp[tone + 1] - night[tone + 1]) * l) * open, (night[tone + 2] + (lamp[tone + 2] - night[tone + 2]) * l) * open)
        to.corner(k, stand.foot.x + c * x + s * z, stand.foot.y + y, stand.foot.z - s * x + c * z)
    }

    private companion object { const val FAR = 2.5f; const val UP = 0.0006f; const val SIDE = 0.03f }
}
