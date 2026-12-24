package com.jamesashley.expedition.film

import com.jamesashley.expedition.figure.Batch
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

internal val FOOT = P3(0f, 1.05f, -0.75f)
private const val TAU = 2 * PI.toFloat()

internal class Cord(val p: List<P3>, val slope: FloatArray, val held: Boolean, val wasted: Float, val zip: Boolean)
internal class Mast(val at: P3, val out: P3, val planted: Boolean)
internal class Shelf(val at: P3, val crack: Float, val key: String)
/** Everything one picture needs: a copy, so that it can be drawn while the climb goes on. */
internal data class Shot(val t: Float, val eye: Eye, val close: Eye, val mark: P3, val hands: List<P3>, val closed: List<Boolean>, val open: List<Boolean>, /** The climbers' quads as figure.Batch writes them. */ val flesh: FloatArray,
                    val ropes: List<Cord>, val pull: Cord?, val tie: Tie?, val target: P3?, val masts: List<Mast>, val pegs: List<P3>, val shelves: List<Shelf>, val coilOn: Anchor, val meter: Float, val coil: Float, val leg: Int, val gust: GustStage, val side: Int,
                    val cue: P3?, val palm: Palm?, val basket: Basket?, val pool: P3?, val found: P3?)

/** The mountain with all that stands and moves on it, from any eye. [on]: the table, or a bank of cloud. */
internal class Scene(private val m: Massif, private val level: Level, private val tu: Tuning, private val on: Base) {
    private val skies = level.legs.runningFold(level.sky) { s, l -> l.sky ?: s }.drop(1)
    fun sky(leg: Int): Sky = skies.getOrElse(leg) { level.sky }
    private val rock = listOf(if (on == Base.Cloud) m.cloud else m.mesh)
    private class Coat(val rgb: Array<IntArray>)
    private fun tone(f: Int, k: Int, sky: Sky, times: FloatArray? = null, lamp: Float = 0f): Int {
        val g = rock[k]; val q = g.paint[f].toInt(); val b = g.band[f].toInt(); val o = 0.65f + 0.35f * (g.shade[f * 3] + g.shade[f * 3 + 1] + g.shade[f * 3 + 2]) / 3
        fun c(i: Int): Float { val v = Ink.of(q, i) * Tones.of(sky, q, b, i) * o; return if (times == null) v else v + (Ink.of(q, i) * Tones.of(Sky.Noon, q, b, i) * o * times[i] - v) * lamp }
        return Ink.pack(c(0), c(1), c(2))
    }
    private val coats = (skies + level.sky).distinct().associateWith { sky -> Coat(Array(rock.size) { k -> IntArray(rock[k].count) { f -> tone(f, k, sky) } }) }
    /** The facets that go when an ice ledge falls: its top, lip and shadow line, by the rule of view/Cut.kt. */
    private val falls = level.ledges.withIndex().filter { it.value.ground == Ground.Ice }.associate { (i, l) -> val g = rock[0]; val c = l.at - FOOT; val o = l.out.unit(); val wide = if (i == 0) .095f else .082f; val back = if (i == 0) -.092f else -.070f
        l.key to (0 until g.count).filter { f ->
            val q = f * 9; val dx = (g.pos[q] + g.pos[q + 3] + g.pos[q + 6]) / 3 - c.x; val h = (g.pos[q + 1] + g.pos[q + 4] + g.pos[q + 7]) / 3 - c.y; val dz = (g.pos[q + 2] + g.pos[q + 5] + g.pos[q + 8]) / 3 - c.z
            val u = abs(dx * o.z - dz * o.x); val v = dx * o.x + dz * o.z; val n = g.normal[f * 3 + 1]; val p = g.paint[f].toInt(); val white = p == RockMesh.SNOW || p == RockMesh.ICE
            h <= .014f && h >= -.0165f && u <= wide && v in back..(.064f) && (white && (n > .98f && abs(h) < .001f || h < .001f && h > -.012f && abs(n) < .35f) || p == RockMesh.STONE && g.band[f].toInt() == Tones.DEEP && h < -.003f && g.shade[f * 3] == 1f)
        }.toIntArray() }
    private val peak = rock[0].let { g -> (0 until g.count * 3).maxOf { g.pos[it * 3 + 1] } }
    /** From [eye] at the whole mountain, camp to summit and [also], in a picture [aspect] wide for its height; [mark] draws the look a little toward it. */
    fun chair(eye: P3, aspect: Float, mark: P3? = null, also: P3? = null): Eye {
        val e = eye - FOOT; val lo = atan2(-.05f - e.y, e.z - .24f); val hi = max(atan2(peak + .02f - e.y, e.z + .10f), also?.let { val a = it - eye; atan2(a.y + .06f, -a.z) } ?: -9f); val mid = (lo + hi) / 2; val half = (hi - lo) / 2 + .03f
        val at = FOOT + P3(0f, e.y + e.z * kotlin.math.tan(mid), 0f); return Eye(eye, if (mark == null) at else at + (mark - at) * .12f, (2 * Math.toDegrees(kotlin.math.atan(kotlin.math.tan(half) * aspect).toDouble())).toFloat().coerceIn(70f, 112f))
    }
    private val top = level.ledges.maxOf { it.at.y } - FOOT.y

