package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Spot
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Surfaces
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Flat facets, metres, in the mountain's frame. Facet f has its corners at [pos] 9f.., its outward normal at [normal] 3f..,
 * its paint (a place in view.Paint) in [paint], its band of light in [band] ([Tones]) and at each corner a [shade] 0..1 that
 * says how open the place is to the sky (1 free, less in corners): multiply by it or leave it out.
 */
class RockMesh(val pos: FloatArray, val normal: FloatArray, val paint: ByteArray, val band: ByteArray, val shade: FloatArray) {
    val count get() = paint.size
    companion object { const val PINE = 4; const val STONE = 7; const val SNOW = 8; const val ICE = 12; const val WOOD = 14 }
}

/**
 * The mountain of one [level], in the mountain's frame. Heavy to make (most of a second): once per level, off the main
 * thread. After that it never changes, and any thread may ask it anything.
 */
class Massif(val level: Level) {
    private val born = System.nanoTime()
    private val hits = ThreadLocal.withInitial { Near.Hit() }
    private val shape: Shape
    internal val skin: Skin
    private val near: Near
    private val lips: List<Shelf>
    /** Samples changed and loose pieces dropped while making it. */
    internal val mended: Int; internal val dropped: Int; internal val log = StringBuilder()
    /** The rock with its ledges, foot, pines and icicles. */
    val mesh: RockMesh
    /** Facets of [mesh] before this are solid rock and ledges; the rest is trimming that [depth] does not know. */
    val solid: Int
    /** The same mountain with its foot in a bank of cloud, for Base.Cloud: drawn instead of [mesh]. Made when first asked for (some 0.1 s). */
    val cloud: RockMesh by lazy { Trim(this, shape).cloud() }

    init {
        var c = born; fun lap(s: String) { val n = System.nanoTime(); log.append("$s ${(n - c) / 1000000} ms; "); c = n }
        // A ledge whose arm was cut through somewhere gets another, then a column of its own, and if ropes cut that too, what arms are left.
        val ban = HashSet<String>(); var sh = Shape(level); var sk = Skinner(sh); var loose = sk.hanging(); var n = 0
        while (loose.isNotEmpty() && n++ < 8) { for (k in loose) { ban += sh.picks[k]!!; if (n == 3) ban += "$k column" else ban -= "$k column" }; sh = Shape(level, ban); sk = Skinner(sh); loose = sk.hanging() }
        shape = sh; lap("shape, $n again")
        val fine = sk.skin(); mended = sk.mended; dropped = sk.dropped; lap("skin ${fine.tris}")
        skin = Thin(fine) { x, y, z -> shape.shelves.any { abs(y - it.c.y - Shape.TOP) < 0.002f && it.c.to(P3(x, y, z)) < 0.12f } }.to(ROCK); lap("thin ${skin.tris}")
        near = Near(skin); lap("near")
        lips = shape.shelves
        val t = Trim(this, shape); mesh = t.mesh(); solid = t.solid; lap("trim ${mesh.count}")
    }

    /**
     * The bands of light of [mesh] (or of [cloud], if [sunk]) under another [sky], facet for facet: for a level whose light changes.
     * Everything else of the mesh stays. As slow as painting it (some 0.1 s): once per sky, off the main thread.
     */
    fun bands(sky: Sky, sunk: Boolean = false): ByteArray =
        if (sky == level.sky) (if (sunk) cloud else mesh).band else Trim(this, shape, sky).let { if (sunk) it.cloud() else it.mesh() }.band

    /** Metres to the rock, negative inside. */
    fun depth(p: P3): Float = depth(p.x, p.y, p.z)
    /** The same without a P3 to make. */
    fun depth(x: Float, y: Float, z: Float): Float {
        var d = near.ask(x, y, z, hits.get()!!)
        for (b in lips) { val v = b.slab(x, y, z); if (v < d) d = v }
        return d
    }

