package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.P3
import java.lang.ref.SoftReference
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.sqrt

/** A closed skin of triangles: [v] three floats a point, [t] three points a triangle, turned outward. */
internal class Skin(val v: FloatArray, val t: IntArray) { val tris get() = t.size / 3; val points get() = v.size / 3 }

/**
 * The three arrays with a place for each sample, some 7 MB: lent from one rock to the next, so that the collector gets no work
 * while somebody climbs. One set is kept, and only as long as memory is not short; who comes while it is out gets a new one.
 */
internal class Bench private constructor(n: Int) {
    val f = FloatArray(n); val stack = IntArray(n); val seen = ByteArray(n)
    companion object {
        private val kept = AtomicReference<SoftReference<Bench>?>()
        fun take(n: Int): Bench { val b = kept.getAndSet(null)?.get(); return if (b != null && b.f.size >= n) b.also { it.seen.fill(0) } else Bench(n + n / 8) }
        fun give(b: Bench) { val k = kept.get()?.get(); if (k == null || k.f.size <= b.f.size) kept.set(SoftReference(b)) }
    }
}

/**
 * Turns a [Shape] into a closed skin (dual contouring: one point in each cell the surface passes, put where the planes round
 * it meet, so edges stay sharp). Before that the inside and outside samples are made so that no cell is ambiguous, hollows
 * are filled and loose pieces dropped: the skin is then one closed surface.
 */
internal class Skinner(private val shape: Field, private val threads: Int = THREADS, step: Float = STEP) {
    private val shelves = (shape as? Shape)?.shelves ?: emptyList(); private val hung = shape is Shape && shape.hung
    private val xs = steps(shape.x0, shape.x1, step, emptyList())
    private val ys = steps(shape.y0, shape.y1, step, shape.layers)
    private val zs = steps(shape.z0, shape.z1, step, emptyList())
    private val nx = xs.size; private val ny = ys.size; private val nz = zs.size
    private val count = nx * ny * nz
    /** Lent by [Bench], may be longer than [count]. */
    private val bench = Bench.take(count); private val f = bench.f
    private fun ix(i: Int, j: Int, k: Int) = (k * ny + j) * nx + i
    /** How many samples had to be changed, and pieces dropped: for the tests. */
    var mended = 0; private set
    var dropped = 0; private set
    /** What each part took, for the tests. */
    val laps = StringBuilder(); private var since = Massif.clock()
    private fun lap(s: String) { val n = Massif.clock(); laps.append("$s ${(n - since) / 100000 / 10f} "); since = n }

    /** Even steps, with the wanted places put in and steps too near them taken out. */
    private fun steps(a: Float, b: Float, h: Float, extra: List<Float>): FloatArray {
        val e = ArrayList<Float>(); for (x in extra.sorted()) if (e.isEmpty() || x - e.last() > 0.0025f) e += x
        val out = ArrayList<Float>(); var x = a; var i = 0
        while (x < b + h) {
            while (i < e.size && e[i] < x) out += e[i++]
            if (e.none { abs(it - x) < 0.0038f }) out += x
            x += h
        }
        return out.sorted().toFloatArray()
    }

    private fun sample() {
        val b = 6
        share((nz + b - 1) / b) { w, n ->
            val shape = w.shape; shape.rough = true; val k0 = n * b
            for (j0 in 0 until ny step b) for (i0 in 0 until nx step b) {
                val i1 = minOf(i0 + b, nx) - 1; val j1 = minOf(j0 + b, ny) - 1; val k1 = minOf(k0 + b, nz) - 1
                val dx = (xs[i1] - xs[i0]) / 2; val dy = (ys[j1] - ys[j0]) / 2; val dz = (zs[k1] - zs[k0]) / 2
                val far = shape.focus(xs[i0] + dx, ys[j0] + dy, zs[k0] + dz, sqrt(dx * dx + dy * dy + dz * dz) + 0.0001f)
                for (k in k0..k1) for (j in j0..j1) { var o = ix(i0, j, k); for (i in i0..i1) { f[o++] = if (far != 0f) far else shape.at(xs[i], ys[j], zs[k]) } }
            }
            shape.rough = false
        }
        // The outermost samples are air, so the skin closes.
        for (k in 0 until nz) for (j in 0 until ny) for (i in 0 until nx) if (i == 0 || j == 0 || k == 0 || i == nx - 1 || j == ny - 1 || k == nz - 1) { val o = ix(i, j, k); if (f[o] <= 0f) f[o] = 1e-4f }
        for (o in 0 until count) if (f[o] == 0f) f[o] = 1e-6f
    }

