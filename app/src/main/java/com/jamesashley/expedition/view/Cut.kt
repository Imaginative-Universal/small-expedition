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

/** The pieces the mountain rises in (art bible, section 7), each growing from its own pivot. */
internal enum class Part { Foot, Left, Right, Main, Ledge, Pines }

/**
 * Some facets of a [RockMesh], no more than [Cutter.MOST], that are one static mesh and grow together from [pivot].
 * [key]: the ledge's, for [Part.Ledge]; [order]: which comes when among its like.
 */
internal class Piece(val part: Part, val pivot: P3, val facets: IntArray, val key: String = "", val order: Int = 0)

/** Deals out the facets of a mountain, all in the mountain's own frame. Heavy enough for a thread of its own; knows no SDK. */
internal object Cutter {
    /** Facets a mesh: 700 x 176 bytes is 120 KB, what a change of sky uploads in one frame. */
    const val MOST = 700
    private const val FOOT = 0.05f

    fun cut(m: RockMesh, level: Level): List<Piece> {
        val of = IntArray(m.count) { -1 }; val out = ArrayList<Piece>()
        fun x(f: Int) = (m.pos[f * 9] + m.pos[f * 9 + 3] + m.pos[f * 9 + 6]) / 3
        fun y(f: Int) = (m.pos[f * 9 + 1] + m.pos[f * 9 + 4] + m.pos[f * 9 + 7]) / 3
        fun z(f: Int) = (m.pos[f * 9 + 2] + m.pos[f * 9 + 5] + m.pos[f * 9 + 8]) / 3

        // Each ledge's snow, lip and shadow line; under them the rock is whole.
        for ((i, l) in level.ledges.withIndex()) {
            val o = l.out.unit(); val wide = if (i == 0) 0.095f else 0.082f; val back = if (i == 0) -0.092f else -0.070f
            for (f in 0 until m.count) {
                if (of[f] >= 0) continue
                val h = y(f) - l.at.y; if (h > 0.014f || h < -0.0165f) continue
                val dx = x(f) - l.at.x; val dz = z(f) - l.at.z; val u = abs(dx * o.z - dz * o.x); val v = dx * o.x + dz * o.z
                if (u > wide || v < back || v > 0.064f) continue
                val white = m.paint[f].toInt().let { it == RockMesh.SNOW || it == RockMesh.ICE }
                val flat = m.normal[f * 3 + 1] > 0.98f && abs(h) < 0.001f; val lip = h < 0.001f && h > -0.012f && abs(m.normal[f * 3 + 1]) < 0.35f
                if (white && (flat || lip) || m.paint[f].toInt() == RockMesh.STONE && m.band[f].toInt() == Tones.DEEP && h < -0.003f && m.shade[f * 3] == 1f) of[f] = i
            }
        }
        val low = level.ledges.sortedBy { it.at.y }.map { it.key }
        for ((i, l) in level.ledges.withIndex()) {
            val all = (0 until m.count).filter { of[it] == i }; if (all.isNotEmpty()) out += Piece(Part.Ledge, l.at, all.toIntArray(), l.key, low.indexOf(l.key))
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
            for (c in all.chunked(MOST)) out += Piece(Part.Pines, trunks[grove.indexOf(g)], c.toIntArray(), order = g)
        }

        // The rest is rock: what is low is the foot, the main peak's own is the main piece, the rest goes left and right of it.
        val main = level.peaks.maxByOrNull { it.tip.y }; val mx = main?.tip?.x ?: 0f; val half = (main?.radius ?: 0.3f) * 0.5f
        val rock = arrayOf(ArrayList<Int>(), ArrayList(), ArrayList(), ArrayList())
        for (f in 0 until m.count) if (of[f] < 0) rock[if (y(f) < FOOT) 0 else if (x(f) < mx - half) 1 else if (x(f) > mx + half) 2 else 3] += f
        val at = arrayOf(P3(0f, 0f, 0f), P3(mx - half * 1.6f, 0f, 0f), P3(mx + half * 1.6f, 0f, 0f), P3(mx, 0f, main?.footZ ?: 0f)); val parts = arrayOf(Part.Foot, Part.Left, Part.Right, Part.Main)
        // From left to right, so that a new sky sweeps over the mountain and no mesh is seen as a patch.
        for (k in 0..3) for ((n, c) in rock[k].sortedBy { x(it) }.chunked(MOST).withIndex()) out += Piece(parts[k], at[k], c.toIntArray(), order = n)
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
    /** The lantern's pool: noon's tones, warmer (art bible, section 3). */
    fun lamp(): Tint { set(Sky.Noon); for (i in rgb.indices) rgb[i] *= when (i % 3) { 0 -> 1.10f; 1 -> 0.92f; else -> 0.62f }; return this }

    companion object {
        private val PAINTS = Paint.values()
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
    fun ledgeAt(order: Int) = 1.60f + 0.08f * order.coerceAtMost(8)
    fun of(p: Piece, t: Float): Float = when (p.part) {
        Part.Foot -> span(t, 0.15f, 0.55f, 0.03f)
        Part.Left -> span(t, 0.40f, 0.95f)
        Part.Right -> span(t, 0.55f, 1.05f)
        Part.Main -> span(t, 1.00f, 1.10f)
        Part.Ledge -> span(t, ledgeAt(p.order), 0.20f, 0.10f)
        Part.Pines -> span(t, 2.00f + 0.09f * p.order.coerceAtMost(6), 0.24f, 0.10f)
    }
    /** The folded roll, the half-raised and the standing tent. */
    fun roll(t: Float) = if (t < 2.05f) 1f else 0f
    fun half(t: Float) = if (t < 2.05f || t >= 2.35f) 0f else 0.75f + 0.25f * smooth((t - 2.05f) / 0.3f)
    fun tent(t: Float) = if (t < 2.35f) 0f else 0.85f + 0.15f * span(t, 2.35f, 0.35f, 0.5f)
    /** Everything that stands on a ledge, and the first pennant. */
    fun things(t: Float) = span(t, 2.30f, 0.30f, 0.10f)
    fun flag(t: Float) = span(t, 2.60f, 0.40f, 0.08f)
    fun party(t: Float) = smooth((t - 2.55f) / 0.35f)
}
