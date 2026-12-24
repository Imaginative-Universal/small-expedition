package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The brief: at every dead moment a solution is offered within 10 s. A player who does nothing at all, at every step of every leg of all eight expeditions. */
class IdleTest {
    private val offer = 10f
    /** What the party does without anybody's help; standing, pointing and cheering is waiting. */
    private val going = setOf(ClimberState.Walk, ClimberState.Zip, ClimberState.Ride, ClimberState.Tug, ClimberState.Fly, ClimberState.Fall, ClimberState.Tent)

    @Test fun doingNothing_somethingIsOffered_withinTenSeconds_atEveryStepOfEveryWay() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val bad = ArrayList<String>(); var n = 0
        for (l in Real.levels) for (i in l.legs.indices) for (done in 0..9) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val t = p.trek; val name = "level ${l.id} leg ${i + 1} after $done"
            // So much of the leg as the game asks for it, then the hands are down for good.
            var did = 0; while (did < done && t.leg == i && !t.over && t.phase == Phase.Climb && p.next()) did++
            if (did < done) { if (t.leg == i && !t.over && !t.through && t.phase == Phase.Climb) bad += "$name: no way on after $did, todo ${t.todo?.first?.key}-${t.todo?.second?.key}"; break }
            n++; p.look = p.away; var still = 0f; var most = 0f; var what = ""; var kinds = LinkedHashSet<String>(); val t0 = t.time
            p.each = { q ->
                val c = q.run.cue; if (c != null) kinds.add(c.kind.name)
                val free = t.phase == Phase.Climb && c == null && t.party.all.none { it.state in going && !(it.state == ClimberState.Zip && it.speed < .01f) }
                still = if (free) still + q.dt else 0f; if (still > most) { most = still; what = "leg ${t.leg + 1}, todo ${t.todo?.first?.key}-${t.todo?.second?.key}, through ${t.through}, ${t.party.all.map { "${it.state}@${it.ledge?.key}" }}" }
            }
            while (t.time - t0 < 60f && t.phase != Phase.Done) p.frame()
            println("idle: $name longest %.1f s without an offer, offers $kinds".format(most)); if (most > offer) bad += "$name: %.1f s, $what".format(most)
        }
        println("idle: $n starts"); assertEquals("[]", bad.toString())
    }

    /** Does what is asked for next: a rope back, a rope, a pull at the basket, a palm held out. False when nothing is for 20 s. */
    private fun Player.next(): Boolean {
        val t = trek; val leg = t.leg; look = away
        if (!until(20f) { t.leg != leg || t.over || t.pullNow || t.ropes.any { it.wasted > 0f } || t.todo?.let { t.byHand || Hang.length(it.first.at, it.second.at, t.tu) <= t.meter + .002f && t.holds(it.first) && t.holds(it.second) } == true }) return false
        if (t.leg != leg || t.over) return false
        val w = t.ropes.firstOrNull { it.wasted > 0f }; val n = t.todo
        if (w != null) { at[1] = w.at(.5f); frame(); if (grab(1) == Grab.Hold) slide(1, at[1] + P3(0f, .17f, 0f)); release(1); rest(1); wait(.5f) }
        else if (t.pullNow) { at[1] = t.basket!!.handle; frame(); grab(1); slide(1, at[1] + P3(0f, -.3f, 0f)); release(1); rest(1) }
        else if (t.byHand) { bring(n!!.first); until(6f) { (t.palm?.aboard ?: 0) == t.climbers.size }; bring(n.second); until(6f) { t.palm?.aboard == 0 }; palm[1] = null; rest(1) }
        else if (tie(n!!.first.at, n.second.at) == null) return false
        frame(); return true
    }
    /** The open hand beside [l], on the player's side of it. */
    private fun Player.bring(l: Anchor) {
        val to = l.at + P3(eye.x - l.at.x, 0f, eye.z - l.at.z).unit() * .07f; val a = palm[1] ?: to + P3(0f, -.05f, .3f); val n = maxOf(1, (a.to(to) / .2f / dt).toInt())
        for (i in 1..n) { palm[1] = a + (to - a) * (i / n.toFloat()); at[1] = palm[1]!!; frame() }
    }
}