    private fun mask(o: Int): Int {
        var m = 0; if (f[o] < 0) m = 1; if (f[o + 1] < 0) m += 2; val a = o + nx; if (f[a] < 0) m += 4; if (f[a + 1] < 0) m += 8
        val b = o + nx * ny; if (f[b] < 0) m += 16; if (f[b + 1] < 0) m += 32; if (f[b + nx] < 0) m += 64; if (f[b + nx + 1] < 0) m += 128; return m
    }
    private fun corner(o: Int, c: Int) = o + (c and 1) + (c shr 1 and 1) * nx + (c shr 2) * nx * ny

    private fun mend() {
        var again = true; var rounds = 0
        while (again && rounds++ < 40) {
            again = false
            for (k in 0 until nz - 1) for (j in 0 until ny - 1) for (i in 0 until nx - 1) {
                val o = ix(i, j, k); val m = mask(o); if (GOOD[m]) continue
                // Fill the outside corner nearest to the rock, never one on the rim of the grid.
                var best = -1; var least = 1e9f
                for (c in 0 until 8) if (m shr c and 1 == 0) {
                    val q = corner(o, c); val a = i + (c and 1); val b = j + (c shr 1 and 1); val d = k + (c shr 2)
                    if (a == 0 || b == 0 || d == 0 || a == nx - 1 || b == ny - 1 || d == nz - 1) continue
                    if (f[q] < least) { least = f[q]; best = q }
                }
                if (best >= 0) { f[best] = -1e-4f; mended++; again = true }
            }
        }
    }

    /** One byte a sample, for whatever step is at work: all nought between steps. */
    private val seen = bench.seen
    /** One number a sample: the places still to go to, and in [skin] each cell's own number. */
    private val stack = bench.stack
    private fun flood(start: Int, tag: Byte, inside: Boolean): Int {
        var top = 0; var n = 0; stack[top++] = start; seen[start] = tag
        while (top > 0) {
            val o = stack[--top]; n++; val i = o % nx; val j = o / nx % ny; val k = o / (nx * ny)
            fun go(q: Int) { if (seen[q] == 0.toByte() && (f[q] < 0) == inside) { seen[q] = tag; stack[top++] = q } }
            if (i > 0) go(o - 1); if (i < nx - 1) go(o + 1); if (j > 0) go(o - nx); if (j < ny - 1) go(o + nx); if (k > 0) go(o - nx * ny); if (k < nz - 1) go(o + nx * ny)
        }
        return n
    }
    private fun whole(most: Boolean = true) {
        flood(0, 1, false)
        for (o in 0 until count) if (f[o] >= 0 && seen[o] == 0.toByte()) f[o] = -1e-4f
        var best = 0; var tag = 2; val size = IntArray(120)
        for (o in 0 until count) if (f[o] < 0 && seen[o] == 0.toByte() && tag < 120) { size[tag] = flood(o, tag.toByte(), true); if (size[tag] > size[best]) best = tag; tag++ }
        if (!most) return
        dropped = tag - 3
        for (o in 0 until count) if (f[o] < 0 && seen[o] != best.toByte()) f[o] = 1e-4f
    }
    /** Drops knobs that hang on by a thread: lumps whose core is not joined to the mountain's core. */
    private fun knobs() {
        val big = nx * ny; val s = seen; val list = ArrayList<IntArray>(); val at = IntArray(400)
        // 1: all six round it are rock too; 2: and theirs; 4: counted.
        for (k in 1 until nz - 1) for (j in 1 until ny - 1) for (i in 1 until nx - 1) { val o = ix(i, j, k); if (f[o] < 0 && f[o - 1] < 0 && f[o + 1] < 0 && f[o - nx] < 0 && f[o + nx] < 0 && f[o - big] < 0 && f[o + big] < 0) s[o] = 1 }
        fun one(o: Int) = s[o].toInt() and 1 != 0
        for (o in big until count - big) if (one(o) && one(o - 1) && one(o + 1) && one(o - nx) && one(o + nx) && one(o - big) && one(o + big)) s[o] = 3
        for (b in 0 until count) if (s[b] == 3.toByte()) {
            var top = 0; var n = 0; stack[top++] = b; s[b] = 7
            while (top > 0) { val o = stack[--top]; if (n < at.size) at[n] = o; n++; for (d in 0..5) { val q = when (d) { 0 -> o - 1; 1 -> o + 1; 2 -> o - nx; 3 -> o + nx; 4 -> o - big; else -> o + big }; if (s[q] == 3.toByte()) { s[q] = 7; stack[top++] = q } } }
            list += if (n < at.size) at.copyOf(n) else IntArray(0)
        }
        s.fill(0)
        // But not what carries a ledge: over a rope's way it may well hang on by no more.
        fun carries(o: Int): Boolean { val x = xs[o % nx]; val y = ys[o / nx % ny]; val z = zs[o / big]; return shelves.any { val dx = x - it.c.x; val dz = z - it.c.z; y < it.c.y && y > it.c.y - 0.09f && dx * dx + dz * dz < 0.0064f } }
        // Nor a tooth of the ridge: as thin as it is, its core comes in patches.
        val teeth = (shape as? Shape)?.beaks.orEmpty()
        fun tooth(o: Int): Boolean { val x = xs[o % nx]; val y = ys[o / nx % ny]; return teeth.any { (tip, _) -> y > tip.y - 0.30f && x > tip.x - 0.12f && x < tip.x + 0.04f } }
        val hook = (shape as? Shape)?.guise?.a != null
        for (c in list) if (c.none { carries(it) || tooth(it) || hook && (shape as Shape).fine(xs[it % nx], ys[it / nx % ny]) }) for (o in c) if (ys[o / nx % ny] > 0.05f) for (k in -2..2) for (j in -2..2) for (i in -2..2) if (i * i + j * j + k * k <= 6) { val q = o + i + j * nx + k * big; if (f[q] < 0) f[q] = 1e-4f }
    }

