package com.jamesashley.expedition.terrain

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.sqrt

/**
 * Takes points out of a closed skin until [want] triangles are left, always where the shape changes least (quadric error, a
 * heap of edges). What was flat becomes few large facets; edges stay. The skin stays closed: an edge goes only if its two
 * ends share exactly two neighbours, and no facet may turn over. A big skin is thinned in [STRIPS] strips side by side first,
 * each on its own thread down to [FIRST] of its facets, then as a whole. The facets of the skin it is given are used up. The strips are always the same: so is what comes out.
 */
internal class Thin(s: Skin, private val threads: Int = Skinner.THREADS, private val heavy: Heavy) {
    /** Where the skin must stay as it is. */
    fun interface Heavy { fun at(x: Float, y: Float, z: Float): Boolean }
    private val nv = s.points; private val x = DoubleArray(nv * 3) { s.v[it].toDouble() }; private val t = s.t
    private val q = DoubleArray(nv * 10)
    /** The facets at each point, as a chain of corners (facet * 3 + 0..2): two chains are joined without room for a third. -1: the end, or a point that is gone. */
    private val head = IntArray(nv) { -1 }; private val tail = IntArray(nv); private val next = IntArray(t.size)
    private val alive = BooleanArray(t.size / 3) { true }
    private val stamp = IntArray(nv); private val mark = IntArray(nv)

    private fun add(p: Int, a: Double, b: Double, c: Double, d: Double, w: Double) {
        val o = p * 10; q[o] += w * a * a; q[o + 1] += w * a * b; q[o + 2] += w * a * c; q[o + 3] += w * a * d; q[o + 4] += w * b * b; q[o + 5] += w * b * c; q[o + 6] += w * b * d; q[o + 7] += w * c * c; q[o + 8] += w * c * d; q[o + 9] += w * d * d
    }
    private fun link(p: Int, c: Int) { next[c] = -1; if (head[p] < 0) head[p] = c else next[tail[p]] = c; tail[p] = c }

    init {
        val w0 = Lane(Heap(0), 0, 0); val n = w0.n
        for (f in 0 until t.size / 3) {
            val a = t[f * 3]; val b = t[f * 3 + 1]; val c = t[f * 3 + 2]; link(a, f * 3); link(b, f * 3 + 1); link(c, f * 3 + 2)
            val l = w0.normal(a, b, c); if (l < 1e-12) continue
            val d = -(n[0] * x[a * 3] + n[1] * x[a * 3 + 1] + n[2] * x[a * 3 + 2])
            val mx = (x[a * 3] + x[b * 3] + x[c * 3]) / 3; val my = (x[a * 3 + 1] + x[b * 3 + 1] + x[c * 3 + 1]) / 3; val mz = (x[a * 3 + 2] + x[b * 3 + 2] + x[c * 3 + 2]) / 3
            val w = l * if (heavy.at(mx.toFloat(), my.toFloat(), mz.toFloat())) 25.0 else 1.0
            for (k in 0..2) { val p = t[f * 3 + k]
                add(p, n[0], n[1], n[2], d, w)
                // A weak pull to where it was, so that points on a flat place stay spread out.
                add(p, 1.0, 0.0, 0.0, -mx, l * PULL); add(p, 0.0, 1.0, 0.0, -my, l * PULL); add(p, 0.0, 0.0, 1.0, -mz, l * PULL)
            }
        }
    }