    private val white = floatArrayOf(1f, 1f, 1f); private val lampTone = floatArrayOf(1.10f, 0.92f, 0.62f)
    private val wall = Ink.pack(0.40f, 0.375f, 0.33f)
    private val strand = Ink.pack(Ink.ROPE); private val dark = Ink.pack(Ink.ROPE, .35f); private val red = Ink.pack(Ink.RED); private val snow = Ink.pack(Ink.SNOW); private val yellow = Ink.pack(Ink.YELLOW); private val ink = Ink.pack(Ink.INK)
    private fun dim(c: Int, k: Float) = ((c shr 16 and 255) * k).toInt() shl 16 or (((c shr 8 and 255) * k).toInt() shl 8) or ((c and 255) * k).toInt()

    // ---- what the figures get ----

    fun tint(sky: Sky): FloatArray = when (sky) { Sky.Dawn -> floatArrayOf(1f, .94f, .92f); Sky.Dusk -> floatArrayOf(1f, .90f, .84f); Sky.Storm -> floatArrayOf(.88f, .92f, .95f); Sky.Night -> floatArrayOf(.50f, .58f, .80f); else -> white }
    private fun lit(p: P3, pool: P3?) = if (pool == null) 0f else ((0.10f - p.to(pool)) / 0.03f).coerceIn(0f, 1f)
    private val batch = Batch(6000).also { it.cull = false }
    /** The party's quads now, in this sky and light. Only from the thread that plays. */
    fun flesh(cast: Cast, sky: Sky, pool: P3?): FloatArray {
        val l = Tones.toward(sky); batch.light.from(l.x, l.y, l.z); batch.begin(); val t = tint(sky)
        for (f in cast.figures) { val k = if (sky == Sky.Night) lit(P3(f.x, f.y + 0.012f, f.z), pool) else 0f; f.tintR = t[0] + (1 - t[0]) * k; f.tintG = t[1] + (1 - t[1]) * k; f.tintB = t[2] + (1 - t[2]) * k; f.write(batch) }
        check(batch.lost == 0) { "${batch.lost} quads of the party did not fit" }; return batch.out.copyOf(batch.count * 4 * Batch.STRIDE)
    }

    // ---- shapes ----

