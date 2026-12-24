package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import kotlin.math.abs
import kotlin.math.max

/** What the machine can judge by itself; the rest is for eyes. Ask once a picture. */
internal class Judge(private val m: Massif) {
    /** The worst of each kind: when, and how bad. */
    val found = LinkedHashMap<String, Pair<Float, Float>>()
    /** How deep ropes run in rock, mm: on the way, and within [NEAR] of a ledge they are tied to. */
    var open = 0f; private set
    var atLedge = 0f; private set
    private val since = HashMap<String, Float>()
    private fun say(what: String, t: Float, bad: Float) { val was = found[what]; if (was == null || bad > was.second) found[what] = t to bad }
    private fun depth(p: P3) = m.depth(p - FOOT)
    private fun lasting(key: String, t: Float, now: Boolean): Boolean { if (!now) { since.remove(key); return false }; return t - since.getOrPut(key) { t } > 0.4f }
    private val seen = HashMap<Int, Pair<Float, Float>>()

    fun look(run: Run) {
        val t = run.time
        for (r in run.ropes) {
            // A rope that hangs still does not change: once is enough.
            val (o, l) = seen.getOrPut(r.id) { var o = 0f; var l = 0f; val a = r.at(0f); val b = r.at(1f); for (i in 1 until 60) { val p = r.at(i / 60f); val e = minOf(p.to(a), p.to(b)); if (e < 0.015f) continue; val d = -depth(p) * 1000; if (minOf(p.to(r.a.at), p.to(r.b.at)) < NEAR) l = max(l, d) else o = max(o, d) }; o to l }
            open = max(open, o); atLedge = max(atLedge, l); if (o > 3f) say("rope ${name(r.a)}-${name(r.b)} runs through rock on the way, mm deep", t, o); if (l > 3f) say("rope ${name(r.a)}-${name(r.b)} runs through its ledge, mm deep", t, l)
        }
        val still = run.climbers.filter { it.rope < 0 && it.state == ClimberState.Wait }
        for (c in still) {
            val pin = run.anchors.minByOrNull { it.at.to(c.at) }!!
            if (pin.kind == AnchorKind.Peg) { val x = c.at - pin.at; val beside = max(abs(x.x) - 0.035f, abs(x.z) - 0.025f); if (lasting("p${c.id}", t, beside > 0.004f)) say("climbers stand beside a peg's 7 x 5 cm ledge, mm out", t, beside * 1000); continue }
            val d = depth(c.at); if (lasting("up${c.id}", t, d > 0.006f)) say("${WHO[c.id]} stands in the air, mm", t, d * 1000); if (lasting("in${c.id}", t, d < -0.006f)) say("${WHO[c.id]} stands in the rock, mm deep", t, -d * 1000)
        }
        for (i in still.indices) for (j in i + 1 until still.size) { val d = still[i].at.to(still[j].at); val k = "${WHO[still[i].id]} and ${WHO[still[j].id]}"; if (lasting(k, t, d < 0.011f)) say("$k stand in each other, mm of 14 missing", t, (0.014f - d) * 1000) }
        for (c in run.climbers) if (c.rope >= 0 && c.state == ClimberState.Walk) { val d = depth(c.at + P3(0f, 0.016f, 0f)); if (lasting("w${c.id}", t, d < 0f)) say("climbers walk through rock, mm deep at the belly", t, -d * 1000) }
    }
    /** Whoever has not come to stand on a ledge, and how: asked when the climb is over and four seconds have passed. */
    fun aloft(run: Run): List<String> = run.climbers.mapNotNull { c ->
        // The last level ends on the player's palm, on purpose.
        val home = run.level?.legs?.last()?.flag == false
        val near = run.anchors.minOf { it.at.to(c.at) }; val d = depth(c.at)
        val how = when { c.state == ClimberState.Tent -> "is not there"; c.state == ClimberState.Fly -> "still flies"; c.state == ClimberState.Held -> "hangs in the player's fingers"; c.state == ClimberState.Ride -> if (home) null else "is still on the palm"; c.rope >= 0 -> "is still on a rope"
            c.state != ClimberState.Ride && d > 0.02f && near > 0.05f -> "stands in the air, %.0f mm from rock".format(d * 1000); else -> null }
        how?.let { "${WHO[c.id]} $it" }
    }
    /** Whether somebody at [eye] sees a ledge at [at] past the rock. */
    fun sees(at: P3, eye: P3) = (-1..1).any { s -> val p = at + P3(0.035f * s, 0.012f, 0f); val d = p - eye; val hit = m.along(eye - FOOT, d.unit(), d.len()); hit == null || hit.at.to(eye - FOOT) >= d.len() - 0.025f }
    /** Ledges of leg [leg]'s way that the player cannot see from [eye]. */
    fun hidden(level: Level, leg: Int, eye: P3): List<String> = level.legs[leg].way.filter { k ->
        val l = level.ledge(k); (-1..1).all { s -> val p = l.at + P3(0.035f * s, 0.012f, 0f); val d = p - eye; val hit = m.along(eye - FOOT, d.unit(), d.len()); hit != null && hit.at.to(eye - FOOT) < d.len() - 0.025f }
    }
    companion object { const val NEAR = 0.10f; val WHO = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob"); fun name(a: Anchor) = a.key.ifEmpty { a.kind.name.lowercase() } }
}