    /** Room for a heap of edges: what it costs to take each out, its ends, and their stamps. */
    private class Heap(edges: Int) {
        var hc = DoubleArray(edges + 64); var ha = IntArray(edges + 64); var hb = IntArray(edges + 64); var hs = IntArray(edges + 64)
        fun grow(n: Int) { hc = hc.copyOf(n); ha = ha.copyOf(n); hb = hb.copyOf(n); hs = hs.copyOf(n) }
    }
    private var spare: Heap? = null
    /** One pair of hands: a heap of edges, cheapest first, and [left] facets of its own to take from. With [own] it moves no point but those of strip [r]. */
    private inner class Lane(private val room: Heap, var left: Int, private var tick: Int, private val own: ByteArray? = null, private val r: Int = 0) {
        private var hc = room.hc; private var ha = room.ha; private var hb = room.hb; private var hs = room.hs; private var hn = 0
        val n = DoubleArray(3); private val at = DoubleArray(3)

        fun normal(a: Int, b: Int, c: Int): Double {
            val ux = x[b * 3] - x[a * 3]; val uy = x[b * 3 + 1] - x[a * 3 + 1]; val uz = x[b * 3 + 2] - x[a * 3 + 2]
            val vx = x[c * 3] - x[a * 3]; val vy = x[c * 3 + 1] - x[a * 3 + 1]; val vz = x[c * 3 + 2] - x[a * 3 + 2]
            n[0] = uy * vz - uz * vy; n[1] = uz * vx - ux * vz; n[2] = ux * vy - uy * vx
            val l = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]); if (l > 1e-14) { n[0] /= l; n[1] /= l; n[2] /= l }; return l
        }
        private fun err(a: Int, b: Int): Double {
            val i = a * 10; val j = b * 10; val (u, v, w) = at
            return u * u * (q[i] + q[j]) + 2 * u * v * (q[i + 1] + q[j + 1]) + 2 * u * w * (q[i + 2] + q[j + 2]) + 2 * u * (q[i + 3] + q[j + 3]) + v * v * (q[i + 4] + q[j + 4]) + 2 * v * w * (q[i + 5] + q[j + 5]) +
                2 * v * (q[i + 6] + q[j + 6]) + w * w * (q[i + 7] + q[j + 7]) + 2 * w * (q[i + 8] + q[j + 8]) + q[i + 9] + q[j + 9]
        }
        /** Leaves the best place for a and b together in [at]. */
        private fun best(a: Int, b: Int): Double {
            val i = a * 10; val j = b * 10
            val m0 = q[i] + q[j]; val m1 = q[i + 1] + q[j + 1]; val m2 = q[i + 2] + q[j + 2]; val m4 = q[i + 4] + q[j + 4]; val m5 = q[i + 5] + q[j + 5]; val m7 = q[i + 7] + q[j + 7]
            val r0 = -(q[i + 3] + q[j + 3]); val r1 = -(q[i + 6] + q[j + 6]); val r2 = -(q[i + 8] + q[j + 8])
            val c0 = m4 * m7 - m5 * m5; val c1 = m2 * m5 - m1 * m7; val c2 = m1 * m5 - m2 * m4; val det = m0 * c0 + m1 * c1 + m2 * c2
            val tr = m0 + m4 + m7
            if (det > 1e-9 * tr * tr * tr) {
                at[0] = (c0 * r0 + c1 * r1 + c2 * r2) / det; at[1] = (c1 * r0 + (m0 * m7 - m2 * m2) * r1 + (m1 * m2 - m0 * m5) * r2) / det; at[2] = (c2 * r0 + (m1 * m2 - m0 * m5) * r1 + (m0 * m4 - m1 * m1) * r2) / det
                var d = 0.0; var l = 0.0; for (k in 0..2) { val m = (x[a * 3 + k] + x[b * 3 + k]) / 2; d += (at[k] - m) * (at[k] - m); val e = x[a * 3 + k] - x[b * 3 + k]; l += e * e }
                if (d < 2.5 * l) return err(a, b)
            }
            for (k in 0..2) at[k] = (x[a * 3 + k] + x[b * 3 + k]) / 2
            return err(a, b)
        }

        fun push(a: Int, b: Int) {
            val c = best(a, b)
            if (hn + 1 >= hc.size) { room.grow(hn * 3 / 2); hc = room.hc; ha = room.ha; hb = room.hb; hs = room.hs }
            var i = ++hn; val s = stamp[a] + stamp[b]
            while (i > 1 && hc[i / 2] > c) { hc[i] = hc[i / 2]; ha[i] = ha[i / 2]; hb[i] = hb[i / 2]; hs[i] = hs[i / 2]; i /= 2 }
            hc[i] = c; ha[i] = a; hb[i] = b; hs[i] = s
        }
        private fun pop() {
            val c = hc[hn]; val a = ha[hn]; val b = hb[hn]; val s = hs[hn]; hn--; var i = 1
            while (true) { var j = i * 2; if (j > hn) break; if (j < hn && hc[j + 1] < hc[j]) j++; if (hc[j] >= c) break; hc[i] = hc[j]; ha[i] = ha[j]; hb[i] = hb[j]; hs[i] = hs[j]; i = j }
            hc[i] = c; ha[i] = a; hb[i] = b; hs[i] = s
        }

        /** Would every facet of [p] that does not hold [o] keep its face, and not be a needle, with p at [at]? */
        private fun fair(p: Int, o: Int): Boolean {
            val sx = x[p * 3]; val sy = x[p * 3 + 1]; val sz = x[p * 3 + 2]
            var i = head[p]
            while (i >= 0) {
                val f = i / 3; i = next[i]; if (!alive[f]) continue; val a = t[f * 3]; val b = t[f * 3 + 1]; val c = t[f * 3 + 2]
                if (a == o || b == o || c == o) continue
                normal(a, b, c); val nx = n[0]; val ny = n[1]; val nz = n[2]
                x[p * 3] = at[0]; x[p * 3 + 1] = at[1]; x[p * 3 + 2] = at[2]; val k = normal(a, b, c); val e = longest(a, b, c)
                x[p * 3] = sx; x[p * 3 + 1] = sy; x[p * 3 + 2] = sz
                if (k < 0.07 * e || nx * n[0] + ny * n[1] + nz * n[2] < 0.35) return false
            }
            return true
        }
        private fun d2(a: Int, b: Int): Double { val u = x[a * 3] - x[b * 3]; val v = x[a * 3 + 1] - x[b * 3 + 1]; val w = x[a * 3 + 2] - x[b * 3 + 2]; return u * u + v * v + w * w }
        private fun longest(a: Int, b: Int, c: Int) = maxOf(d2(a, b), d2(b, c), d2(a, c))
        private fun shared(a: Int, b: Int): Int {
            tick++; var n = 0
            var i = head[a]; while (i >= 0) { val f = i / 3; i = next[i]; if (alive[f]) for (k in 0..2) mark[t[f * 3 + k]] = tick }
            mark[a] = 0; mark[b] = 0
            i = head[b]; while (i >= 0) { val f = i / 3; i = next[i]; if (alive[f]) for (k in 0..2) { val p = t[f * 3 + k]; if (mark[p] == tick) { n++; mark[p] = 0 } } }
            return n
        }

        fun to(want: Int) {
            while (left > want && hn > 0) {
                val a = ha[1]; val b = hb[1]; val s = hs[1]; pop()
                if (head[a] < 0 || head[b] < 0 || stamp[a] + stamp[b] != s) continue
                best(a, b)
                if (shared(a, b) != 2 || !fair(a, b) || !fair(b, a)) continue
                for (k in 0..2) x[a * 3 + k] = at[k]
                for (k in 0 until 10) q[a * 10 + k] += q[b * 10 + k]
                var i = head[b]
                while (i >= 0) {
                    val c = i; val f = c / 3; i = next[c]; if (!alive[f]) continue
                    if (t[f * 3] == a || t[f * 3 + 1] == a || t[f * 3 + 2] == a) { alive[f] = false; left-- } else { t[c] = a; link(a, c) }
                }
                head[b] = -1; stamp[b] += 1000000
                // What is gone leaves the chain, the rest keeps its order.
                i = head[a]; head[a] = -1; while (i >= 0) { val c = i; i = next[c]; if (alive[c / 3]) link(a, c) }
                stamp[a]++
                tick++; val me = tick; i = head[a]
                while (i >= 0) { val f = i / 3; i = next[i]; for (k in 0..2) { val p = t[f * 3 + k]; if (p != a && mark[p] != me) { mark[p] = me; if (own == null || own[p].toInt() == r) push(a, p) } } }
            }
        }
    }

    /** Strips of as many points each along x. A point with a neighbour in another strip stays (-1), also when its neighbour has been merged: so no two threads ever touch the same facet, and what comes out does not depend on which is first. */
    private fun strips(): ByteArray {
        val xs = DoubleArray(nv) { x[it * 3] }; xs.sort(); val cut = DoubleArray(STRIPS - 1) { xs[nv / STRIPS * (it + 1)] }
        val of = ByteArray(nv) { p -> var r = 0; while (r < STRIPS - 1 && x[p * 3] >= cut[r]) r++; r.toByte() }; val out = of.copyOf()
        for (f in 0 until t.size / 3) { val a = t[f * 3]; val b = t[f * 3 + 1]; val c = t[f * 3 + 2]; if (of[a] != of[b] || of[b] != of[c]) { out[a] = -1; out[b] = -1; out[c] = -1 } }
        return out
    }
    private fun strip(r: Int, own: ByteArray, room: Heap?): Heap {
        var mine = 0; for (f in 0 until t.size / 3) if (own[t[f * 3]].toInt() == r || own[t[f * 3 + 1]].toInt() == r || own[t[f * 3 + 2]].toInt() == r) mine++
        val heap = room ?: Heap(mine * ROOM / 4); val w = Lane(heap, mine, 0, own, r)
        for (f in 0 until t.size / 3) for (k in 0..2) { val a = t[f * 3 + k]; val b = t[f * 3 + (k + 1) % 3]; if (a < b && own[a].toInt() == r && own[b].toInt() == r) w.push(a, b) }
        w.to((mine * FIRST).toInt()); return heap
    }

    fun to(want: Int): Skin {
        if (t.size / 3 > 6 * want.coerceAtLeast(4000)) {
            val own = strips(); val next = AtomicInteger(); val bad = AtomicReference<Throwable>()
            fun work() { try { var room: Heap? = null; while (true) { val r = next.getAndIncrement(); if (r >= STRIPS) break; room = strip(r, own, room) }; if (room != null) spare = room } catch (e: Throwable) { bad.set(e) } }
            val all = List(threads.coerceIn(1, STRIPS) - 1) { i -> Thread({ work() }, "thin $i").apply { priority = Thread.currentThread().priority; start() } }
            work(); for (h in all) h.join(); bad.get()?.let { throw it }
        }
        var left = alive.count { it }
        val w = Lane(spare ?: Heap(left * ROOM / 4), left, 1 shl 28)
        for (f in alive.indices) if (alive[f]) for (k in 0..2) { val a = t[f * 3 + k]; val b = t[f * 3 + (k + 1) % 3]; if (a < b) w.push(a, b) }
        w.to(want); left = w.left
        val id = tail; id.fill(-1); var c = 0; val out = IntArray(left * 3); var o = 0
        for (f in alive.indices) if (alive[f]) for (k in 0..2) { val p = t[f * 3 + k]; if (id[p] < 0) id[p] = c++; out[o++] = id[p] }
        val v = FloatArray(c * 3); for (p in 0 until nv) if (id[p] >= 0) for (k in 0..2) v[id[p] * 3 + k] = x[p * 3 + k].toFloat()
        return Skin(v, out)
    }
    private companion object { const val PULL = 0.0012; const val STRIPS = 4; /** Quarters of a heap's place a facet: more are seldom in it at once. */ const val ROOM = 8; /** Enough left for the whole to choose from. */ const val FIRST = 0.25 }
}