    private fun Raster.slab(a: P3, b: P3, rgb: IntArray) {
        fun p(x: Int, y: Int, z: Int) = P3(if (x == 0) a.x else b.x, if (y == 0) a.y else b.y, if (z == 0) a.z else b.z)
        quad(p(0, 1, 0), p(0, 1, 1), p(1, 1, 1), p(1, 1, 0), rgb[0], true); quad(p(0, 0, 1), p(1, 0, 1), p(1, 1, 1), p(0, 1, 1), rgb[1], true); quad(p(0, 0, 0), p(0, 0, 1), p(0, 1, 1), p(0, 1, 0), rgb[2], true); quad(p(1, 0, 0), p(1, 0, 1), p(1, 1, 1), p(1, 1, 0), rgb[2], true)
    }
    private fun Raster.room() {
        val floor = Ink.pack(0.20f, 0.165f, 0.125f); val y = FOOT.y - 0.74f
        for (i in -6..5) for (j in 0..5) quad(P3(i * .5f, y, -3f + j * .5f), P3(i * .5f, y, -2.5f + j * .5f), P3(i * .5f + .5f, y, -2.5f + j * .5f), P3(i * .5f + .5f, y, -3f + j * .5f), floor, true)
        quad(P3(-3f, y, -3f), P3(3f, y, -3f), P3(3f, y + .1f, -3f), P3(-3f, y + .1f, -3f), Ink.pack(.5f, .48f, .44f), true)
        if (on == Base.Cloud) return
        slab(FOOT + P3(-.75f, -.04f, -.42f), FOOT + P3(.75f, 0f, .42f), intArrayOf(Ink.pack(.30f, .215f, .145f), Ink.pack(.20f, .14f, .09f), Ink.pack(.15f, .10f, .07f)))
        for (x in intArrayOf(-1, 1)) slab(FOOT + P3(x * .68f - .03f, -.74f, .30f), FOOT + P3(x * .68f + .03f, -.04f, .36f), IntArray(3) { Ink.pack(.14f, .10f, .07f) })
    }
    private fun Raster.tube(a: P3, b: P3, r: Float, rgb: Int) {
        val d = (b - a).unit(); if (d.len() < .5f) return; val u = d.cross(if (abs(d.y) < .9f) P3.UP else P3(1f, 0f, 0f)).unit() * r; val v = d.cross(u); val o = arrayOf(u, v, u * -1f, v * -1f)
        for (i in 0..3) { val p = o[i]; val q = o[(i + 1) % 4]; quad(a + p, a + q, b + q, b + p, dim(rgb, 0.82f + 0.18f * ((p + q).unit().y)), true) }
    }
    private fun Raster.ball(p: P3, r: Float, rgb: Int) { for (i in 0 until 8) for (j in 0 until 4) { fun q(i: Int, j: Int): P3 { val a = TAU * i / 8; val b = PI.toFloat() * j / 4; return p + P3(cos(a) * sin(b), cos(b), sin(a) * sin(b)) * r }; quad(q(i, j), q(i + 1, j), q(i + 1, j + 1), q(i, j + 1), dim(rgb, 0.72f + 0.28f * cos(PI.toFloat() * (j + .5f) / 4)), true) } }
    private fun Raster.ring(p: P3, r: Float, wide: Float, rgb: Int, y: P3 = P3(0f, 0.55f, -0.83f), dashed: Boolean = false) { val x = P3(1f, 0f, 0f); for (i in 0 until 24) { if (dashed && i % 2 == 0) continue; fun q(i: Int, r: Float): P3 { val a = TAU * i / 24; return p + x * (cos(a) * r) + y * (sin(a) * r) }; quad(q(i, r), q(i + 1, r), q(i + 1, r + wide), q(i, r + wide), rgb, true) } }
    private val flat = P3(0f, 0f, -1f)

    // ---- ropes, flags, cracks ----

