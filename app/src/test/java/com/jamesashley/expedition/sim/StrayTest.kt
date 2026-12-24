package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Ropes that go wrong, on the real rock of the two hardest expeditions (full-game-rules.md: Ropes 7, Zip, Haul). */
class StrayTest {
    private val tu = Tuning()
    private fun at(level: Int, leg: Int): Player {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val l = Real.levels.first { it.id == level }; return trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), leg)
    }
    private fun Player.pegs() = trek.w.anchors.filter { it.kind == AnchorKind.Peg }
    /** Never more on a peg than fit, and who hangs in the row before it keeps apart. */
    private fun Player.guardPegs() { each = { p ->
        for (a in p.pegs()) { val on = p.trek.party.all.count { it.ledge === a }; assertTrue("%.1f: $on on a peg".format(p.run.time), on <= tu.pegRoom) }
        val row = p.trek.party.all.filter { it.state == ClimberState.Zip && it.speed < .01f && p.trek.spot(it)!!.kind == AnchorKind.Peg }
        for (i in row.indices) for (j in 0 until i) if (row[i].on === row[j].on) assertTrue("${row[i].gone} ${row[j].gone}", kotlin.math.abs(row[i].gone - row[j].gone) > tu.spacing * .6f)
    } }
    /** A steep rope down from [from] to a peg in the rock toward [to]. */
    private fun Player.pegDown(from: String, to: String): Rope {
        val a = on(from).at; val b = on(to).at
        for (k in 3..8) { val r = tie(a, trek.surfaces.near(a + (b - a) * (k / 10f), .15f)?.at ?: continue) ?: continue; if (r.b.kind == AnchorKind.Peg && (r as Cord).zip && !r.climbable) return r; return fail("${r.a.key}-${r.b.key} ${r.climbable}").let { r } }
        throw AssertionError("no place for a peg")
    }

    @Test fun level8_aSteepRopeRiddenDown_isNotTuggedOff_nobodyStandsInAnother_andAllSevenComeHome() {
        val p = at(8, 3); assertEquals(7, p.run.climbers.size); p.guardPegs(); val r = p.pegDown("summit", "rib") as Cord; val peg = p.pegs().single()
        // Nobody ties on: three stand on the peg, four hang in a row on the rope.
        assertTrue(p.until(15f) { p.trek.party.all.count { it.on === r && it.state == ClimberState.Zip && it.speed < .01f } == 4 }); assertEquals(3, p.trek.party.all.count { it.ledge === peg })
        p.wait(8f); assertFalse(r.tugged); assertTrue(r in p.run.ropes); assertEquals(4, p.trek.party.all.count { it.on === r })
        var t = 0f; val t0 = p.run.time; while (p.run.result == null && t < 120f) { t = p.run.time - t0; p.goOn() }
        assertEquals("${p.trek.todo?.first?.key}-${p.trek.todo?.second?.key} ${p.trek.party.all.map { "${it.state}@${it.ledge?.key}" }}", 7, p.run.result?.count)
    }
    /** What the pulses and the ghost hand ask for. */
    private fun Player.goOn() {
        val w = run.ropes.firstOrNull { it.wasted > 0f }; val n = trek.todo
        if (w != null) { at[1] = w.at(.5f); look = away; frame(); if (grab(1) == Grab.Hold) slide(1, at[1] + P3(0f, .17f, 0f)); release(1); rest(1); wait(.5f) }
        else if (n != null && !trek.byHand) { tie(n.first.at, n.second.at); wait(.5f) } else wait(.5f)
    }
    @Test fun aPegThatLeadsNowhere_letsThemAllGo_theRowToo() {
        // The next rope leaves from the summit itself: those on the peg and those in the row are cut off together, and come back together.
        val p = at(8, 3); p.guardPegs(); val r = p.pegDown("summit", "rib") as Cord; assertTrue(p.until(15f) { p.trek.party.all.count { it.on === r && it.speed < .01f } == 4 })
        val t0 = p.run.time; var t = 0f; while (p.run.result == null && t < 150f) { t = p.run.time - t0; if (t > 20f || p.trek.gather !== p.pegs().firstOrNull()) p.goOn() else p.frame() }
        assertEquals(7, p.run.result?.count)
    }

    @Test fun byTheHandle_theNearerThingIsTaken_byHandAndByGaze() {
        var close = 0
        for ((level, leg) in listOf(7 to 0, 7 to 1, 7 to 2, 7 to 3, 7 to 4, 8 to 0, 8 to 1, 8 to 2)) for (gaze in listOf(false, true)) {
            val q = at(level, leg); val b = q.run.basket ?: continue; if (q.trek.hoist?.open != true) continue
            for (l in q.trek.w.anchors.filter { it.crack < 1f && it.ground != Ground.Snow }.map { it.key }) {
                val p = at(level, leg); val a = p.on(l); val name = "level $level leg ${leg + 1} gaze $gaze $l"
                if (if (gaze) angle(p.eye, (a.at - p.eye).unit(), b.handle) <= tu.gazeWide else a.at.to(b.handle) <= tu.haulGrab) close++
                if (gaze) p.lookAt(a.at) else { p.look = p.away; p.at[1] = a.at }
                p.frame(); assertEquals(name, Grab.Pull, p.grab(1)); assertEquals(name, a, p.run.pull!!.from); assertFalse(name, p.run.basket!!.held)
            }
            q.look = q.away; val h = q.run.basket!!.handle; if (gaze) q.lookAt(h) else q.at[1] = h; q.frame(); val g = q.grab(1)
            val rival = q.trek.w.anchors.any { if (gaze) angle(q.eye, q.look, it.at) < 1f else it.at.to(h) < .01f }; if (!rival) { assertEquals("level $level leg ${leg + 1} gaze $gaze", Grab.Hold, g); assertTrue(q.run.basket!!.held) }
        }
        println("handle: $close pinches at a ledge with the handle in reach too"); assertTrue(close > 0)
    }
}
