package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A mountain as it stands on one real surface: what is drawn, and its bands of light under any sky, facet for facet. */
class Standing internal constructor(val mesh: RockMesh, private val rock: Massif, private val from: IntArray?, /** Which facets are the body of snow over the edge, without its icicles. */ internal val snow: IntRange = IntRange.EMPTY) {
    fun bands(sky: Sky): ByteArray {
        if (sky == rock.level.sky) return mesh.band
        val was = rock.bands(sky); if (from == null) return was
        val sun = Tones.toward(sky)
        return ByteArray(from.size) { if (from[it] >= 0) was[from[it]] else Spill.tone(mesh.normal[it * 3], mesh.normal[it * 3 + 1], mesh.normal[it * 3 + 2], sun).toByte() }
    }
}

/**
 * Where the real surface ends under the foot, the snow spills over its edge. Beyond the edge the flat foot of the rock as built
 * is cut away up to [CUT]; one body of snow takes its place: along the edge a curtain 4 to 10 cm long, and under rock that
 * stands out over the edge a drift that narrows downward and back to the edge. The rock above stays as it is.
 */
internal class Spill(private val m: Massif, private val top: Tabletop) {
    private val rnd = Random(m.level.seed * 131L + 9)
    private fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
    private val base = m.mesh; private val pos = base.pos
    private val x0: Float; private val z0: Float; private val nx: Int; private val nz: Int
    /** Metres to where the foot covers the ground, to rock at [CUT], beyond the edge; below nought: in it. And how high the foot is. */
    /** Scraps of the foot beyond the edge that nothing would hold: left out. */
    private val lost: BooleanArray
    private val foot: FloatArray; private val rock: FloatArray; private val out: FloatArray; private val high: FloatArray

    init {
        var a = 9f; var b = -9f; var c = 9f; var d = -9f
        for (i in 0 until base.rock * 3) if (pos[i * 3 + 1] < CUT + 0.02f) { a = min(a, pos[i * 3]); b = max(b, pos[i * 3]); c = min(c, pos[i * 3 + 2]); d = max(d, pos[i * 3 + 2]) }
        x0 = a - 0.06f; z0 = c - 0.06f; nx = ((b + 0.06f - x0) / MAP).toInt() + 2; nz = ((d + 0.06f - z0) / MAP).toInt() + 2
        out = FloatArray(nx * nz) { top.beyond(x0 + it % nx * MAP, z0 + it / nx * MAP) }
        high = FloatArray(nx * nz); val low = IntArray(nx * nz); val mid = IntArray(nx * nz); val tops = FloatArray(nx * nz)
        // Looking straight down through the skin: how often a line up from each height has left the rock.
        if (out.any { it > 0f }) for (f in 0 until base.rock) {
            val o = f * 9; val ax = pos[o]; val az = pos[o + 2]; val bx = pos[o + 3]; val bz = pos[o + 5]; val cx = pos[o + 6]; val cz = pos[o + 8]
            val area = (bx - ax) * (cz - az) - (bz - az) * (cx - ax); if (area == 0f) continue
            val i0 = max(((min(ax, min(bx, cx)) - x0) / MAP).toInt(), 0); val i1 = min(((max(ax, max(bx, cx)) - x0) / MAP).toInt() + 1, nx - 1)
            for (k in max(((min(az, min(bz, cz)) - z0) / MAP).toInt(), 0)..min(((max(az, max(bz, cz)) - z0) / MAP).toInt() + 1, nz - 1)) for (i in i0..i1) {
                val x = x0 + i * MAP + 1.3e-5f; val z = z0 + k * MAP + 2.1e-5f
                val wa = ((bx - x) * (cz - z) - (bz - z) * (cx - x)) / area; val wb = ((cx - x) * (az - z) - (cz - z) * (ax - x)) / area; val wc = 1 - wa - wb
                if (wa < 0 || wb < 0 || wc < 0) continue
                val y = wa * pos[o + 1] + wb * pos[o + 4] + wc * pos[o + 7]; val w = if (area < 0) 1 else -1; val q = k * nx + i
                if (y > 0.0015f) low[q] += w; tops[q] = max(tops[q], y); if (y > CUT) mid[q] += w else if (w > 0) high[q] = max(high[q], y)
            }
        }
        // What stays: all that joins the surface through the foot at its edge or through rock at the cut, and whatever is part of something tall.
        lost = BooleanArray(low.size); val seen = BooleanArray(low.size); val stack = IntArray(low.size)
        fun solid(q: Int) = mid[q] > 0 || low[q] > 0 && out[q] < 0.025f
        for (s in low.indices) if (!seen[s] && solid(s)) {
            var n = 0; var t = 0; stack[t++] = s; seen[s] = true; var held = false; val all = ArrayList<Int>()
            while (t > 0) { val q = stack[--t]; all += q; n++; if (out[q] < -0.015f || tops[q] > 0.07f) held = true; val i = q % nx; val k = q / nx
                if (i > 0 && !seen[q - 1] && solid(q - 1)) { seen[q - 1] = true; stack[t++] = q - 1 }; if (i < nx - 1 && !seen[q + 1] && solid(q + 1)) { seen[q + 1] = true; stack[t++] = q + 1 }
                if (k > 0 && !seen[q - nx] && solid(q - nx)) { seen[q - nx] = true; stack[t++] = q - nx }; if (k < nz - 1 && !seen[q + nx] && solid(q + nx)) { seen[q + nx] = true; stack[t++] = q + nx } }
            if (!held) for (q in all) { lost[q] = true; low[q] = 0; mid[q] = 0; high[q] = 0f }
        }
        foot = field(BooleanArray(low.size) { low[it] > 0 }); rock = field(BooleanArray(mid.size) { mid[it] > 0 })
        for (q in high.indices) if (mid[q] > 0) high[q] = CUT
    }