    /** Small holes that one can look through from the front are closed with a thin wall of rock, unless a rope or a ledge needs them open. */
    private fun holes() {
        val sh = shape as? Shape ?: return; val big = nx * ny; val on = IntArray(big); val seen = ByteArray(big); val st = IntArray(big)
        for (o in 0 until count) if (f[o] < 0) on[o % big]++
        fun flood(s: Int): ArrayList<Int> { val all = ArrayList<Int>(); var t = 0; st[t++] = s; seen[s] = 1; while (t > 0) { val q = st[--t]; all += q; val i = q % nx; val j = q / nx
            fun go(p: Int) { if (seen[p] == 0.toByte() && on[p] == 0) { seen[p] = 1; st[t++] = p } }
            if (i > 0) go(q - 1); if (i < nx - 1) go(q + 1); if (j > 0) go(q - nx); if (j < ny - 1) go(q + nx) }; return all }
        flood(big - 1)
        for (s in 0 until big) if (seen[s] == 0.toByte() && on[s] == 0) {
            val all = flood(s); if (all.size > 45) continue; val mine = all.toHashSet()
            // Where most of the rock round it stands, there goes the wall.
            val votes = IntArray(nz); for (q in all) for (d in intArrayOf(-1, 1, -nx, nx)) { val p = q + d; if (p in 0 until big && p !in mine) for (k in 1 until nz - 1) if (f[k * big + p] < 0) votes[k]++ }
            val order = (2 until nz - 2).sortedByDescending { votes[it - 1] + 2 * votes[it] + votes[it + 1] }
            val k = order.firstOrNull { k -> votes[k] > 0 && all.all { !sh.needed(xs[it % nx], ys[it / nx], zs[k]) } } ?: continue
            for (q in all) for (e in -1..1) { val o = (k + e) * big + q; if (!sh.needed(xs[q % nx], ys[q / nx], zs[k + e])) { f[o] = -1e-4f; mended++ } }
        }
    }

