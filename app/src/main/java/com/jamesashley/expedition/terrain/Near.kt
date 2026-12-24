package com.jamesashley.expedition.terrain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The nearest place on a closed skin and on which side of it a point lies. Each corner of a 2 cm grid knows its nearest facet;
 * a point asks the facets of the eight corners round it, then the facets in reach of the best. No allocation; one thread at a time
 * is NOT needed: every question uses its own [Hit].
 */
internal class Near(private val s: Skin) {
    /** An answer: signed distance, the place, the outward slope there, and the facet. */
    class Hit { var d = 0f; var x = 0f; var y = 0f; var z = 0f; var nx = 0f; var ny = 0f; var nz = 0f; var f = 0; internal var q = 0f; internal var part = 0; internal var ax = 0f; internal var ay = 0f; internal var az = 0f }

    private val v = s.v; private val t = s.t; private val nt = s.tris
    val fn = FloatArray(nt * 3); private val vn = FloatArray(s.points * 3); private val en = FloatArray(nt * 9)
    private val ox: Float; private val oy: Float; private val oz: Float; private val nx: Int; private val ny: Int; private val nz: Int
    private val near: IntArray; private val dist: FloatArray; private val first: IntArray; private val list: IntArray

    init {
        val edge = HashMap<Long, Int>(nt * 3)
        for (f in 0 until nt) {
            val a = t[f * 3] * 3; val b = t[f * 3 + 1] * 3; val c = t[f * 3 + 2] * 3
            val ux = v[b] - v[a]; val uy = v[b + 1] - v[a + 1]; val uz = v[b + 2] - v[a + 2]; val wx = v[c] - v[a]; val wy = v[c + 1] - v[a + 1]; val wz = v[c + 2] - v[a + 2]
            var x = uy * wz - uz * wy; var y = uz * wx - ux * wz; var z = ux * wy - uy * wx; val l = sqrt(x * x + y * y + z * z) + 1e-20f; x /= l; y /= l; z /= l
            fn[f * 3] = x; fn[f * 3 + 1] = y; fn[f * 3 + 2] = z
            for (k in 0..2) {
                val p = t[f * 3 + k] * 3; val q = t[f * 3 + (k + 1) % 3] * 3; val r = t[f * 3 + (k + 2) % 3] * 3
                val ex = v[q] - v[p]; val ey = v[q + 1] - v[p + 1]; val ez = v[q + 2] - v[p + 2]; val gx = v[r] - v[p]; val gy = v[r + 1] - v[p + 1]; val gz = v[r + 2] - v[p + 2]
                val cs = (ex * gx + ey * gy + ez * gz) / (sqrt((ex * ex + ey * ey + ez * ez) * (gx * gx + gy * gy + gz * gz)) + 1e-20f)
                val an = kotlin.math.acos(cs.coerceIn(-1f, 1f)); vn[p] += x * an; vn[p + 1] += y * an; vn[p + 2] += z * an
                edge[p.toLong() shl 32 or q.toLong()] = f * 3 + k
            }
        }
        for (f in 0 until nt) for (k in 0..2) {
            val p = t[f * 3 + k] * 3; val q = t[f * 3 + (k + 1) % 3] * 3; val g = (edge[q.toLong() shl 32 or p.toLong()] ?: (f * 3)) / 3
            for (i in 0..2) en[(f * 3 + k) * 3 + i] = fn[f * 3 + i] + fn[g * 3 + i]
        }
        var x0 = 1e9f; var y0 = 1e9f; var z0 = 1e9f; var x1 = -1e9f; var y1 = -1e9f; var z1 = -1e9f
        for (i in v.indices step 3) { x0 = min(x0, v[i]); x1 = max(x1, v[i]); y0 = min(y0, v[i + 1]); y1 = max(y1, v[i + 1]); z0 = min(z0, v[i + 2]); z1 = max(z1, v[i + 2]) }
        ox = x0 - EDGE; oy = y0 - EDGE; oz = z0 - EDGE; nx = ((x1 + EDGE - ox) / H).toInt() + 2; ny = ((y1 + EDGE - oy) / H).toInt() + 2; nz = ((z1 + EDGE - oz) / H).toInt() + 2
        val n = nx * ny * nz; near = IntArray(n) { -1 }; dist = FloatArray(n) { 1e9f }
        // Facets by the cells their boxes touch.
        val cnt = IntArray(n + 1)
        fun cells(f: Int, go: (Int) -> Unit) {
            fun lo(k: Int) = min(v[t[f * 3] * 3 + k], min(v[t[f * 3 + 1] * 3 + k], v[t[f * 3 + 2] * 3 + k]))
            fun hi(k: Int) = max(v[t[f * 3] * 3 + k], max(v[t[f * 3 + 1] * 3 + k], v[t[f * 3 + 2] * 3 + k]))
            for (k in ((lo(2) - oz) / H).toInt()..((hi(2) - oz) / H).toInt()) for (j in ((lo(1) - oy) / H).toInt()..((hi(1) - oy) / H).toInt()) for (i in ((lo(0) - ox) / H).toInt()..((hi(0) - ox) / H).toInt()) go((k * ny + j) * nx + i)
        }
        for (f in 0 until nt) cells(f) { cnt[it + 1]++ }
        for (i in 0 until n) cnt[i + 1] += cnt[i]
        first = cnt; list = IntArray(cnt[n]); val at = cnt.copyOf(); for (f in 0 until nt) cells(f) { list[at[it]++] = f }
        // Every corner of a touched cell measures the facets there; then nearness spreads both ways through the grid.
        val h = Hit()
        fun tell(o: Int, f: Int) { if (near[o] == f) return; h.q = dist[o]; if (closer(f, ox + (o % nx) * H, oy + (o / nx % ny) * H, oz + (o / (nx * ny)) * H, h)) { dist[o] = h.q; near[o] = f } }
        for (c in 0 until n) for (e in first[c] until first[c + 1]) for (q in 0..7) tell(c + (q and 1) + (q shr 1 and 1) * nx + (q shr 2) * nx * ny, list[e])
        fun spread(back: Boolean) {
            val s = if (back) -1 else 1
            for (kk in 0 until nz) for (jj in 0 until ny) for (ii in 0 until nx) {
                val i = if (back) nx - 1 - ii else ii; val j = if (back) ny - 1 - jj else jj; val k = if (back) nz - 1 - kk else kk; val o = (k * ny + j) * nx + i
                for (m in 1..7) { val a = i - s * (m and 1); val b = j - s * (m shr 1 and 1); val c = k - s * (m shr 2); if (a in 0 until nx && b in 0 until ny && c in 0 until nz) { val f = near[(c * ny + b) * nx + a]; if (f >= 0) tell(o, f) } }
                if (jj > 0) { val p = o - s * nx + s; if (i + s in 0 until nx && near[p] >= 0) tell(o, near[p]) }
                if (kk > 0) { val p = o - s * nx * ny + s; if (i + s in 0 until nx && near[p] >= 0) tell(o, near[p]); val q = o - s * nx * ny + s * nx; if (j + s in 0 until ny && near[q] >= 0) tell(o, near[q]) }
            }
        }
        spread(false); spread(true)
    }

