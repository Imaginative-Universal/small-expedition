package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

/** What a piece is: the snow or cloud round the foot, the rock (Left and Right are no longer told apart), a ledge's snow, trees. */
internal enum class Part { Foot, Left, Right, Main, Ledge, Pines }

/**
 * Some facets of a [RockMesh], no more than [Cutter.MOST], that are one static mesh with its corners told from [pivot].
 * [key]: the ledge's, for [Part.Ledge]; [order]: which comes when among its like; [host]: the part of the rock it is or
 * stands on. [layer]: a level slice of the rock; [ground]: it lies round the foot and does not rise. [lo], [hi]: its heights.
 */
internal class Piece(val part: Part, val pivot: P3, val facets: IntArray, val key: String = "", val order: Int = 0, val host: Part = part, val layer: Boolean = false, val ground: Boolean = false, /** Snow over the real edge of what the mountain stands on: it does not spread, it comes down. */ val hang: Boolean = false, val lo: Float = 0f, val hi: Float = 1f) {
    /** How high the whole mountain is. */
    var top = 0.8f
    fun moved(m: RockMesh, to: IntArray) = Piece(part, pivot, to, key, order, host, layer, ground, hang, Cutter.low(m, to), Cutter.high(m, to))
}

/** Deals out the facets of a mountain, all in the mountain's own frame. Heavy enough for a thread of its own; knows no SDK. */
internal object Cutter {
    /** Facets a mesh. Each is made once and never sent again; on the emulator every one costs the main thread 20 to 35 ms, big or small, so few and big ones. */
    const val MOST = 1400
    /** How high the foot reaches; the rest of the rock grows from there. */
    const val FOOT = 0.05f
    /** How thick a layer of rock is. */
    const val THICK = 0.05f
    /** How far under a ledge's top the bare rim of rock round it reaches, metres. */
    const val RIM = 0.0035f

