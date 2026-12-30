package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** Two Left (design/small-stories.md, B 3) from the camp to the flag, both ways, and what the player's hand changes in it. */
class TwoLeftTest {
    companion object {
        const val DT = 1f / 72f
        val EYE = P3(0.05f, 0.45f, 0.65f)
        /** Where the rules have them on a ledge (sim/Party.kt, slot): two rows of three, millimeters. */
        private val SLOTS = listOf(-50f to 20f, -10f to 20f, 30f to 20f, -30f to -20f, 10f to -20f, 50f to -20f)
        /** And in the camp (sim/Troop.kt, CAMP). */
        private val CAMP = listOf(30.1f to -13.7f, -43.4f to 34.1f, 1.8f to -17.1f, 61.4f to -8.7f, -59.2f to 39.3f, 37.5f to -44.2f)
        fun home(i: Int) = P3(CAMP[i].first * 0.001f, 0f, CAMP[i].second * 0.001f)
        fun slot(i: Int) = P3(SLOTS[i].first * 0.001f, 0f, SLOTS[i].second * 0.001f)
    }
    class Shelf(override val id: Int, override val key: String, override val at: P3, override val flag: Int = 0) : Anchor { override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val planted = false }
    class Cord(override val a: Anchor, override val b: Anchor) : Rope {
        override val id = 1; override val fixed = false; override val loose = false; override val held = false; override val exposure = 1f; override val sway = 0f; override val tug = 0f; override val length = 0.4f; override val steepest = 0f; override val climbable = true
        override fun slope(t: Float) = 0f; override fun point(t: Float, out: FloatArray, o: Int) { val p = a.at + (b.at - a.at) * t; out[o] = p.x; out[o + 1] = p.y; out[o + 2] = p.z }
    }
    class Reach(override val from: Anchor, override val end: P3, override val target: Anchor?) : Pull {
        override val hand = 1; override val far = false; override val taut = false; override val tie = if (target == null) Tie.Recoil else Tie.Anchor; override val ledge: Spot? = null; override val ghost: Line? = null
        override val length = 0.3f; override val steepest = 0f; override val climbable = true; override fun slope(t: Float) = 0f; override fun point(t: Float, out: FloatArray, o: Int) { val p = from.at + (end - from.at) * t; out[o] = p.x; out[o + 1] = p.y; out[o + 2] = p.z }
    }
    class Play(men: List<Man>, private val camp: Anchor, private val low: Anchor) : Run by Fake(men) {
        override var leg = 0; override var level: Level? = null; override var anchors: List<Anchor> = emptyList(); override var fork: Fork? = null; override var chose = 0
        override var pull: Pull? = null; override var ropes: List<Rope> = emptyList(); override var gust = Gust(GustStage.None, 0f, 1, 0f); override var result: Result? = null; override var basket: Basket? = null
        override val coilOn: Anchor get() = if (leg == 0) camp else low
    }
    /** Camp, a first flag, a fork to the left and right of it, its flag, the summit. [flip]: the leading way goes to the left. */
    class Hill(own: Hand = Hand.Own, flip: Boolean = false, tale: Int = if (own == Hand.Own) Figure.CORA else -1, val eye: P3 = EYE) {
        val s = if (flip) -1f else 1f
        val camp = Shelf(0, "camp", P3.ZERO); val low = Shelf(1, "low", P3(0f, 0.10f, -0.05f), 1); val one = Shelf(2, "one", P3(0.17f * s, 0.18f, -0.08f)); val two = Shelf(3, "two", P3(-0.17f * s, 0.19f, -0.08f)); val high = Shelf(4, "high", P3(0f, 0.28f, -0.12f), 2); val summit = Shelf(5, "summit", P3(0.02f, 0.38f, -0.16f), 3)
        val men = List(6) { Man(it, at = home(it)) }
        val run = Play(men, camp, low)
        val c = Cast(Kit.rigs); val seen = Array(6) { LinkedHashSet<Deed>() }; var worst = 0f; private val was = arrayOfNulls<P3>(6); var time = 0f
        init { val all = listOf(camp, low, one, two, high, summit); run.anchors = all
            run.level = Level(0, "", emptySet(), Sky.Dawn, 3, all.map { LedgeSpec(it.key, it.at) }, emptyList(), listOf(Leg("low", 1f, listOf("low")), Leg("high", 1f, listOf("one", "high"), fork = "two"), Leg("summit", 1f, listOf("summit"))))
            c.worn = { if (it == Figure.EVAN) Worn(hand = own) else Worn.NONE }; c.due = { tale } }
        fun tick() { time += DT; c.step(run, DT, eye.x, eye.y, eye.z); for (f in c.figures) if (f.id < 6) { c.tale(f.id)?.let { seen[f.id] += it }; val p = P3(f.x, f.y, f.z); was[f.id]?.let { worst = max(worst, it.to(p) / DT) }; was[f.id] = p } }
        fun run(s: Float, look: () -> Unit = {}) { for (i in 0 until (s / DT).toInt()) { tick(); look() } }
        fun until(limit: Float, what: () -> Boolean): Boolean { var s = 0f; while (s < limit) { if (what()) return true; tick(); s += DT }; return what() }
        /** All of them are on [a], where the rules have them. */
        fun on(a: Shelf) { for (m in men) m.at = a.at + slot(m.id); was.fill(null) }
        /** On the ledge before the fork; [camp]: what was in the camp has been told, or a hand has been at the rope. */
        fun before(camp: Boolean = true) { run.leg = 1; run.fork = Fork(low, one, two, 0); on(low); if (camp) { run.pull = Reach(low, low.at, null); tick(); run.pull = null } }
        fun tie(way: Int) { run.fork = Fork(low, one, two, way); run.ropes = listOf(Cord(low, if (way == 1) one else two)); run.pull = null }
        fun over(way: Int) { on(if (way == 1) one else two) }
        fun flag(way: Int) { run.fork = null; run.leg = 2; run.chose = way; on(high) }
        val hand get() = c.figures[Figure.EVAN].let { it.hand ?: it.worn.hand }
        fun deed(id: Int) = c.tale(id)
    }