    private fun Raster.cord(c: Cord, t: Float) {
        val r = .002f * (if (c.held) 1.5f else 1f) * (1f + if (c.wasted > 0f) .6f * abs(sin(t * 4.7f)) else 0f)
        for (i in 1 until c.p.size) { val steep = abs(c.slope[i]) > tu.climbLimit && !c.zip; tube(c.p[i - 1], c.p[i], r, if (steep) (if (i / 2 % 2 == 0) red else snow) else if (i % 2 == 0) strand else dark) }
        for (e in listOf(c.p.first(), c.p.last())) ball(e, .004f, if (c.wasted > 0f) yellow else strand)
    }
    private fun Raster.plain(a: P3, b: P3) { val n = max(2, (a.to(b) / .006f).toInt()); for (i in 0 until n) tube(a + (b - a) * (i / n.toFloat()), a + (b - a) * ((i + 1) / n.toFloat()), .0016f, if (i % 2 == 0) strand else dark) }
    /** The cloth as view/PeakLive hangs it: limp at half height, up and out when it is planted. */
    private fun Raster.pennant(f: Mast, at: Turn, wind: Float, t: Float) {
        val up = if (f.planted) 1f else 0f; val out = (0.40f + 0.25f * up + wind).coerceAtMost(1.1f); var x0 = 1.4f; var y0 = 40f + 23.5f * up; var z0 = 0f
        for (i in 0..5) {
            val band = i == 0; val q = i - 1; val len = if (band) 3f else 9f; val droop = if (band) 0f else (1f - out).coerceAtLeast(0f) * (0.45f + 0.35f * q); val flap = if (band) 0f else (0.25f + 0.5f * wind) * sin(t * (5f + 13f * wind) - q * 1.1f)
            val x1 = x0 + len * cos(droop) * cos(flap); val y1 = y0 - len * sin(droop); val z1 = z0 + len * sin(flap) * 0.8f; val h0 = if (band) 13f else 13f * (1f - q / 5f); val h1 = if (band) 13f else 13f * (1f - (q + 1) / 5f)
            fun p(x: Float, y: Float, z: Float) = at.of(P3(x, y, z) * 0.001f)
            quad(p(x0, y0 + h0, z0), p(x1, y1 + h1, z1), p(x1, y1 - h1, z1), p(x0, y0 - h0, z0), if (band) snow else if (flap > 0.12f) dim(red, .88f) else red, true); x0 = x1; y0 = y1; z0 = z1
        }
    }
    private fun Raster.cracks(s: Shelf) {
        val k = (s.crack * 2f).coerceAtMost(1f); val y = P3(0f, .0014f, 0f)
        for (i in 0..2) { val a = TAU * i / 3 + 0.5f; var from = s.at + y; for (q in 1..3) { val u = q / 3f * k * .058f; val b = a + (if (q == 2) -.25f else .15f); val to = s.at + y + P3(cos(b) * u, 0f, sin(b) * u * .75f); val side = P3(-(to.z - from.z), 0f, to.x - from.x).unit() * .0009f; quad(from - side, to - side, to + side, from + side, ink, true); from = to } }
    }

    // ---- hands ----

    private val skin = Ink.pack(.62f, .40f, .29f); private val sleeve = Ink.pack(.10f, .16f, .24f)
    /** A plain hand: thumb and forefinger meet at the point that pinches, the rest lies behind it, toward the player. */
    private fun Raster.mitt(p: P3, shut: Boolean, right: Boolean, eye: P3) {
        val s = if (right) 1f else -1f; val open = if (shut) 0f else .022f
        val palm = p + P3(s * .035f, -.045f, .085f); val wrist = palm + P3(s * .03f, -.045f, .06f); val elbow = wrist + P3(s * .06f, -.12f, .12f)
        tube(p + P3(0f, open, 0f), p + P3(s * .012f, .012f + open, .032f), .007f, skin); tube(p + P3(s * .012f, .012f + open, .032f), palm + P3(-s * .01f, .03f, -.03f), .008f, skin)
        tube(p + P3(-s * open * .4f, -open * .5f, .002f), palm + P3(-s * .025f, 0f, -.02f), .009f, skin); tube(palm, wrist, .026f, skin)
        for (i in 0..2) tube(palm + P3(s * (.005f + i * .014f), .022f - i * .008f, -.03f), palm + P3(s * (.0f + i * .013f), -.004f - i * .008f, -.055f), .008f, skin)
        ball(palm, .032f, skin); if (wrist.z < eye.z - .12f) tube(wrist, elbow, .028f, sleeve)
    }
    /** An open hand, flat, its palm's skin at [p]. */
    private fun Raster.flatHand(p: P3, right: Boolean, eye: P3) {
        val s = if (right) 1f else -1f; val c = p + P3(0f, -.011f, 0f); val x = P3(s, 0f, 0f); val z = P3(0f, 0f, 1f)
        slab(c + P3(-.041f, -.011f, -.042f), c + P3(.041f, .011f, .046f), intArrayOf(skin, dim(skin, .86f), dim(skin, .76f)))
        for (i in 0..3) tube(c + x * (-.031f + .0205f * i) + z * -.040f, c + x * (-.033f + .022f * i) + z * -(if (i == 0) .098f else if (i == 3) .090f else .112f) + P3(0f, .004f, 0f), .0095f, skin)
        tube(c + x * -.036f + z * .020f, c + x * -.074f + z * -.022f + P3(0f, .006f, 0f), .0105f, skin)
        val wrist = c + z * .075f + P3(s * .006f, -.008f, 0f); tube(c + z * .040f, wrist, .024f, skin); if (wrist.z < eye.z - .10f) tube(wrist, wrist + P3(s * .05f, -.10f, .14f), .030f, sleeve)
    }

