package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.random.Random

/** Hints that stay and grow (full-game-rules.md, "Hints"): on expedition 3, where only the palm leads on, and on every other leg. */
class HintTest {
    private val tu = Tuning()
    private fun real(level: Int, leg: Int, with: Tuning = tu): Player {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        val l = Real.levels.first { it.id == level }; return trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), leg, with)
    }
    private fun Player.tap(l: Anchor, pull: P3 = P3.ZERO, long: Float = .2f): Grab { look = away; at[1] = l.at; frame(); val g = grab(1); slide(1, l.at + pull); wait(long); release(1); frame(); rest(1); return g }
    private fun Player.open(at: P3?) { palm[1] = at; if (at != null) this.at[1] = at }

    @Test fun onThree_theGhostPalmIsThereAtOnce_andStaysThroughEveryPull() {
        val p = real(3, 0); p.frame(); var gone = 0; assertTrue(p.run.cue!!.flat); p.each = { if (it.run.cue?.flat != true) gone++ }
        repeat(12) { p.tap(p.on("camp"), P3(.05f, .08f, .06f), .1f + .06f * it); p.wait(.3f) }; assertEquals(0, gone)
    }
    @Test fun itsStrength_risesWithEveryTry_andWithTime_andNeverFalls() {
        val p = real(3, 0); p.frame(); val s0 = p.run.cue!!.strength; assertEquals(tu.hintFrom, s0, .02f); var last = 0f; p.each = { val s = it.run.cue!!.strength; assertTrue("$last, then $s", s >= last && s <= 1f); last = s }
        p.wait(2f); val slow = last - s0; assertTrue("$slow", slow > .03f); val a = last; p.tap(p.on("camp"), P3(.03f, .1f, .05f)); assertTrue("a try: $a, then $last", last > a + tu.hintTry * .9f)
        repeat(8) { p.tap(p.on("camp")); p.wait(.4f) }; assertEquals(1f, last, 0f)
        val q = real(3, 0); q.wait(tu.hintGrow + 1f); assertEquals("by time alone", 1f, q.run.cue!!.strength, 0f)
    }
    @Test fun anOpenPalmNearIt_putsItOutAtOnce_andItIsBackAsStrongAsBefore() {
        val p = real(3, 0); p.wait(3f); repeat(3) { p.tap(p.on("camp")); p.wait(.3f) }; val s = p.run.cue!!.strength; val c = p.on("camp").at
        p.open(c + P3(.10f, .05f, .22f)); p.frame(); assertEquals("nobody has stepped on yet", 0, p.run.palm?.aboard ?: 0); assertEquals(0f, p.run.cue!!.strength, 0f)
        p.open(null); p.rest(1); p.frame(); assertTrue(p.run.cue!!.strength >= s)
    }
    @Test fun whereNoRopeCanWork_theRingDoesNotLight_andGivesOneRopeOnly() {
        val p = real(3, 0); p.each = { val h = it.run.hover; assertTrue("lights ${h?.id}", h == null || h.target != Target.Anchor) }
        p.look = p.away; p.at[1] = p.on("camp").at; p.wait(.3f); p.rest(1); p.lookAt(p.on("camp").at); p.wait(.3f)
        assertEquals("the first shows that it springs back", Grab.Pull, p.tap(p.on("camp"), P3(.05f, .1f, .05f))); assertEquals(1, p.all<Event.Recoiled>().size)
        repeat(5) { assertEquals(Grab.Nothing, p.tap(p.on("camp"), P3(.05f, .1f, .05f))); assertNull(p.run.pull) }; assertEquals(1, p.all<Event.Recoiled>().size)
    }
    @Test fun whereARopeCanWork_ringsLightAndGive_asBefore() {
        val p = real(3, 1); p.look = p.away; val a = p.trek.todo!!.first; assertFalse(p.trek.byHand); p.at[1] = a.at; p.frame(); assertEquals(Target.Anchor, p.run.hover!!.target); p.rest(1)
        repeat(4) { assertEquals(Grab.Pull, p.tap(a, P3(.03f, .1f, .05f))) }; assertNotNull(p.tie(a.at, p.trek.todo!!.second.at))
    }
    @Test fun aShortLookAndPinchOfTheSystem_callsTheCarvedHand_andTheFirstPinchDoes() {
        val p = real(3, 0); val c = p.on("camp"); p.lookAt(c.at); p.at[1] = c.at; p.frame(); p.run.point(1, c.at, p.eye, p.look); p.wait(.2f); p.release(1); p.frame(); p.rest(1)
        assertTrue(p.until(3f) { p.run.palm?.wooden == true }); assertTrue(p.until(6f) { p.run.palm!!.aboard == 6 })
        val t = p.on("turret"); p.lookAt(t.at); p.at[1] = t.at; p.frame(); p.run.point(1, t.at, p.eye, p.look); p.wait(.2f); p.release(1); p.frame(); assertTrue(p.until(12f) { p.run.leg == 1 })
    }
    @Test fun aLongPullOfTheSystem_callsNothing_butTheNextPinchDoes() {
        val p = real(3, 0); val c = p.on("camp").at
        fun pull(): Grab { p.lookAt(c); p.at[1] = c; p.frame(); val g = p.run.point(1, c, p.eye, p.look); p.slide(1, c + P3(.1f, .12f, .05f)); p.release(1); p.frame(); p.rest(1); return g }
        assertEquals(Grab.Pull, pull()); p.wait(.5f); assertNull(p.run.palm); assertEquals(Grab.Nothing, pull()); assertTrue(p.until(2f) { p.run.palm?.wooden == true })
    }
    @Test fun theirOwnPalm_takesThemOverFromTheCarvedHand_withoutAJump() {
        val p = real(3, 0); val c = p.on("camp"); p.lookAt(c.at); p.at[1] = c.at; p.run.point(1, c.at, p.eye, p.look); p.wait(.1f); p.release(1); p.rest(1); assertTrue(p.until(9f) { p.run.palm?.aboard == 6 }); p.wait(.6f)
        val was = Array(6) { p.run.climbers[it].at }; p.each = { for (k in it.run.climbers) { assertTrue("jumps ${k.at.to(was[k.id])}", k.at.to(was[k.id]) < .03f); was[k.id] = k.at } }
        val w = p.run.palm!!.at; p.open(w + P3(.04f, 0f, .05f)); assertTrue(p.until(1.5f) { p.run.palm?.wooden == false }); assertEquals(6, p.run.palm!!.aboard); assertEquals(1, p.run.palm!!.hand)
        p.wait(.5f); p.each = {}; p.bring(p.on("turret")); assertTrue(p.until(6f) { p.run.leg == 1 })
    }
    @Test fun aNewLeg_beginsWithAFaintHint() {
        val p = real(3, 0); repeat(8) { p.tap(p.on("camp")); p.wait(.2f) }; assertEquals(1f, p.run.cue!!.strength, 0f)
        p.bring(p.on("camp")); assertTrue(p.until(6f) { p.run.palm?.aboard == 6 }); p.bring(p.on("turret")); assertTrue(p.until(6f) { p.run.leg == 1 }); p.palm[1] = null; p.rest(1); assertTrue(p.until(12f) { p.run.cue?.kind == CueKind.GhostHand }); assertTrue("${p.run.cue!!.strength}", p.run.cue!!.strength < .5f)
    }

    @Test fun whoeverRepeatsWhatWorked_noticesTheHintOfEveryLegWithin10s() {
        val out = ArrayList<String>(); val bad = ArrayList<String>(); real(1, 0)
        for (l in Real.levels) for (leg in l.legs.indices) for (how in Pinch.values()) {
            var worst = 0f; var what = ""
            for (s in 1..4) {
                val p = real(l.id, leg); val r = Repeater(p, how, s); val ok = r.first(10f); val t = p.trek; if (r.after > worst || !ok) { worst = if (ok) r.after else 99f; what = r.noticed?.let { "${it.kind}${if (it.flat) " flat" else ""}" } ?: "${p.run.cue?.kind}" }
                if (!ok) bad += "${l.id} leg ${leg + 1} $how seed $s: cue ${p.run.cue?.kind}, todo ${t.todo?.let { it.first.key + "-" + it.second.key }}, by hand ${t.byHand}, fails ${t.fails}, ${r.ropes} of ${r.pinches}, ropes ${p.run.ropes.size}"
                else if (r.noticed!!.kind == CueKind.GhostHand && t.todo != null && r.noticed!!.flat != t.byHand && !t.carry.loaded) bad += "${l.id} leg ${leg + 1} $how seed $s: the wrong hint"
            }
            out += "${l.id}/${leg + 1} $how %.1f s $what".format(worst)
        }
        println("noticed at the latest: $out"); assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** What people do who try things and tie nothing: a rope carried from ledge to ledge and never let go, the same brought back, pinches at the climbers, at the ropes, and all of it in turn. */
    private enum class Habit { Held, Round, Climbers, Ropes, Mixed }
    /** Seconds from their first try until a hint is there, without the time in which nothing can be done; at most [most]. */
    private fun Player.wander(habit: Habit, how: Pinch, seed: Int, most: Float): Float {
        val rnd = Random(seed); val t = trek; var waits = 0f; each = { if (t.idling) waits += dt }; val seen = { run.cue.let { it != null && it.kind != CueKind.Coil } }; val done = { seen() || waits >= most || run.time > 60f }
        fun pinch(q: P3): Grab { if (how == Pinch.Near) at[1] = q else rest(1); look = if (how == Pinch.Near) away else (q - eye).unit(); frame(); return if (how == Pinch.System) { at[1] = q; run.point(1, q, eye, look) } else grab(1) }
        var n = rnd.nextInt(3)
        while (!done()) {
            when (if (habit == Habit.Mixed) Habit.values()[1 + n++ % 3] else habit) {
                Habit.Climbers -> { val c = t.party.all[rnd.nextInt(t.party.all.size)]; pinch(c.at); wait(.2f); release(1); wait(.8f) }
                Habit.Ropes -> { val r = t.w.cords.filter { !it.waste }.randomOrNull(rnd); if (r == null) pinch(t.gather.at + P3(.1f, .3f, .2f)) else pinch(r.at(.5f)); wait(.3f); release(1); wait(.7f) }
                else -> {
                    val a = t.gather; val g = pinch(a.at); val to = t.anchors.filter { it !== a }.shuffled(rnd); var k = 0
                    if (g == Grab.Pull) while (!done() && run.pull != null && (habit == Habit.Held || k < 4)) { val b = to[k++ % to.size]; look = if (how == Pinch.Near) away else (b.at - eye).unit(); if (how == Pinch.Near) at[1] = b.at; until(.8f) { done() } }
                    if (done()) break
                    if (how == Pinch.Near) at[1] = a.at; look = if (how == Pinch.Near) away else (a.at - eye).unit(); until(.6f) { done() }; if (done()) break; release(1); wait(.4f)
                }
            }
            if (run.result != null) break
        }
        return if (seen()) waits else 99f
    }
    @Test fun whoeverTriesLedgeAfterLedge_seesAHintWithin10s_whateverTheyDoInBetween() {
        real(1, 0); fun worst(with: Tuning): Map<String, Float> {
            val out = LinkedHashMap<String, Float>(); for (l in Real.levels) for (leg in l.legs.indices) for (how in Pinch.values()) for (h in Habit.values()) for (s in 1..3) { val p = real(l.id, leg, with); val t = p.wander(h, how, s, TRIES); val k = "${l.id}/${leg + 1} $how $h"; out[k] = maxOf(out[k] ?: 0f, t) }; return out
        }
        val before = worst(tu.copy(trekTry = 1e9f)); assertTrue("without the rule a rope held out keeps the hint away", before.any { it.key.endsWith("Held") && it.value > TRIES })
        val now = worst(tu); println("tries until a hint, slowest: ${now.entries.sortedByDescending { it.value }.take(12)}"); val bad = now.filter { it.value > TRIES }; assertTrue("${bad.size} of ${now.size}: $bad", bad.isEmpty())
    }

    @Test fun aShortPullIntoTheRockBesideThem_springsBack_andTheCoilStaysWhole() {
        fun pulls(with: Tuning): Player { val p = real(4, 0, with); val c = p.on("camp"); for (i in 0..15) p.tap(c, P3(.2f * kotlin.math.cos(i * .4f), .2f * kotlin.math.sin(i * .4f), -.06f), .3f); return p }
        assertTrue("without the rule the same pulls drive pegs", pulls(tu.copy(pegLeast = 0f)).all<Event.Tied>().any { it.tie == Tie.Peg })
        val p = pulls(tu); assertEquals(0, p.all<Event.Tied>().size); assertEquals(0, p.all<Event.Wasted>().size); assertEquals(p.run.level!!.legs[0].coil, p.run.meter, 0f)
    }
    @Test fun whoHangs_isShownWithALift_andCopyingItHelps() {
        val p = real(4, 0); assertNotNull(p.hand("camp", "gap")); assertTrue(p.until(25f) { p.run.climbers.any { it.state == ClimberState.Dangle } }); assertTrue(p.until(tu.hangHint + .5f) { p.run.cue?.kind == CueKind.Anchor })
        val c = p.run.cue!!; assertEquals(Shows.Lift, p.run.shows(c)); p.look = p.away; p.at[1] = c.at; p.frame(); assertEquals(Grab.Lift, p.grab(1)); p.slide(1, c.to!!); p.release(1); p.rest(1); assertTrue(p.run.climbers.none { it.state == ClimberState.Dangle })
    }
    /** Whole expeditions by nothing but short pulls and the motions the hints show, by hand, from afar and by the system's pinch: every picture must be the gesture that works. */
    @Test fun whoeverKnowsNothing_andCopiesTheHints_getsThroughEveryExpedition() {
        real(1, 0); val bad = ArrayList<String>(); val all = HashMap<String, MutableList<Repeater.Copy>>(); val times = ArrayList<String>()
        for (l in Real.levels) for (how in Pinch.values()) for (s in 1..SEEDS) {
            val p = real(l.id, 0); val r = Repeater(p, how, s); val ok = r.climb(MOST); val at = "${l.id} $how seed $s"
            times += "$at %.0f s".format(p.run.time); if (!ok) bad += "$at: leg ${p.run.leg + 1} after %.0f s, day ${p.run.daylight}, cue ${p.run.cue?.kind}, last ${r.copies.takeLast(4).map { "${it.shows} ${it.note} ${it.worked}" }}".format(p.run.time)
            for (c in r.copies) all.getOrPut("${l.id}/${c.leg + 1} ${c.shows} $how") { ArrayList() } += c
        }
        for (k in all.keys.sorted()) { val v = all.getValue(k); println("TABLE $k: worked ${v.count { it.worked }} of ${v.size}, noticed after %.1f s (worst %.1f)".format(v.map { it.waited }.sorted()[v.size / 2], v.maxOf { it.waited }) + v.firstOrNull { !it.worked }?.let { ", failed e.g. at ${it.note}" }.orEmpty()) }
        println("times $times"); for (b in bad) println("BAD $b"); assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
    private companion object { const val SEEDS = 4; /** Seconds of trying until a hint must be there. */ const val TRIES = 10f; const val MOST = 300f }
}