    /** Signed metres to the rim of a set of map points: exact along rows, then over columns; then softened a little. */
    private fun field(on: BooleanArray): FloatArray {
        fun far(to: Boolean): FloatArray {
            val g = FloatArray(on.size)
            for (k in 0 until nz) { var d = 1e3f; for (i in 0 until nx) { d = if (on[k * nx + i] == to) 0f else d + 1; g[k * nx + i] = d }; d = 1e3f; for (i in nx - 1 downTo 0) { d = if (on[k * nx + i] == to) 0f else d + 1; g[k * nx + i] = min(g[k * nx + i], d) } }
            return FloatArray(on.size) { val i = it % nx; val k = it / nx; var b = 1e6f; for (e in 0 until nz) { val dz = (e - k).toFloat(); if (dz * dz < b) { val v = g[e * nx + i]; b = min(b, v * v + dz * dz) } }; sqrt(b) }
        }
        val a = far(true); val b = far(false); val s = FloatArray(on.size) { (if (on[it]) 0.5f - b[it] else a[it] - 0.5f) * MAP }
        return FloatArray(s.size) { val i = it % nx; val k = it / nx; if (i == 0 || k == 0 || i == nx - 1 || k == nz - 1) s[it] else (s[it] * 4 + s[it - 1] + s[it + 1] + s[it - nx] + s[it + nx]) / 8 }
    }
    private fun ask(f: FloatArray, x: Float, z: Float): Float {
        val u = ((x - x0) / MAP).coerceIn(0f, nx - 1.001f); val v = ((z - z0) / MAP).coerceIn(0f, nz - 1.001f); val i = u.toInt(); val k = v.toInt(); val a = u - i; val b = v - k; val o = k * nx + i
        return (f[o] * (1 - a) + f[o + 1] * a) * (1 - b) + (f[o + nx] * (1 - a) + f[o + nx + 1] * a) * b
    }
    /** 0..1 in flat patches with straight sides. */
    private fun rag(x: Float, z: Float, size: Float, salt: Int): Float {
        val u = x / size + 40f; val v = z / size + 40f; val i = u.toInt(); val j = v.toInt(); val a = u - i; val b = v - j
        fun h(i: Int, j: Int): Float { var h = i * 374761393 + j * 668265263 + (m.level.seed + salt) * 1274126177; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65535f }
        val p = h(i, j); val q = h(i + 1, j + 1); return if (a > b) { val k = h(i + 1, j); p + (k - p) * a + (q - k) * b } else { val k = h(i, j + 1); p + (k - p) * b + (q - k) * a }
    }
    private val least = top.below?.let { it + 0.004f } ?: -9f
    /** All that a place on the ground says of the snow over it, worked out once: [WAYS] numbers a map point. */
    private val say: FloatArray by lazy { val a = FloatArray(nx * nz * WAYS)
        for (q in 0 until nx * nz) { val o = q * WAYS; a[o] = out[q]; a[o + 1] = rock[q]; a[o + 2] = foot[q]; a[o + 3] = high[q].coerceAtMost(CUT) + 0.005f + min(0f, (out[q] + 0.012f) * 0.25f); if (foot[q] > 0.07f || out[q] < -0.08f) continue
            val x = x0 + q % nx * MAP; val z = z0 + q / nx * MAP
            // How far down it hangs at the edge there: less toward the ends of the foot.
            a[o + 4] = min((0.040f + 0.060f * rag(x, z, 0.085f, 3)) * ((0.012f - foot[q]) / 0.05f).coerceIn(0f, 1f), -least)
            a[o + 5] = 0.012f + 0.016f * rag(x, z, 0.05f, 7); a[o + 6] = 0.012f + 0.010f * rag(x, z, 0.06f, 11); a[o + 7] = 0.045f + 0.050f * rag(x, z, 0.07f, 5) }
        a }