    // ---- the sky's things ----

    /** The night card behind the mountain, its stars and moon. */
    private val card: Array<P3> = run {
        val n = 66; val lo = -0.35f; val cy = 0.12f; val span = PI.toFloat() - 2 * lo; val r = FloatArray(n); val g = m.mesh
        for (i in 0 until g.count * 3) { val x = g.pos[i * 3]; val y = g.pos[i * 3 + 1] - cy; var a = atan2(y, x); if (a < -PI.toFloat() / 2) a += TAU; val j = ((a - lo) / span * (n - 1) + .5f).toInt(); if (j in 0 until n) r[j] = max(r[j], hypot(x, y)) }
        val s = FloatArray(n) { i -> var a = 0f; for (d in -6..6) a = max(a, r[(i + d).coerceIn(0, n - 1)]); a }
        Array(n) { i -> var a = 0f; for (d in -3..3) a += s[(i + d).coerceIn(0, n - 1)]; val e = a / 7 + .075f + .022f * abs(sin(PI.toFloat() * 11 * i / (n - 1))); val b = lo + span * i / (n - 1); FOOT + P3(cos(b) * e, (cy + sin(b) * e).coerceAtLeast(0f), -.27f) }
    }
    private fun Raster.night() {
        val c = FOOT + P3(0f, .12f, -.27f); val rgb = Ink.pack(Ink.INK, .45f); for (i in 1 until card.size) tri(c.x, c.y, c.z, card[i - 1].x, card[i - 1].y, card[i - 1].z, card[i].x, card[i].y, card[i].z, rgb, true)
        val f = P3(0f, 0f, .0015f)
        for (i in 0 until 14) { val j = 8 + (i * 37 % 51); if (j in 40..52) continue; val p = c + (card[j] - c) * (if (i % 3 == 0) .93f else if (i % 3 == 1) .88f else .955f) + f; val s = .0028f + .0027f * ((i * .618f) % 1f); quad(p + P3(-s, 0f, 0f), p + P3(0f, -s, 0f), p + P3(s, 0f, 0f), p + P3(0f, s, 0f), snow, true) }
        val o = c + (card[46] - c) * .90f + f; for (i in 0 until 10) { fun q(q: Int, k: Float): P3 { val a = -1.45f + 2.9f * q / 10; val u = .028f * cos(a) * k; val w = .028f * sin(a); return o + P3(-u * .94f + w * .34f, w * .94f + u * .34f, 0f) }; quad(q(i, 1f), q(i + 1, 1f), q(i + 1, .42f), q(i, .42f), Ink.pack(Ink.CANVAS), true) }
    }
    private fun Raster.sun(sky: Sky) { val x = (if (Tones.toward(sky).x >= 0f) 1f else -1f) * .27f; val c = FOOT + P3(x, top * .72f + .26f, -.25f); for (i in 0 until 28) { val q = { i: Int -> c + P3(cos(TAU * i / 28), sin(TAU * i / 28), 0f) * .07f }; val a = q(i); val b = q(i + 1); tri(c.x, c.y, c.z, a.x, a.y, a.z, b.x, b.y, b.z, yellow, true) } }
    private fun Raster.storm() {
        for ((i, p) in listOf(P3(-.42f, top, -.20f), P3(.10f, top + .14f, -.22f), P3(.44f, top - .06f, -.18f)).withIndex()) { val w = .20f - .018f * i
            for (k in 0..1) for ((dx, dy, r) in listOf(Triple(-.30f, .02f, .17f), Triple(-.02f, .07f, .24f), Triple(.28f, .02f, .18f))) { val c = FOOT + p + P3(dx * w, dy * w - (if (k == 0) w * .035f else 0f), k * .0015f); val rgb = if (k == 0) Ink.pack(.35f, .40f, .46f) else Ink.pack(Ink.STONE, .5f)
                for (q in 0 until 12) { val o = { q: Int -> c + P3(cos(TAU * q / 12) * r * w, sin(TAU * q / 12) * r * w * .72f, 0f) }; val a = o(q); val b = o(q + 1); tri(c.x, c.y, c.z, a.x, a.y, a.z, b.x, b.y, b.z, rgb, true) } } }
    }

