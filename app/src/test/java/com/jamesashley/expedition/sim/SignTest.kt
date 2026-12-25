package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test

/** What the run says of itself so that a stranger can read it (full-game-rules.md): the used rope, the refused rope, the ring, the calm round Hob, the first light. */
class SignTest {
    private val tu = Tuning()
    private fun Player.pull(from: String, to: String, gaze: Boolean) = if (gaze) gaze(from, to) else hand(from, to)

    // ---- a used rope is taken back ----

    private val cold = ledges("camp -32 9 18", "floe -8 14 20 Ice", "rock 16 20 20")
    private fun icy(with: Tuning = tu) = trek(level(cold, listOf(Leg("rock", .32f, listOf("floe", "rock"))), setOf(Idea.Ice)), tu = with)
    /** Does what the hand of light does, no more: pinch at one end of the way, open at the other. */
    private fun Player.copy(c: Cue, gaze: Boolean = false) { if (gaze) lookAt(c.at) else at[1] = c.at; frame(); assertEquals(Grab.Hold, grab(1)); slide(1, at[1] + (c.to!! - c.at)); release(1); rest(1); look = away; frame() }

    @Test fun theUsedRope_isShownBeforeAllAreOver_towardThem_andCopyingTheHandIsEnough() {
        for (gaze in listOf(false, true)) {
            val p = icy(); val r = p.pull("camp", "floe", gaze)!!; assertTrue("$gaze ${p.run.cue?.kind}", p.until(12f) { p.run.cue?.kind == CueKind.Rope }); val c = p.run.cue!!; assertFalse("not after they are stuck", p.allAt("floe")); assertTrue("it glows ${r.wasted}", r.wasted > 0f)
            assertNull("one thing at a time", p.run.mark); assertTrue("toward them", c.to!!.to(p.on("floe").at) < c.at.to(p.on("floe").at)); assertTrue("${c.at.to(c.to!!)}", c.at.to(c.to!!) >= tu.takeBack)
            p.each = { for (x in it.run.climbers) if (x.rope == r.id) assertTrue("nobody loses it from under them", r in it.run.ropes) }
            p.copy(c, gaze); assertTrue("comes in, ${r.wasted} ${(r as Cord).asked} ${r.held}", p.until(4f) { r !in p.run.ropes }); assertTrue("all over ${p.run.climbers.map { it.state }}", p.allAt("floe")); assertEquals(1, p.all<Event.TakenBack>().size); assertEquals(0, p.all<Event.Recoiled>().size)
            assertEquals("gaze $gaze", "rock", p.run.mark!!.key); assertNotNull(p.pull("floe", "rock", gaze)); assertNull(p.run.mark); assertTrue(p.until(30f) { p.run.result != null }); assertEquals(0, p.all<Event.Fell>().size)
        }
    }
    @Test fun theCoil_isWhereTheyStand_andGrowsAsTheRopeComesIn() {
        val p = icy(); val r = p.hand("camp", "floe")!!; assertTrue(p.until(12f) { p.run.cue?.kind == CueKind.Rope }); assertEquals("floe", p.run.coilOn.key); assertEquals(0f, p.run.reel, 0f)
        p.copy(p.run.cue!!); assertTrue(p.until(4f) { r !in p.run.ropes }); p.frame(); val a = p.run.reel; assertTrue("$a of ${r.length}", a > r.length * .9f); p.wait(tu.reelTime / 2); assertEquals(r.length / 2, p.run.reel, .03f); p.wait(tu.reelTime / 2 + .05f); assertEquals(0f, p.run.reel, 0f)
        assertEquals("the rules have it all at once", .32f, p.run.meter, 1e-4f)
    }
    @Test fun theFirstOne_waitsLongerForAHand_thanTheOnesAfterIt() {
        fun off(p: Player, r: Rope): Float { assertTrue(p.until(20f) { r !in p.run.ropes || r.wasted > .1f }); val t = p.run.time; assertTrue(p.until(20f) { r !in p.run.ropes }); return p.run.time - t }
        val p = icy(); val first = off(p, p.hand("camp", "floe")!!); assertEquals(tu.iceFirst * .9f, first, .3f)
        val all = ledges("camp -32 9 18", "floe -8 14 20 Ice", "rock 16 20 20", "far 40 26 20"); val q = trek(level(all, listOf(Leg("far", .32f, listOf("floe", "rock", "far"))), setOf(Idea.Ice)))
        val a = q.hand("camp", "floe")!!; assertTrue(q.until(12f) { q.run.cue?.kind == CueKind.Rope }); q.copy(q.run.cue!!); assertTrue(q.until(4f) { a !in q.run.ropes }); val next = off(q, q.hand("floe", "rock")!!); assertEquals(tu.iceWaste * .9f, next, .3f)
    }

    // ---- a refused rope ----