    /** [over]: the facets of the body of snow over the edge ([com.jamesashley.expedition.terrain.Standing]); its icicles go with it. */
    fun cut(m: RockMesh, level: Level, over: IntRange = IntRange.EMPTY): List<Piece> {
        val of = IntArray(m.count) { -1 }; val out = ArrayList<Piece>()
        fun x(f: Int) = (m.pos[f * 9] + m.pos[f * 9 + 3] + m.pos[f * 9 + 6]) / 3
        fun y(f: Int) = (m.pos[f * 9 + 1] + m.pos[f * 9 + 4] + m.pos[f * 9 + 7]) / 3
        fun z(f: Int) = (m.pos[f * 9 + 2] + m.pos[f * 9 + 5] + m.pos[f * 9 + 8]) / 3

        // Each ledge's snow, lip and shadow line; under them the rock is whole.
        for ((i, l) in level.ledges.withIndex()) {
            val o = l.out.unit(); val wide = if (i == 0) 0.095f else 0.082f; val back = if (i == 0) -0.092f else -0.076f
            for (f in 0 until m.count) {
                if (of[f] >= 0) continue
                val h = y(f) - l.at.y; if (h > 0.014f || h < -0.0165f) continue
                // One that reaches far up or down is the rock's, wherever its middle is.
                if ((0..2).any { abs(m.pos[f * 9 + it * 3 + 1] - l.at.y) >= 0.03f }) continue
                val dx = x(f) - l.at.x; val dz = z(f) - l.at.z; val u = abs(dx * o.z - dz * o.x); val v = dx * o.x + dz * o.z
                if (u > wide || v < back || v > 0.064f) continue
                val white = m.paint[f].toInt().let { it == RockMesh.SNOW || it == RockMesh.ICE }
                val flat = m.normal[f * 3 + 1] > 0.98f && abs(h) < 0.001f; val lip = h < 0.001f && h > -0.012f && abs(m.normal[f * 3 + 1]) < 0.35f
                // The bare rim of rock round a ledge's top and its underside go with their ledge: left in the rock it stayed on the ground as an empty outline when the mountain sank.
                if (white && (flat || lip) || m.paint[f].toInt() == RockMesh.STONE && (flat || high(m, f) - l.at.y in -RIM..0.001f) || m.paint[f].toInt() == RockMesh.STONE && m.band[f].toInt() == Tones.DEEP && h < -0.003f && m.shade[f * 3] == 1f) of[f] = i
            }
        }
        val main = level.peaks.maxByOrNull { it.tip.y }; val mx = main?.tip?.x ?: 0f; val half = (main?.radius ?: 0.3f) * 0.5f
        fun part(x: Float, y: Float) = if (y < FOOT) Part.Foot else if (x < mx - half) Part.Left else if (x > mx + half) Part.Right else Part.Main
        val low = level.ledges.sortedBy { it.at.y }.map { it.key }
        for ((i, l) in level.ledges.withIndex()) {
            val all = (0 until m.count).filter { of[it] == i }; if (all.isNotEmpty()) out += Piece(Part.Ledge, l.at, all.toIntArray(), l.key, low.indexOf(l.key), part(l.at.x, l.at.y))
        }

        // Pines: each starts with its trunk; its cones follow it in the mesh and stand over it.
        val trunks = ArrayList<P3>(); val tree = IntArray(m.count) { -1 }; var on = false
        for (f in 0 until m.count) {
            val p = m.paint[f].toInt()
            if (p == RockMesh.WOOD) {
                if (!on || hypot(x(f) - trunks.last().x, z(f) - trunks.last().z) > 0.008f) trunks += P3(x(f), minOf(m.pos[f * 9 + 1], m.pos[f * 9 + 4], m.pos[f * 9 + 7]), z(f))
                on = true
            } else if (on && !(p == RockMesh.PINE || p == RockMesh.SNOW && hypot(x(f) - trunks.last().x, z(f) - trunks.last().z) < 0.022f && y(f) > trunks.last().y)) on = false
            if (on) tree[f] = trunks.size - 1
        }
        val grove = IntArray(trunks.size) { -1 }; var groves = 0
        for (i in trunks.indices) if (grove[i] < 0) { for (j in i until trunks.size) if (grove[j] < 0 && hypot(trunks[i].x - trunks[j].x, trunks[i].z - trunks[j].z) < 0.10f) grove[j] = groves; groves++ }
        for (g in 0 until groves) {
            val all = (0 until m.count).filter { tree[it] >= 0 && grove[tree[it]] == g && of[it] < 0 }; for (f in all) of[f] = PINES
            val at = trunks[grove.indexOf(g)]; for (c in all.chunked(MOST)) out += Piece(Part.Pines, at, c.toIntArray(), order = g, host = part(at.x, at.y))
        }

        // The snow or the cloud round the foot stays on the ground; the rest is rock, in layers.
        val ground = BooleanArray(m.count); val zero = P3(0f, 0f, 0f)
        if (!over.isEmpty()) {
            val hang = (0 until m.count).filter { of[it] < 0 && (it in over || low(m, intArrayOf(it)) < -0.004f) }; for (f in hang) of[f] = HANG
            for ((n, c) in hang.chunked(MOST).withIndex()) out += Piece(Part.Foot, zero, c.toIntArray(), order = 90 + n, ground = true, hang = true)
        }
        var last = m.count - 1; while (last >= m.rock && of[last] < 0 && m.paint[last].toInt() == RockMesh.SNOW && high(m, last) < 0.09f) ground[last--] = true
        for (f in 0 until m.rock) if (of[f] < 0 && m.paint[f].toInt() == RockMesh.SNOW && high(m, f) < 0.032f && m.normal[f * 3 + 1] > 0.25f) ground[f] = true
        for ((n, c) in (0 until m.count).filter { ground[it] }.chunked(MOST).withIndex()) out += Piece(Part.Foot, zero, c.toIntArray(), order = n, ground = true)
        val kept = out.map { it.moved(m, it.facets) }
        return topped(kept + beds(m, (0 until m.count).filter { of[it] < 0 && !ground[it] }) { f -> layer(y(f)) })
    }
    /** Which layer a height is in; what is under the ground belongs to the lowest. */
    /** By the very heights the saw cuts at: a flat facet on such a height must not be rounded out of its layer. */
    fun layer(y: Float): Int { var l = kotlin.math.floor(y / THICK).toInt(); if (y < l * THICK) l-- else if (y >= (l + 1) * THICK) l++; return l.coerceAtLeast(0) }
    /** The [rock] facets as pieces, a layer or part of one each, by [bed]: the layer a facet is in. */
    fun beds(m: RockMesh, rock: List<Int>, bed: (Int) -> Int): List<Piece> {
        val out = ArrayList<Piece>(); val by = rock.groupBy(bed)
        for (l in by.keys.sortedDescending()) for (c in by.getValue(l).sortedBy { m.pos[it * 9] }.chunked(MOST)) { val f = c.toIntArray(); out += Piece(if ((l + 1) * THICK <= FOOT + 1e-4f) Part.Foot else Part.Main, P3(0f, 0f, 0f), f, order = l, layer = true, lo = low(m, f), hi = high(m, f)) }
        return out
    }
    fun topped(all: List<Piece>): List<Piece> { val t = all.maxOf { it.hi }; for (p in all) p.top = t; return all }
    private fun high(m: RockMesh, f: Int) = max(m.pos[f * 9 + 1], max(m.pos[f * 9 + 4], m.pos[f * 9 + 7]))
    fun high(m: RockMesh, all: IntArray): Float { var h = -9f; for (f in all) h = max(h, high(m, f)); return h }
    fun low(m: RockMesh, all: IntArray): Float { var h = 9f; for (f in all) for (k in 0..2) h = kotlin.math.min(h, m.pos[f * 9 + 1 + k * 3]); return h }
    private const val PINES = 1000; private const val HANG = 1001