    private inner class Snow : Field {
        override val x0: Float; override val x1: Float; override val z0: Float; override val z1: Float; override val y0 = max(-0.112f, least - 0.01f); override val y1 = CUT + 0.022f
        override var rough = false; override var gx = 0f; override var gy = 1f; override var gz = 0f; override val stuff get() = Shape.SNOW; override val cellA get() = 1; override val cellB get() = 1
        init {
            var a = 9f; var b = -9f; var c = 9f; var d = -9f
            for (q in out.indices) if (out[q] > -0.05f && foot[q] < 0.05f) { val x = this@Spill.x0 + q % nx * MAP; val z = this@Spill.z0 + q / nx * MAP; a = min(a, x); b = max(b, x); c = min(c, z); d = max(d, z) }
            x0 = a - 0.03f; x1 = b + 0.03f; z0 = c - 0.03f; z1 = d + 0.03f
        }
        override fun across(a0: Int, b0: Int, a1: Int, b1: Int) = P3.UP
        override fun twin() = Snow()
        override fun focus(x: Float, y: Float, z: Float, rad: Float): Float { val e = ask(out, x, z); if (-0.06f - e > rad) return -0.06f - e; val f = ask(foot, x, z) - 0.06f; return if (f > rad) f else 0f }
        private var o = 0; private var wa = 0f; private var wb = 0f; private var wc = 0f; private var wd = 0f
        private fun get(w: Int) = say[o + w] * wa + say[o + WAYS + w] * wb + say[o + nx * WAYS + w] * wc + say[o + nx * WAYS + WAYS + w] * wd
        private fun body(x: Float, y: Float, z: Float): Float {
            val u = ((x - this@Spill.x0) / MAP).coerceIn(0f, nx - 1.001f); val v = ((z - this@Spill.z0) / MAP).coerceIn(0f, nz - 1.001f); val i = u.toInt(); val j = v.toInt(); val a = u - i; val b = v - j
            o = (j * nx + i) * WAYS; wa = (1 - a) * (1 - b); wb = a * (1 - b); wc = (1 - a) * b; wd = a * b
            // On the surface ([lid]) a drift that ends in the foot's own snow; over the edge it rounds off.
            val e = get(0); val k = get(1); val f = get(2); val lid = get(3); val h = get(4); val thick = get(5)
            // The curtain: thinner the lower it hangs.
            val down = if (h > 0.004f) (-y / h).coerceIn(0f, 1f) else 0f
            val curtain = max(max(e - thick * (1.15f - 0.75f * down) - 0.004f + max(0f, y) * 0.7f, f - 0.004f), max(-h - y, (y - lid) * 0.8f))
            // Under rock that stands out: in toward its middle the lower it is, and up the further from the edge.
            val drift = max(max((k - get(6) - 0.8f * min(0f, y)) * 0.8f, (y - min(CUT + 0.007f, CUT + 0.007f - max(0f, k) * 0.9f)) * 0.7f), (-get(7) + 0.16f * max(0f, e) - y) * 0.9f)
            val s = min(curtain, drift)
            // Not into the table: on it nothing goes below its top, beside it nothing touches its side.
            val table = min(0.0015f - e, 0.0008f - y)
            return max(max(s, table), max(-0.045f - e, least - y))
        }
        override fun at(x: Float, y: Float, z: Float): Float {
            val v = body(x, y, z); if (rough) return v
            val e = 0.0015f; gx = body(x + e, y, z) - v; gy = body(x, y + e, z) - v; gz = body(x, y, z + e) - v
            val l = sqrt(gx * gx + gy * gy + gz * gz); if (l > 1e-9f) { gx /= l; gy /= l; gz /= l }; return v
        }
    }