    /** Is facet [f] nearer to the point than h.q (squared)? Then h holds its nearest place. (After Ericson, closest point on a triangle.) */
    private fun closer(f: Int, x: Float, y: Float, z: Float, h: Hit): Boolean {
        val a = t[f * 3] * 3; val b = t[f * 3 + 1] * 3; val c = t[f * 3 + 2] * 3
        val ax = v[a]; val ay = v[a + 1]; val az = v[a + 2]; val px = x - ax; val py = y - ay; val pz = z - az
        val off = px * fn[f * 3] + py * fn[f * 3 + 1] + pz * fn[f * 3 + 2]; if (off * off >= h.q) return false
        val ux = v[b] - ax; val uy = v[b + 1] - ay; val uz = v[b + 2] - az; val wx = v[c] - ax; val wy = v[c + 1] - ay; val wz = v[c + 2] - az
        val d1 = ux * px + uy * py + uz * pz; val d2 = wx * px + wy * py + wz * pz
        var s: Float; var r: Float; var part: Int
        val uu = ux * ux + uy * uy + uz * uz; val uw = ux * wx + uy * wy + uz * wz; val ww = wx * wx + wy * wy + wz * wz
        val d3 = d1 - uu; val d4 = d2 - uw; val d5 = d1 - uw; val d6 = d2 - ww
        if (d1 <= 0 && d2 <= 0) { s = 0f; r = 0f; part = 1 }
        else if (d3 >= 0 && d4 <= d3) { s = 1f; r = 0f; part = 2 }
        else if (d6 >= 0 && d5 <= d6) { s = 0f; r = 1f; part = 3 }
        else {
            val vc = d1 * d4 - d3 * d2; val vb = d5 * d2 - d1 * d6; val va = d3 * d6 - d5 * d4
            if (vc <= 0 && d1 >= 0 && d3 <= 0) { s = d1 / (d1 - d3); r = 0f; part = 4 }
            else if (vb <= 0 && d2 >= 0 && d6 <= 0) { s = 0f; r = d2 / (d2 - d6); part = 6 }
            else if (va <= 0 && d4 - d3 >= 0 && d5 - d6 >= 0) { r = (d4 - d3) / ((d4 - d3) + (d5 - d6)); s = 1 - r; part = 5 }
            else { val k = 1f / (va + vb + vc); s = vb * k; r = vc * k; part = 0 }
        }
        val qx = ax + ux * s + wx * r; val qy = ay + uy * s + wy * r; val qz = az + uz * s + wz * r
        val e = (x - qx) * (x - qx) + (y - qy) * (y - qy) + (z - qz) * (z - qz)
        if (e >= h.q) return false
        h.q = e; h.x = qx; h.y = qy; h.z = qz; h.f = f; h.part = part
        return true
    }