    /** Metres to the bare rock, the ledges' slabs left out. */
    internal fun ground(p: P3) = near.ask(p.x, p.y, p.z, hits.get()!!)
    internal fun parts(p: P3): String { val h = Near.Hit(); near.ask(p.x, p.y, p.z, h); return "rock ${h.d} facet ${h.f} at ${h.x} ${h.y} ${h.z}, slabs ${lips.map { it.slab(p.x, p.y, p.z) }.min()}" }
    /** The place on the rock nearest to [p], no further than [r]. */
    fun nearest(p: P3, r: Float): Spot? {
        val h = hits.get()!!; val d0 = near.ask(p.x, p.y, p.z, h); var at = P3(h.x, h.y, h.z); var n = P3(h.nx, h.ny, h.nz)
        var d = if (lips.any { it.slab(at.x, at.y, at.z) < -0.001f }) 9f else abs(d0)
        for (b in lips) {
            val v = b.slab(p.x, p.y, p.z); if (abs(v) >= d) continue
            // Down the slope of its distance to its face.
            var q = p; var m = P3.UP; val e = 0.0006f
            repeat(4) { val w = b.slab(q.x, q.y, q.z); if (it == 0 || abs(w) > 2e-5f) { m = P3(b.slab(q.x + e, q.y, q.z) - b.slab(q.x - e, q.y, q.z), b.slab(q.x, q.y + e, q.z) - b.slab(q.x, q.y - e, q.z), b.slab(q.x, q.y, q.z + e) - b.slab(q.x, q.y, q.z - e)).unit(); q = q - m * w } }
            // A face of the slab that is buried in the rock is no place at all.
            if (near.ask(q.x, q.y, q.z, h) < -0.001f) continue
            d = abs(v); at = q; n = m
        }
        // Where slab and rock overlap: the ledge's top is what is seen.
        repeat(3) {
            for (b in lips) if (b.slab(at.x, at.y, at.z) < -0.001f) { at = P3(at.x, b.c.y, at.z); n = P3.UP }
            if (near.ask(at.x, at.y, at.z, h) < -0.001f) { at = P3(h.x, h.y, h.z); n = P3(h.nx, h.ny, h.nz) }
        }
        if (depth(at.x, at.y, at.z) < -0.001f) { val b = lips.minByOrNull { it.c.to(at) }!!; at = b.world(b.u(p).coerceIn(-0.05f, 0.05f), b.v(p).coerceIn(-0.035f, 0.035f), 0f); n = P3.UP }
        return if (at.to(p) <= r) Spot(at, n, room = false) else null
    }

    /** The first rock along the unit line [look] from [eye], no further than [max]. */
    fun along(eye: P3, look: P3, max: Float): Spot? {
        var t = 0f; var i = 0
        while (t <= max && i++ < 160) {
            val d = depth(eye.x + look.x * t, eye.y + look.y * t, eye.z + look.z * t)
            if (d < 0.0008f) return nearest(eye + look * t, 0.05f)
            t += max(d * 0.98f, 0.0008f)
        }
        return null
    }

    /** Up to [n] places on the rock within [r] of [p], nearest first, at least 4 cm apart. */
    internal fun several(p: P3, r: Float, n: Int): List<Spot> {
        val v = skin.v; val t = skin.t; val all = ArrayList<Pair<Float, Int>>()
        for (f in 0 until skin.tris) { val m = middle(v, t, f); val d = m.to(p); if (d <= r) all += d to f }
        all.sortBy { it.first }
        val out = ArrayList<Spot>(); nearest(p, r)?.let { out += it }
        for ((_, f) in all) { if (out.size >= n) break; val m = middle(v, t, f); if (out.none { it.at.to(m) < 0.04f }) out += Spot(m, P3(near.fn[f * 3], near.fn[f * 3 + 1], near.fn[f * 3 + 2]), room = false) }
        return out.take(n)
    }
    private fun middle(v: FloatArray, t: IntArray, f: Int): P3 { val a = t[f * 3] * 3; val b = t[f * 3 + 1] * 3; val c = t[f * 3 + 2] * 3; return P3((v[a] + v[b] + v[c]) / 3, (v[a + 1] + v[b + 1] + v[c + 1]) / 3, (v[a + 2] + v[b + 2] + v[c + 2]) / 3) }

    /** This rock standing at [stand], together with the [room], in the root's frame. Spot.room tells which answered. */
    fun placed(stand: Stand, room: Surfaces): Surfaces = Placed(this, stand, room)

    private class Placed(private val m: Massif, stand: Stand, private val room: Surfaces) : Surfaces {
        private val f = stand.foot; private val c = cos(stand.yaw); private val s = sin(stand.yaw)
        private fun home(p: P3): P3 { val x = p.x - f.x; val z = p.z - f.z; return P3(c * x - s * z, p.y - f.y, s * x + c * z) }
        private fun turn(p: P3) = P3(c * p.x + s * p.z, p.y, -s * p.x + c * p.z)
        private fun unturn(p: P3) = P3(c * p.x - s * p.z, p.y, s * p.x + c * p.z)
        private fun out(q: Spot) = Spot(turn(q.at) + f, turn(q.normal), room = false)
        override val source get() = "rock and " + room.source
        override fun near(p: P3, r: Float): Spot? { val a = m.nearest(home(p), r)?.let(::out); val b = room.near(p, r); return if (a == null) b else if (b == null || a.at.to(p) <= b.at.to(p)) a else b }
        override fun several(p: P3, r: Float, n: Int): List<Spot> = (m.several(home(p), r, n).map(::out) + room.several(p, r, n)).sortedBy { it.at.to(p) }.take(n)
        override fun along(eye: P3, look: P3, max: Float): Spot? { val a = m.along(home(eye), unturn(look), max)?.let(::out); val b = room.along(eye, look, max); return if (a == null) b else if (b == null || a.at.to(eye) <= b.at.to(eye)) a else b }
        override fun depth(p: P3): Float { val x = p.x - f.x; val z = p.z - f.z; return m.depth(c * x - s * z, p.y - f.y, s * x + c * z) }
    }

    internal companion object { /** Facets of the bare rock; ledges and trimming come on top. */ const val ROCK = 5200 }
}
