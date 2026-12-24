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

/** The pieces the mountain rises in (art bible, section 7), each growing from its own pivot. */
internal enum class Part { Foot, Left, Right, Main, Ledge, Pines }

/**
 * Some facets of a [RockMesh], no more than [Cutter.MOST], that are one static mesh and grow together from [pivot].
 * [key]: the ledge's, for [Part.Ledge]; [order]: which comes when among its like; [host]: the part of the rock it is or
 * stands on.
 */
internal class Piece(val part: Part, val pivot: P3, val facets: IntArray, val key: String = "", val order: Int = 0, val host: Part = part)

/** Deals out the facets of a mountain, all in the mountain's own frame. Heavy enough for a thread of its own; knows no SDK. */
internal object Cutter {
    /** Facets a mesh: 700 x 176 bytes is 120 KB, what a change of sky uploads in one frame. */
    const val MOST = 700
    /** How high the foot reaches; the rest of the rock grows from there. */
    const val FOOT = 0.05f

    fun cut(m: RockMesh, level: Level): List<Piece> {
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
                if (white && (flat || lip) || m.paint[f].toInt() == RockMesh.STONE && m.band[f].toInt() == Tones.DEEP && h < -0.003f && m.shade[f * 3] == 1f) of[f] = i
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

        // The rest is rock: what is low is the foot, the main peak's own is the main piece, the rest goes left and right of it.
        val rock = Array(4) { ArrayList<Int>() }
        for (f in 0 until m.count) if (of[f] < 0) rock[part(x(f), y(f)).ordinal] += f
        val foot = P3(0f, 0f, 0f); val over = foot
        // In layers from the top down, so that the line between two skies ([Front]) crosses few of them at a time.
        for (k in 0..3) for ((n, c) in rock[k].sortedByDescending { y(it) }.chunked(MOST).withIndex()) out += Piece(Part.entries[k], if (k == 0) foot else over, c.toIntArray(), order = n)
        return out
    }
    private const val PINES = 1000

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

/** What each paint becomes in each band under a sky, or on the way from one sky to another: [rgb] at (paint * 4 + band) * 3, linear. */
internal class Tint {
    val rgb = FloatArray(Paint.values().size * 12)
    fun set(from: Sky, to: Sky = from, k: Float = 0f): Tint {
        for (p in PAINTS) for (b in 0..3) for (c in 0..2) {
            val own = when (c) { 0 -> p.r; 1 -> p.g; else -> p.b }; val a = Tones.of(from, p.ordinal, b, c)
            rgb[(p.ordinal * 4 + b) * 3 + c] = own * (a + (Tones.of(to, p.ordinal, b, c) - a) * k)
        }
        return this
    }
    /** The lantern's pool: noon's tones, warmer (art bible, section 3). Rock and ice have colours of their own: their blue, warmed, turns olive. */
    fun lamp(): Tint {
        set(Sky.Noon); for (i in rgb.indices) rgb[i] *= when (i % 3) { 0 -> 1.10f; 1 -> 0.92f; else -> 0.62f }
        for ((p, c) in listOf(Paint.STONE to LAMP_ROCK, Paint.ICE to LAMP_ICE)) for (i in 0..11) rgb[p.ordinal * 12 + i] = ((c[i / 3] shr (16 - 8 * (i % 3)) and 255) / 255f).pow(2.2f)
        return this
    }

    companion object {
        private val PAINTS = Paint.values()
        /** Light, middle, shade and deep, sRGB. */
        private val LAMP_ROCK = intArrayOf(0xC79468, 0x99694C, 0x68463C, 0x412E33); private val LAMP_ICE = intArrayOf(0xF4E6CC, 0xD3BFA9, 0x9A8684, 0x5F5661)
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

/** When each part of the mountain comes, seconds after the tent touched down (art bible, section 7). All sizes 0..1, past 1 by 6 %. */
internal object Rise {
    const val LONG = 3f
    /** Bigger than whole for a moment, then settled. */
    fun pop(k: Float, over: Float = 0.06f): Float = when { k <= 0f -> 0f; k >= 1f -> 1f; k < 0.78f -> smooth(k / 0.78f) * (1f + over); else -> 1f + over * (1f - smooth((k - 0.78f) / 0.22f)) }
    private fun span(t: Float, from: Float, long: Float, over: Float = 0.06f) = pop((t - from) / long, over)
    /** The camp's snow is under the tent from the first; the others pop out one after another. */
    fun ledgeAt(p: Piece) = if (p.key == "camp") 0.15f else 1.60f + 0.08f * p.order.coerceAtMost(8)
    fun of(p: Piece, t: Float): Float = when (p.part) {
        Part.Foot, Part.Left, Part.Right, Part.Main -> rock(p.part, t)
        Part.Ledge -> span(t, ledgeAt(p), 0.20f, 0.10f)
        Part.Pines -> span(t, 2.00f + 0.09f * p.order.coerceAtMost(6), 0.24f, 0.10f)
    }
    /** How high a part of the rock stands. The foot's is also how wide all of it is: so no two parts ever gape beside each other. */
    private fun rock(p: Part, t: Float): Float = when (p) {
        Part.Left -> max(low(t), span(t, 0.40f, 0.95f, 0.10f))
        Part.Right -> max(low(t), span(t, 0.60f, 1.00f, 0.10f))
        Part.Main -> max(low(t), span(t, 1.00f, 1.10f, 0.10f))
        else -> span(t, 0.15f, 0.55f, 0.03f)
    }
    /** Before their turn the summits lie as a low rough lid on the foot, so that nobody looks into it. */
    private fun low(t: Float) = 0.05f * rock(Part.Foot, t)
    /**
     * Where [p] stands at [t] and how big it is: x, y and z in the mountain's frame, its width and its height. The foot
     * spreads over the ground, then the summits shoot up out of it one after another, each from the foot's top; what stands on them rides along.
     */
    fun at(p: Piece, t: Float, to: FloatArray) {
        val wide = rock(Part.Foot, t); val y = p.pivot.y; val own = of(p, t)
        to[0] = p.pivot.x * wide; to[2] = p.pivot.z * wide
        to[1] = if (y <= Cutter.FOOT) y * wide else Cutter.FOOT * wide + (y - Cutter.FOOT) * rock(p.host, t)
        // All rock grows from one pivot, or the corners that two pieces share would round apart and show pinholes; the summits still from the foot's top.
        if (p.part <= Part.Main) to[1] = if (p.part == Part.Foot) 0f else Cutter.FOOT * (wide - own)
        to[3] = if (p.part <= Part.Main) wide else own; to[4] = own
    }
    /** Everything that stands on a ledge, and the first pennant. */
    fun things(t: Float) = span(t, 2.30f, 0.30f, 0.10f)
    fun flag(t: Float) = span(t, 2.60f, 0.40f, 0.08f)
    fun party(t: Float) = smooth((t - 2.55f) / 0.35f)
}