    val log = StringBuilder(); private var last = System.nanoTime()
    private fun lap(s: String) { val n = System.nanoTime(); log.append("$s ${(n - last) / 1000000}; "); last = n }
    fun make(): Standing {
        lap("maps")
        // Nothing of the foot reaches over the edge.
        if (out.indices.none { out[it] > 0.002f && foot[it] < 0f }) return Standing(m.mesh, m, null)
        val o = Out(); val tree = Bsp.of(top.rim); var rockEnd = -1
        for (f in 0 until base.count) {
            if (f >= base.rock) { if (rockEnd < 0) rockEnd = o.n; if (gone(f)) continue; o.copy(f); continue }
            var y0 = 9f; var y1 = -9f; for (k in 0..2) { val y = pos[f * 9 + k * 3 + 1]; y0 = min(y0, y); y1 = max(y1, y) }
            val e = (0..2).map { top.beyond(pos[f * 9 + it * 3], pos[f * 9 + it * 3 + 2]) }
            val size = (0..2).maxOf { k -> val a = f * 9 + k * 3; val b = f * 9 + (k + 1) % 3 * 3; val x = pos[a] - pos[b]; val z = pos[a + 2] - pos[b + 2]; sqrt(x * x + z * z) }
            if (y0 >= CUT - 0.001f && y1 < 0.07f && e.min() > 0f) { val i = (((pos[f * 9] + pos[f * 9 + 3] + pos[f * 9 + 6]) / 3 - x0) / MAP + 0.5f).toInt().coerceIn(0, nx - 1); val k = (((pos[f * 9 + 2] + pos[f * 9 + 5] + pos[f * 9 + 8]) / 3 - z0) / MAP + 0.5f).toInt().coerceIn(0, nz - 1); if (lost[k * nx + i]) continue }
            if (y0 >= CUT || e.max() < 0f && e.min() < -size) { o.copy(f); continue }
            val t = listOf(o.corner(f, 0), o.corner(f, 1), o.corner(f, 2)); val upper = clip(t, 0f, -1f, 0f, -CUT); if (upper.size > 2) o.fan(upper, f)
            // One that lies on the surface whole stays whole: no needless corners along its sides.
            val low = clip(t, 0f, 1f, 0f, CUT); val on = tree.inside(low); if (upper.size < 3 && on.sumOf { size(it) } > size(low) * 0.9999) { o.copy(f); continue }
            for (p in on) o.fan(p, f)
        }
        val rockTrims = o.n; if (rockEnd < 0) rockEnd = o.n
        lap("cut"); val snow = Snow(); val sk = Skinner(snow, Skinner.THREADS, 0.0115f)
            .ready().skin(); lap("skin ${sk.tris}"); val want = min(MOST, sk.tris)
        val thin = Thin(sk) { _, _, _ -> false }.to(want); val sun = Tones.toward(m.level.sky)
        // The thinning may push a corner a little under what lies below.
        for (i in 0 until thin.points) if (thin.v[i * 3 + 1] < least) thin.v[i * 3 + 1] = least
        // Or into the side of the table: back out to its edge.
        for (i in 0 until thin.points) if (thin.v[i * 3 + 1] < -0.003f) {
            val x = thin.v[i * 3]; val z = thin.v[i * 3 + 2]; val e = top.beyond(x, z); if (e > -0.001f) continue
            val h = 0.002f; val u = top.beyond(x + h, z) - e; val w = top.beyond(x, z + h) - e; val l = max(sqrt(u * u + w * w), 1e-6f)
            thin.v[i * 3] = x - u / l * e; thin.v[i * 3 + 2] = z - w / l * e
        }
        for (f in 0 until thin.tris) { fun p(k: Int) = thin.t[f * 3 + k].let { P3(thin.v[it * 3], thin.v[it * 3 + 1], thin.v[it * 3 + 2]) }
            o.snow(p(0), p(1), p(2), RockMesh.SNOW, sun) }
        val snowEnd = o.n; lap("thin"); icicles(o, thin, sun)
        return Standing(o.done(rockEnd), m, o.from.copyOf(o.n), rockTrims until snowEnd)
    }