    /**
     * The edge of a ledge's top as pairs of x and z from its middle, in order round it, so that its lip can be drawn again
     * in yellow; taken from the facets of its own [piece]. An oval where none are found.
     */
    fun rim(m: RockMesh, piece: Piece): FloatArray {
        val c = piece.pivot; val all = ArrayList<FloatArray>()
        for (f in piece.facets) {
            if (m.normal[f * 3 + 1] < 0.98f || m.band[f].toInt() != Tones.LIGHT) continue
            // The top is a fan round its middle; flat snow behind the ledge is not.
            if ((0..2).none { hypot(m.pos[f * 9 + it * 3] - c.x, m.pos[f * 9 + it * 3 + 2] - c.z) < 0.001f }) continue
            for (k in 0..2) {
                val x = m.pos[f * 9 + k * 3] - c.x; val y = m.pos[f * 9 + k * 3 + 1] - c.y; val z = m.pos[f * 9 + k * 3 + 2] - c.z
                if (abs(y) < 0.0006f && hypot(x, z) > 0.025f && all.none { hypot(it[0] - x, it[1] - z) < 0.002f }) all += floatArrayOf(x, z)
            }
        }
        if (all.size < 6) return FloatArray(28) { i -> val a = i / 2 * (2 * Math.PI / 14); (if (i % 2 == 0) kotlin.math.cos(a) * 0.068 else kotlin.math.sin(a) * 0.046).toFloat() }
        all.sortBy { atan2(it[1], it[0]) }
        return FloatArray(all.size * 2) { all[it / 2][it % 2] }
    }
}

/** What each paint becomes in each band under a sky in one of the expeditions ([Looks]): [rgb] at (paint * 4 + band) * 3, linear. */
internal class Tint {
    val rgb = FloatArray(Paint.values().size * 12)
    fun set(from: Sky, level: Int = 0): Tint {
        for (p in PAINTS) for (b in 0..3) for (c in 0..2) {
            val own = when (c) { 0 -> p.r; 1 -> p.g; else -> p.b }; rgb[(p.ordinal * 4 + b) * 3 + c] = own * Looks.of(level, from, p.ordinal, b, c)
        }
        return this
    }
    /** The lantern's light where the eyes rest: noon's tones, warmer, and the rock in amber (art bible, section 3). Rock and ice have colours of their own: their blue, warmed, turns olive. */
    fun lamp(): Tint = warm(LAMP_ROCK, LAMP_ICE, 1f)
    /** The step round that: ochre, plainly darker, plainly not night. */
    fun ember(): Tint = warm(EMBER_ROCK, EMBER_ICE, 0.46f)
    private fun warm(rock: IntArray, ice: IntArray, k: Float): Tint {
        set(Sky.Noon); for (i in rgb.indices) rgb[i] *= if (k == 1f) when (i % 3) { 0 -> 1.10f; 1 -> 0.86f; else -> 0.50f } else k * when (i % 3) { 0 -> 1.10f; 1 -> 0.74f; else -> 0.33f }
        for ((p, c) in listOf(Paint.STONE to rock, Paint.ICE to ice)) for (i in 0..11) rgb[p.ordinal * 12 + i] = ((c[i / 3] shr (16 - 8 * (i % 3)) and 255) / 255f).pow(2.2f)
        return this
    }

