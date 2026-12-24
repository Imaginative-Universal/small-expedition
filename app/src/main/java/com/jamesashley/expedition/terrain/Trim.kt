package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Spot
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
    private var pos = FloatArray(9 * 14000); private var nor = FloatArray(3 * 14000); private var paint = ByteArray(14000); private var band = ByteArray(14000); private var shade = FloatArray(3 * 14000); private var n = 0
    var solid = 0; private set
    private var bare = 0
    /** Where in the mesh each pine and stone lies, and where it stands. */
    internal val things = ArrayList<Thing>()
    internal class Thing(val first: Int, val last: Int, val at: P3)
    private val top = max(level.peaks.maxOf { it.tip.y }, level.ledges.maxOf { it.at.y })

    /** A facet a, b, c, counter-clockwise from outside. [tone] -1: by the light. */
    private fun face(a: P3, b: P3, c: P3, p: Int, tone: Int = -1, sh: Float = 1f, slim: P3? = null) {
        // A sliver is left out, unless it has a [slim] slope given: one of the skin, where its neighbours would show a hairline.
        val q = (b - a).cross(c - a); val u = if (q.len() < 1e-10f) slim ?: return else q.unit()
        if (n == paint.size) { pos = pos.copyOf(n * 18); nor = nor.copyOf(n * 6); paint = paint.copyOf(n * 2); band = band.copyOf(n * 2); shade = shade.copyOf(n * 6) }
        var o = n * 9; for (v in arrayOf(a, b, c)) { pos[o++] = v.x; pos[o++] = v.y; pos[o++] = v.z }
        nor[n * 3] = u.x; nor[n * 3 + 1] = u.y; nor[n * 3 + 2] = u.z; paint[n] = p.toByte(); band[n] = (if (tone >= 0) tone else Tones.band(u dot sun)).toByte()
        shade[n * 3] = sh; shade[n * 3 + 1] = sh; shade[n * 3 + 2] = sh; n++
    }
    private fun quad(a: P3, b: P3, c: P3, d: P3, p: Int, tone: Int = -1) { face(a, b, c, p, tone); face(a, c, d, p, tone) }
    private fun done() = RockMesh(pos.copyOf(n * 9), nor.copyOf(n * 3), paint.copyOf(n), band.copyOf(n), shade.copyOf(n * 3), bare)

    fun mesh(): RockMesh {
        build(false); return done()
    }
    private fun build(sunk: Boolean) {
        rock(sunk); bare = n; for (s in shape.shelves) ledge(s); solid = n
        cracks(); icicles(); if (shape.beaks.isEmpty()) cornice() else for ((tip, down) in shape.beaks) beak(tip, down); if (!sunk) { pines(); stones() }
    }

    private fun rock(sunk: Boolean) {
        val v = m.skin.v; val t = m.skin.t; val nt = m.skin.tris
        fun p(i: Int) = P3(v[i * 3], v[i * 3 + 1], v[i * 3 + 2])
        val white = BooleanArray(nt); val pin = BooleanArray(nt); val dark = BooleanArray(nt); val calm = BooleanArray(nt); val icy = BooleanArray(nt); val area = FloatArray(nt)
        for (f in 0 until nt) {
            val a = p(t[f * 3]); val b = p(t[f * 3 + 1]); val c = p(t[f * 3 + 2]); val x = (b - a).cross(c - a); area[f] = x.len() / 2; val q = x.unit(); val mid = (a + b + c) * (1f / 3)
            shape.focus(mid.x, mid.y, mid.z, 0.01f); shape.at(mid.x, mid.y, mid.z)
            icy[f] = shape.stuff == Shape.ICE
            for (s in shape.shelves) {
                val u = abs(s.u(mid)); val w = s.v(mid); val h = mid.y - s.c.y
                if (abs(h - Shape.TOP) < 0.004f && u < s.halfW + 0.012f && w in -s.back - 0.015f..s.front + 0.012f) { dark[f] = true; pin[f] = true }
                // The wall behind a ledge is bare rock, never in full light: climbers show against it.
                if (h > -0.004f && h < 0.058f && u < s.halfW + 0.02f && w in -s.back - 0.10f..0f) { calm[f] = true; pin[f] = true }
            }
            if (q.y < -0.30f) { dark[f] = true; pin[f] = true }
            white[f] = !pin[f] && q.y > -0.1f && (q.y >= 0.72f || shape.stuff == Shape.SNOW || q.y >= 0.45f && mid.y / top > 0.55f || !shape.hung && mid.y < 0.024f && q.y > -0.3f && m.depth(mid + P3(0f, 0.045f, 0f)) > 0.02f)
        }
        // Specks go: a patch smaller than a thumbnail takes the colour round it.
        val next = IntArray(nt * 3) { -1 }; val edge = HashMap<Long, Int>(nt * 3)
        for (f in 0 until nt) for (k in 0..2) { val a = t[f * 3 + k].toLong(); val b = t[f * 3 + (k + 1) % 3].toLong(); val o = edge.remove(b shl 32 or a); if (o != null) { next[f * 3 + k] = o / 3; next[o] = f } else edge[a shl 32 or b] = f * 3 + k }
        for (turn in 0..1) {
            val of = IntArray(nt) { -1 }; val stack = IntArray(nt); val white0 = white.copyOf()
            for (s in 0 until nt) if (of[s] < 0) {
                var n = 0; var top = 0; var sum = 0f; var held = false; stack[top++] = s; of[s] = s; val all = ArrayList<Int>()
                while (top > 0) { val f = stack[--top]; n++; all += f; sum += area[f]; if (pin[f]) held = true; for (k in 0..2) { val g = next[f * 3 + k]; if (g >= 0 && of[g] < 0 && white0[g] == white0[s]) { of[g] = s; stack[top++] = g } } }
                if (sum < (if (white0[s]) SPECK else SPECK * 0.6f) && !held) for (f in all) white[f] = !white0[s]
            }
        }
        val tones = IntArray(nt); val free = FloatArray(nt); val ups = Array(nt) { f -> val a = p(t[f * 3]); (p(t[f * 3 + 1]) - a).cross(p(t[f * 3 + 2]) - a).unit() }
        // Faces: neighbours that look nearly the same way take one band, by their mean direction, so that light and dark part only at a real crease.
        val mean = arrayOfNulls<P3>(nt); val pile = IntArray(nt)
        for (s in (0 until nt).sortedByDescending { area[it] }) if (mean[s] == null) {
            var top = 0; var sum = P3.ZERO; val all = ArrayList<Int>(); pile[top++] = s; mean[s] = ups[s]
            while (top > 0) { val f = pile[--top]; all += f; sum += ups[f] * area[f]; for (k in 0..2) { val g = next[f * 3 + k]; if (g >= 0 && mean[g] == null && white[g] == white[s] && (ups[g] dot ups[s]) > 0.88f && (ups[g] dot ups[f]) > 0.88f) { mean[g] = ups[s]; pile[top++] = g } } }
            val way = if (sum.len() > 1e-12f) sum.unit() else ups[s]; for (f in all) mean[f] = way
        }
        // How free each facet lies: five times three questions a facet, by far the most of this step, so all hands help.
        Skinner.hands(nt, 256) { f ->
            val a = p(t[f * 3]); val b = p(t[f * 3 + 1]); val c = p(t[f * 3 + 2]); val q = ups[f]
            free[f] = (open(a, q) + open(b, q) + open(c, q) + 2 * open((a + b + c) * (1f / 3), q)) / 5
        }
        for (f in 0 until nt) {
            var tone = Tones.band(mean[f]!! dot sun); if (calm[f]) tone = max(tone, Tones.MID); if (free[f] < NOOK && !white[f]) tone = min(tone + 1, Tones.DEEP); if (dark[f]) tone = Tones.DEEP
            tones[f] = tone
        }
        // Calm faces: a small patch of one band takes the band it borders most, unless a real edge lies between.
        for (turn in 0..2) {
            val was = tones.copyOf(); val seen = BooleanArray(nt); val stack = IntArray(nt)
            for (s in 0 until nt) if (!seen[s]) {
                var top = 0; var sum = 0f; val all = ArrayList<Int>(); stack[top++] = s; seen[s] = true; val edge4 = FloatArray(4)
                while (top > 0) { val f = stack[--top]; all += f; sum += area[f]; for (k in 0..2) { val g = next[f * 3 + k]; if (g < 0 || white[g] != white[s]) continue; if (was[g] == was[s]) { if (!seen[g]) { seen[g] = true; stack[top++] = g } } else if ((ups[f] dot ups[g]) > 0.70f) edge4[was[g]] += p(t[f * 3 + k]).to(p(t[f * 3 + (k + 1) % 3])) } }
                if (sum < 0.0002f * (turn + 1) * 1.4f && !all.any { dark[it] }) { val b = (0..3).maxByOrNull { edge4[it] }!!; if (edge4[b] > 0f && !(b == Tones.LIGHT && calm[s])) for (f in all) tones[f] = b }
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
    /** How free a place is, 0..1: how much nearer the rock is, going out from it, than it would be over a plain. */
    private fun open(p: P3, q: P3): Float {
        var s = 0f; val d = (q + P3(0f, 0.35f, 0f)).unit()
        for (t in floatArrayOf(0.012f, 0.035f, 0.08f)) s += (m.depth(p + d * t) / (t * (d dot q).coerceAtLeast(0.3f))).coerceIn(0f, 1f)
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
        if (ice) return
        // Trodden round the ring; and snow blown into the corners at the back, clear of the 12 x 8 cm.
        val q = 7; val t = r(0f, 1f); val a = Array(q) { val b = t - 2 * PI.toFloat() * it / q; val g = r(0.85f, 1.15f); s.world(cos(b) * 0.030f * g, sin(b) * 0.0175f * g, 0.0004f) }
        for (i in 1 until q - 1) face(a[0], a[i], a[i + 1], p, Tones.MID)
        for (e in -1..1 step 2) {
            // A low mound with a foot 4 mm high all round, its back in the wall.
            val w = s.halfW - 0.003f; val h = r(0.009f, 0.014f); val x = r(0.030f, 0.046f); val back = -s.back - 0.014f
            val at = arrayOf(s.world(e * w, back, 0f), s.world(e * (w - x), back, 0f), s.world(e * (w - x * r(0.80f, 0.95f)), -0.0425f, 0f), s.world(e * (w - x * 0.35f), -0.0410f, 0f), s.world(e * w, r(-0.038f, -0.030f), 0f))
            if (e < 0) at.reverse()
            val m0 = at.reduce { a, b -> a + b } * 0.2f; val crown = m0 * 0.5f + s.world(e * (w - x * 0.4f), back, 0f) * 0.5f + P3(0f, h, 0f)
            val up = Array(5) { at[it] + P3(0f, DRIFT, 0f) }
            for (i in 0 until 5) { val o = (i + 1) % 5; quad(at[i], at[o], up[o], up[i], p, Tones.MID); face(up[i], up[o], crown, p); face(m0, at[o], at[i], p, Tones.DEEP) }
        }
    }

    /** Is the place clear of every ledge, of the ropes of the way and of the sight of a ledge from the front, for a thing [h] high and [w] wide? */
    private fun free(p: P3, h: Float, w: Float): Boolean {
        for (s in shape.shelves) {
            val u = abs(s.u(p)) - w; val v = s.v(p); if (u < s.halfW + 0.01f && v > -s.back - 0.02f && v < s.front + 0.04f + w && p.y + h > s.c.y - 0.03f && p.y < s.c.y + 0.09f) return false
            // Between the eye and a ledge?
            val eye = P3(0f, 0.45f, 0.75f); val top = p + P3(0f, h, 0f); val far = eye.to(s.c); val near = eye.to(top); if (near < far) { val x = eye + (s.c - eye) * (near / far); if (abs(x.x - top.x) < s.halfW + w && top.y > x.y - 0.02f) return false }
        }
        for ((a, b) in ways) { val d = b - a; val k = ((p - a) dot d) / (d dot d); val c = a + d * k.coerceIn(0f, 1f); val x = c.x - p.x; val z = c.z - p.z; if (sqrt(x * x + z * z) < 0.03f + w && p.y + h > c.y - (d dot d) * 0.25f - 0.03f && p.y < c.y + 0.05f) return false }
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

    /** Edges of the bare rock: the two facets at each and its ends, once. */
    private val edges: List<IntArray> by lazy {
        val t = m.skin.t; val e = HashMap<Long, Int>(); val out = ArrayList<IntArray>()
        for (f in 0 until m.skin.tris) for (k in 0..2) { val a = t[f * 3 + k]; val b = t[f * 3 + (k + 1) % 3]; val o = e.remove(b.toLong() shl 32 or a.toLong()); if (o != null) out += intArrayOf(o, f, a, b) else e[a.toLong() shl 32 or b.toLong()] = f }
        out
    }
    private fun point(i: Int) = P3(m.skin.v[i * 3], m.skin.v[i * 3 + 1], m.skin.v[i * 3 + 2])
    private fun up(f: Int) = P3(nor[f * 3], nor[f * 3 + 1], nor[f * 3 + 2])

    /** Ice hangs from edges between a front and the underside of an overhang. */
    private fun icicles() {
        val used = ArrayList<P3>()
        for (e in edges) {
            if (used.size >= (if (shape.hung) 9 else 6)) break
            val a = point(e[2]); val b = point(e[3]); val mid = (a + b) * 0.5f; val d = b - a; val u = up(e[0]); val w = up(e[1]); val under = if (u.y < w.y) u else w; val front = if (u.y < w.y) w else u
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
        val ridge = edges.filter { e -> val u = up(e[0]); val w = up(e[1]); val a = point(e[2]); val b = point(e[3]); val d = b - a; min(u.x, w.x) < -0.15f && max(u.x, w.x) > 0.15f && u.y > -0.05f && w.y > -0.05f && min(a.y, b.y) > 0.5f * top && abs(d.y) < 0.75f * d.len() &&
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

    private fun pine(p: P3, h: Float) {
        val w = h * r(0.40f, 0.46f) / 2; val turn = r(0f, 1f); val snowy = rnd.nextInt(6); val lean = P3(r(-0.04f, 0.04f) * h, 0f, r(-0.04f, 0.04f) * h)
        cone(p - P3(0f, 0.003f, 0f), p + P3(0f, h * 0.4f, 0f), h * 0.05f, 4, 0f) { RockMesh.WOOD }
        for (i in 0..2) { val b = p + P3(0f, h * (0.14f + 0.25f * i), 0f) + lean * (i / 3f); cone(b, b + P3(0f, h * (0.44f - 0.04f * i), 0f), w * (1f - 0.24f * i), 6, turn + i * 0.4f) { k -> if (i == 2 && k % 2 == 0 || k == snowy) RockMesh.SNOW else RockMesh.PINE } }
    }
    private fun pines() {
        var left = 16; var tries = 0; val all = ArrayList<P3>()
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
        var left = 11; var tries = 0
        while (left > 0 && tries++ < 600) {
            val at = m.along(P3(r(shape.x0, shape.x1), 0.12f, r(-0.10f, shape.z1)), P3(0f, -1f, 0f), 0.2f) ?: continue
            val s = r(0.003f, 0.011f); if (at.at.y > 0.030f || at.at.y < 0.001f || at.normal.y < 0.80f || !free(at.at, s * 1.5f, s)) continue
            val k = 5; val turn = r(0f, 6f); val dirs = Array(k) { val a = turn - 2 * PI.toFloat() * it / k; P3(cos(a), 0f, sin(a)) * (s * r(0.75f, 1.2f)) }
            // Its whole foot in the snow, or it would show air under one side.
            if (dirs.any { m.depth(at.at + it + P3(0f, -0.0005f, 0f)) > 0f }) continue
            val low = at.at.y - max(0.0005f, min(0.002f, at.at.y)); val p = P3(at.at.x, low, at.at.z); val h = at.at.y - low + s * r(0.8f, 1.3f); val lid = P3(r(-0.2f, 0.2f) * s, h, r(-0.2f, 0.2f) * s)
            val ring = Array(k) { p + dirs[it] }; val up = Array(k) { p + dirs[it] * 0.6f + lid + P3(0f, -h * r(0f, 0.35f), 0f) }
            val was = n
            for (i in 0 until k) { val j = (i + 1) % k; quad(ring[i], ring[j], up[j], up[i], RockMesh.STONE); face(p + lid, up[i], up[j], RockMesh.STONE); face(p, ring[j], ring[i], RockMesh.STONE, Tones.DEEP) }
            things += Thing(was, n, at.at); left--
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
    private companion object { /** Snow blown onto a ledge is at least this thick at its edge. */ const val DRIFT = 0.004f; /** Square metres under which a patch of colour is a speck; how closed a nook is a band darker. */ const val SPECK = 0.0006f; const val NOOK = 0.40f; const val SINK = 0.030f }
}