    /** Takes needles and fins thinner than some 2 cm off the back and the flanks: what no ledge, no summit and no foot needs. */
    private fun plane() {
        val big = nx * ny; val s = seen
        // 1: all six round it are rock too; 2: near such a one.
        for (o in big until count - big) if (f[o] < 0 && f[o - 1] < 0 && f[o + 1] < 0 && f[o - nx] < 0 && f[o + nx] < 0 && f[o - big] < 0 && f[o + big] < 0) s[o] = 1
        for (k in 1 until nz - 1) for (j in 1 until ny - 1) for (i in 1 until nx - 1) { val o = ix(i, j, k); if (s[o].toInt() and 1 != 0) for (c in -1..1) for (b in -1..1) for (a in -1..1) if (a * a + b * b + c * c <= 2) { val q = o + a + b * nx + c * big; s[q] = (s[q].toInt() or 2).toByte() } }
        for (k in 1 until nz - 1) if (zs[k] < -0.05f) for (j in 1 until ny - 1) if (ys[j] > 0.05f || hung) for (i in 1 until nx - 1) { val o = ix(i, j, k); if (f[o] >= 0f || s[o].toInt() and 2 != 0) continue
            val x = xs[i]; val y = ys[j]; if ((shape as Shape).fine(x, y)) continue; f[o] = 1e-4f; mended++ }
        s.fill(0)
    }

    /** What one thread needs: a shape of its own, and the crossings it finds: place and slope of the surface on every grid edge it cuts. */
    private class Worker(val shape: Field) {
        var hp = FloatArray(6 * 4000); var hn = 0
        fun cross(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, in0: Boolean): Int {
            // a inside, b outside.
            var ta = if (in0) 0f else 1f; var tb = 1f - ta
            val fa = shape.at(x0 + (x1 - x0) * ta, y0 + (y1 - y0) * ta, z0 + (z1 - z0) * ta); val fb = shape.at(x0 + (x1 - x0) * tb, y0 + (y1 - y0) * tb, z0 + (z1 - z0) * tb)
            var gx = 0f; var gy = 0f; var gz = 0f; var t = 0.5f
            if (fa >= 0f || fb < 0f) { /* A sample was changed by hand: a place without a slope, so the cut comes out rounded off. */ }
            else {
                repeat(7) { val m = (ta + tb) / 2; if (shape.at(x0 + (x1 - x0) * m, y0 + (y1 - y0) * m, z0 + (z1 - z0) * m) < 0f) ta = m else tb = m }
                t = (ta + tb) / 2
                val lo = shape.at(x0 + (x1 - x0) * ta, y0 + (y1 - y0) * ta, z0 + (z1 - z0) * ta); val a0 = shape.cellA; val b0 = shape.cellB; val sa = shape.stuff
                val hi = shape.at(x0 + (x1 - x0) * tb, y0 + (y1 - y0) * tb, z0 + (z1 - z0) * tb)
                gx = shape.gx; gy = shape.gy; gz = shape.gz
                if (hi - lo > 0.0012f && (a0 != shape.cellA || b0 != shape.cellB) && sa == shape.stuff && a0 > 0 && shape.cellA > 0) { val n = shape.across(a0, b0, shape.cellA, shape.cellB); gx = n.x; gy = n.y; gz = n.z }
            }
            val l = sqrt(gx * gx + gy * gy + gz * gz) + 1e-12f
            if ((hn + 1) * 6 > hp.size) hp = hp.copyOf(hp.size * 2)
            val o = hn * 6; hp[o] = x0 + (x1 - x0) * t; hp[o + 1] = y0 + (y1 - y0) * t; hp[o + 2] = z0 + (z1 - z0) * t; hp[o + 3] = gx / l; hp[o + 4] = gy / l; hp[o + 5] = gz / l
            return hn++
        }
    }
    private val workers = arrayOfNulls<Worker>(threads)
    /** Does [go] for 0 until [n] on some threads. Which thread does which changes nothing. */
    private fun share(n: Int, go: (Worker, Int) -> Unit) {
        val next = AtomicInteger(); val bad = AtomicReference<Throwable>()
        fun work(i: Int) { try { val w = workers[i] ?: Worker(if (i == 0) shape else shape.twin()).also { workers[i] = it }; while (true) { val k = next.getAndIncrement(); if (k >= n) break; go(w, k) } } catch (e: Throwable) { bad.set(e); next.set(n) } }
        val all = (1 until threads).map { i -> Thread({ work(i) }, "rock $i").apply { priority = Thread.currentThread().priority; start() } }
        work(0); for (t in all) t.join(); bad.get()?.let { throw it }
    }
    /** All crossings, layer after layer. */
    private var hp = FloatArray(0)

    /** Samples a body that may be of several pieces. */
    fun ready(): Skinner { sample(); mend(); whole(false); mend(); return this }

