package com.jamesashley.expedition.figure

import kotlin.math.max
import kotlin.math.sqrt

/** The light on the figures: where it comes from (unit), the least a face gets (art bible, section 3: 0.35), and one tint for all. */
class Light(var x: Float = 0.4466f, var y: Float = 0.7443f, var z: Float = 0.4962f, var floor: Float = 0.35f) {
    /** Takes a direction of any length, for the sky of an expedition. */
    fun from(ax: Float, ay: Float, az: Float) { val l = sqrt(ax * ax + ay * ay + az * az); x = ax / l; y = ay / l; z = az / l }
}

/**
 * Many turned [Flesh]es as one list of coloured quads, [STRIDE] floats a vertex: x, y, z and the colour packed into four
 * bytes. Per bone it makes the light and the eye local, so a face costs one or two dot products, and only corners that
 * differ are turned. Faces turned from the eye are left out. Allocates nothing once made. Not thread-safe.
 * Example: `batch.begin(); batch.eye(x, y, z); batch.add(flesh, mats, bone * 12, 1f, 1f, 1f); upload(batch.out, batch.count)`.
 */
class Batch(val cap: Int) {
    val out = FloatArray(cap * 4 * STRIDE)
    /** Quads written, and those there was no room for. */
    var count = 0; private set
    var lost = 0; private set
    val light = Light()
    /** False: faces turned away are written too, for a mesh that is baked once. */
    var cull = true
    private var ex = 0f; private var ey = 0f; private var ez = 0f
    private val at = FloatArray(MOST_PTS * 3)

    fun begin() { count = 0; lost = 0 }
    fun eye(x: Float, y: Float, z: Float) { ex = x; ey = y; ez = z }

    /** Writes [f] as [m] (at [o], [Mat]'s layout, into metres) places it, its colours times the tint. */
    fun add(f: Flesh, m: FloatArray, o: Int, tr: Float, tg: Float, tb: Float) {
        val a = m[o]; val b = m[o + 1]; val c = m[o + 2]; val tx = m[o + 3]
        val d = m[o + 4]; val e = m[o + 5]; val g = m[o + 6]; val ty = m[o + 7]
        val h = m[o + 8]; val i = m[o + 9]; val j = m[o + 10]; val tz = m[o + 11]
        // The eye in the bone's own frame, by the inverse: a limb may be stretched.
        val c0 = e * j - g * i; val c1 = g * h - d * j; val c2 = d * i - e * h; val det = a * c0 + b * c1 + c * c2
        if (det < 1e-15f) return
        val q = 1f / det; val px = ex - tx; val py = ey - ty; val pz = ez - tz
        val lx = (c0 * px + (c * i - b * j) * py + (b * g - c * e) * pz) * q
        val ly = (c1 * px + (a * j - c * h) * py + (c * d - a * g) * pz) * q
        val lz = (c2 * px + (b * h - a * i) * py + (a * e - b * d) * pz) * q
        val s0 = 1f / sqrt(a * a + d * d + h * h); val s1 = 1f / sqrt(b * b + e * e + i * i); val s2 = 1f / sqrt(c * c + g * g + j * j)
        // Two eyes, and a head that moves until the frame is shown: a face counts as turned away only when it is for all of them.
        val slack = if (cull) -EYES * s0 else -1e9f
        val sx = (light.x * a + light.y * d + light.z * h) * s0 * 0.595f; val sy = (light.x * b + light.y * e + light.z * i) * s1 * 0.595f; val sz = (light.x * c + light.y * g + light.z * j) * s2 * 0.595f
        val floor = max(light.floor, f.least)

        val pts = f.pts; val at = at; var k = 0
        while (k < pts.size) {
            val x = pts[k]; val y = pts[k + 1]; val z = pts[k + 2]
            at[k] = a * x + b * y + c * z + tx; at[k + 1] = d * x + e * y + g * z + ty; at[k + 2] = h * x + i * y + j * z + tz
            k += 3
        }
        val plane = f.plane; val idx = f.idx; val rgb = f.rgb; val out = out; var n = count; val faces = f.shines.size
        for (w in 0 until faces) {
            val r = w * 4; val nx = plane[r]; val ny = plane[r + 1]; val nz = plane[r + 2]
            if (nx * lx + ny * ly + nz * lz - plane[r + 3] < slack) continue
            if (n >= cap) { lost++; continue }
            // ADR-0003's rule, 0.08 + 0.85 * (0.7 n.l + 0.3), with a floor.
            var v = nx * sx + ny * sy + nz * sz + 0.335f
            if (v < floor) v = floor
            if (f.shines[w]) v = 1f
            val u = w * 3
            var cr = (rgb[u] * v * tr * 255f + 0.5f).toInt(); var cg = (rgb[u + 1] * v * tg * 255f + 0.5f).toInt(); var cb = (rgb[u + 2] * v * tb * 255f + 0.5f).toInt()
            if (cr > 255) cr = 255; if (cg > 255) cg = 255; if (cb > 255) cb = 255
            // Bytes r, g, b, a in memory. Alpha 254, not 255: with 255 the bits could be a not-a-number, which a copy may change.
            val col = Float.fromBits((254 shl 24) or (cb shl 16) or (cg shl 8) or cr)
            var p = n * 4 * STRIDE
            var t = idx[r] * 3; out[p] = at[t]; out[p + 1] = at[t + 1]; out[p + 2] = at[t + 2]; out[p + 3] = col
            t = idx[r + 1] * 3; out[p + 4] = at[t]; out[p + 5] = at[t + 1]; out[p + 6] = at[t + 2]; out[p + 7] = col
            t = idx[r + 2] * 3; out[p + 8] = at[t]; out[p + 9] = at[t + 1]; out[p + 10] = at[t + 2]; out[p + 11] = col
            t = idx[r + 3] * 3; out[p + 12] = at[t]; out[p + 13] = at[t + 1]; out[p + 14] = at[t + 2]; out[p + 15] = col
            n++
        }
        count = n
    }

    companion object {
        /** Floats a vertex; four bytes each, so 16 bytes a vertex and 64 a quad. */
        const val STRIDE = 4
        /** Metres from between the eyes to an eye, with some to spare. */
        private const val EYES = 0.045f
        private const val MOST_PTS = 512
    }
}
