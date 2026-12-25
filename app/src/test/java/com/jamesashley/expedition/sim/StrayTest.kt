package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Ropes that go wrong, on the real rock of the two hardest expeditions (full-game-rules.md: Ropes 7, Zip, Haul). */
class StrayTest {
    private val tu = Tuning()
    private fun at(level: Int, leg: Int): Player {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        if (level == 0) return trek(crowded, ROCK, leg)
        val l = Real.levels.first { it.id == level }; return trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), leg)
    }
    private val crowded = level(ledges("camp -30 7 19", "porch 7 15 22", "lip -12 31 13", "nail -2 25 24", "nob -13 19 25", "crown 3 58 4"), listOf(Leg("porch", .8f, listOf("porch")), Leg("lip", .8f, listOf("lip"), basket = true), Leg("crown", .6f, listOf("crown"))), setOf(Idea.Haul), haul = Haul("lip", "camp"), id = 0)
    private fun cm(x: Int, y: Int, z: Int, footX: Int, footZ: Int, radius: Int) = Peak(P3(x / 100f, y / 100f, z / 100f), footX / 100f, footZ / 100f, radius / 100f)
    /** The way home as expedition 8 had it on 2026-12-24 at 14:33: kept here, for the page is drawn anew and this is about the rules. */
    private val old = Level(8, "test", setOf(*Idea.values()), Sky.Storm, 206, ledges("camp -30 6 20", "rib -4 19 10", "hut 22 28 13", "ice -7 35 24 Ice", "nook -32 25 11", "ridge 5 48 14", "cornice 34 44 19 Snow", "summit 21 56 4"), listOf(cm(-1, 52, -14, -1, -10, 38), cm(-26, 62, -10, -24, -8, 18), cm(36, 68, -10, 30, -8, 22)),
        listOf(Leg("hut", .65f, listOf("hut")), Leg("nook", .35f, listOf("ice", "nook")), Leg("summit", .74f, listOf("ridge", "summit"), basket = true), Leg("camp", 1.04f, listOf("camp"), flag = false)), 0f, null, Haul("ridge", "nook"))
    private fun wayHome(): Player {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        return trek(old.placed(FOOT, 0f), Real.rock(old, Stand(FOOT, 0f, Base.Top)), 3)
    }
    private fun Player.pegs() = trek.w.anchors.filter { it.kind == AnchorKind.Peg }
    /** Never more on a peg than fit, and who hangs in the row before it keeps apart. */
    private fun Player.guardPegs() { each = { p ->
        for (a in p.pegs()) { val on = p.trek.party.all.count { it.ledge === a }; assertTrue("%.1f: $on on a peg".format(p.run.time), on <= tu.pegRoom) }
        val row = p.trek.party.all.filter { it.state == ClimberState.Zip && it.speed < .01f && p.trek.spot(it)!!.kind == AnchorKind.Peg }
        for (i in row.indices) for (j in 0 until i) if (row[i].on === row[j].on) assertTrue("${row[i].gone} ${row[j].gone}", kotlin.math.abs(row[i].gone - row[j].gone) > tu.spacing * .6f)
    } }
    private fun Player.state(r: Cord): String { return "${r.a.key}-${r.b.key} zip ${r.zip} span ${r.span} waste ${r.waste} tugged ${r.tugged} hangs ${r in run.ropes} todo ${trek.todo?.first?.key}-${trek.todo?.second?.key} gather ${trek.gather.key} cue ${run.cue} ${trek.party.all.map { "${it.state}@${it.ledge?.key} %.3f".format(it.gone) }}" }
    /** A zip line from [from] down to a peg in the rock on the way to [to]. */
    private fun Player.pegDown(from: String, to: String): Cord {
        val a = on(from).at; val b = on(to).at; val side = (b - a).cross(P3.UP).unit(); look = away; at[1] = a; frame(); assertEquals(Grab.Pull, grab(1)); val was = run.ropes.map { it.id }
        for (f in listOf(.55f, .7f, .4f, .85f)) for (up in listOf(0f, -.04f, .04f, -.08f)) for (s in listOf(0f, .05f, -.05f)) {
            slide(1, a + (b - a) * f + P3(0f, up, .02f) + side * s, 1.5f); wait(.25f); val q = run.pull!!
            if (q.tie == Tie.Peg && q.zip) { release(1); frame(); rest(1); return run.ropes.first { it.id !in was } as Cord }
        }
        throw AssertionError("no place for a peg")
    }

    @Test fun level8_aSteepRopeRiddenDown_isNotTuggedOff_nobodyStandsInAnother_andAllSevenComeHome() {
        val p = wayHome(); assertEquals(7, p.run.climbers.size); p.guardPegs(); val r = p.pegDown("summit", "camp"); val peg = p.pegs().single()
        // Nobody ties on: three stand on the peg, four hang in a row on the rope.
        if (!p.until(20f) { p.trek.party.all.count { it.on === r && it.state == ClimberState.Zip && it.speed < .01f } == 4 }) fail(p.state(r)); assertEquals(3, p.trek.party.all.count { it.ledge === peg })
        p.wait(8f); assertTrue(r in p.run.ropes); assertEquals(4, p.trek.party.all.count { it.on === r })
        // On from the peg over a rope nobody could climb: it is ridden, and those below leave it alone.
        val on = p.tie(peg.at, p.on("rib").at) as Cord; assertTrue(on.zip); assertFalse(on.climbable)
        assertTrue(p.until(30f) { p.allAt("rib") }); p.wait(5f); assertFalse(on.tugged); assertTrue(on in p.run.ropes)
        val t0 = p.run.time; while (p.run.result == null && p.run.time - t0 < 120f) p.goOn()
        assertEquals("${p.trek.todo?.first?.key}-${p.trek.todo?.second?.key} ${p.trek.party.all.map { "${it.state}@${it.ledge?.key}" }}", 7, p.run.result?.count)
    }
    /** What the pulses and the ghost hand ask for. */
    private fun Player.goOn() {
        val w = run.ropes.firstOrNull { it.wasted > 0f }; val n = trek.todo
        if (w != null) { at[1] = w.at(.5f); look = away; frame(); if (grab(1) == Grab.Hold) slide(1, at[1] + P3(0f, .17f, 0f)); release(1); rest(1); wait(.5f) }
        else if (n != null && !trek.byHand) { tie(n.first.at, n.second.at); wait(.5f) } else wait(.5f)
    }
    @Test fun aRowCutOffWithItsPeg_comesBackTogether() {
        // The coil gets them on from the summit, not from the peg: nobody may wait three by three for a place to be lost from.
        val p = wayHome(); p.guardPegs(); val r = p.pegDown("summit", "camp"); if (!p.until(20f) { p.trek.party.all.count { it.on === r && it.state == ClimberState.Zip && it.speed < .01f } == 4 }) fail(p.state(r))
        p.trek.w.coil -= p.trek.w.left; p.trek.w.age++; val t0 = p.run.time; while (p.run.result == null && p.run.time - t0 < 150f) p.goOn()
        assertEquals("${p.trek.todo?.first?.key}-${p.trek.todo?.second?.key} ${p.trek.party.all.map { "${it.state}@${it.ledge?.key}" }}", 7, p.run.result?.count)
    }

    @Test fun byTheHandle_theNearerThingIsTaken_byHandAndByGaze() {
        var close = 0; val clear = ArrayList<String>()
        // 0: a mountain of the test's own, with a ledge close by the handle; on the real ones it hangs clear of them all.
        for ((level, leg) in listOf(7 to 0, 7 to 1, 7 to 2, 8 to 0, 8 to 1, 8 to 2, 0 to 0, 0 to 1)) for (gaze in listOf(false, true)) {
            val q = at(level, leg); val b = q.run.basket ?: continue; if (q.trek.hoist?.open != true) continue
            for (l in q.trek.w.anchors.filter { it.crack < 1f && it.ground != Ground.Snow }.map { it.key }) {
                val p = at(level, leg); val a = p.on(l); val name = "level $level leg ${leg + 1} gaze $gaze $l"
                if (if (gaze) angle(p.eye, (a.at - p.eye).unit(), b.handle) <= tu.gazeWide else a.at.to(b.handle) <= tu.haulGrab) close++
                if (gaze) p.lookAt(a.at) else { p.look = p.away; p.at[1] = a.at }
                p.frame(); assertEquals(name, Grab.Pull, p.grab(1)); assertEquals(name, a, p.run.pull!!.from); assertFalse(name, p.run.basket!!.held)
            }
            if (level > 0) q.trek.w.anchors.minByOrNull { if (gaze) angle(q.eye, (b.handle - q.eye).unit(), it.at) else it.at.to(b.handle) }!!.let { clear += "$level leg ${leg + 1}: ${it.key} " + if (gaze) "%.1f degrees".format(angle(q.eye, (b.handle - q.eye).unit(), it.at)) else "%.0f mm".format(it.at.to(b.handle) * 1000) }
            q.look = q.away; val h = q.run.basket!!.handle; if (gaze) q.lookAt(h) else q.at[1] = h; q.frame(); val lit = q.run.hover?.target; val g = q.grab(1); assertEquals("what lights is what is taken", g == Grab.Hold && q.run.basket!!.held, lit == Target.Basket)
            val rival = q.trek.w.anchors.any { if (gaze) angle(q.eye, q.look, it.at) < 1f else it.at.to(h) < .01f }; if (!rival) { assertEquals("level $level leg ${leg + 1} gaze $gaze", Grab.Hold, g); assertTrue(q.run.basket!!.held) }
        }
        println("handle: $close pinches at a ledge with the handle in reach too; nearest on the real ones $clear")
        assertTrue("no ledge of the made-up mountain is in reach of its handle any more: this test proves nothing until its ledges are moved there; nearest on the real ones $clear", close > 0)
    }
}