    private val short = level(ledges("camp -28 6 18", "knee 8 14 20", "east 32 30 12", "top 0 54 4"), listOf(Leg("knee", .6f, listOf("knee")), Leg("top", .8f, listOf("east", "top"))))
    @Test fun tooLong_saysSo_whoMayTryIt_andLightsTheNearerLedge() {
        val far = level(ledges("camp -38 6 18", "knee -14 14 20", "east 10 24 16", "top 38 40 10"), listOf(Leg("knee", .5f, listOf("knee")), Leg("top", .48f, listOf("east", "top"))))
        for (gaze in listOf(false, true)) {
            val p = trek(far, leg = 1); assertNull(p.run.mark); assertNull(p.pull("knee", "top", gaze)); val e = p.all<Event.Recoiled>().single(); assertEquals("gaze $gaze", Refused.TooLong, e.why); assertEquals(p.on("top").at, e.to); assertTrue(e.climber in 0..5)
            assertEquals("lit in the same moment", "east", p.run.mark!!.key); p.wait(1f); assertEquals("east", p.run.mark!!.key); assertTrue("nobody waits", p.run.climbers.all { it.state == ClimberState.Wait }); assertNotNull(p.pull("knee", "east", gaze)); assertNull(p.run.mark)
        }
    }
    @Test fun rockInTheWay_saysSo() {
        val a = FIRST.ledge("knee").at; val b = FIRST.ledge("east").at; val p = trek(FIRST, Rocks(FOOT.z - .12f, listOf((a + b) * .5f to .05f)), 1); for (gaze in listOf(false, true)) assertNull(p.pull("knee", "east", gaze)); assertEquals(listOf(Refused.Rock, Refused.Rock), p.all<Event.Recoiled>().map { it.why })
    }
    @Test fun aRopeThoughtBetterOf_isNoRefusal() {
        val p = trek(FIRST, leg = 1); val a = p.on("knee").at; p.look = p.away; p.at[1] = a; p.frame(); p.grab(1); p.slide(1, a + P3(.1f, .1f, .05f)); p.slide(1, a); p.wait(.3f); p.release(1); p.frame(); assertNull(p.all<Event.Recoiled>().single().why); assertNull(p.run.mark)
        p.at[1] = a; p.frame(); p.grab(1); p.slide(1, a + P3(.1f, .1f, .05f)); p.run.cancel(); p.frame(); assertNull(p.all<Event.Recoiled>().last().why); assertNull(p.run.mark)
    }
    /** The first minute's lesson: straight to the summit. The nearer ledge is lit at once, no hand grabs at the red rope, and it is off a moment after the tug. */
    @Test fun tooSteep_theNearerLedgeIsLitAtOnce_andTheRopeIsOffSoonAfterTheTug() {
        fun run(with: Tuning): Float {
            val p = trek(short, leg = 1, tu = with); p.each = { assertTrue("no hand at the red rope", it.run.cue?.kind != CueKind.Rope) }; val r = p.hand("knee", "top")!!; assertFalse("steep", r.climbable); assertEquals("east", p.run.mark!!.key); assertTrue("spoils the way", p.all<Event.Wasted>().isNotEmpty())
            val t = p.run.time; assertTrue("off", p.until(14f) { r !in p.run.ropes }); val off = p.run.time - t; assertEquals(1, p.all<Event.TooSteep>().size); assertEquals("east", p.run.mark!!.key); assertNotNull(p.hand("knee", "east")); assertTrue("to the east", p.until(40f) { p.allAt("east") }); assertNotNull(p.hand("east", "top")); assertTrue(p.until(30f) { p.run.result != null }); return off
        }
        val quick = run(tu); val slow = run(tu.copy(tryTime = 6f)); println("\nthe red rope is off after $quick s; with a longer try $slow s"); assertTrue("$quick", quick <= tu.tryTime + 1.5f); assertTrue(quick < slow)
        val p = trek(short, leg = 1); val r = p.hand("knee", "top")!!; assertTrue(p.until(9f) { p.all<Event.TooSteep>().isNotEmpty() }); val t = p.run.time; assertTrue(p.until(9f) { r !in p.run.ropes }); assertTrue("${p.run.time - t}", p.run.time - t <= tu.tryTime + .2f)
    }

    // ---- the ring, and the flag that is too far ----

