package com.jamesashley.expedition.sim

import kotlin.math.max

/**
 * What can still be done (full-game-rules.md, "No dead ends"): a graph over the ledges and pegs there are, with the ropes that hang as
 * free ways and the ropes that could be tied at their real length and slope. New pegs are not counted: a player may
 * find them, but the game does not lean on that.
 */
internal class Outlook(private val w: World, private val surfaces: Surfaces) {
    private val tu = w.tu
    /** A rope that could hang between two ledges. */
    class Hop(val length: Float, val climb: Boolean, val clear: Boolean)
    /** What is known of each pair, by both ids: open addressing, so that asking makes nothing. */
    private var keys = LongArray(256); private var kept = arrayOfNulls<Hop>(256); private var many = 0
    private fun place(k: Long): Int { var i = ((k * 31) xor (k shr 27)).toInt() and keys.size - 1; while (kept[i] != null && keys[i] != k) i = i + 1 and keys.size - 1; return i }
    private fun keep(k: Long, h: Hop): Hop {
        if (many * 2 >= keys.size) { val a = keys; val b = kept; keys = LongArray(a.size * 2); kept = arrayOfNulls(a.size * 2); for (i in a.indices) b[i]?.let { val j = place(a[i]); keys[j] = a[i]; kept[j] = it } }
        val i = place(k); keys[i] = k; kept[i] = h; many++; return h
    }
    private var ahead = 0
    /** Looks at one more pair, while there is time: the rock is asked along the whole rope, too much for all pairs in one frame. */
    fun prepare() { val n = w.ledges.size; if (ahead >= n * n) return; while (ahead < n * n) { val i = ahead / n; val j = ahead++ % n; if (i < j) { hop(w.ledges[i], w.ledges[j]); return } } }
    fun hop(a: Ledge, b: Ledge): Hop {
        val lo = minOf(a.id, b.id); val hi = max(a.id, b.id); val key = lo.toLong() shl 32 or hi.toLong()
        kept[place(key)]?.let { return it }
        return keep(key, Hop(Hang.length(a.at, b.at, tu), Hang.climbable(a.at, b.at, tu), deepest(surfaces, Curve(tu).also { it.set(a.at, b.at, a.end(b.at, tu), b.end(a.at, tu)) }, tu) <= tu.rockDip))
    }
    /** The party could go from [a] to [b] by a new rope. */
    fun may(a: Ledge, b: Ledge): Boolean {
        if (a.ground == Ground.Snow || b.ground == Ground.Snow) return false
        val h = hop(a, b); return h.clear && (h.climb || w.zips && a.at.y - b.at.y >= tu.zipFall * Hang.run(a.at, b.at, tu))
    }

    /** For every ledge, by [Ledge.ix]: the new rope needed from there to the goal, the ledge to go to next, and whether that needs a new rope. */
    inner class Sight(n: Int, private val chain: Boolean = false) { val need = FloatArray(n) { FAR }; val next = arrayOfNulls<Ledge>(n); val fresh = BooleanArray(n)
        /** That new way is the palm, not a rope. */
        val carry = BooleanArray(n)
        /** The best new rope from [a] itself with which the goal can be reached for [have], not by way of [a] again; or null. */
        fun from(a: Ledge, have: Float): Pair<Ledge, Ledge>? {
            var best: Ledge? = null; var least = have
            for (v in w.ledges) if (v !== a && need[v.ix] < FAR && may(a, v) && !w.joined(a, v)) {
                val c = hop(a, v).length; val all = if (chain) max(need[v.ix], c) else need[v.ix] + c; if (all > least) continue
                var at = v; var n = need.size; while (at !== a && n-- > 0) at = next[at.ix] ?: break
                if (at !== a) { least = all; best = v }
            }
            return best?.let { a to it }
        }
        /** The first new rope on the way from [from], or null. */
        fun first(from: Ledge): Pair<Ledge, Ledge>? {
            var a = from; if (need[from.ix] >= FAR) return null
            repeat(need.size) { val b = next[a.ix] ?: return null; if (fresh[a.ix]) return a to b; a = b }; return null
        }
    }

    /**
     * Ways to [goal], as if the ropes for which [gone] says so were off. [chain]: ropes behind the party come back for the next
     * hop (Ice), so a way needs its longest rope, not the sum. [shut]: a rope that hangs but is not to be used. [palm]: the player's hand carries them anywhere near, for no rope.
     */
    fun look(goal: Ledge, chain: Boolean, palm: Boolean = false, shut: Cord? = null, gone: (Cord) -> Boolean = { false }): Sight {
        val n = w.anchors.size; val s = Sight(n, chain); val done = BooleanArray(n); s.need[goal.ix] = 0f
        while (true) {
            var u = -1; for (i in 0 until n) if (!done[i] && s.need[i] < FAR && (u < 0 || s.need[i] < s.need[u])) u = i
            if (u < 0) return s
            done[u] = true; val at = w.anchors[u]
            for (v in w.ledges) if (!done[v.ix]) {
                var cost = FAR; var new = true; val r = rope(v, at)
                if (r != null && r === shut) {} else if (r != null && !gone(r)) { if (r.climbable || r.zip && r.top === v) { cost = STEP; new = false } }
                else if (may(v, at)) cost = hop(v, at).length
                var hand = false
                if (palm && new && at.ground != Ground.Snow && v.ground != Ground.Snow && v.at.to(at.at) <= tu.palmFar) { cost = 5 * STEP; hand = true }
                if (cost >= FAR) continue
                val q = if (chain) max(s.need[u], cost) + STEP else s.need[u] + cost
                if (q < s.need[v.ix]) { s.need[v.ix] = q; s.next[v.ix] = at; s.fresh[v.ix] = new; s.carry[v.ix] = hand }
            }
        }
    }
    private fun rope(a: Ledge, b: Ledge): Cord? { for (r in w.cords) if (!r.leaving && r.joins(a, b)) return r; return null }

    /** Of ways that need the same rope, the one over fewer ledges; and the slack for it when needs are compared. */
    companion object { const val STEP = 1e-4f; const val SLACK = 2e-3f }
}