    companion object {
        private val PAINTS = Paint.values()
        /** Light, middle, shade and deep, sRGB. */
        private val LAMP_ROCK = intArrayOf(0xE3A84A, 0xC98A35, 0xA86C2C, 0x855026); private val LAMP_ICE = intArrayOf(0xF6E6C2, 0xDDC59A, 0xB89A78, 0x8A7460)
        private val EMBER_ROCK = intArrayOf(0x8A5F2B, 0x6F4A25, 0x5C3C24, 0x4A3126); private val EMBER_ICE = intArrayOf(0xB9A684, 0x9C8768, 0x7C6952, 0x5D4F45)
        /** The one tint of figures, tent and props within the lantern's pool. */
        val GLOW = floatArrayOf(1f, 0.92f, 0.70f)
        /** The one tint of figures, tent and props under a sky. */
        fun props(sky: Sky): FloatArray = when (sky) {
            Sky.Dawn -> floatArrayOf(1f, 0.94f, 0.92f); Sky.Noon -> floatArrayOf(1f, 1f, 1f); Sky.Dusk -> floatArrayOf(1f, 0.90f, 0.84f)
            Sky.Night -> floatArrayOf(0.50f, 0.58f, 0.80f); Sky.Storm -> floatArrayOf(0.88f, 0.92f, 0.95f)
        }
        /** How much of a vertex's openness to the sky shows: a little, or the bands would no longer be flat. */
        fun open(shade: Float) = 0.82f + 0.18f * shade
    }
}

/**
 * How the mountain comes and goes. It is never squashed: finished, it moves up out of the snow round its foot, and only what is over the
 * ground shows; when it leaves it sinks the same way. Out of a wall it is pushed layer by layer, the lowest first.
 */
internal object Rise {
    const val LONG = 3f
    /** Bigger than whole for a moment, then settled. */
    fun pop(k: Float, over: Float = 0.06f): Float = when { k <= 0f -> 0f; k >= 1f -> 1f; k < 0.78f -> smooth(k / 0.78f) * (1f + over); else -> 1f + over * (1f - smooth((k - 0.78f) / 0.22f)) }
    private fun span(t: Float, from: Float, long: Float, over: Float = 0.06f) = pop((t - from) / long, over)
    /** The snow round the foot lies there first: it spreads from the camp outward. */
    fun ground(t: Float) = span(t, 0f, 0.70f, 0.02f)
    /** How far under its place a mountain [top] high still is, metres, 0 or less. */
    fun drop(t: Float, top: Float): Float { val u = ((t - 0.30f) / 1.85f).coerceIn(0f, 1f); return -(top + 0.01f) * (1f - u) * (1f - u) }
    /** At a wall: how high the rock has come out of it by [t], metres; over that there is nothing yet. */
    fun line(t: Float, top: Float) = lineAt(smooth((t - 0.15f) / 2.0f), top)
    fun lineAt(k: Float, top: Float) = -0.02f + (top + EDGE + 0.04f) * k
    /** How much of a layer [lo] high stands out of the wall under that [line]: none of it is ever a flat picture on the wall. */
    fun out(line: Float, lo: Float): Float { val q = smooth((line - lo.coerceAtLeast(0f)) / EDGE); return if (q < 0.15f) 0f else q }
    const val EDGE = 0.10f
    /** Where [p] stands at [t] and how big it is: x, y and z in the mountain's frame, its width and its height. */
    fun at(p: Piece, t: Float, to: FloatArray) = sit(p, drop(t, p.top), ground(t), to, hang(t, 1f))
    /**
     * How far the snow over a table's edge has come down. The foot's snow spreads up to the edge first, then this runs down over
     * it; when all goes ([away] 1 there .. 0 gone) it is drawn up again before the foot's snow leaves the edge, so that no strip of it is ever left hanging alone.
     */
    fun hang(t: Float, away: Float): Float = smooth((t - 0.70f) / 0.40f) * smooth((away - 0.30f) / 0.65f)
    /** The same when the mountain is [drop] from its place and its ground [wide] wide. What would be under the ground is pressed flat onto it, never drawn below. */
    fun sit(p: Piece, drop: Float, wide: Float, to: FloatArray, hang: Float = wide) {
        to[0] = p.pivot.x; to[1] = p.pivot.y; to[2] = p.pivot.z; to[3] = 1f; to[4] = 1f
        if (p.ground) { to[3] = if (p.hang) (if (hang > 0f) 1f else 0f) else wide; to[4] = if (p.hang) hang else wide; return }
        if (drop >= 0f) return
        val floor = kotlin.math.min(p.lo, 0f); val high = p.hi + drop; if (high <= floor + 1e-4f) { to[3] = 0f; to[4] = 0f; return }
        val low = max(p.lo + drop, floor); val k = if (p.hi - p.lo < 1e-5f) 1f else (high - low) / (p.hi - p.lo); to[4] = k; to[1] = low - (p.lo - p.pivot.y) * k
    }
    /** Everything that stands on a ledge, and the first pennant: only once the rock stands. */
    fun things(t: Float) = span(t, 2.20f, 0.30f, 0.10f)
    fun flag(t: Float) = span(t, 2.45f, 0.45f, 0.08f)
    fun party(t: Float) = smooth((t - 2.55f) / 0.35f)
}