    /** Pines, stones and icicles go with the snow they stood on. */
    private val trims = m.trims
    private fun gone(f: Int): Boolean { for (t in trims) if (f in t.first until t.last) return t.at.y < CUT + 0.004f && top.beyond(t.at.x, t.at.z) > -0.012f - t.wide; return false }

    /** At the lowest rims of the curtain, in threes and fours. */
    private fun icicles(o: Out, s: Skin, sun: P3) {
        val used = ArrayList<P3>(); val low = (0 until s.points).map { P3(s.v[it * 3], s.v[it * 3 + 1], s.v[it * 3 + 2]) }.filter { it.y < -0.028f }.sortedBy { it.y + 0.03f * rag(it.x, it.z, 0.04f, 13) }
        for (p in low) {
            if (used.size >= 26) break; if (used.any { it.to(p) < (if (used.size % 4 == 0) 0.045f else 0.013f) }) continue
            val l = min(r(0.012f, 0.040f), p.y - least); if (l < 0.006f) continue
            used += p; val w = 0.0013f + l * 0.055f; val up = p + P3(0f, 0.007f, 0f); val tip = p - P3(0f, l, 0f); val turn = r(0f, 1.5f)
            fun ring(i: Int): P3 { val a = turn - 2 * PI.toFloat() * i / 4; return up + P3(cos(a) * w, 0f, sin(a) * w) }
            for (i in 0..3) o.snow(ring(i + 1), ring(i), tip, RockMesh.ICE, sun); o.snow(ring(0), ring(1), ring(2), RockMesh.ICE, sun); o.snow(ring(0), ring(2), ring(3), RockMesh.ICE, sun)
        }
    }

    private fun size(p: List<V>): Double { var a = 0.0; for (i in 1 until p.size - 1) { val u = p[i]; val v = p[i + 1]; val o = p[0]; a += (P3(u.x - o.x, u.y - o.y, u.z - o.z).cross(P3(v.x - o.x, v.y - o.y, v.z - o.z))).len() }; return a }
    private class V(val x: Float, val y: Float, val z: Float)
    /** What of a flat piece lies where a x + b y + c z <= d. */
    private fun clip(p: List<V>, a: Float, b: Float, c: Float, d: Float) = Bsp.half(p, a, b, c, d)

    private inner class Out {
        var n = 0; var pos = FloatArray(9 * (base.count + 4000)); var nor = FloatArray(3 * (base.count + 4000)); var paint = ByteArray(base.count + 4000); var band = ByteArray(base.count + 4000); var shade = FloatArray(3 * (base.count + 4000)); var from = IntArray(base.count + 4000)
        fun corner(f: Int, k: Int) = V(base.pos[f * 9 + k * 3], base.pos[f * 9 + k * 3 + 1], base.pos[f * 9 + k * 3 + 2])
        private fun room() { if (n < paint.size) return; val s = n * 2; pos = pos.copyOf(s * 9); nor = nor.copyOf(s * 3); paint = paint.copyOf(s); band = band.copyOf(s); shade = shade.copyOf(s * 3); from = from.copyOf(s) }
        private fun like(f: Int) { base.normal.copyInto(nor, n * 3, f * 3, f * 3 + 3); paint[n] = base.paint[f]; band[n] = base.band[f]; base.shade.copyInto(shade, n * 3, f * 3, f * 3 + 3); from[n] = f; n++ }
        fun copy(f: Int) { room(); base.pos.copyInto(pos, n * 9, f * 9, f * 9 + 9); like(f) }
        fun fan(p: List<V>, f: Int) { for (i in 1 until p.size - 1) { room(); var o = n * 9; for (q in arrayOf(p[0], p[i], p[i + 1])) { pos[o++] = q.x; pos[o++] = q.y; pos[o++] = q.z }; like(f) } }
        fun snow(a: P3, b: P3, c: P3, p: Int, sun: P3) {
            val q = (b - a).cross(c - a); if (q.len() < 1e-10f) return; val u = q.unit(); room(); var o = n * 9; for (v in arrayOf(a, b, c)) { pos[o++] = v.x; pos[o++] = v.y; pos[o++] = v.z }
            nor[n * 3] = u.x; nor[n * 3 + 1] = u.y; nor[n * 3 + 2] = u.z; paint[n] = p.toByte(); band[n] = tone(u.x, u.y, u.z, sun).toByte(); shade.fill(1f, n * 3, n * 3 + 3); from[n] = -1; n++
        }
        fun done(rock: Int) = RockMesh(pos.copyOf(n * 9), nor.copyOf(n * 3), paint.copyOf(n), band.copyOf(n), shade.copyOf(n * 3), rock)
    }