    /** The ledges with no rock of the one great piece under them. */
    fun hanging(): List<String> {
        since = Massif.clock(); sample(); lap("sample"); plane(); lap("fins"); knobs(); lap("knobs"); holes(); lap("holes"); mend(); lap("mend"); whole(); lap("whole"); mend(); lap("mend")
        return shelves.filter { s -> var i = 0; while (xs[i + 1] < s.c.x) i++; var k = 0; while (zs[k + 1] < s.c.z) k++; var j = 0; while (ys[j + 1] < s.c.y - 0.022f) j++; (0..7).count { f[corner(ix(i, j, k), it)] < 0 } < 8 }.map { it.spec.key }
    }
    /** Gives the big arrays back: after this nothing may be asked any more. [skin] does it itself. */
    fun done() = Bench.give(bench)
    /** For a camp at a wall: the slice each sample was carried back from. */
    private var from: ShortArray? = null
    private var rooted = 0f
    /** Carries all that lies behind [z] straight back to the wall [Shape.BACK] behind the foot, so that the skin is one with it. After [hanging]. */
    fun root(z: Float) {
        val big = nx * ny; val s = ShortArray(count) { (it / big).toShort() }
        for (k in nz - 3 downTo 1) if (zs[k] < z && zs[k] > -Shape.BACK) for (o in k * big until (k + 1) * big) if (f[o] >= 0f && f[o + big] < 0f) { val i = o % nx; val j = o / nx % ny; if (i > 0 && j > 0 && i < nx - 1 && j < ny - 1) { f[o] = -1e-4f; s[o] = s[o + big] } }
        from = s; rooted = z; seen.fill(0); mend(); whole(); mend()
    }
    fun skin(): Skin {
        since = Massif.clock(); val big = nx * ny; val cell = stack; var nv = 0
        // Only cells the surface passes get a number, and room for the cuts on the three edges that begin at their first corner: along x, y, z.
        for (k in 0 until nz) for (j in 0 until ny) for (i in 0 until nx) { val o = ix(i, j, k); cell[o] = if (i < nx - 1 && j < ny - 1 && k < nz - 1 && mask(o).let { it != 0 && it != 255 }) nv++ else -1 }
        val cuts = IntArray(nv * 3) { -1 }
        // In bricks, so that the shape is told only once where to look.
        val b = 5; val layers = (nz + b - 1) / b; val found = arrayOfNulls<FloatArray>(layers)
        share(layers) { me, n -> val shape = me.shape; val k0 = n * b; me.hn = 0; for (j0 in 0 until ny step b) for (i0 in 0 until nx step b) {
            val i1 = minOf(i0 + b, nx) - 1; val j1 = minOf(j0 + b, ny) - 1; val k1 = minOf(k0 + b, nz) - 1; var told = false
            fun tell() { if (told) return; told = true; val x = xs[minOf(i1 + 1, nx - 1)]; val y = ys[minOf(j1 + 1, ny - 1)]; val z = zs[minOf(k1 + 1, nz - 1)]; val dx = (x - xs[i0]) / 2; val dy = (y - ys[j0]) / 2; val dz = (z - zs[k0]) / 2; shape.focus(xs[i0] + dx, ys[j0] + dy, zs[k0] + dz, sqrt(dx * dx + dy * dy + dz * dz) + 0.0002f) }
            /** A cut across: of a carried sample it is made where the sample came from, and leans neither back nor forth. */
            fun side(i: Int, j: Int, k: Int, u: Int, w: Int, a: Boolean): Int {
                val own = from; val i0 = if (a) i else i + u; val j0 = if (a) j else j + w; var c = own?.get(ix(i0, j0, k))?.toInt() ?: k
                // Of all slices in front that fill it, the one that reaches furthest: that is the outline.
                if (own != null && zs[k] < rooted) { val ox = ix(if (a) i + u else i, if (a) j + w else j, 0); val ix0 = ix(i0, j0, 0); var least = 1e9f; var q = c; while (q < nz && zs[q] < rooted + STEP) { if (f[ix0 + q * big] < 0f && own[ix0 + q * big].toInt() == q && f[ox + q * big] in 0f..least) { least = f[ox + q * big]; c = q }; q++ } }
                if (c == k) { tell(); return me.cross(xs[i], ys[j], zs[k], xs[i + u], ys[j + w], zs[k], a) }
                shape.focus((xs[i] + xs[i + u]) / 2, (ys[j] + ys[j + w]) / 2, zs[c], STEP); told = false
                val h = me.cross(xs[i], ys[j], zs[c], xs[i + u], ys[j + w], zs[c], a); val q = h * 6; val l = sqrt(me.hp[q + 3] * me.hp[q + 3] + me.hp[q + 4] * me.hp[q + 4]) + 1e-9f; me.hp[q + 2] = zs[k]; me.hp[q + 3] /= l; me.hp[q + 4] /= l; me.hp[q + 5] = 0f; return h
            }
            for (k in k0..k1) for (j in j0..j1) for (i in i0..i1) {
                val o = ix(i, j, k); val own = cell[o] * 3; if (own < 0) continue; val a = f[o] < 0
                if (i < nx - 1 && (f[o + 1] < 0) != a) cuts[own] = side(i, j, k, 1, 0, a)
                if (j < ny - 1 && (f[o + nx] < 0) != a) cuts[own + 1] = side(i, j, k, 0, 1, a)
                if (k < nz - 1 && (f[o + big] < 0) != a) { tell(); cuts[own + 2] = me.cross(xs[i], ys[j], zs[k], xs[i], ys[j], zs[k + 1], a)
                    if (from != null && zs[k] <= -Shape.BACK && !a) { val q = cuts[own + 2] * 6; me.hp[q + 2] = -Shape.BACK; me.hp[q + 3] = 0f; me.hp[q + 4] = 0f; me.hp[q + 5] = -1f } }
            }
        }; found[n] = me.hp.copyOf(me.hn * 6) }
        lap("cross")
        // Each layer counted its crossings from nought: now one after the other.
        hp = FloatArray(found.sumOf { it!!.size }); var gone = 0
        for (n in 0 until layers) { found[n]!!.copyInto(hp, gone * 6); if (gone > 0) for (o in n * b * big until minOf((n + 1) * b, nz) * big) if (cell[o] >= 0) for (e in cell[o] * 3..cell[o] * 3 + 2) if (cuts[e] >= 0) cuts[e] += gone; gone += found[n]!!.size / 6; found[n] = null }
        lap("join"); val v = FloatArray(3 * nv); val e = IntArray(12)
        fun cut(o: Int, way: Int): Int { val c = cell[o]; return if (c < 0) -1 else cuts[c * 3 + way] }
        for (k in 0 until nz - 1) for (j in 0 until ny - 1) for (i in 0 until nx - 1) {
            val o = ix(i, j, k); if (cell[o] < 0) continue
            e[0] = cut(o, 0); e[1] = cut(o + nx, 0); e[2] = cut(o + big, 0); e[3] = cut(o + nx + big, 0); e[4] = cut(o, 1); e[5] = cut(o + 1, 1); e[6] = cut(o + big, 1); e[7] = cut(o + big + 1, 1)
            e[8] = cut(o, 2); e[9] = cut(o + 1, 2); e[10] = cut(o + nx, 2); e[11] = cut(o + nx + 1, 2)
            meet(e, v, cell[o] * 3, xs[i], ys[j], zs[k], xs[i + 1], ys[j + 1], zs[k + 1])
        }
        lap("points"); val t = IntArray(6 * gone); var nt = 0
        fun quad(a: Int, b: Int, c: Int, d: Int, flip: Boolean) {
            val p = cell[a]; val q = if (flip) cell[d] else cell[b]; val r = cell[c]; val s = if (flip) cell[b] else cell[d]
            fun d2(i: Int, j: Int): Float { val x = v[i * 3] - v[j * 3]; val y = v[i * 3 + 1] - v[j * 3 + 1]; val z = v[i * 3 + 2] - v[j * 3 + 2]; return x * x + y * y + z * z }
            val o = nt * 6
            if (d2(p, r) <= d2(q, s)) { t[o] = p; t[o + 1] = q; t[o + 2] = r; t[o + 3] = p; t[o + 4] = r; t[o + 5] = s } else { t[o] = p; t[o + 1] = q; t[o + 2] = s; t[o + 3] = q; t[o + 4] = r; t[o + 5] = s }
            nt++
        }
        for (k in 0 until nz - 1) for (j in 0 until ny - 1) for (i in 0 until nx - 1) {
            val o = ix(i, j, k); val own = cell[o] * 3; if (own < 0) continue; val out = f[o] >= 0
            if (cuts[own] >= 0) quad(o - nx - big, o - big, o, o - nx, out)
            if (cuts[own + 1] >= 0) quad(o - big - 1, o - 1, o, o - big, out)
            if (cuts[own + 2] >= 0) quad(o - 1 - nx, o - nx, o, o - 1, out)
        }
        lap("facets"); done(); return Skin(v, if (nt == gone) t else t.copyOf(nt * 6))
    }