    // ---- all of it ----

    private fun on(a: P3, out: P3, u: Float, v: Float) = Turn.at(a) * Turn.yaw(atan2(out.x, out.z)) * Turn.at(P3(u, 0f, v))
    private fun out(a: Anchor) = level.ledges.firstOrNull { it.key == a.key }?.out ?: a.normal

    fun draw(r: Raster, eye: Eye, s: Shot, hands: Boolean) {
        val sky = sky(s.leg); val light = tint(sky); val night = sky == Sky.Night; r.start(eye, wall); r.room(); when (sky) { Sky.Night -> r.night(); Sky.Storm -> r.storm(); else -> r.sun(sky) }
        val coat = coats.getValue(sky); val gone = s.shelves.filter { it.crack >= 1f }.flatMap { falls[it.key]?.toList() ?: emptyList() }.toHashSet(); val pool = s.pool?.minus(FOOT)
        for (k in rock.indices) {
            val q = rock[k].pos; val c = coat.rgb[k]
            for (f in c.indices) {
                if (k == 0 && f in gone) continue; val o = f * 9; var rgb = c[f]
                if (night && pool != null) { val x = (q[o] + q[o + 3] + q[o + 6]) / 3 - pool.x; val y = (q[o + 1] + q[o + 4] + q[o + 7]) / 3 - pool.y; val z = (q[o + 2] + q[o + 5] + q[o + 8]) / 3 - pool.z; val d = x * x + y * y + z * z; if (d < .01f) rgb = tone(f, k, sky, lampTone, ((.10f - sqrt(d)) / .03f).coerceIn(0f, 1f)) }
                r.tri(q[o] + FOOT.x, q[o + 1] + FOOT.y, q[o + 2] + FOOT.z, q[o + 3] + FOOT.x, q[o + 4] + FOOT.y, q[o + 5] + FOOT.z, q[o + 6] + FOOT.x, q[o + 7] + FOOT.y, q[o + 8] + FOOT.z, rgb)
            }
        }
        val camp = level.camp; r.model(Models.of("tent_open"), on(camp.at, camp.out, -.040f, -.032f), light); r.model(Models.of(if (night) "lantern_lit" else "lantern"), on(camp.at, camp.out, .004f, .008f), if (night) white else light) { it != "mound" }
        for (l in s.shelves) { if (l.crack >= 1f) continue; r.model(Models.of("tie_ring"), Turn.at(l.at), white); if (l.crack > 0f) r.cracks(l) }
        for (p in s.pegs) { r.slab(p + P3(-.035f, -.006f, -.025f), p + P3(.035f, 0f, .025f), intArrayOf(Ink.pack(Ink.SNOW, .95f), Ink.pack(Ink.SNOW, .7f), Ink.pack(Ink.SNOW, .55f))); r.model(Models.of("peg"), Turn.at(p), white) }
        val wind = if (s.gust == GustStage.Blow) .8f else if (s.gust == GustStage.Warn) .3f else 0f
        for (f in s.masts) { val at = on(f.at, f.out, 0f, -.026f); r.model(Models.of("pennant"), at, white) { it == "pole" }; r.pennant(f, at, wind, s.t) }
        val full = ceil(s.coil / .10f - .01f).toInt().coerceIn(1, 6); val loops = if (s.meter <= .02f) 0 else ceil(full * s.meter / s.coil - .02f).toInt().coerceIn(1, full); val first = s.coilOn.kind == AnchorKind.Camp
        r.model(Models.of("rope_coil"), on(s.coilOn.at, out(s.coilOn), if (first) .056f else -.042f, if (first) .012f else .006f), white) { it.startsWith("loop") && it.drop(4).toInt() <= loops || it == "tag" && loops in 1..2 && loops < full }
        for (k in s.ropes) r.cord(k, s.t); s.pull?.let { r.cord(it, s.t); r.ball(it.p.last(), .006f, if (s.tie == Tie.Recoil) snow else yellow) }
        s.target?.let { r.ring(it + P3(0f, .004f, 0f), .038f, .006f, yellow); r.ring(it + P3(0f, .003f, 0f), .044f, .003f, ink) }
        s.cue?.let { r.ring(it + P3(0f, .012f, .01f), .018f + .006f * sin(s.t * 6), .003f, snow) }
        s.found?.let { p -> FINDS[level.find?.what]?.let { r.model(Models.of(it), Turn.at(p + P3(.040f, 0f, -.016f)), white) } }
        s.basket?.let { b -> val y = P3(0f, -.024f, 0f); r.model(Models.of("basket"), Turn.at(b.at), light); r.model(Models.of("pulley"), Turn.at(b.pulley), light); r.plain(b.at + P3(0f, .052f, 0f), b.pulley + y + P3(-.010f, 0f, 0f)); r.plain(b.pulley + y + P3(.010f, 0f, 0f), b.handle); r.ball(b.handle, if (b.held) .010f else .0085f, Ink.pack(Ink.WOOD)) }
        s.palm?.let { p -> if (p.wooden) r.model(Models.of("hand_wood"), Turn.at(p.at) * Turn.yaw(atan2(s.eye.at.x - p.at.x, s.eye.at.z - p.at.z)), light) else { r.ring(p.at + P3(0f, .001f, 0f), .040f, .0025f, snow, flat, p.steady < .5f); r.ring(p.at + P3(0f, .001f, 0f), .0425f, .0012f, ink, flat, p.steady < .5f) } }
        val v = s.flesh; val n = Batch.STRIDE
        for (q in 0 until v.size / (4 * n)) {
            val o = q * 4 * n; val b = v[o + 3].toRawBits(); val rgb = Ink.pack((b and 255) / 255f, (b shr 8 and 255) / 255f, (b shr 16 and 255) / 255f)
            r.tri(v[o], v[o + 1], v[o + 2], v[o + n], v[o + n + 1], v[o + n + 2], v[o + 2 * n], v[o + 2 * n + 1], v[o + 2 * n + 2], rgb); r.tri(v[o], v[o + 1], v[o + 2], v[o + 2 * n], v[o + 2 * n + 1], v[o + 2 * n + 2], v[o + 3 * n], v[o + 3 * n + 1], v[o + 3 * n + 2], rgb)
        }
        if (wind > 0f) for (i in 0 until 26) { val k = (s.t * (if (s.gust == GustStage.Blow) 1.6f else .5f) + i * .37f) % 1.4f - .7f; val p = FOOT + P3(k * -s.side, .08f + (i * .618f % 1f) * .62f, .22f + .1f * (i % 3)); r.tube(p, p + P3(if (s.gust == GustStage.Blow) .06f else .02f, 0f, 0f), .0012f, snow) }
        if (hands) for (h in 0..1) if (s.open[h]) r.flatHand(s.hands[h], h == 1, eye.at) else r.mitt(s.hands[h], s.closed[h], h == 1, eye.at)
    }
    private companion object { val FINDS = mapOf("mitten" to "mitten", "campfire" to "campfire_cold", "rope end" to "rope_cut", "lantern" to "lantern_lit", "ski" to "ski_broken") }
}
