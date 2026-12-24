package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** What left simulated newcomers without an answer (production/qa/first-timer.md), on the real expeditions. */
class FirstTimerTest {
    private val tu = Tuning()
    private fun at(level: Int, leg: Int): Player {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val l = Real.levels.first { it.id == level }; return trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), leg)
    }
    /** The cue as "from-to", by the ledges it is nearest to. */
    private fun Player.shown(): String { val c = run.cue ?: return "none"; fun key(p: P3) = run.anchors.minByOrNull { it.at.to(p) }!!.key
        return if (c.kind == CueKind.GhostHand) key(c.at) + "-" + key(c.to!!) else c.kind.name + " " + key(c.at) }

    @Test fun theWayHome_marksTheCampAtOnce_andShowsTheOneSlide() {
        val p = at(8, 3); p.frame(); assertEquals("camp", p.run.home?.key); p.wait(.2f); assertNull("nothing asks for a pinch at the camp", p.run.cue)
        assertTrue(p.until(3f) { p.run.cue?.kind == CueKind.GhostHand }); assertEquals("summit-camp", p.shown()); assertFalse(p.run.cue!!.flat)
        assertNotNull(p.hand("summit", "camp")); assertTrue(p.until(25f) { p.allAt("camp") }); assertNull(p.run.home); assertNull(at(8, 1).run.home)
    }
    /** From the start of every stretch, as far as its own way goes: the ghost hand shows that way and no other. */
    @Test fun theGhostHand_showsThePagesWay_onEveryStretchOfEveryLevel() {
        at(1, 0); val bad = ArrayList<String>(); var n = 0
        for (l in Real.levels) for ((i, g) in l.legs.withIndex()) {
            val p = at(l.id, i); val t = p.trek; var a = t.start.key; val name = "level ${l.id} leg ${i + 1}"; var k = 0
            while (k < g.way.size && t.leg == i && !t.over) {
                val b = g.way[k]; val x = p.on(a) as Ledge; val y = p.on(b) as Ledge; if (t.w.connected(x, y)) { a = b; k++; continue }
                p.look = p.away; var seen = "nothing"; var asked = 0
                // Ropes that pulse come back first; the basket is another matter.
                while (seen == "nothing" && asked++ < 12) { if (!p.until(20f) { p.shine(); t.leg != i || t.ropes.any { it.wasted > 0f } || t.cue?.kind == CueKind.GhostHand }) break
                    if (t.leg != i) break; if (t.ropes.any { it.wasted > 0f }) p.next() else seen = p.shown() }
                if (t.leg != i) break
                n++; if (seen != "$a-$b") { bad += "$name: shows $seen, the page has $a-$b, left ${t.meter}, helped ${t.helped}"; break }
                if (!p.next()) { bad += "$name: $a-$b cannot be done"; break }; a = b; k++
            }
        }
        println("page: $n hops shown"); assertTrue("$n", n > 30); assertEquals("[]", bad.toString())
    }

    /** Pinches [from], drags the end by the eyes toward [to] and back again, and opens. */
    private fun Player.thinkBetter(from: String, to: String) { rest(1); lookAt(on(from).at); frame(); assertEquals(Grab.Pull, grab(1)); wait(.2f); lookAt(on(to).at); wait(.5f); lookAt(on(from).at); wait(.5f); release(1); frame(); look = away }
    @Test fun aRopePulledOutAndBroughtBack_doesNotCallTheHand_aShortPinchDoes() {
        for ((leg, a, b) in listOf(Triple(0, "camp", "turret"), Triple(1, "turret", "crown"), Triple(2, "crown", "bell"))) {
            val p = at(3, leg); p.thinkBetter(a, b); p.wait(3f); assertNull("leg ${leg + 1}", p.run.palm); assertTrue(p.run.climbers.none { it.state == ClimberState.Ride })
            p.lookAt(p.on(a).at); p.frame(); p.grab(1); p.wait(.15f); p.release(1); p.frame(); p.look = p.away; assertTrue("leg ${leg + 1}", p.until(8f) { (p.run.palm?.aboard ?: 0) == 6 })
        }
    }
    @Test fun aHandThatStandsLoaded_isShownWhereToGo_andThePinchThereSendsIt() {
        for ((leg, a, b) in listOf(Triple(0, "camp", "turret"), Triple(2, "crown", "bell"))) {
            val p = at(3, leg); fun tap(k: String) { p.lookAt(p.on(k).at); p.frame(); p.grab(1); p.wait(.15f); p.release(1); p.frame(); p.look = p.away }
            tap(a); assertTrue(p.until(8f) { p.run.palm?.aboard == 6 }); assertTrue("leg ${leg + 1}", p.until(tu.palmHint + 1f) { p.run.cue?.kind == CueKind.GhostHand }); val c = p.run.cue!!
            assertTrue(c.flat); assertEquals(b, p.run.anchors.minByOrNull { it.at.to(c.to!!) }!!.key); assertTrue(c.at.to(p.run.palm!!.at) < .02f)
            tap(b); p.wait(.5f); assertNotEquals(CueKind.GhostHand, p.run.cue?.kind); assertTrue(p.until(15f) { p.allAt(b) })
        }
    }

    @Test fun thePullAtTheBasket_copiedAsShown_winsANotchThatStays() {
        val p = at(7, 1); p.hand("stair", "lip"); assertTrue(p.until(30f) { p.run.cue.let { it != null && it.kind == CueKind.GhostHand && it.at.to(p.run.basket!!.handle) < .02f } }); val c = p.run.cue!!; val d = c.at.y - c.to!!.y; assertEquals(.26f, d, .005f)
        p.at[1] = c.at; p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, c.at + P3(0f, -d, 0f)); p.release(1); p.rest(1); p.wait(4f); assertEquals(1f / tu.haulNotches, p.run.basket!!.up, 1e-3f)
    }

    /** Pulls from [from] toward [to], is lost on the way for [gone] seconds, and comes back open, [off] beside [to]. */
    private fun Player.lostOnTheWay(from: String, to: String, gone: Float, off: P3) {
        rest(1); look = away; at[1] = on(from).at; frame(); assertEquals(Grab.Pull, grab(1)); val a = on(from).at; slide(1, a + (on(to).at - a) * .5f)
        lost[1] = true; wait(gone); lost[1] = false; at[1] = on(to).at + off; run.move(1, at[1], eye, look); run.release(1); frame(); rest(1); wait(.2f)
    }
    @Test fun theFirstRope_aHandLostAndFoundOpenAtALedge_tiesThere() {
        val p = at(1, 0); p.lostOnTheWay("camp", "knee", .3f, P3(.06f, 0f, .04f)); assertEquals(1, p.run.ropes.size); val r = p.trek.ropes.single(); assertEquals(setOf("camp", "knee"), setOf(r.a.key, r.b.key)); assertNull(p.run.pull)
    }
    @Test fun theFirstRope_aHandLostAndFoundElsewhere_orBackAtTheStart_orTooLate_springsBack() {
        for ((gone, off) in listOf(.3f to P3(0f, 0f, .30f), .7f to P3.ZERO)) { val p = at(1, 0); p.lostOnTheWay("camp", "knee", gone, off); assertEquals("$gone $off", 0, p.run.ropes.size); assertNull(p.run.pull) }
        val p = at(1, 0); p.lostOnTheWay("camp", "camp", .3f, P3(.01f, 0f, 0f)); assertEquals(0, p.run.ropes.size); assertNull(p.run.pull)
    }
    @Test fun afterTheFirstRope_aLostHandNeverTies_evenIfThatRopeIsGone() {
        val p = at(1, 1); val n = p.run.ropes.size; p.lostOnTheWay("knee", "east", .3f, P3.ZERO); assertEquals(n, p.run.ropes.size); assertNull(p.run.pull)
        assertNotNull(p.hand("knee", "east"))
    }
}
