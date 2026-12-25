package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

class CastTest {
    class Man(override val id: Int, override var state: ClimberState = ClimberState.Wait, override var at: P3 = P3(0f, 0f, 0f)) : Climber {
        override var clock = 0f; override var facing = P3(0f, 0f, 1f); override var slope = 0f; override var walked = 0f; override var rope = -1; override var ropeT = 0f; override var grip = 1f; override var left = 1f
        override var cheer = 0f; override var wave = 0f; override var pointing: P3? = null; override var gazing: P3? = null; override var front = false
    }
    class Fake(override var climbers: List<Climber>) : Run { override var leg = 0
        override var phase = Phase.Climb; override var still = 0f; override var time = 0f; override val daylight = 1f; override val meter = 1f; override val coil = 1f; var tied: Anchor? = null; override val coilOn: Anchor get() = tied ?: anchors.first(); var wires = emptyList<Rope>(); override val ropes get() = wires
        override var level: Level? = null; override var palm: Palm? = null; override var pull: Pull? = null; override var hover: Hover? = null; override var cue: Cue? = null; override var gust = Gust(GustStage.None, 0f, 1, 0f); override var result: Result? = null; override var anchors: List<Anchor> = emptyList(); override var basket: Basket? = null
        override fun way(flag: Int) = emptyList<Anchor>(); override fun drain(to: MutableList<Event>) {}
    }
    companion object { fun camp(id: Int = 1) = Level(id, "", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", P3.ZERO, P3(0f, 0f, 1f))), emptyList(), listOf(Leg("camp", 1f, emptyList()))) }
    private fun Cast.run(r: Run, s: Float) { for (i in 0 until (s * 72).toInt()) step(r, 1f / 72, 0f, 0.2f, 0.6f) }

    class Ice(override val at: P3, override val crack: Float) : Anchor { override val id = 1; override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }

    /** The head comes in: whoever is near holds the hat and the scarf goes away from the player; who is far along the mountain does not. */
    @Test fun step_playerLeansIn_nearOnesHoldTheirHats() {
        val c = Cast(Kit.rigs); val r = Fake(listOf(Man(0), Man(1, at = P3(0.03f, 0f, 0f)), Man(3, at = P3(0.7f, 0f, 0f))))
        fun go(a: Float, b: Float, s: Float) { val n = (s * 72).toInt(); for (i in 0 until n) c.step(r, 1f / 72, 0f, 0.1f, a + (b - a) * i / n) }
        go(0.7f, 0.7f, 1f); assertFalse(c.figures[0].windy); go(0.7f, 0.33f, 0.7f); go(0.33f, 0.33f, 0.4f)
        assertTrue(c.figures[0].windy && c.figures[1].windy); assertFalse(c.figures[3].windy); assertTrue(c.figures[0].windZ < -0.2f)
        // Ada's right mitten is at her hood.
        val m = FloatArray(3); c.figures[0].mitten(true, m, 0); assertTrue("mitten at ${m[1] * 1000} mm", m[1] > 0.018f)
        go(0.33f, 0.33f, 4f); assertFalse(c.figures[0].windy)
    }

    /** After the summit the cheer goes on in rounds, from the player's left to the right, and nobody looks glum between them. */
    @Test fun step_summitWon_cheersGoRoundAndAllBeam() {
        val men = List(6) { Man(it, at = P3(0.1f - 0.03f * it, 0f, 0f)) }; val r = Fake(men); val c = Cast(Kit.rigs); c.run(r, 1f)
        r.result = Result(3, BooleanArray(7) { it != 2 }, 0.5f, 60f, false)
        val first = FloatArray(6) { -1f }; var up = 0; var n = 0; var glum = 0
        for (i in 0 until 20 * 72) { c.step(r, 1f / 72, 0f, 0.2f, 0.6f); for (k in 0..5) { val f = c.figures[k]; if (f.cheer > 0f && first[k] < 0f) first[k] = i / 72f; if (k != 2 && i > 72) { n++; if (f.cheer > 0f) up++; if (f.face != Face.Joy) glum++ } } }
        // 5 stands farthest left.
        assertTrue(first.joinToString(), first[5] < first[4] && first[4] < first[3] && first[3] < first[1] && first[1] < first[0]); assertEquals("was not up there", -1f, first[2], 0f)
        assertTrue("${up * 100 / n}% of the time", up * 100 / n in 25..45); assertTrue("$glum of $n", glum < n / 50)
        r.result = Result(1, BooleanArray(7) { true }, 0f, 60f, true); c.run(r, 6f); assertTrue("dusk is no feast", c.figures.all { it.cheer == 0f && !it.glad })
    }

    @Test fun step_iceHaulAndBasket_haveTheirOwnPose() {
        val r = Fake(listOf(Man(0, at = P3(0.03f, 0f, 0f)), Man(1, at = P3(0.4f, 0f, 0f)), Man(6, ClimberState.Ride, P3(0.4f, -0.1f, 0.1f)))); val c = Cast(Kit.rigs)
        r.anchors = listOf(Ice(P3(0f, 0f, 0f), 0.4f)); r.basket = Basket(0.5f, P3(0.4f, -0.112f, 0.1f), P3(0.4f, 0.13f, 0.085f), P3.ZERO, 0.5f, true); c.run(r, 1.5f)
        // The first on it listens to the ice: see TalesTest. Only then does she tiptoe.
        assertEquals(Deed.Ear, c.figures[0].deed); assertTrue(c.figures[1].hauling); c.run(r, 4f)
        assertEquals(0.4f, c.figures[0].crack, 0f); assertEquals(Face.Worry, c.figures[0].face); assertEquals(0f, c.figures[1].crack, 0f)
        assertTrue(c.figures[1].hauling); assertFalse(c.figures[0].hauling); assertTrue(c.figures[6].boxed); assertEquals(Face.Joy, c.figures[6].face)
        // Hob waves over his head like a king.
        val m = FloatArray(3); c.figures[6].mitten(true, m, 0); assertTrue(m[1] > -0.1f + 0.017f)
    }

    /** The reviewers, on 6: "they stand with their backs to the player". Whatever the rules have them face, ice under them or not. */
    @Test fun step_whoeverWaits_showsTheFace() {
        for (ice in listOf(false, true)) for (way in listOf(P3(0f, 0f, -1f), P3(1f, 0f, -0.3f), P3(-1f, 0f, -1f).unit())) { val men = (0..5).map { i -> Man(i, at = P3(0.05f * (i - 2.5f), 0f, 0f)).also { it.facing = way; it.gazing = if (i == 3) P3(0f, 0.1f, -1f) else null } }; val r = Fake(men); val c = Cast(Kit.rigs); if (ice) r.anchors = listOf(Ice(P3.ZERO, 0.4f)); c.run(r, 6f)
            for (f in c.figures) if (f.id < 6 && f.deed == null) { var d = f.heading - kotlin.math.atan2(-f.x, 0.6f - f.z); while (d > 3.1416f) d -= 6.2832f; while (d < -3.1416f) d += 6.2832f; assertTrue("${f.id}, ice $ice: $d", kotlin.math.abs(d) < 1.0f) } }
    }
    /** Fallen onto the table: he sits up toward the player, a hand on the head, snow ploughed behind him. */
    @Test fun step_fallen_sitsAndRubsTheHeadBesideASkidMark() {
        val m = Man(4, ClimberState.Fall, P3(0f, 0f, 0f)).apply { facing = P3(0f, 0f, -1f) }; val r = Fake(listOf(m)); val c = Cast(Kit.rigs); m.at = P3(0f, 0.3f, 0f); for (i in 0 until 40) { m.clock += 1f / 72; m.at = P3(0f, 0.3f * (1f - i / 39f), 0f); c.step(r, 1f / 72, 0f, 0.3f, 0.6f) }
        for (i in 0 until 60) { m.clock += 1f / 72; c.step(r, 1f / 72, 0f, 0.3f, 0.6f) }; val f = c.figures[4]; assertEquals("a skid mark", 1, f.toys); assertEquals("to the player", 1f, kotlin.math.cos(f.heading), 0.02f); val h = FloatArray(3); f.mitten(true, h, 0); assertTrue("hand at ${h[1]}", h[1] > 0.017f)
    }

    /** Only those who just stand may be left out of a frame. */
    @Test fun resting_onlyWhoJustStands() {
        val f = Figure(Kit.rigs[0]); fun go(s: ClimberState) { f.state = s; for (i in 0..90) f.step(1f / 72, 0f, 0.2f, 0.6f) }
        go(ClimberState.Wait); assertTrue(f.resting); f.cheer = 1f; go(ClimberState.Wait); assertFalse(f.resting); f.cheer = 0f
        for (s in ClimberState.entries) if (s != ClimberState.Wait) { go(s); assertFalse("$s", f.resting) }
    }

    @Test fun step_climberNearARim_isGivenAHand() {
        val up = Man(1, ClimberState.Walk, P3(0f, -0.012f, -0.014f)).apply { rope = 3; slope = 0.8f }; val top = Man(0); val far = Man(2, at = P3(0.2f, 0f, 0f))
        val c = Cast(Kit.rigs); c.run(Fake(listOf(top, up, far)), 1f)
        assertNotNull(c.figures[0].help); assertSame(c.figures[0].help, c.figures[1].help); assertNull(c.figures[2].help)
        // Their mittens meet.
        val a = FloatArray(6); val b = FloatArray(6); for (k in 0..1) { c.figures[0].mitten(k == 1, a, k * 3); c.figures[1].mitten(k == 1, b, k * 3) }
        var least = 1f; for (i in 0..1) for (j in 0..1) least = minOf(least, P3(a[i * 3], a[i * 3 + 1], a[i * 3 + 2]).to(P3(b[j * 3], b[j * 3 + 1], b[j * 3 + 2])))
        assertTrue("${least * 1000} mm apart", least < 0.004f)
    }

    /** Up to the rim on a steep rope, the last one on it, and off it: the start of [Deed.Rim]. */
    private fun atTheRim(): Triple<Cast, Man, Man> {
        val up = Man(1, ClimberState.Walk, P3(0f, -0.012f, -0.014f)).apply { rope = 3; slope = 0.8f }; val top = Man(0, at = P3(0f, 0f, 0.012f)); val c = Cast(Kit.rigs); val r = Fake(listOf(top, up)); c.run(r, 0.3f)
        up.state = ClimberState.Wait; up.rope = -1; up.slope = 0f; up.at = P3(0f, 0f, 0.002f); c.run(r, 0.5f); return Triple(c, top, up)
    }
    private fun together(c: Cast): Float { val a = FloatArray(6); val b = FloatArray(6); for (k in 0..1) { c.figures[0].mitten(k == 1, a, k * 3); c.figures[1].mitten(k == 1, b, k * 3) }; var l = 1f; for (i in 0..1) for (j in 0..1) l = minOf(l, P3(a[i * 3], a[i * 3 + 1], a[i * 3 + 2]).to(P3(b[j * 3], b[j * 3 + 1], b[j * 3 + 2]))); return l }

    @Test fun step_lastOneOverTheRim_hangsByAMittenAndIsPulledUp() {
        val (c, top, up) = atTheRim(); assertEquals(Deed.Rim, c.figures[0].deed); assertEquals(Deed.Rim, c.figures[1].deed)
        assertTrue("hangs ${c.figures[1].y * 1000} mm", c.figures[1].y < -0.030f); assertTrue("${together(c) * 1000} mm apart", together(c) < 0.010f)
        c.run(Fake(listOf(top, up)), 1.3f); assertEquals("up again", 0f, c.figures[1].y, 0.001f); c.run(Fake(listOf(top, up)), 1.5f); assertNotEquals(Deed.Rim, c.figures[0].deed); assertNotEquals(Deed.Rim, c.figures[1].deed)
    }

    @Test fun step_wantedInTheMiddleOfThePull_endsInThatFrame() {
        for (who in 0..1) { val (c, top, up) = atTheRim(); val m = if (who == 0) top else up; m.state = ClimberState.Walk; m.rope = 5; val r = Fake(listOf(top, up)); c.run(r, 0.02f); assertNotEquals("$who", Deed.Rim, c.figures[who].deed)
            c.run(r, 1.0f); assertEquals("$who: the other is not left hanging", 0f, c.figures[1].y, 0.002f) }
    }

    @Test fun step_downhillOrLevel_noHand() { val on = Man(1, ClimberState.Walk, P3(0f, 0.01f, -0.014f)).apply { rope = 3; slope = -0.8f }; val c = Cast(Kit.rigs); c.run(Fake(listOf(Man(0), on)), 0.5f); assertNull(c.figures[0].help) }

    @Test fun step_climberGone_shrinksAway() {
        val c = Cast(Kit.rigs); c.run(Fake(listOf(Man(0), Man(6))), 0.6f); assertTrue(c.figures[6].visible)
        c.run(Fake(listOf(Man(0))), 0.6f); assertFalse(c.figures[6].visible); assertTrue(c.figures[0].visible)
    }

    /** From the left (side -1) the scarf goes to the player's right. */
    @Test fun step_gustFromTheLeft_blowsScarfRight() {
        val r = Fake(listOf(Man(1))); val c = Cast(Kit.rigs); c.run(r, 0.5f); val o = Bone.Scarf3.ordinal * 12 + 3; val was = c.figures[1].bones[o]
        val h = Bone.Head.ordinal * 12 + 3; val hw = c.figures[1].bones[h]; val stood = c.figures[1].x; r.gust = Gust(GustStage.Blow, 0f, -1, 1f); c.run(r, 1.5f); assertTrue("they lean against it", c.figures[1].bones[h] - c.figures[1].x < hw - stood - 0.001f); assertTrue("and are pushed along", c.figures[1].x - stood in 0.003f..Squall.SLIDES + 0.001f); assertTrue(c.figures[1].bones[o] - c.figures[1].bones[h] > was - hw + 0.001f)
    }
}
