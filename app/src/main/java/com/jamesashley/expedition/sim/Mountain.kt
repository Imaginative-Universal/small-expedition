package com.jamesashley.expedition.sim

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Where an anchor goes: the point ropes tie to, the surface's normal (up in the air), on a real surface or not. */
internal class Place(val at: P3, val normal: P3, val real: Boolean, /** Bare rock of the mountain, not the room: a peg. */ val rock: Boolean = false) {
    companion object { fun air(at: P3) = Place(at, P3.UP, false) }
}
/** A surface as a ledge (rule 3, "Which surfaces"), or null if it cannot carry one or the answer makes no sense. */
internal fun ledgeOn(s: Spot?, eye: P3, tu: Tuning): Place? {
    s ?: return null
    var n = s.normal.unit(); val sum = s.at.x + s.at.y + s.at.z + n.x + n.y + n.z
    if (sum.isNaN() || sum.isInfinite() || n.len() < 0.5f) return null
    if (s.room && n dot (eye - s.at) < 0f) n *= -1f
    return when { n.y >= tu.upFacing -> Place(s.at, n, s.room, !s.room); n.y >= tu.underLimit -> Place(s.at + n * (tu.ledgeD / 2), n, s.room, !s.room); else -> null }
}
internal class Way(val stones: List<Place>, val flag: Place)

/**
 * The solver, rule 10 of rope-and-party.md: turns the layout table and the room into places for camp, flags and stones.
 * Real surfaces move an anchor only while the climb stays valid, so with any answers at all, odd ones too, the way it
 * gives can be climbed; with none it gives the table. Asks the room only when made and when a flag appears.
 */
internal class Mountain(private val surfaces: Surfaces, private val eye: P3, yaw: Float, private val tu: Tuning) {
    /** Radians, after the rotation search (rule 10.6). */
    val yaw: Float
    val camp: Place
    val flag1: Place

    init {
        var bestYaw = yaw; var best = findCamp(yaw); var most = score(yaw, best); var k = 1
        while (k * TURN <= tu.turnMax + 0.01f) {
            for (s in SIDES) {
                val y = yaw + Math.toRadians((s * k * TURN).toDouble()).toFloat(); val c = findCamp(y); val n = score(y, c)
                if (n > most) { most = n; best = c; bestYaw = y }
            }
            k++
        }
        this.yaw = bestYaw; camp = best; flag1 = Place.air(best.at + turned(FLAG1, bestYaw))
    }

    /** The way to flag [n] (2 or 3) from the flags and stones [before] it, camp first, the last flag last. */
    fun way(n: Int, before: List<P3>): Way = way(n, before, yaw)

    /** A surface as a ledge (rule 3, "Which surfaces"), or null if it cannot carry one or the answer makes no sense. */
    fun ledgeOn(s: Spot?): Place? = ledgeOn(s, eye, tu)

    private fun findCamp(yaw: Float): Place {
        val table = eye + turned(CAMP, yaw); val up = turned(FLAG1, yaw); var best: Place? = null; var near = Float.MAX_VALUE
        // The box of rule 10.1 lies wholly within this distance of the table position.
        val dy = max(abs(tu.campLow - CAMP.y), abs(tu.campHigh - CAMP.y)); val dz = max(abs(-tu.campNear - CAMP.z), abs(-tu.campFar - CAMP.z))
        for (s in surfaces.several(table, sqrt(tu.campSide * tu.campSide + dy * dy + dz * dz), CAMP_TRIES)) {
            val p = ledgeOn(s) ?: continue; if (p.normal.y < tu.upFacing) continue
            val q = turned(p.at - eye, -yaw); val far = p.at.to(table)
            if (far < near && -q.z in tu.campNear..tu.campFar && q.y in tu.campLow..tu.campHigh && abs(q.x - CAMP.x) <= tu.campSide &&
                (p.at + up).to(eye) <= tu.flag1Reach) { near = far; best = p }
        }
        return best ?: Place.air(table)
    }

    /** Anchors on real surfaces if the whole layout stood at this yaw. */
    private fun score(yaw: Float, camp: Place): Int {
        val f1 = camp.at + turned(FLAG1, yaw); val w2 = way(2, listOf(camp.at, f1), yaw)
        val w3 = way(3, listOf(camp.at, f1) + w2.stones.map { it.at } + w2.flag.at, yaw)
        return (w2.stones + w2.flag + w3.stones + w3.flag + camp).count { it.real }
    }

