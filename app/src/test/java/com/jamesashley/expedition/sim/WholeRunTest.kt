package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** Criterion 12's scripted run, and the same in many made-up rooms. */
class WholeRunTest {
    @Test fun emptyRoom_scriptedRun_allSixAtFlag3BeforeDusk() {
        val p = Player(Expedition(NoSurfaces, EYE, 0f, 7)); assertTrue(p.playAll())
        val r = p.run.result!!; assertEquals(3, r.flag); assertEquals(6, r.count); assertFalse(r.dusk)
        println("\nclean run: %.1f s, daylight left %.2f, rope left %.2f, slipped %d, fell %d".format(r.seconds, p.run.daylight, r.ropeLeft, p.all<Event.Slipped>().size, p.all<Event.Fell>().size))
        for ((t, e) in p.events) if (e is Event.FlagPlanted || e is Event.FlagShown || e is Event.GustWarn || e is Event.Tied) println("  %.1f %s".format(t, e.javaClass.simpleName))
    }

    @Test fun anyFrameRate_scriptedRun_isTheSameClimb() {
        for (dt in listOf(1f / 120, 1f / 30, 0.1f)) { val p = Player(Expedition(NoSurfaces, EYE, 0.7f, 7), dt, yaw = 0.7f); assertTrue("dt $dt", p.playAll()) }
    }

    @Test fun sameSeedAndCommands_giveTheSameRun() {
        fun once() = Player(Expedition(randomRoom(3), EYE, .3f, 3), yaw = .3f).also { it.playAll() }.let { p -> p.events.map { "${it.first} ${it.second.javaClass.simpleName} ${it.second.at}" } }
        assertEquals(once(), once())
    }

    @Test fun randomRooms_scriptedRun_allSixAtFlag3() {
        var real = 0; val bad = ArrayList<Int>()
        for (s in 1..200) {
            val p = Player(Expedition(randomRoom(s, if (s % 2 == 0) 400 else 4000), EYE, s * .31f, s), 1f / 40, yaw = s * .31f)
            if (!p.playAll()) bad.add(s) else real += p.run.anchors.count { it.real }
        }
        println("\nrandom rooms: failed $bad, mean anchors on real surfaces ${real / 200f}"); assertEquals("seeds", emptyList<Int>(), bad)
    }

    @Test fun cost_ofAStep_isPrinted() {
        repeat(8) { Player(Expedition(randomRoom(5, odd = false), EYE, 0f, 5)).playAll() }
        val p = Player(Expedition(NoSurfaces, EYE, 0f, 7)); p.playAll(); val n = p.frames
        println("\nstep cost: mean %.4f ms, worst %.3f ms over %d frames".format(p.nanos / 1e6 / n, p.worst / 1e6, n)); assertTrue(n > 1000)
    }
}