    @Test fun everyHintThatLeadsToALedge_hasItsRingThere_onEveryLeg() {
        val bad = ArrayList<String>(); var seen = 0
        for (l in Real.levels) for (leg in l.legs.indices) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top)), leg); p.each = { val c = it.run.cue; val to = c?.to; val m = it.run.mark
                if (c != null && c.kind != CueKind.Rope && to != null && it.run.anchors.any { a -> a.at == to }) { seen++; if (m?.at != to) bad += "${l.id}/${leg + 1} ${c.kind}: ring ${m?.key}" }
                if (c?.kind == CueKind.Coil && m == null) bad += "${l.id}/${leg + 1}: none at the coil" }
            var n = 0; while (p.trek.leg == leg && p.run.result == null && n++ < 12) { p.look = p.away; p.wait(9f); if (!p.next()) break }
        }
        assertTrue(bad.distinct().take(12).joinToString("\n"), bad.isEmpty()); assertTrue("$seen", seen > 1000)
    }
    @Test fun aFlagTheyCannotReachYet_isDimmer_untilTheyCan() {
        val p = trek(short, leg = 1); assertTrue(p.on("top").distant); assertFalse(p.on("knee").distant); assertNotNull(p.hand("knee", "east")); assertTrue(p.until(20f) { p.allAt("east") }); assertFalse(p.on("top").distant)
        assertNotNull(p.hand("east", "top")); assertTrue(p.until(30f) { p.run.result != null }); assertTrue(p.run.anchors.none { it.distant })
        val q = trek(short); assertFalse("one rope away", q.on("knee").distant)
        for ((l, leg) in listOf(1 to 1, 2 to 2, 5 to 1)) { val v = Real.levels.first { it.id == l }; val x = trek(v.placed(FOOT, 0f), Real.rock(v, Stand(FOOT, 0f, Base.Top)), leg); assertTrue("$l", x.on(v.legs[leg].goal).distant) }
    }

    // ---- Hob ----

    private val high = ledges("camp -38 11 19", "gap 38 19 17")
    private fun stormy() = trek(level(high, listOf(Leg("gap", 1.6f, listOf("gap"), basket = true)), setOf(Idea.Haul, Idea.Wind), haul = Haul("gap", "camp")))
    @Test fun whileTheBasketIsHauled_noGustComes_andWhatBlowsEnds() {
        val q = stormy(); q.hand("camp", "gap"); assertTrue("without a hand on it the wind blows", q.until(20f) { q.run.gust.stage != GustStage.None }); assertFalse(q.run.calm)
        q.at[1] = q.run.basket!!.handle; q.frame(); assertEquals(Grab.Hold, q.grab(1)); q.frame(); assertTrue(q.run.calm); assertEquals(GustStage.None, q.run.gust.stage); assertEquals(1, q.all<Event.GustEnd>().size)
        val p = stormy(); p.hand("camp", "gap"); p.at[1] = p.run.basket!!.handle; p.frame(); assertEquals(Grab.Hold, p.grab(1)); p.slide(1, p.at[1] + P3(0f, -.3f, 0f)); val t = p.run.time
        p.each = { if (it.run.calm) { assertEquals(GustStage.None, it.run.gust.stage); assertEquals(99f, it.run.gustIn, 0f) } }
        p.wait(6f); assertTrue(p.run.calm); p.release(1); p.rest(1); p.wait(tu.haulCalm - .2f); assertTrue("between two pulls", p.run.calm); p.wait(.4f); assertTrue("${p.run.time - t}", !p.run.calm || p.trek.pullNow && !p.trek.party.anyOut)
    }
    @Test fun whileHobIsFound_itIsCalm() { val v = Real.levels.first { it.id == 8 }; val p = trek(v.placed(FOOT, 0f), Real.rock(v, Stand(FOOT, 0f, Base.Top)), 1); var n = 0; while (p.trek.leg == 1 && n++ < 6) p.next(); assertTrue(p.run.still > 0f); assertTrue(p.run.calm) }

    // ---- the first light ----

    private val dark = ledges("camp -32 9 18", "porch 0 14 20", "well 30 22 20")
    private fun night(vararg legs: Leg = arrayOf(Leg("porch", .5f, listOf("porch")), Leg("well", .5f, listOf("well"))), leg: Int = 0, sky: Sky = Sky.Night) = trek(level(dark, legs.toList(), setOf(Idea.Night), sky), leg = leg)
    @Test fun theLight_runsFromTheCampToTheLook_andSomethingAnswersThere_whereverItGoes() {
        val p = night(); p.lookAt(p.on("porch").at); p.frame(); val off = { k: String -> angle(p.eye, p.run.lantern!!.look, p.on(k).at) }
        assertTrue("begins at the camp: ${off("camp")}", off("camp") < 3f); p.wait(tu.nightRun); assertTrue(off("porch") < .1f)
        assertTrue(p.until(.3f) { p.run.lantern!!.answer != null }); assertEquals(p.on("porch").at, p.run.lantern!!.answer); p.frame(); assertTrue("one of them points there", p.run.climbers.any { it.pointing == p.on("porch").at }); assertTrue(p.run.lantern!!.since < .1f)
        p.lookAt(p.on("well").at); assertTrue("again, where they look now", p.until(1.6f) { p.run.lantern!!.answer == p.on("well").at }); p.wait(tu.nightAnswer + .1f); assertNull(p.run.lantern!!.answer)
        p.lookAt(p.on("porch").at); p.wait(3f); assertNull("the beat is over", p.run.lantern!!.answer); assertNotNull("nothing has waited for it", p.hand("camp", "porch"))
    }
    @Test fun whoLooksElsewhereAtFirst_isAnsweredWhenTheyLook_andNotByDay_orLater() {
        val p = night(); p.wait(12f); assertNull(p.run.lantern!!.answer); p.lookAt(p.on("porch").at); assertTrue(p.until(.5f) { p.run.lantern!!.answer != null })
        val q = night(leg = 1); q.lookAt(q.on("well").at); q.wait(3f); q.each = { assertNull(it.run.lantern?.answer) }; q.wait(2f)
    }
}
