package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The brief: at every dead moment a solution is offered within 10 s. A player who does nothing at all, at every step of every way of all eight expeditions. */
class IdleTest {
    private val offer = 10f
    /** What the party does without anybody's help; standing, pointing and cheering is waiting. */
    private val going = setOf(ClimberState.Walk, ClimberState.Zip, ClimberState.Ride, ClimberState.Tug, ClimberState.Fly, ClimberState.Fall, ClimberState.Tent)

    @Test fun doingNothing_somethingIsOffered_withinTenSeconds_atEveryStepOfEveryWay() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val bad = ArrayList<String>(); var n = 0
        for (l in Real.levels) for (i in l.legs.indices) for (done in 0..l.legs[i].way.size) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), i); val t = p.trek; val name = "level ${l.id} leg ${i + 1} after $done"
            // The first ropes of the way, then the hands are down for good.
            var strung = true; var a = t.start.key
            for (b in l.legs[i].way.take(done)) { if (p.trek.w.joined(p.on(a) as Ledge, p.on(b) as Ledge)) { a = b; continue }; if (p.hand(a, b) == null) { strung = false; break }; a = b }
            if (!strung) { println("idle: $name not strung by hand"); continue }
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
}