    /** A plan cut into pieces that lie wholly on or off the surface: any simple outline, notches too. */
    private class Bsp(val a: Float, val c: Float, val d: Float, val on: Bsp?, val off: Bsp?) {
        /** The parts of [p] on the surface. */
        fun inside(p: List<V>): List<List<V>> {
            if (p.size < 3) return emptyList()
            val l = half(p, a, 0f, c, d); val r = half(p, -a, 0f, -c, -d)
            return (if (l.size < 3) emptyList() else on?.inside(l) ?: listOf(l)) + (if (r.size < 3) emptyList() else off?.inside(r) ?: emptyList())
        }
        companion object {
            fun of(rim: FloatArray): Bsp { val n = rim.size / 2; return build((0 until n).map { val j = (it + 1) % n; floatArrayOf(rim[it * 2], rim[it * 2 + 1], rim[j * 2], rim[j * 2 + 1]) })!! }
            private fun build(s: List<FloatArray>): Bsp? {
                if (s.isEmpty()) return null
                val e = s.maxByOrNull { val x = it[2] - it[0]; val z = it[3] - it[1]; x * x + z * z }!!; val ux = e[2] - e[0]; val uz = e[3] - e[1]; val l = sqrt(ux * ux + uz * uz)
                // The inside lies to the left: outward is to the right.
                val a = uz / l; val c = -ux / l; val d = a * e[0] + c * e[1]; val on = ArrayList<FloatArray>(); val off = ArrayList<FloatArray>()
                for (q in s) if (q !== e) { val v = a * q[0] + c * q[1] - d; val w = a * q[2] + c * q[3] - d
                    if (v <= 1e-6f && w <= 1e-6f) { if (v < -1e-6f || w < -1e-6f) on += q } else if (v >= -1e-6f && w >= -1e-6f) off += q
                    else { val t = v / (v - w); val x = q[0] + (q[2] - q[0]) * t; val z = q[1] + (q[3] - q[1]) * t; val h = floatArrayOf(q[0], q[1], x, z); val g = floatArrayOf(x, z, q[2], q[3]); if (v < 0) { on += h; off += g } else { off += h; on += g } } }
                return Bsp(a, c, d, build(on), build(off))
            }
            fun half(p: List<V>, a: Float, b: Float, c: Float, d: Float): List<V> {
                val out = ArrayList<V>(p.size + 1)
                for (i in p.indices) { val s = p[i]; val e = p[(i + 1) % p.size]; val v = a * s.x + b * s.y + c * s.z - d; val w = a * e.x + b * e.y + c * e.z - d
                    if (v <= 0f) out += s
                    if (v < 0f && w > 0f || v > 0f && w < 0f) {
                        // Reckoned the same way from both ends, or neighbours part.
                        val turn = s.x > e.x || s.x == e.x && (s.z > e.z || s.z == e.z && s.y > e.y); val g = if (turn) e else s; val h = if (turn) s else e; val t = if (turn) w / (w - v) else v / (v - w)
                        out += V(g.x + (h.x - g.x) * t, g.y + (h.y - g.y) * t, g.z + (h.z - g.z) * t)
                    } }
                return out
            }
        }
    }

    companion object {
        /** Beyond the edge the rock as built ends at this height: over the flat snow, under every ledge. */
        const val CUT = 0.032f
        const val MAP = 0.01f; private const val WAYS = 8; const val MOST = 900
        fun tone(x: Float, y: Float, z: Float, sun: P3): Int = if (y < -0.6f) Tones.DEEP else Tones.band(x * sun.x + y * sun.y + z * sun.z)
    }
}