    /** The point nearest to all the planes at the crossings [e], held toward their middle and inside the cell. */
    private fun meet(e: IntArray, v: FloatArray, o: Int, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        var mx = 0f; var my = 0f; var mz = 0f; var n = 0
        for (i in e) if (i >= 0) { mx += hp[i * 6]; my += hp[i * 6 + 1]; mz += hp[i * 6 + 2]; n++ }
        mx /= n; my /= n; mz /= n
        var a = 0.03; var b = 0.0; var c = 0.0; var d = 0.03; var g = 0.0; var h = 0.03; var p = 0.0; var q = 0.0; var r = 0.0
        for (i in e) if (i >= 0) {
            val k = i * 6; val x = hp[k + 3].toDouble(); val y = hp[k + 4].toDouble(); val z = hp[k + 5].toDouble()
            val s = x * (hp[k] - mx) + y * (hp[k + 1] - my) + z * (hp[k + 2] - mz)
            a += x * x; b += x * y; c += x * z; d += y * y; g += y * z; h += z * z; p += x * s; q += y * s; r += z * s
        }
        val c0 = d * h - g * g; val c1 = c * g - b * h; val c2 = b * g - c * d; val det = a * c0 + b * c1 + c * c2
        val x = (c0 * p + c1 * q + c2 * r) / det; val y = (c1 * p + (a * h - c * c) * q + (b * c - a * g) * r) / det; val z = (c2 * p + (b * c - a * g) * q + (a * d - b * b) * r) / det
        v[o] = (mx + x.toFloat()).coerceIn(x0, x1); v[o + 1] = (my + y.toFloat()).coerceIn(y0, y1); v[o + 2] = (mz + z.toFloat()).coerceIn(z0, z1)
    }