    @Test fun step_camp_sheGoesRoundHimAndTheHandIsBare() {
        val h = Hill(); assertTrue(h.until(12f) { h.c.two.part == Story.Part.None && h.time > 1f }); assertEquals(Hand.Bare, h.hand)
        assertTrue("${h.seen[Figure.EVAN]}", h.seen[Figure.EVAN].containsAll(listOf(Deed.Hide, Deed.Look, Deed.Shrug))); assertTrue("${h.seen[Figure.CORA]}", h.seen[Figure.CORA].containsAll(listOf(Deed.Peek, Deed.Gape))); assertTrue("${h.worst} m/s", h.worst < 0.6f); assertNull(h.c.lark)
    }
    /** A rope in the hand does not keep them from it, and one that is tied not before they are wanted. */
    @Test fun step_camp_goesOnWithTheRopeInHandAndTied() {
        val h = Hill(); h.run.pull = Reach(h.camp, P3(0.05f, 0.05f, 0f), null); assertTrue(h.until(4f) { h.deed(Figure.CORA) == Deed.Peek && h.c.two.plays }); h.run.pull = null; h.run.ropes = listOf(Cord(h.camp, h.low)); h.run(1f); assertTrue(h.c.two.plays)
        assertTrue(h.until(8f) { h.c.two.part == Story.Part.None }); assertTrue(Deed.Gape in h.seen[Figure.CORA]); assertTrue(Deed.Shrug in h.seen[Figure.EVAN])
        h.before(camp = false); h.run(3.6f); assertEquals("told once", Deed.Tug, h.deed(Figure.CORA))
    }
    /** Who sets out before it is told sees it on the ledge before the fork; a hand at the rope there makes room for the choice. */
    @Test fun step_quickPlayer_theCampsSceneComesBeforeTheFork() {
        for (pulls in listOf(false, true)) { val h = Hill(); h.run.ropes = listOf(Cord(h.camp, h.low)); h.run(1f); assertFalse(Deed.Peek in h.seen[Figure.CORA]); h.before(camp = false); h.run.ropes = emptyList()
            var out = 0f; assertTrue(h.until(6f) { h.deed(Figure.CORA) == Deed.Peek && h.c.two.plays }); assertEquals(Story.Part.Camp, h.c.two.part)
            if (pulls) { h.run.pull = Reach(h.low, h.one.at, h.one); h.run(DT * 1.5f); assertEquals(Story.Part.Open, h.c.two.part); h.run.pull = null; h.run(0.2f); assertEquals(Story.Part.Open, h.c.two.part) }
            else { assertTrue(h.until(9f) { for (id in listOf(Figure.CORA, Figure.EVAN)) { val f = h.c.figures[id]; if (h.time > 1.5f) out = max(out, max(kotlin.math.abs(f.x - h.low.at.x) - 0.072f, kotlin.math.abs(f.z - h.low.at.z) - 0.045f)) }; h.c.two.part == Story.Part.Open }); assertTrue(Deed.Gape in h.seen[Figure.CORA]); assertTrue("$out m off the ledge", out <= 0f) }
            assertTrue(h.until(5f) { h.deed(Figure.CORA) == Deed.Tug }) }
    }
    /** In every scene but the camp's walk round him, nobody stands in anybody. */
    @Test fun step_scenes_nobodyStandsInAnybody() {
        for (way in 1..2) for (flip in listOf(false, true)) { val h = Hill(flip = flip); var least = 1f; var who = ""
            fun look(what: String) { for (a in h.c.figures) for (b in h.c.figures) if (a.id < b.id && b.id < 6) { val d = kotlin.math.hypot(a.x - b.x, a.z - b.z); if (d < least) { least = d; who = "$what: ${Rig.NAMES[a.id]} in ${Rig.NAMES[b.id]}" } } }
            h.before(); h.run(1.5f); h.run(4f) { look("fork") }; h.tie(way); h.over(way); h.run(1.2f); h.run(3f) { look("ledge $way") }; h.run(4f); h.flag(way); h.run(1.2f); h.run(2.5f) { look("flag $way") }
            assertTrue("$who, $least m", least > 0.019f) }
    }
    @Test fun step_beforeTheFork_eachThrowsToTheirOwnLedge_andAgain() {
        for (flip in listOf(false, true)) { val h = Hill(flip = flip); h.before(); h.run(3.6f); assertTrue(h.c.two.visible); assertEquals(Deed.Tug, h.deed(Figure.CORA)); assertEquals(Deed.Tug, h.deed(Figure.EVAN))
            val c = h.c.figures[Figure.CORA]; val e = h.c.figures[Figure.EVAN]; assertTrue("each on their side", (c.x - e.x) * h.s > 0.05f)
            var lobs = 0; var was = false; h.run(24f) { val now = h.deed(Figure.CORA) == Deed.Lob; if (now && !was) lobs++; was = now }; assertEquals(1, lobs) }
    }
    @Test fun step_ropeOnItsWay_thatOneHopsAndTheOtherSinks() {
        val h = Hill(); h.before(); h.run(3.6f); h.run.pull = Reach(h.low, h.low.at + P3(0.02f, 0.02f, 0.02f), null); h.run(0.2f); assertEquals(Deed.Tug, h.deed(Figure.CORA))
        h.run.pull = Reach(h.low, h.one.at + P3(-0.05f, 0f, 0f), null); h.run(0.2f); assertEquals(Deed.Hop, h.deed(Figure.CORA)); assertEquals(Deed.Sink, h.deed(Figure.EVAN))
        h.run.pull = Reach(h.low, h.two.at, h.two); h.run(0.2f); assertEquals(Deed.Sink, h.deed(Figure.CORA)); assertEquals(Deed.Hop, h.deed(Figure.EVAN))
        h.run.pull = null; h.run(0.2f); assertEquals(Deed.Tug, h.deed(Figure.CORA))
    }
    @Test fun step_corasLedge_itIsKnittedAndFits() {
        val h = Hill(); h.before(); h.run(3.6f); h.tie(1); h.run(0.3f); assertNull("let go", h.deed(Figure.CORA)); assertEquals(Hand.Bare, h.hand); h.over(1); assertTrue(h.until(3f) { h.deed(Figure.CORA) == Deed.Fit }); assertEquals(Deed.Fit, h.deed(Figure.EVAN))
        h.run(TwoLeft.KNITTED + 0.1f); assertEquals(Hand.Knitted, h.hand); assertTrue(Deed.Stitch in h.seen[Figure.CORA]); assertTrue(h.until(4f) { h.deed(Figure.CORA) == null }); h.flag(1); assertTrue(h.until(3f) { h.deed(Figure.EVAN) == Deed.Thumb }); h.run(2f); assertEquals(0f, h.c.two.roll, 0f); assertFalse(Deed.Turn in h.seen[Figure.CORA])
        h.run(4f); assertNull(h.deed(Figure.EVAN)); assertEquals(Hand.Knitted, h.hand)
    }
    @Test fun step_evansLedge_theThumbPointsDownUntilSheTurnsIt() {
        val h = Hill(); h.before(); h.run(3.6f); h.tie(2); h.over(2); assertTrue(h.until(3f) { h.deed(Figure.EVAN) == Deed.Don }); h.run(TwoLeft.PUTS + 0.1f); assertEquals(Hand.Left, h.hand); h.run(5f); h.flag(2)
        assertTrue(h.until(3f) { h.deed(Figure.EVAN) == Deed.Thumb }); h.run(0.8f); assertEquals(0f, h.c.two.roll, 0f); assertTrue(h.until(3f) { h.c.two.roll > 3.1f }); assertEquals(Deed.Turn, h.deed(Figure.CORA)); h.run(4f); assertEquals(Hand.Left, h.hand)
    }
    /** The headset draws them all in one mesh (view/PeakView, FIGURES): yarn, wool and mitten have room in it, with everything on that they can wear. */
    @Test fun write_withTheYarn_fitsTheMesh() {
        val h = Hill(); h.c.worn = { Worn(true, 2) }; val b = Batch(6000); var most = 0
        fun look() { b.begin(); b.eye(EYE.x, EYE.y, EYE.z); for (f in h.c.figures) if (f.visible) f.write(b); most = max(most, b.count) }
        h.run(2f) { look() }; h.before(); h.run(5f) { look() }; h.tie(2); h.run(0.5f) { look() }; h.over(2); h.run(5f) { look() }; h.flag(2); h.run(5f) { look() }
        println("Two Left: at most $most quads"); assertTrue("$most", most < 3100)
    }
    /** Who is quicker than the scenes still gets what was chosen, and whoever is wanted is free in that frame. */
    @Test fun step_quickPlayer_nobodyWaitsAndTheHandIsRight() {
        val h = Hill(); h.before(); h.run(0.4f); h.tie(2); h.run(DT * 1.5f); assertNull(h.deed(Figure.EVAN)); h.over(2); h.run(1f); h.men[Figure.EVAN].state = ClimberState.Walk; h.men[Figure.EVAN].rope = 1; h.run(DT * 1.5f); assertNull(h.deed(Figure.EVAN)); assertNull(h.deed(Figure.CORA)); assertEquals(Hand.Bare, h.hand)
        h.men[Figure.EVAN].state = ClimberState.Wait; h.men[Figure.EVAN].rope = -1; h.flag(2); h.run(DT * 1.5f); assertEquals(Hand.Left, h.hand)
    }
    @Test fun step_gust_theThingsAreGoneAndComeAgain() {
        val h = Hill(); h.before(); h.run(3.6f); h.run.gust = Gust(GustStage.Warn, 0f, 1, 1f); h.run(DT * 1.5f); assertNull(h.deed(Figure.CORA)); h.run(0.5f); assertFalse(h.c.two.visible); h.run.gust = Gust(GustStage.None, 0f, 1, 0f); h.run(4f); assertTrue(h.c.two.visible)
    }
    /** A state and what is played in it share one number ([Figure.ACTS]): one deed too many and it shows the pose of another. */
    @Test fun deeds_allHaveTheirOwnPose() = assertTrue("${Deed.entries.size}", Deed.entries.size + Figure.DEEDS <= Figure.ACTS)
    @Test fun step_storyIsOver_theMountainTellsItNoMore() {
        val h = Hill(Hand.Knitted); h.run(3f); assertFalse(Deed.Hide in h.seen[Figure.EVAN]); h.before(); h.run(5f); assertFalse(h.c.two.visible); assertFalse(Deed.Lob in h.seen[Figure.CORA]); assertEquals(Hand.Knitted, h.hand)
    }
}