    private fun way(n: Int, before: List<P3>, yaw: Float): Way {
        val target = before.last() + turned(if (n == 2) FLAG2 else FLAG3, yaw); val snap = if (n == 2) tu.snap2 else tu.snap3
        for (s in surfaces.several(target, snap, tu.snapTries)) {
            if (s.at.to(target) > snap + SLOP) continue
            val p = ledgeOn(s) ?: continue
            if (valid(n, before, p.at)) finish(n, before, p, yaw)?.let { return it }
        }
        val air = Place.air(target)
        return finish(n, before, air, yaw) ?: Way((stones(n, before.last(), target) ?: emptyList()).map { Place.air(it) }, air)
    }

    /** Rule 10.4: the stones, each on a real surface where the way stays good; null if even the plain ones do not do. */
    private fun finish(n: Int, before: List<P3>, flag: Place, yaw: Float): Way? {
        val at = (stones(n, before.last(), flag.at) ?: return null).toMutableList(); if (!leadsOn(n, before, at, flag.at, yaw)) return null
        val out = at.map { Place.air(it) }.toMutableList(); val snap = if (n == 2) tu.snap2 else tu.snap3
        for (i in at.indices) {
            val s = surfaces.near(at[i], snap) ?: continue; if (s.at.to(at[i]) > snap + SLOP) continue
            val p = ledgeOn(s) ?: continue; val was = at[i]
            val a = if (i == 0) before.last() else at[i - 1]; val b = if (i == at.size - 1) flag.at else at[i + 1]
            at[i] = p.at
            // Two ledges in one place could not be told apart by hand or eye.
            val clear = before.all { it.to(p.at) >= 2 * tu.catchR } && flag.at.to(p.at) >= 2 * tu.catchR && at.indices.all { it == i || at[it].to(p.at) >= 2 * tu.catchR }
            if (clear && Hang.climbable(a, p.at, tu) && Hang.climbable(p.at, b, tu) && leadsOn(n, before, at, flag.at, yaw)) out[i] = p else at[i] = was
        }
        return Way(out, flag)
    }

    /** Flag 3 at its table place must still work from here: it is the answer when no surface does. */
    private fun leadsOn(n: Int, before: List<P3>, stones: List<P3>, flag: P3, yaw: Float): Boolean =
        n != 2 || valid(3, before + stones + flag, flag + turned(FLAG3, yaw))

    /** Rule 10.5. */
    private fun valid(n: Int, before: List<P3>, flag: P3): Boolean {
        val a = before.last(); val st = stones(n, a, flag) ?: return false
        var p = a; for (q in st) { if (!Hang.climbable(p, q, tu)) return false; p = q }
        if (!Hang.climbable(p, flag, tu)) return false
        for (q in before) if (Hang.steepest(q, flag, tu) < tu.directMin) return false
        return n != 2 || (flag.y - a.y) / Hang.run(a, flag, tu) >= tu.chainMin
    }

    /**
     * Rule 10.3: the zigzag, or null if it takes more than two stones. The rule's "swap sides once" is left out: the two
     * sides mirror each other, so the slopes are the same on both.
     */
    private fun stones(n: Int, a: P3, b: P3): List<P3>? {
        val dx = b.x - a.x; val dz = b.z - a.z; val d = sqrt(dx * dx + dz * dz); val h = b.y - a.y
        val hops = max(2, max(ceil(h / tu.hopRise).toInt(), ceil(d / tu.hopRun).toInt())); if (hops > 3) return null
        val leg = if (n == 2) tu.leg2 else tu.leg3; val part = d / hops
        val w = sqrt(max(0f, leg * leg - part * part)) / (hops - 1); val l = max(d, 1e-4f); val across = P3(-dz / l * w, 0f, dx / l * w)
        val first = a + (b - a) * (1f / hops); val side = if ((first + across).to(eye) >= (first - across).to(eye)) 1f else -1f
        return List(hops - 1) { i -> a + (b - a) * ((i + 1f) / hops) + across * (if (i % 2 == 0) side else -side) }
    }

    companion object {
        /** The layout table: camp from the eye, each flag from the last one; +x right, -z ahead. */
        val CAMP = P3(-0.30f, -0.40f, -0.45f); val FLAG1 = P3(0.42f, 0.08f, 0f)
        val FLAG2 = P3(-0.20f, 0.34f, -0.21f); val FLAG3 = P3(0.46f, 0.32f, -0.837f)
        private const val TURN = 10f; private val SIDES = intArrayOf(1, -1); private const val CAMP_TRIES = 24; private const val SLOP = 0.005f
        /** From the layout's frame to the root's directions: turned by [yaw] about +y, positive to the left. */
        fun turned(p: P3, yaw: Float): P3 { val c = cos(yaw); val s = sin(yaw); return P3(c * p.x + s * p.z, p.y, -s * p.x + c * p.z) }
    }
}
