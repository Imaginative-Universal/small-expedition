package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Spot
import com.jamesashley.expedition.sim.rope
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Paints the rock's facets and adds what is too fine for the skin: ledge lips, shadow lines, icicles, pines, loose stones. */
internal class Trim(private val level: Level, private val m: Body, private val shape: Shape, sky: Sky = level.sky) {
    private val rnd = Random(level.seed * 101L + 5)
    private fun r(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()
    private val sun = Tones.toward(sky)
    private var pos = FloatArray(9 * MANY); private var nor = FloatArray(3 * MANY); private var paint = ByteArray(MANY); private var band = ByteArray(MANY); private var shade = FloatArray(3 * MANY); private var n = 0
    var solid = 0; private set
    private var bare = 0
    /** Where in the mesh each pine and stone lies, and where it stands. */
    internal val things = ArrayList<Thing>()
    /** [wide]: how far it reaches from there. */
    internal class Thing(val first: Int, val last: Int, val at: P3, val wide: Float = 0f)
    private val top = max(level.peaks.maxOf { it.tip.y }, level.ledges.maxOf { it.at.y })

    /** A facet a, b, c, counter-clockwise from outside. [tone] -1: by the light. */
    private fun face(a: P3, b: P3, c: P3, p: Int, tone: Int = -1, sh: Float = 1f, slim: P3? = null) {
        // A sliver is left out, unless it has a [slim] slope given: one of the skin, where its neighbours would show a hairline.
        val ux = b.x - a.x; val uy = b.y - a.y; val uz = b.z - a.z; val wx = c.x - a.x; val wy = c.y - a.y; val wz = c.z - a.z
        var qx = uy * wz - uz * wy; var qy = uz * wx - ux * wz; var qz = ux * wy - uy * wx; val l = sqrt(qx * qx + qy * qy + qz * qz)
        if (l < 1e-10f) { val s = slim ?: return; qx = s.x; qy = s.y; qz = s.z } else if (l >= 1e-6f) { val k = 1f / l; qx *= k; qy *= k; qz *= k }
        if (n == paint.size) { pos = pos.copyOf(n * 27 / 2); nor = nor.copyOf(n * 9 / 2); paint = paint.copyOf(n * 3 / 2); band = band.copyOf(n * 3 / 2); shade = shade.copyOf(n * 9 / 2) }
        val o = n * 9; pos[o] = a.x; pos[o + 1] = a.y; pos[o + 2] = a.z; pos[o + 3] = b.x; pos[o + 4] = b.y; pos[o + 5] = b.z; pos[o + 6] = c.x; pos[o + 7] = c.y; pos[o + 8] = c.z
        nor[n * 3] = qx; nor[n * 3 + 1] = qy; nor[n * 3 + 2] = qz; paint[n] = p.toByte(); band[n] = (if (tone >= 0) tone else Tones.band(qx * sun.x + qy * sun.y + qz * sun.z)).toByte()
        shade[n * 3] = sh; shade[n * 3 + 1] = sh; shade[n * 3 + 2] = sh; n++
    }
    private fun quad(a: P3, b: P3, c: P3, d: P3, p: Int, tone: Int = -1) { face(a, b, c, p, tone); face(a, c, d, p, tone) }
    private fun done() = RockMesh(pos.copyOf(n * 9), nor.copyOf(n * 3), paint.copyOf(n), band.copyOf(n), shade.copyOf(n * 3), bare)

    fun mesh(): RockMesh {
        build(false); loose(); return done()
    }
    private fun build(sunk: Boolean) {
        rock(sunk); bare = n; for (s in shape.shelves) ledge(s); solid = n
        cracks(); field(); icicles(); if (shape.beaks.isEmpty()) cornice() else for ((tip, down) in shape.beaks) beak(tip, down); if (!sunk) { pines(); stones() }
    }

    private fun rock(sunk: Boolean) {
        val v = m.skin.v; val t = m.skin.t; val nt = m.skin.tris
        fun p(i: Int) = P3(v[i * 3], v[i * 3 + 1], v[i * 3 + 2])
        val white = BooleanArray(nt); val pin = BooleanArray(nt); val dark = BooleanArray(nt); val calm = BooleanArray(nt); val icy = BooleanArray(nt); val area = FloatArray(nt)
        for (f in 0 until nt) {
            val a = p(t[f * 3]); val b = p(t[f * 3 + 1]); val c = p(t[f * 3 + 2]); val x = (b - a).cross(c - a); area[f] = x.len() / 2; val q = x.unit(); val mid = (a + b + c) * (1f / 3)
            shape.focus(mid.x, mid.y, mid.z, 0.01f); shape.at(mid.x, mid.y, mid.z)
            // Level with a ledge of ice only the ledge itself is ice: what else lay there would hang on when it falls.
            icy[f] = shape.stuff == Shape.ICE && shape.shelves.none { s -> s.spec.ground == Ground.Ice && beside(a, s.c) && beside(b, s.c) && beside(c, s.c) }
            val all = shape.shelves; for (i in all.indices) { val s = all[i]
                val dx = mid.x - s.c.x; val dy = mid.y - s.c.y; val dz = mid.z - s.c.z; val u = abs(dx * s.r.x + dy * s.r.y + dz * s.r.z); val w = dx * s.o.x + dy * s.o.y + dz * s.o.z; val h = mid.y - s.c.y
                if (abs(h - Shape.TOP) < 0.004f && u < s.halfW + 0.012f && w in -s.back - 0.015f..s.front + 0.012f) { dark[f] = true; pin[f] = true }
                // The wall behind a ledge is bare rock, never in full light: climbers show against it.
                if (h > -0.004f && h < 0.058f && u < s.halfW + 0.02f && w in -s.back - 0.10f..0f) { calm[f] = true; pin[f] = true }
            }
            if (q.y < -0.30f) { dark[f] = true; pin[f] = true }
            // The gully beside the field of snow on expedition 2 ([Mark]) lies in the deepest shade, whatever way its walls look.
            if (level.id == 2 && mid.x in 0.160f..0.232f && mid.y in 0.300f..0.520f && mid.z < 0.075f - 0.17f * mid.x - 0.20f * mid.y) { dark[f] = true; pin[f] = true }
            white[f] = !pin[f] && q.y > -0.1f && (q.y >= 0.72f || shape.stuff == Shape.SNOW || q.y >= 0.45f && mid.y / top > 0.55f || !shape.hung && mid.y < 0.024f && q.y > -0.3f && m.depth(mid + P3(0f, 0.045f, 0f)) > 0.02f)
        }
        // Specks go: a patch smaller than a thumbnail takes the colour round it.
        val next = IntArray(nt * 3) { m.pair[it].let { o -> if (o < 0) -1 else o / 3 } }; val stack = IntArray(nt); val all = IntArray(nt)
        for (turn in 0..1) {
            val of = IntArray(nt) { -1 }; val white0 = white.copyOf()
            for (s in 0 until nt) if (of[s] < 0) {
                var n = 0; var top = 0; var sum = 0f; var held = false; stack[top++] = s; of[s] = s
                while (top > 0) { val f = stack[--top]; all[n++] = f; sum += area[f]; if (pin[f]) held = true; for (k in 0..2) { val g = next[f * 3 + k]; if (g >= 0 && of[g] < 0 && white0[g] == white0[s]) { of[g] = s; stack[top++] = g } } }
                if (sum < (if (white0[s]) SPECK else SPECK * 0.6f) && !held) for (i in 0 until n) white[all[i]] = !white0[s]
            }
        }
        val tones = IntArray(nt); val free = FloatArray(nt); val ups = Array(nt) { f -> val a = p(t[f * 3]); (p(t[f * 3 + 1]) - a).cross(p(t[f * 3 + 2]) - a).unit() }
        // Faces: neighbours that look nearly the same way take one band, by their mean direction, so that light and dark part only at a real crease.
        val mean = arrayOfNulls<P3>(nt)
        // Biggest first, of the same size the first first.
        val order = LongArray(nt) { (Int.MAX_VALUE - area[it].toRawBits()).toLong() shl 32 or it.toLong() }; order.sort()
        for (e in order) { val s = e.toInt(); if (mean[s] != null) continue
            var top = 0; var n = 0; var sx = 0f; var sy = 0f; var sz = 0f; stack[top++] = s; mean[s] = ups[s]
            while (top > 0) { val f = stack[--top]; all[n++] = f; sx += ups[f].x * area[f]; sy += ups[f].y * area[f]; sz += ups[f].z * area[f]; for (k in 0..2) { val g = next[f * 3 + k]; if (g >= 0 && mean[g] == null && white[g] == white[s] && (ups[g] dot ups[s]) > 0.88f && (ups[g] dot ups[f]) > 0.88f) { mean[g] = ups[s]; stack[top++] = g } } }
            val sum = P3(sx, sy, sz); val way = if (sum.len() > 1e-12f) sum.unit() else ups[s]; for (i in 0 until n) mean[all[i]] = way
        }
        // How free each facet lies: five times three questions a facet, by far the most of this step, so all hands help.
        Skinner.hands(nt, 256) { f ->
            val a = t[f * 3] * 3; val b = t[f * 3 + 1] * 3; val c = t[f * 3 + 2] * 3; val q = ups[f]; val e = 1f / 3
            free[f] = (open(v[a], v[a + 1], v[a + 2], q) + open(v[b], v[b + 1], v[b + 2], q) + open(v[c], v[c + 1], v[c + 2], q) + 2 * open((v[a] + v[b] + v[c]) * e, (v[a + 1] + v[b + 1] + v[c + 1]) * e, (v[a + 2] + v[b + 2] + v[c + 2]) * e, q)) / 5
        }
        for (f in 0 until nt) {
            var tone = Tones.band(mean[f]!! dot sun); if (calm[f]) tone = max(tone, Tones.MID); if (free[f] < NOOK && !white[f]) tone = min(tone + 1, Tones.DEEP); if (dark[f]) tone = Tones.DEEP
            tones[f] = tone
        }
        // Calm faces: a small patch of one band takes the band it borders most, unless a real edge lies between.
        for (turn in 0..2) {
            val was = tones.copyOf(); val seen = BooleanArray(nt); val edge4 = FloatArray(4)
            for (s in 0 until nt) if (!seen[s]) {
                var top = 0; var n = 0; var sum = 0f; var held = false; stack[top++] = s; seen[s] = true; edge4.fill(0f)
                while (top > 0) { val f = stack[--top]; all[n++] = f; if (dark[f]) held = true; sum += area[f]; for (k in 0..2) { val g = next[f * 3 + k]; if (g < 0 || white[g] != white[s]) continue; if (was[g] == was[s]) { if (!seen[g]) { seen[g] = true; stack[top++] = g } } else if ((ups[f] dot ups[g]) > 0.70f) { val a = t[f * 3 + k] * 3; val b = t[f * 3 + (k + 1) % 3] * 3; val dx = v[b] - v[a]; val dy = v[b + 1] - v[a + 1]; val dz = v[b + 2] - v[a + 2]; edge4[was[g]] += sqrt(dx * dx + dy * dy + dz * dz) } } }
                if (sum < 0.0002f * (turn + 1) * 1.4f && !held) { val b = (0..3).maxByOrNull { edge4[it] }!!; if (edge4[b] > 0f && !(b == Tones.LIGHT && calm[s])) for (i in 0 until n) tones[all[i]] = b }
            }
        }
        // On cloud the thin skirt is left out: the lobes lie where it was.
        // Nor may a scrap of it stay behind, cut off from the mountain.
        val whole = IntArray(m.skin.points) { it }; fun root(a: Int): Int { var x = a; while (whole[x] != x) { whole[x] = whole[whole[x]]; x = whole[x] }; return x }
        fun stays(f: Int) = !sunk || (0..2).any { p(t[f * 3 + it]).y > (if (white[f]) 0.045f else 0.012f) } && !(ups[f].y < -0.6f && p(t[f * 3]).y < 0.03f)
        val high = FloatArray(m.skin.points)
        if (sunk) { for (f in 0 until nt) if (stays(f)) { whole[root(t[f * 3])] = root(t[f * 3 + 1]); whole[root(t[f * 3 + 1])] = root(t[f * 3 + 2]) }; for (i in high.indices) { val o = root(i); high[o] = max(high[o], v[i * 3 + 1]) } }
        for (f in 0 until nt) if (stays(f) && (!sunk || high[root(t[f * 3])] > 0.06f)) face(p(t[f * 3]), p(t[f * 3 + 1]), p(t[f * 3 + 2]), if (white[f]) RockMesh.SNOW else if (icy[f]) RockMesh.ICE else RockMesh.STONE, tones[f], free[f], mean[f]!!.let { if (it.len() > 0.5f) it else P3.UP })
    }
    private fun beside(p: P3, c: P3) = abs(p.y - c.y) < 0.0125f && (p.x - c.x) * (p.x - c.x) + (p.z - c.z) * (p.z - c.z) < 0.0125f
    /** How free a place is, 0..1: how much nearer the rock is, going out from it, than it would be over a plain. */
    private fun open(x: Float, y: Float, z: Float, q: P3): Float {
        var s = 0f; var dx = q.x + 0f; var dy = q.y + 0.35f; var dz = q.z + 0f; val l = sqrt(dx * dx + dy * dy + dz * dz); if (l >= 1e-6f) { val k = 1f / l; dx *= k; dy *= k; dz *= k }
        val up = (dx * q.x + dy * q.y + dz * q.z).coerceAtLeast(0.3f)
        for (i in 0..2) { val t = if (i == 0) 0.012f else if (i == 1) 0.035f else 0.08f; s += (m.depth(x + dx * t, y + dy * t, z + dz * t) / (t * up)).coerceIn(0f, 1f) }
        return s / 3
    }

    /** The five signs of a ledge: bright top, lip, shadow line; bracket and back wall are in the rock. */
    private fun ledge(s: Shelf) {
        val k = s.rim.size / 2; val ice = s.spec.ground == Ground.Ice; val p = if (ice) RockMesh.ICE else RockMesh.SNOW
        // Clockwise in (u, v) is counter-clockwise from above.
        fun at(i: Int, w: Float, inset: Float): P3 { val j = (2 * k - i) % k; val u = s.rim[j * 2]; val v = s.rim[j * 2 + 1]; val l = sqrt(u * u + v * v); return s.world(u - u / l * inset, v - v / l * inset, w) }
        fun low(i: Int) = if (ice) -0.010f else -s.lip[(2 * k - i) % k]
        val mid = s.world(0f, 0f, 0f); val foot = -0.0145f
        for (i in 0 until k) {
            face(mid, at(i, 0f, 0f), at(i + 1, 0f, 0f), p, Tones.LIGHT)
            quad(at(i, 0f, 0f), at(i, low(i), 0.0005f), at(i + 1, low(i + 1), 0.0005f), at(i + 1, 0f, 0f), p, Tones.MID)
            quad(at(i, low(i), 0.0005f), at(i, low(i), 0.012f), at(i + 1, low(i + 1), 0.012f), at(i + 1, low(i + 1), 0.0005f), RockMesh.STONE, Tones.DEEP)
            quad(at(i, low(i), 0.012f), at(i, foot, 0.012f), at(i + 1, foot, 0.012f), at(i + 1, low(i + 1), 0.012f), RockMesh.STONE, Tones.DEEP)
            face(s.world(0f, 0f, foot), at(i + 1, foot, 0.012f), at(i, foot, 0.012f), RockMesh.STONE, Tones.DEEP)
        }
        val camp = s.spec === level.camp; if (!camp) behind(s)
        if (ice) return
        // Trodden round the ring.
        val q = 7; val t = r(0f, 1f); val a = Array(q) { val b = t - 2 * PI.toFloat() * it / q; val g = r(0.85f, 1.15f); s.world(cos(b) * 0.030f * g, sin(b) * 0.0175f * g, 0.0004f) }
        for (i in 1 until q - 1) face(a[0], a[i], a[i + 1], p, Tones.MID)
        // The edge, told apart by mountain. What lies on the top is thinner than the yellow line that is drawn over it (view/PeakLive.kt).
        fun back(i: Int) = s.rim[((2 * k - i) % k) * 2 + 1] < -0.034f
        when (s.kind) {
            Shelf.CUSHION -> curl(s, ::at)
            Shelf.STEP -> {
                // A slab of rock, its snow gone from the edge, a joint across.
                if (s.laden) curl(s, ::at) else {
                    for (i in 0 until k) if (!back(i) && !back(i + 1)) quad(at(i, 0.0005f, 0.0004f), at(i + 1, 0.0005f, 0.0004f), at(i + 1, 0.0005f, 0.0085f), at(i, 0.0005f, 0.0085f), RockMesh.STONE, Tones.LIGHT)
                    stone(k, ::at)
                }
                if (!camp) { val k2 = 6; val us = FloatArray(k2 + 1) { s.crack + (if (it == k2) 0f else r(-0.0065f, 0.0065f)) }
                    fun gap(i: Int, e: Float) = s.world(us[i] + e * (0.0011f + 0.0016f * i / k2), -s.rear + (0.0385f + s.rear) * i / k2, 0.0006f)
                    for (i in 0 until k2) quad(gap(i, -1f), gap(i + 1, -1f), gap(i + 1, 1f), gap(i, 1f), p, Tones.DEEP) }
            }
            Shelf.LIP -> {
                // Bare rock like a blade: a broad dark margin, ragged where the snow begins.
                val w = FloatArray(k) { r(0.009f, 0.017f) }
                for (i in 0 until k) if (!back(i) && !back(i + 1)) quad(at(i, 0.0005f, 0.0004f), at(i + 1, 0.0005f, 0.0004f), at(i + 1, 0.0005f, w[(i + 1) % k]), at(i, 0.0005f, w[i]), RockMesh.STONE, Tones.MID)
                stone(k, ::at)
            }
            Shelf.SCREE -> {
                // Snow in patches, rubble between.
                for (i in 0 until k) if (!back(i) && !back(i + 1) && (i % 4 != 1)) quad(at(i, 0.0005f, 0.0004f), at(i + 1, 0.0005f, 0.0004f), at(i + 1, 0.0005f, if (i % 4 == 0) 0.0008f else 0.013f), at(i, 0.0005f, if (i % 4 == 2) 0.0008f else 0.013f), RockMesh.STONE, Tones.MID)
                stone(k, ::at); if (!camp) under(s)
            }
            else -> {
                // A thick edge of clear ice under the snow.
                for (i in 0 until k) if (!back(i) && !back(i + 1)) quad(at(i, -0.0028f, -0.0005f), at(i, -0.0135f, 0.002f), at(i + 1, -0.0135f, 0.002f), at(i + 1, -0.0028f, -0.0005f), RockMesh.ICE)
                if (!camp) fringe(s)
            }
        }
    }

    /** The front of a slab of bare rock: its joints and light, over the dark of the lip. */
    private fun stone(k: Int, at: (Int, Float, Float) -> P3) {
        for (i in 0 until k) { val low = r(0.0090f, 0.0125f); val cut = r(0.0035f, 0.0055f); quad(at(i, -0.0024f, -0.0004f), at(i, -low, cut * 0.5f), at(i + 1, -low, cut * 0.5f), at(i + 1, -0.0024f, -0.0004f), RockMesh.STONE) }
    }

    /** Every rope a player may hang near a ledge, on the way or not: nothing is built into them. */
    private val lines: List<P3> by lazy { val l = level.ledges; l.indices.flatMap { i -> (i + 1 until l.size).filter { l[it].at.to(l[i].at) < 0.50f }.flatMap { j -> val c = level.rope(l[i].key, l[j].key); List(61) { c.at(it / 60f) } } } }
    private fun near(p: P3, d: Float) = lines.any { it.to(p) < d }

    /** The snow curls over the front of a cushion and hangs there, thickest off the middle. */
    private fun curl(s: Shelf, at: (Int, Float, Float) -> P3) {
        val k = s.rim.size / 2; fun v(i: Int) = s.rim[((2 * k - i) % k) * 2 + 1]
        val run = (0 until 2 * k).map { it % k }.let { all -> val from = all.indexOfFirst { v(it) < 0.012f && v((it + 1) % k) >= 0.012f }; generateSequence(from + 1) { it + 1 }.takeWhile { v(it % k) >= 0.012f }.map { it % k }.toList() }; if (run.size < 4) return
        val peak = r(0.30f, 0.70f); val out = FloatArray(run.size) { val g = it / (run.size - 1f); val fat = (1f - abs(g - peak) / max(peak, 1f - peak)).coerceIn(0f, 1f); if (it == 0 || it == run.size - 1 || near(at(run[it], -0.004f, -0.004f), 0.011f)) 0f else 0.0030f + (if (s.laden) 0.0070f else 0.0085f) * fat }
        for (n in 0 until run.size - 1) { val i = run[n]; val j = run[n + 1]; val a = out[n]; val b = out[n + 1]; if (a + b == 0f) continue
            // Bulging out under the edge, then back in below: a lip of snow, not a board.
            val a1 = at(i, -0.0035f - 0.10f * a, -a); val b1 = at(j, -0.0035f - 0.10f * b, -b); val a2 = at(i, -0.0095f - 1.05f * a, -a * 0.75f); val b2 = at(j, -0.0095f - 1.05f * b, -b * 0.75f); val a3 = at(i, -0.0090f, 0.006f); val b3 = at(j, -0.0090f, 0.006f)
            quad(at(i, 0f, 0f), a1, b1, at(j, 0f, 0f), RockMesh.SNOW, Tones.LIGHT); quad(a1, a2, b2, b1, RockMesh.SNOW, Tones.MID); quad(a2, a3, b3, b2, RockMesh.SNOW, Tones.SHADE)
        }
    }

    /** Icicles close together along the front of a shelf of ice. */
    private fun fringe(s: Shelf) {
        val n = 11; for (i in 0 until n) {
            val u = (s.halfW - 0.008f) * (-1f + 2f * (i + r(0.2f, 0.8f)) / n); val v = s.front - 0.004f; val l = r(0.010f, 0.018f) + (if (i % 3 == 1) 0.014f else 0f); val top = s.world(u, v, -0.0095f); val tip = s.world(u, v, -0.0095f - l)
            if (near(top, 0.014f) || near(tip, 0.014f) || near((top + tip) * 0.5f, 0.014f)) continue
            cone(top, tip, 0.0022f + l * 0.07f, 4, r(0f, 1.5f)) { RockMesh.ICE }
        }
    }

    /** The wall runs over the back edge of a ledge: rock, blocks, rubble or a drift, from where the flat top ends to the face behind. */
    private fun behind(s: Shelf) {
        val w = s.halfW + 0.004f; val far = -s.back - 0.030f; val kind = if (s.spec.ground == Ground.Ice) Shelf.SHELF else s.kind; val e = if (s.crack > 0) 1f else -1f
        // As high as the ropes over it leave room for.
        fun room(u: Float, h: Float): Float { var q = h; while (q > 0.003f && (0..3).any { near(s.world(u, -0.040f - 0.010f * it, q), 0.012f) }) q -= 0.002f; return if (q > 0.003f) q else 0f }
        if (kind == Shelf.STEP) {
            // Steps up to the wall, each a block of its own, higher to one side.
            val n = 4; for (i in 0 until n) { val a = -w + 2 * w * i / n; val b = -w + 2 * w * (i + 1) / n; val g = (if (e > 0) i else n - 1 - i) / (n - 1f); val h = min(room(a, 0.007f + 0.019f * g), room(b, 0.007f + 0.019f * g)) * r(0.85f, 1.05f); if (h > 0.003f) box(s, a + 0.0006f, b - 0.0006f, far, -s.rear + r(0f, 0.004f) + 0.004f * g, h) }
            return
        }
        val n = if (kind == Shelf.LIP) 7 else 6; val snow = kind == Shelf.CUSHION
        val us = FloatArray(n + 1) { -w + 2 * w * (it + (if (it == 0 || it == n) 0f else r(-0.25f, 0.25f))) / n }
        val hs = FloatArray(n + 1) { val u = us[it]; val side = abs(u) / w; room(u, when (kind) { Shelf.CUSHION -> r(0.004f, 0.006f); Shelf.SCREE -> r(0.004f, 0.009f); Shelf.SHELF -> r(0.006f, 0.013f); else -> r(0.007f, 0.012f) + 0.012f * side * (if (it % 2 == 0) 1f else 0.35f) }) }
        val tall = FloatArray(n + 1) { val u = us[it]; if (hs[it] == 0f) 0f else room(u, hs[it] + when (kind) { Shelf.CUSHION -> 0.010f + 0.006f * e * u / w; Shelf.SCREE -> r(0.004f, 0.009f); Shelf.SHELF -> r(0.002f, 0.006f); else -> r(0.006f, 0.016f) }) }
        val foot = Array(n + 1) { val side = abs(us[it]) / w; s.world(us[it], -s.rear + 0.0010f + (if (side > 0.80f) (if (snow) 0.008f else 0.011f) else r(0f, 0.004f)), -0.0005f) }
        val brow = Array(n + 1) { val f = foot[it]; f + s.o * -(0.0025f + (if (snow) 0.005f else 0.002f)) + P3(0f, hs[it] + 0.0005f, 0f) }
        val rear = Array(n + 1) { s.world(us[it], far, tall[it]) }; val deep = Array(n + 1) { s.world(us[it], far, -0.010f) }; val low = Array(n + 1) { P3(foot[it].x, s.c.y - 0.010f, foot[it].z) }
        for (i in 0 until n) { val j = i + 1; if (hs[i] == 0f && hs[j] == 0f) continue
            quad(foot[i], foot[j], brow[j], brow[i], if (snow) RockMesh.SNOW else RockMesh.STONE, if (snow) Tones.MID else -1); quad(brow[i], brow[j], rear[j], rear[i], if (kind == Shelf.SCREE && i % 3 != 1) RockMesh.STONE else RockMesh.SNOW); quad(deep[j], deep[i], rear[i], rear[j], RockMesh.STONE); quad(deep[i], deep[j], low[j], low[i], RockMesh.STONE, Tones.DEEP); quad(low[i], low[j], foot[j], foot[i], RockMesh.STONE, Tones.DEEP)
            if (i == 0 || hs[i - 1] == 0f && hs[i] == 0f) { quad(deep[i], low[i], foot[i], rear[i], RockMesh.STONE); face(foot[i], brow[i], rear[i], RockMesh.STONE) }
            if (j == n || hs[j] == 0f) { quad(low[j], deep[j], rear[j], foot[j], RockMesh.STONE); face(foot[j], rear[j], brow[j], RockMesh.STONE) }
        }
        // A few boulders at its foot, no two alike, gaps between them; a row of even ones looked like a comb.
        if (kind == Shelf.SCREE) for ((where, size) in listOf(-0.84f to 0.0088f, -0.60f to 0.0050f, -0.12f to 0.0060f, 0.42f to 0.0086f, 0.63f to 0.0046f)) {
            val rad = size * r(0.92f, 1.08f); val high = rad * r(0.95f, 1.25f); val u = (w - 0.006f) * (where + r(-0.05f, 0.05f)); val v = -s.rear + 0.0025f; if (near(s.world(u, v, high), 0.013f)) continue
            val c = s.world(u, v, -0.0005f); val m = 5; val turn = r(0f, 6f); val dirs = Array(m) { val a = turn - 2 * PI.toFloat() * it / m; P3(cos(a), 0f, sin(a)) * (rad * r(0.82f, 1.06f)) }
            val lid = P3(0f, high, 0f); val up = Array(m) { c + dirs[it] * 0.68f + lid + P3(0f, -high * r(0f, 0.30f), 0f) }
            for (a in 0 until m) { val b = (a + 1) % m; quad(c + dirs[a], c + dirs[b], up[b], up[a], RockMesh.STONE); face(c + lid, up[a], up[b], if (size > 0.008f) RockMesh.SNOW else RockMesh.STONE); face(c, c + dirs[b], c + dirs[a], RockMesh.STONE, Tones.DEEP) }
        }
    }

    /** A block on a ledge from ([a], [v0]) to ([b], [v1]), [h] high, snow on it. */
    private fun box(s: Shelf, a: Float, b: Float, v0: Float, v1: Float, h: Float) {
        fun at(u: Float, v: Float, w: Float) = s.world(u, v, w)
        val k = 0.0015f
        quad(at(a, v1, 0f), at(b, v1, 0f), at(b - k, v1 - k, h), at(a + k, v1 - k, h), RockMesh.STONE); quad(at(b, v0, 0f), at(a, v0, 0f), at(a + k, v0, h), at(b - k, v0, h), RockMesh.STONE)
        quad(at(b, v1, 0f), at(b, v0, 0f), at(b - k, v0, h), at(b - k, v1 - k, h), RockMesh.STONE); quad(at(a, v0, 0f), at(a, v1, 0f), at(a + k, v1 - k, h), at(a + k, v0, h), RockMesh.STONE)
        quad(at(a + k, v1 - k, h), at(b - k, v1 - k, h), at(b - k, v0, h), at(a + k, v0, h), RockMesh.SNOW, Tones.LIGHT); quad(at(a, v0, 0f), at(b, v0, 0f), at(b, v1, 0f), at(a, v1, 0f), RockMesh.STONE, Tones.DEEP)
    }

    private val ropes: List<P3> by lazy { level.legs.indices.flatMap { i -> val from = if (i == 0) level.camp.key else level.legs[i - 1].goal; (listOf(from) + level.legs[i].way).zipWithNext { a, b -> val c = level.rope(a, b); List(61) { c.at(it / 60f) } }.flatten() } }

    /** What hangs from under an overhang: roots, or stones about to fall. Never where a rope passes. */
    private fun under(s: Shelf) {
        val roots = Math.floorMod(level.seed / 3 + s.spec.key.length, 2) == 0; val k = if (roots) 7 else 5
        for (i in 0 until k) {
            val u = (s.halfW - 0.012f) * (-1f + 2f * (i + r(0.25f, 0.75f)) / k); val v = s.front - r(0.009f, 0.016f); val l = if (roots) r(0.014f, 0.034f) else r(0.009f, 0.017f); val w = if (roots) r(0.0014f, 0.0022f) else r(0.005f, 0.008f)
            val top = s.world(u, v, -0.0135f); val tip = s.world(u + r(-0.006f, 0.006f), v - r(0f, 0.008f), -0.0135f - l)
            if (ropes.any { it.to(top) < 0.016f + w || it.to(tip) < 0.016f + w || it.to((top + tip) * 0.5f) < 0.016f + w }) continue
            // A root has a knee.
            if (roots) { val knee = top + (tip - top) * 0.5f + s.o * r(0.002f, 0.005f); cone(top, knee, w, 4, r(0f, 1.5f), Tones.DEEP) { RockMesh.STONE }; cone(knee + (top - knee) * 0.35f, tip, w * 0.7f, 4, r(0f, 1.5f), Tones.DEEP) { RockMesh.STONE } }
            else cone(top, tip, w, 5, r(0f, 1.5f)) { RockMesh.STONE }
        }
    }

    /** Is the place clear of every ledge, of the ropes of the way and of the sight of a ledge from the front, for a thing [h] high and [w] wide? */
    private fun free(p: P3, h: Float, w: Float): Boolean {
        for (s in shape.shelves) {
            val ax = p.x - s.c.x; val ay = p.y - s.c.y; val az = p.z - s.c.z; val u = abs(ax * s.r.x + ay * s.r.y + az * s.r.z) - w; val v = ax * s.o.x + ay * s.o.y + az * s.o.z; if (u < s.halfW + 0.01f && v > -s.back - 0.02f && v < s.front + 0.04f + w && p.y + h > s.c.y - 0.03f && p.y < s.c.y + 0.09f) return false
            // Between the eye and a ledge?
            val top = p.y + h; val bx = s.c.x - 0f; val by = s.c.y - 0.45f; val bz = s.c.z - 0.75f; val tx = p.x - 0f; val ty = top - 0.45f; val tz = p.z - 0.75f; val far = sqrt(bx * bx + by * by + bz * bz); val near = sqrt(tx * tx + ty * ty + tz * tz)
            if (near < far) { val k = near / far; if (abs(0f + bx * k - p.x) < s.halfW + w && top > 0.45f + by * k - 0.02f) return false }
        }
        for (i in ways.indices) { val (a, b) = ways[i]; val dx = b.x - a.x; val dy = b.y - a.y; val dz = b.z - a.z; val dd = dx * dx + dy * dy + dz * dz; val k = (((p.x - a.x) * dx + (p.y - a.y) * dy + (p.z - a.z) * dz) / dd).coerceIn(0f, 1f); val cy = a.y + dy * k; val x = a.x + dx * k - p.x; val z = a.z + dz * k - p.z; if (sqrt(x * x + z * z) < 0.03f + w && p.y + h > cy - dd * 0.25f - 0.03f && p.y < cy + 0.05f) return false }
        return true
    }
    private val ways: List<Pair<P3, P3>> = level.legs.indices.flatMap { i -> val from = if (i == 0) level.camp.key else level.legs[i - 1].goal; (listOf(from) + level.legs[i].way).zipWithNext { a, b -> level.ledge(a).at to level.ledge(b).at } }

    /** A cone of [k] sides from a ring at [c] to [tip]; [side] tells the paint of each side. */
    private fun cone(c: P3, tip: P3, r: Float, k: Int, turn: Float, tone: Int = -1, side: (Int) -> Int) {
        val ax = (tip - c).unit(); val u = ax.cross(if (abs(ax.x) < 0.8f) P3(1f, 0f, 0f) else P3(0f, 0f, 1f)).unit(); val v = ax.cross(u)
        fun at(i: Int): P3 { val a = turn + 2 * PI.toFloat() * (i % k) / k; return c + u * (cos(a) * r) + v * (sin(a) * r) }
        for (i in 0 until k) { face(at(i), at(i + 1), tip, side(i), tone); face(c, at(i + 1), at(i), side(i), Tones.DEEP) }
    }

    /** Dark upright cracks in the front, from under a ledge toward the next: thin strips that lie on the rock. */
    private fun cracks() {
        var made = 0; var tries = 0
        while (made < 7 && tries++ < 90) {
            val s = shape.shelves[tries % shape.shelves.size]; val start = s.world(r(-0.09f, 0.09f), 0f, r(-0.10f, -0.05f))
            var x = start.x; var y = start.y; var way = r(-0.45f, 0.45f); val at = ArrayList<Spot>(); val long = r(0.09f, 0.24f); var gone = 0f; var bend = r(0.03f, 0.08f)
            while (gone < long && y > 0.03f) {
                val h = m.along(P3(x, y, 0.45f), P3(0f, 0f, -1f), 0.7f) ?: break
                if (h.normal.z < 0.30f || h.normal.y > 0.45f || at.isNotEmpty() && h.at.to(at.last().at) > 0.013f) break
                if (shape.shelves.any { val w = h.at.y - it.c.y; w > -0.03f && w < 0.07f && abs(it.u(h.at)) < it.halfW + 0.015f && it.v(h.at) > -it.back - 0.02f }) break
                at += h; val step = 0.005f; x += way * step; y -= step; gone += step
                if (gone > bend) { way = -way * r(0.4f, 1.3f) + r(-0.15f, 0.15f); bend += r(0.03f, 0.08f) }
            }
            if (at.size < 15) continue
            val wide = r(0.0022f, 0.0042f); made++
            fun edge(i: Int, k: Float): P3 { val g = i.toFloat() / (at.size - 1); val w = wide * min(1f, min(g * 7f + 0.05f, (1 - g) * 2.2f)) * (if (i % 5 < 2) 1.25f else 0.85f)
                val d = (at[min(i + 1, at.size - 1)].at - at[max(i - 1, 0)].at).unit(); val n = (at[i].normal + at[max(i - 1, 0)].normal + at[min(i + 1, at.size - 1)].normal).unit(); return at[i].at + n * 0.0011f + n.cross(d).unit() * (w * k) }
            for (i in 0 until at.size - 1) quad(edge(i, 1f), edge(i, -1f), edge(i + 1, -1f), edge(i + 1, 1f), RockMesh.STONE, Tones.DEEP)
        }
    }

    /** Edges of the bare rock, each once, as the corner where it begins: it goes [from] a point [to] another, between facet [one] and the corner's own. */
    private val edges: IntArray by lazy { val q = m.pair; var k = 0; for (c in q.indices) if (q[c] in 0 until c) k++; val out = IntArray(k); k = 0; for (c in q.indices) if (q[c] in 0 until c) out[k++] = c; out }
    /** Expedition 2: a field of snow on the high cliff beside the gully. The cliff is the edge of the air the ledges need, so the snow lies on it 5 mm thick at most, its rim sunk in the rock. */
    private fun field() {
        if (level.id != 2) return
        fun on(x: Float, y: Float, out: Float): P3 { var z = 0.045f; while (z > -0.05f && m.depth(P3(x, y, z)) > 0f) z -= 0.0005f; return P3(x, y, z + out) }
        val xs = floatArrayOf(0.046f, 0.078f, 0.106f, 0.136f, 0.166f, 0.172f, 0.162f, 0.169f, 0.142f, 0.114f, 0.088f, 0.062f); val ys = floatArrayOf(0.346f, 0.333f, 0.350f, 0.330f, 0.340f, 0.385f, 0.422f, 0.468f, 0.462f, 0.470f, 0.432f, 0.400f); val k = xs.size
        val c = P3(0.120f, 0.392f, 0f); val rim = Array(k) { on(xs[it], ys[it], -0.0015f) }; val high = Array(k) { val q = if (it % 2 == 0) 0.62f else 0.74f; on(c.x + (xs[it] - c.x) * q, c.y + (ys[it] - c.y) * q, 0.0035f) }; val mid = on(c.x, c.y, 0.0050f)
        for (i in 0 until k) { val j = (i + 1) % k; quad(rim[i], rim[j], high[j], high[i], RockMesh.SNOW, if (ys[i] + ys[j] < 0.72f) Tones.MID else Tones.LIGHT); face(mid, high[i], high[j], RockMesh.SNOW, Tones.LIGHT) }
    }

    private fun one(c: Int) = m.pair[c] / 3
    private fun from(c: Int) = m.skin.t[c]
    private fun to(c: Int) = m.skin.t[if (c % 3 == 2) c - 2 else c + 1]
    private fun point(i: Int) = P3(m.skin.v[i * 3], m.skin.v[i * 3 + 1], m.skin.v[i * 3 + 2])
    private fun up(f: Int) = P3(nor[f * 3], nor[f * 3 + 1], nor[f * 3 + 2])

    /** Ice hangs from edges between a front and the underside of an overhang. */
    private fun icicles() {
        val used = ArrayList<P3>()
        for (e in edges) {
            if (used.size >= (if (shape.hung) 9 else 6)) break
            // Seldom enough does one side look down.
            if (nor[one(e) * 3 + 1] > -0.40f && nor[e / 3 * 3 + 1] > -0.40f) continue
            val a = point(from(e)); val b = point(to(e)); val mid = (a + b) * 0.5f; val d = b - a; val u = up(one(e)); val w = up(e / 3); val under = if (u.y < w.y) u else w; val front = if (u.y < w.y) w else u
            if (under.y > -0.40f || front.y < -0.32f || front.z < 0.2f || d.len() < 0.018f || abs(d.y) > 0.6f * d.len() || mid.z < (if (shape.hung && mid.y < 0.05f) -0.20f else 0f) || (if (shape.hung) mid.y in 0.05f..0.18f else mid.y < 0.18f) || used.any { it.to(mid) < 0.12f }) continue
            if (shape.shelves.any { abs(it.u(mid)) < it.halfW + 0.05f && it.v(mid) > -it.back && abs(mid.y - it.c.y) < 0.055f } || !free(mid - P3(0f, 0.045f, 0f), 0.045f, 0.01f)) continue
            if (m.depth(mid - P3(0f, 0.03f, 0f)) < 0.004f) continue
            used += mid; val k = 3 + rnd.nextInt(3); val span = min(0.8f, 0.045f / d.len())
            for (i in 0 until k) { val root = mid + d * (span * ((i + r(0.3f, 0.7f)) / k - 0.5f)) - front * 0.0015f; val l = r(0.012f, 0.036f); cone(root + P3(0f, 0.003f, 0f), root - P3(0f, l, 0f), 0.0014f + l * 0.05f, 4, r(0f, 1.5f)) { RockMesh.ICE } }
        }
    }

    /** Blown snow on a tooth: it lies along the back and bends down over the lee side, +x, a beak with a dark underside. */
    private fun beak(tip: P3, down: P3) {
        // Down to where the skin really ends: its tip may be a little lower than meant.
        var at = tip; var i = 0; while (m.depth(at + down * 0.010f + P3(0.004f, -0.004f, 0f)) > -0.002f) { at += down * 0.004f; if (i++ > 12) return }
        val off = P3(down.y, -down.x, 0f); val l = r(0.075f, 0.100f); val out = r(0.026f, 0.036f); val low = at + down * l
        // The section, round against the clock: beak, crown, brow, the thin end on the back, in the rock, the throat.
        val rim = listOf(at + P3(out, -0.020f, 0f), at + P3(0.012f, 0.007f, 0f), at + off * 0.010f, low + off * 0.002f, low - off * 0.012f, at + P3(0.002f, -0.030f, 0f))
        val wide = floatArrayOf(0.009f, 0.018f, 0.024f, 0.015f, 0.014f, 0.016f); val tone = intArrayOf(Tones.LIGHT, Tones.LIGHT, Tones.LIGHT, Tones.DEEP, Tones.DEEP, Tones.DEEP)
        // The deeper down the back, the thicker the blade it covers.
        fun p(k: Int, e: Float) = rim[k % 6] + P3(0f, 0f, e * (wide[k % 6] + max(0f, at.y - rim[k % 6].y) * 0.17f))
        for (k in 0..5) quad(p(k, 1f), p(k, -1f), p(k + 1, -1f), p(k + 1, 1f), RockMesh.SNOW, tone[k])
        for (k in 1..4) { face(p(0, 1f), p(k, 1f), p(k + 1, 1f), RockMesh.SNOW, Tones.MID); face(p(0, -1f), p(k + 1, -1f), p(k, -1f), RockMesh.SNOW, Tones.SHADE) }
    }

    /** One lip of blown snow along the best high ridge, hanging out to the lee side, +x. */
    private fun cornice() {
        val ridge = edges.filter { e -> val ux = nor[one(e) * 3]; val wx = nor[e / 3 * 3]; min(ux, wx) < -0.15f && max(ux, wx) > 0.15f }.map { intArrayOf(one(it), it / 3, from(it), to(it)) }.filter { e -> val u = up(e[0]); val w = up(e[1]); val a = point(e[2]); val b = point(e[3]); val d = b - a; min(u.x, w.x) < -0.15f && max(u.x, w.x) > 0.15f && u.y > -0.05f && w.y > -0.05f && min(a.y, b.y) > 0.5f * top && abs(d.y) < 0.75f * d.len() &&
            m.depth((a + b) * 0.5f + P3(0f, 0.02f, 0f)) > 0.012f && (u + w).y > 0.3f }
        var best: List<Int> = emptyList(); var long = 0f
        for (s in ridge) {
            val chain = arrayListOf(s[2], s[3]); val left = ridge.toMutableList(); left.remove(s)
            for (end in 0..1) while (true) {
                val p = if (end == 1) chain.last() else chain.first(); val o = if (end == 1) chain[chain.size - 2] else chain[1]; val go = (point(p) - point(o)).unit()
                val n = left.filter { (it[2] == p || it[3] == p) }.map { it to (if (it[2] == p) it[3] else it[2]) }.filter { it.second !in chain && ((point(it.second) - point(p)).unit() dot go) > 0.45f }.maxByOrNull { (point(it.second) - point(p)).unit() dot go } ?: break
                left.remove(n.first); if (end == 1) chain.add(n.second) else chain.add(0, n.second)
            }
            var l = 0f; for (i in 1 until chain.size) l += point(chain[i]).to(point(chain[i - 1])); if (l > long) { long = l; best = chain }
        }
        if (long < 0.05f) return
        val line = ArrayList<P3>(); for (i in 1 until best.size) { val a = point(best[i - 1]); val b = point(best[i]); val k = max(1, (a.to(b) / 0.018f).toInt()); for (j in 0 until k) line += a + (b - a) * (j.toFloat() / k) }; line += point(best.last())
        val go = (line.last() - line[0]).let { P3(it.x, 0f, it.z) }.unit(); var lee = P3(go.z, 0f, -go.x); if (lee.x < 0) lee = lee * -1f; val turned = (P3.UP.cross(go) dot lee) > 0
        val size = FloatArray(line.size) { i -> val g = i.toFloat() / (line.size - 1); min(1f, min(g, 1 - g) * 4f + 0.15f) * r(0.8f, 1.15f) }
        // Five points of the section: windward toe, crest, lip above, lip below, root under it.
        fun ring(i: Int): Array<P3> { val k = size[i]; val c = line[i]; fun q(x: Float, y: Float) = c + lee * (x * k) + P3(0f, y * k, 0f)
            return arrayOf(q(-0.014f, -0.010f), q(-0.002f, 0.008f), q(0.017f, 0.005f), q(0.022f, -0.006f), q(0.004f, -0.012f)) }
        val tone = intArrayOf(-1, Tones.LIGHT, Tones.MID, Tones.DEEP, Tones.DEEP)
        for (i in 0 until line.size - 1) { val a = ring(i); val b = ring(i + 1); for (j in 0..4) { val n = (j + 1) % 5; if (turned) quad(a[j], b[j], b[n], a[n], RockMesh.SNOW, tone[j]) else quad(a[j], a[n], b[n], b[j], RockMesh.SNOW, tone[j]) } }
        for (e in 0..1) { val a = ring(if (e == 0) 0 else line.size - 1); for (j in 1..3) if ((e == 0) == turned) face(a[0], a[j], a[j + 1], RockMesh.SNOW, Tones.MID) else face(a[0], a[j + 1], a[j], RockMesh.SNOW, Tones.MID) }
    }

    /** What grows here: a forest, a few firs, firs bent by the wind, nothing at all, spikes of ice, low bushes, dead trunks. */
    private enum class Wood(val most: Int) { Firs(16), Few(7), Bent(12), None(0), Spikes(12), Bushes(14), Dead(11) }
    private val wood = when (level.id) { 1 -> Wood.Firs; 2 -> Wood.Few; 3 -> Wood.Firs; 4 -> Wood.Bent; 5 -> Wood.None; 6 -> Wood.Spikes; 7 -> Wood.Bushes; 8 -> Wood.Dead; else -> Wood.entries[Math.floorMod(level.seed * 3 + 1, Wood.entries.size)] }
    private fun pine(p: P3, h: Float) {
        val turn = r(0f, 1f)
        when (wood) {
            Wood.Spikes -> { for (i in 0..2) { val a = turn * 6f + i * 2.1f; val l = h * floatArrayOf(0.95f, 0.6f, 0.45f)[i]; val o = P3(cos(a), 0f, sin(a)) * (h * 0.13f * min(i, 1)); cone(p + o - P3(0f, 0.003f, 0f), p + o * 1.9f + P3(0f, l, 0f), l * 0.15f, 5, turn + i) { RockMesh.ICE } }; return }
            Wood.Dead -> {
                // Bare, broken off, with the stumps of two branches.
                val top = p + P3(r(-0.10f, 0.10f) * h, h * 0.95f, r(-0.06f, 0.06f) * h); cone(p - P3(0f, 0.003f, 0f), top, h * 0.075f, 5, turn) { RockMesh.WOOD }
                for (i in 0..1) { val a = turn * 6f + i * 2.6f; val at = p + (top - p) * (0.38f + 0.18f * i); cone(at, at + P3(cos(a) * 0.20f, 0.13f, sin(a) * 0.20f) * h, h * 0.032f, 3, turn) { RockMesh.WOOD } }; return
            }
            Wood.Bushes -> {
                cone(p - P3(0f, 0.003f, 0f), p + P3(0f, h * 0.3f, 0f), h * 0.05f, 4, 0f) { RockMesh.WOOD }
                for (i in 0..1) { val o = P3(cos(turn * 6f), 0f, sin(turn * 6f)) * (h * 0.20f * i); cone(p + o + P3(0f, h * 0.04f, 0f), p + o + P3(0f, h * (0.52f - 0.16f * i), 0f), h * (0.30f - 0.06f * i), 6, turn + i) { k -> if (k == 1) RockMesh.SNOW else RockMesh.PINE } }; return
            }
            else -> {}
        }
        val bent = if (wood == Wood.Bent) 0.42f * h else 0f
        val w = h * r(0.40f, 0.46f) / 2; val snowy = rnd.nextInt(6); val lean = P3(r(-0.04f, 0.04f) * h + bent, 0f, r(-0.04f, 0.04f) * h)
        cone(p - P3(0f, 0.003f, 0f), p + P3(0f, h * 0.4f, 0f) + lean * 0.3f, h * 0.05f, 4, 0f) { RockMesh.WOOD }
        for (i in 0..2) { val b = p + P3(0f, h * (0.14f + 0.25f * i), 0f) + lean * (0.4f * i * i / 4f + 0.1f * i); cone(b, b + P3(0f, h * (0.44f - 0.04f * i), 0f) + lean * (0.14f + 0.16f * i), w * (1f - 0.24f * i), 6, turn + i * 0.4f) { k -> if (i == 2 && k % 2 == 0 || k == snowy) RockMesh.SNOW else RockMesh.PINE } }
    }
    private fun pines() {
        var left = wood.most; var tries = 0; val all = ArrayList<P3>()
        while (left > 0 && tries++ < 500) {
            val cx = r(shape.x0 + 0.08f, shape.x1 - 0.08f); val cz = r(-0.05f, shape.z1 - 0.05f); val group = intArrayOf(5, 3, 3, 1)[tries % 4]; var n = 0
            for (i in 0 until group * 4) {
                if (n >= group || left <= 0) break
                val x = cx + r(-0.045f, 0.045f); val z = cz + r(-0.035f, 0.035f); val h = min(0.053f, r(0.026f, 0.052f) * if (n == 0) 1.1f else 0.85f)
                val s = m.along(P3(x, 0.22f, z), P3(0f, -1f, 0f), 0.3f) ?: continue
                if (s.at.y < 0.002f || s.at.y > 0.25f * top || s.normal.y < 0.45f || !free(s.at, h, h * 0.23f) || all.any { it.to(s.at) < 0.017f } || n == 0 && all.any { it.to(s.at) < 0.09f }) continue
                if (m.depth(s.at + P3(0f, h * 0.55f, 0f)) < h * 0.2f) continue
                val was = this.n; pine(s.at, h); things += Thing(was, this.n, s.at); all += s.at; n++; left--
            }
        }
    }

    /** Stones that lie on the foot's snow, sunk in a little. None beside it: the foot may stand out over a table's edge or hang on a wall. */
    private fun stones() {
        var left = if (wood == Wood.None) 20 else 11; var tries = 0
        while (left > 0 && tries++ < 600) {
            val at = m.along(P3(r(shape.x0, shape.x1), 0.12f, r(-0.10f, shape.z1)), P3(0f, -1f, 0f), 0.2f) ?: continue
            val s = r(0.003f, 0.011f); if (at.at.y > 0.030f || at.at.y < 0.001f || at.normal.y < 0.80f || !free(at.at, s * 1.5f, s)) continue
            val k = 5; val turn = r(0f, 6f); val dirs = Array(k) { val a = turn - 2 * PI.toFloat() * it / k; P3(cos(a), 0f, sin(a)) * (s * r(0.75f, 1.2f)) }
            // Its whole foot in the snow, or it would show air under one side.
            if (dirs.any { m.depth(at.at + it + P3(0f, -0.0005f, 0f)) > 0f }) continue
            val low = at.at.y - max(0.0005f, min(0.002f, at.at.y)); val p = P3(at.at.x, low, at.at.z); val h = at.at.y - low + s * r(0.8f, 1.3f) * tall; val lid = P3(r(-0.2f, 0.2f) * s, h, r(-0.2f, 0.2f) * s)
            val ring = Array(k) { p + dirs[it] }; val up = Array(k) { p + dirs[it] * 0.6f + lid + P3(0f, -h * r(0f, 0.35f), 0f) }
            val was = n
            for (i in 0 until k) { val j = (i + 1) % k; quad(ring[i], ring[j], up[j], up[i], RockMesh.STONE); face(p + lid, up[i], up[j], RockMesh.STONE); face(p, ring[j], ring[i], RockMesh.STONE, Tones.DEEP) }
            things += Thing(was, n, at.at); left--
        }
    }
    /** How the stones here break: 1 as thick as wide; plates on 2 and 3, splinters on 8. */
    private val tall = when (level.id) { 2, 3 -> 0.45f; 8 -> 2.1f; 5 -> 1.3f; 0 -> floatArrayOf(0.45f, 1f, 1.3f, 2.1f)[Math.floorMod(level.seed, 4)]; else -> 1f }

    /**
     * Beyond the snow's edge, on the bare table: some stones, then three or four scraps of snow. The scraps come last in the mesh.
     * Not for a wall or a cloud; what would lie past a table's edge goes with the snow there ([Spill]).
     */
    private fun loose() {
        val mid = P3((shape.x0 + shape.x1) / 2, 0f, 0.05f); val all = ArrayList<P3>()
        /** Where the snow ends that way, and as far beyond it as [out]. */
        fun beyond(a: Float, out: Float): P3 { val d = P3(cos(a), 0f, sin(a)); var t = 0.62f; while (t > 0.1f && m.depth(mid.x + d.x * t + 0f, mid.y + d.y * t + 0.002f, mid.z + d.z * t + 0f) > 0.0015f) t -= 0.004f; return mid + d * (t + out) }
        fun clear(p: P3, w: Float) = p.z > -0.12f && m.depth(p + P3(0f, 0.003f, 0f)) in w + 0.002f..0.030f && all.none { it.to(p) < w + 0.022f } && free(p, 0.012f, w)
        var tries = 0; var left = 9
        while (left > 0 && tries++ < 160) {
            val s = r(0.0030f, 0.0070f); val p = beyond(r(-0.5f, 3.6f), r(0.008f, 0.030f)); if (!clear(p, s)) continue
            val k = 5; val turn = r(0f, 6f); val was = n; val h = s * r(0.9f, 1.4f) * tall; val lid = P3(r(-0.2f, 0.2f) * s, h, r(-0.2f, 0.2f) * s)
            val ring = Array(k) { val a = turn - 2 * PI.toFloat() * it / k; p + P3(cos(a), 0f, sin(a)) * (s * r(0.75f, 1.2f)) }; val up = Array(k) { p + (ring[it] - p) * 0.6f + lid + P3(0f, -h * r(0f, 0.35f), 0f) }
            for (i in 0 until k) { val j = (i + 1) % k; quad(ring[i], ring[j], up[j], up[i], RockMesh.STONE); face(p + lid, up[i], up[j], RockMesh.STONE); face(p, ring[j], ring[i], RockMesh.STONE, Tones.DEEP) }
            things += Thing(was, n, p, s); all += p; left--
        }
        tries = 0; left = 4
        while (left > 0 && tries++ < 160) {
            val w = r(0.011f, 0.024f); val p = beyond(r(-0.5f, 3.6f), w + r(0.004f, 0.014f)); if (!clear(p, w * 0.8f)) continue
            val k = 7; val turn = r(0f, 6f); val long = r(0f, 3f); val was = n; val h = r(0.0018f, 0.0032f)
            val ring = Array(k) { val a = turn - 2 * PI.toFloat() * it / k; p + P3(cos(a), 0f, sin(a)) * (w * r(0.55f, 1f) * (0.75f + 0.25f * abs(cos(a - long)))) }; val up = Array(k) { p + (ring[it] - p) * 0.86f + P3(0f, h, 0f) }; val top = p + P3(0f, h * 1.25f, 0f)
            for (i in 0 until k) { val j = (i + 1) % k; quad(ring[i], ring[j], up[j], up[i], RockMesh.SNOW, Tones.MID); face(top, up[i], up[j], RockMesh.SNOW, Tones.LIGHT); face(p, ring[j], ring[i], RockMesh.SNOW, Tones.SHADE) }
            things += Thing(was, n, p, w); all += p; left--
        }
    }

    /** One fat lobe: eight sides, rounded above, flat below. */
    private fun lobe(c: P3, w: Float, d: Float, up: Float, turn: Float) {
        val hs = floatArrayOf(-0.045f, -0.026f, 0.10f * up, 0.60f * up, 0.90f * up, up); val ks = floatArrayOf(0.66f, 0.95f, 1f, 0.80f, 0.45f, 0f)
        fun at(i: Int, j: Int): P3 { val a = turn - 2 * PI.toFloat() * (i % 8) / 8; return c + P3(cos(a) * w * ks[j], hs[j], sin(a) * d * ks[j]) }
        for (i in 0 until 8) {
            for (j in 0 until 5) { val b = if (j == 0) Tones.SHADE else if (j >= 3) Tones.LIGHT else if (j == 2 && up > 0.03f && cos(turn - 2 * PI.toFloat() * (i + 0.5f) / 8) * sun.x > 0f) Tones.LIGHT else Tones.MID; if (j == 4) face(at(i, 4), at(i + 1, 4), at(i, 5), RockMesh.SNOW, b) else quad(at(i, j), at(i + 1, j), at(i + 1, j + 1), at(i, j + 1), RockMesh.SNOW, b) }
            face(c + P3(0f, hs[0], 0f), at(i + 1, 0), at(i, 0), RockMesh.SNOW, Tones.SHADE)
        }
    }
    /**
     * The mountain at a wall, and at both sides five slabs of the wall that turned to rock, climbing away from it, each smaller
     * and thinner than the last, with snow on top. Each is closed, flush with the wall, and laps over the one before.
     */
    fun wall(): RockMesh {
        build(false); val back = -Shape.BACK; val v = m.skin.v; val t = m.skin.t
        for (e in intArrayOf(-1, 1)) {
            /** How far the rock at the wall reaches at a height. */
            fun reach(y: Float): Float { var x = 0f; for (f in 0 until m.skin.tris) for (k in 0..2) { val a = t[f * 3 + k] * 3; val b = t[f * 3 + (k + 1) % 3] * 3; if (v[a + 2] > back + 0.02f || v[b + 2] > back + 0.02f || (v[a + 1] > y) == (v[b + 1] > y)) continue; x = max(x, e * (v[a] + (v[b] - v[a]) * (y - v[a + 1]) / (v[b + 1] - v[a + 1]))) }; return x }
            var y = r(0.085f, 0.115f); var x = reach(y); var was = 0f
            for (i in 0 until 5) {
                val w = (0.092f - 0.012f * i) * r(0.92f, 1.08f); val h = w * r(0.56f, 0.78f); val front = back + 0.0125f - 0.0014f * i; val lean = r(0.05f, 0.20f) * h
                // The first is half in the mountain; the next lies over the corner of the one before.
                x += if (i == 0) w * 0.18f else (was + w) * 0.5f * r(0.66f, 0.78f)
                fun p(u: Float, q: Float) = P3(e * (x + u * w + q * lean), y + q * h, 0f)
                val pts = arrayListOf(p(-0.42f, -0.5f), p(0.30f, -0.44f), p(0.5f, -0.12f), p(0.42f, 0.40f), p(-0.36f, 0.5f), p(-0.5f, 0.05f)); if (e < 0) pts.reverse()
                plate(pts, front, RockMesh.STONE, if (i % 2 == 0) Tones.MID else Tones.SHADE)
                val a = p(0.44f, 0.38f); val b = p(-0.38f, 0.48f); val snow = arrayListOf(a, a + P3(-e * 0.003f, 0.0065f, 0f), b + P3(e * 0.004f, 0.0075f, 0f), b); if (e < 0) snow.reverse()
                plate(snow, front + 0.002f, RockMesh.SNOW, Tones.MID)
                was = w; y += h * r(0.50f, 0.66f)
            }
        }
        // A pine or a stone close to the wall is cut off at it.
        for (i in 2 until n * 9 step 3) if (pos[i] < back) pos[i] = back
        return done()
    }
    /** A flat piece on the wall: [at] its outline, counter-clockwise seen from the room, closed from the wall to [front]. */
    private fun plate(at: List<P3>, front: Float, p: Int, tone: Int) {
        fun f(i: Int, z: Float) = at[i % at.size].let { P3(it.x, it.y, z) }
        for (i in 1 until at.size - 1) { face(f(0, front), f(i, front), f(i + 1, front), p, tone); face(f(0, -Shape.BACK), f(i + 1, -Shape.BACK), f(i, -Shape.BACK), p, Tones.DEEP) }
        for (i in at.indices) quad(f(i, -Shape.BACK), f(i + 1, -Shape.BACK), f(i + 1, front), f(i, front), p)
    }
    /** The whole mountain again for a bank of cloud: its foot sunk into fat lobes, no table things round it. */
    fun cloud(): RockMesh {
        build(true); for (i in 1 until n * 9 step 3) if (pos[i] < SINK) pos[i] -= 0.034f * (1f - pos[i] / SINK)
        val mid = P3((shape.x0 + shape.x1) / 2, 0f, 0.02f)
        fun edge(a: Float): Float { var t = 0.6f; while (t > 0.05f && m.depth(mid + P3(cos(a) * t, 0.028f, sin(a) * t)) > 0.004f) t -= 0.01f; return t }
        // No lobe stands before a ledge: it stays under the ledge's top.
        fun fit(c: P3, w: Float, up: Float): Float { var u = up; for (s in shape.shelves) if (s.v(c) > -0.02f && abs(s.u(c)) < s.halfW + w * 0.8f && s.v(c) < 0.25f) u = min(u, s.c.y - 0.022f - c.y); return max(u, 0.018f) }
        lobe(mid, (shape.x1 - shape.x0) * 0.42f, 0.22f, fit(mid, 0.3f, 0.034f), 0.2f)
        // Round the foot by its length, so that no gap shows the cut rock; then a lower row outside.
        val rim = ArrayList<P3>(); var a = r(0f, 1f); val end = a + 2 * PI.toFloat()
        while (a < end - 0.06f) { val t = edge(a); rim += P3(cos(a) * t, 0f, sin(a) * t); var e = a; val was = rim.last(); while (e < end) { e += 0.02f; val g = edge(e); if (P3(cos(e) * g, 0f, sin(e) * g).to(was) > 0.105f) break }; a = e }
        for (p in rim) { val w = r(0.068f, 0.095f); val c = mid + p * (1f + 0.012f / p.len()) + P3(0f, -0.004f, 0f); lobe(c, w, w * r(0.75f, 0.95f), fit(c, w, r(0.045f, 0.072f)), r(0f, 1f)) }
        for (i in rim.indices step 2) { val p = rim[i]; val w = r(0.045f, 0.07f); val c = mid + p * (1f + r(0.06f, 0.09f) / p.len()) + P3(0f, -0.014f, 0f); lobe(c, w, w * 0.85f, fit(c, w, r(0.030f, 0.045f)), r(0f, 1f)) }
        return done()
    }
    private companion object { /** Room for so many facets at first. */ const val MANY = 9000; /** Snow blown onto a ledge is at least this thick at its edge. */ const val DRIFT = 0.004f; /** Square metres under which a patch of colour is a speck; how closed a nook is a band darker. */ const val SPECK = 0.0006f; const val NOOK = 0.40f; const val SINK = 0.030f }
}