    fun ask(px: Float, py: Float, pz: Float, h: Hit): Float {
        // From outside the grid ask at its edge: far away only the size matters.
        val x = px.coerceIn(ox + 0.001f, ox + (nx - 1.001f) * H); val y = py.coerceIn(oy + 0.001f, oy + (ny - 1.001f) * H); val z = pz.coerceIn(oz + 0.001f, oz + (nz - 1.001f) * H)
        val i = ((x - ox) / H).toInt(); val j = ((y - oy) / H).toInt(); val k = ((z - oz) / H).toInt(); val o = (k * ny + j) * nx + i
        h.q = 1e9f; h.f = -1; var last = -1
        for (c in 0..7) { val f = near[o + (c and 1) + (c shr 1 and 1) * nx + (c shr 2) * nx * ny]; if (f != last && f != h.f || c == 0) closer(f, px, py, pz, h); last = f }
        val r = sqrt(h.q)
        if (r < 0.03f) {
            val i0 = max(((x - r - ox) / H).toInt(), 0); val i1 = min(((x + r - ox) / H).toInt(), nx - 1); val j0 = max(((y - r - oy) / H).toInt(), 0); val j1 = min(((y + r - oy) / H).toInt(), ny - 1); val k0 = max(((z - r - oz) / H).toInt(), 0); val k1 = min(((z + r - oz) / H).toInt(), nz - 1)
            for (c in k0..k1) for (b in j0..j1) for (a in i0..i1) { val q = (c * ny + b) * nx + a; for (e in first[q] until first[q + 1]) closer(list[e], px, py, pz, h) }
        }
        val f = h.f
        when (h.part) {
            0 -> { h.ax = fn[f * 3]; h.ay = fn[f * 3 + 1]; h.az = fn[f * 3 + 2] }
            in 1..3 -> { val p = t[f * 3 + h.part - 1] * 3; h.ax = vn[p]; h.ay = vn[p + 1]; h.az = vn[p + 2] }
            else -> { val e = (f * 3 + h.part - 4) * 3; h.ax = en[e]; h.ay = en[e + 1]; h.az = en[e + 2] }
        }
        val side = (px - h.x) * h.ax + (py - h.y) * h.ay + (pz - h.z) * h.az
        h.nx = fn[f * 3]; h.ny = fn[f * 3 + 1]; h.nz = fn[f * 3 + 2]
        h.d = if (side < 0f) -sqrt(h.q) else sqrt(h.q)
        return h.d
    }
    private companion object { const val H = 0.02f; const val EDGE = 0.10f }
}