    companion object {
        const val STEP = 0.0105f
        /** How many threads shape the rock: some of them, the frames need the rest. What comes out is the same with any number; only the test of that sets it. */
        @Volatile var THREADS = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
        /** Does [go] for 0 until [n], [some] at a time, on [THREADS] threads. What [go] writes must be its own number's only. */
        fun hands(n: Int, some: Int, go: (Int) -> Unit) {
            val next = AtomicInteger(); val bad = AtomicReference<Throwable>()
            fun work() { try { while (true) { val a = next.getAndAdd(some); if (a >= n) break; for (i in a until minOf(a + some, n)) go(i) } } catch (e: Throwable) { bad.set(e); next.set(n) } }
            val all = List(minOf(THREADS - 1, (n - 1) / some)) { i -> Thread({ work() }, "rock $i").apply { priority = Thread.currentThread().priority; start() } }
            work(); for (t in all) t.join(); bad.get()?.let { throw it }
        }
        /** Which of the 256 ways to fill a cell's corners give one plain sheet: both sides in one piece, no side of the cell crossed twice. */
        val GOOD = BooleanArray(256) { m -> joined(m) && joined(m.inv() and 255) && FACES.none { q -> val a = m shr q[0] and 1; val b = m shr q[1] and 1; val c = m shr q[2] and 1; val d = m shr q[3] and 1; a == d && b == c && a != b } }
        private val FACES get() = arrayOf(intArrayOf(0, 1, 2, 3), intArrayOf(4, 5, 6, 7), intArrayOf(0, 1, 4, 5), intArrayOf(2, 3, 6, 7), intArrayOf(0, 2, 4, 6), intArrayOf(1, 3, 5, 7))
        private fun joined(m: Int): Boolean {
            if (m == 0) return true
            var got = m and -m; while (true) { var g = got; for (c in 0 until 8) if (got shr c and 1 == 1) for (b in intArrayOf(1, 2, 4)) if (m shr (c xor b) and 1 == 1) g = g or (1 shl (c xor b)); if (g == got) break; got = g }
            return got == m
        }
    }
}
