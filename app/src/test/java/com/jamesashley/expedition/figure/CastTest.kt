package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

class CastTest {
    class Man(override val id: Int, override var state: ClimberState = ClimberState.Wait, override var at: P3 = P3(0f, 0f, 0f)) : Climber {
        override var clock = 0f; override var facing = P3(0f, 0f, 1f); override var slope = 0f; override var walked = 0f; override var rope = -1; override var ropeT = 0f; override var grip = 1f; override var left = 1f
        override var cheer = 0f; override var wave = 0f; override var pointing: P3? = null; override var gazing: P3? = null; override var front = false
    }
    class Fake(override var climbers: List<Climber>) : Run {
        override val phase = Phase.Climb; override val time = 0f; override val daylight = 1f; override val meter = 1f; override val coil = 1f; override val coilOn: Anchor get() = error("not asked for"); override val anchors = emptyList<Anchor>(); override val ropes = emptyList<Rope>()
        override val pull: Pull? = null; override val hover: Hover? = null; override val cue: Cue? = null; override var gust = Gust(GustStage.None, 0f, 1, 0f); override val result: Result? = null
        override fun way(flag: Int) = emptyList<Anchor>(); override fun drain(to: MutableList<Event>) {}
    }
    private fun Cast.run(r: Run, s: Float) { for (i in 0 until (s * 72).toInt()) step(r, 1f / 72, 0f, 0.2f, 0.6f) }

    @Test fun step_climberNearARim_isGivenAHand() {
        val up = Man(1, ClimberState.Walk, P3(0f, -0.012f, -0.014f)).apply { rope = 3; slope = 0.8f }; val top = Man(0); val far = Man(2, at = P3(0.2f, 0f, 0f))
        val c = Cast(Kit.rigs); c.run(Fake(listOf(top, up, far)), 1f)
        assertNotNull(c.figures[0].help); assertSame(c.figures[0].help, c.figures[1].help); assertNull(c.figures[2].help)
        // Their mittens meet.
        val a = FloatArray(6); val b = FloatArray(6); for (k in 0..1) { c.figures[0].mitten(k == 1, a, k * 3); c.figures[1].mitten(k == 1, b, k * 3) }
        var least = 1f; for (i in 0..1) for (j in 0..1) least = minOf(least, P3(a[i * 3], a[i * 3 + 1], a[i * 3 + 2]).to(P3(b[j * 3], b[j * 3 + 1], b[j * 3 + 2])))
        assertTrue("${least * 1000} mm apart", least < 0.004f)
    }

    @Test fun step_downhillOrLevel_noHand() { val on = Man(1, ClimberState.Walk, P3(0f, 0.01f, -0.014f)).apply { rope = 3; slope = -0.8f }; val c = Cast(Kit.rigs); c.run(Fake(listOf(Man(0), on)), 0.5f); assertNull(c.figures[0].help) }

    @Test fun step_climberGone_shrinksAway() {
        val c = Cast(Kit.rigs); c.run(Fake(listOf(Man(0), Man(6))), 0.6f); assertTrue(c.figures[6].visible)
        c.run(Fake(listOf(Man(0))), 0.6f); assertFalse(c.figures[6].visible); assertTrue(c.figures[0].visible)
    }

    /** From the left (side -1) the scarf goes to the player's right. */
    @Test fun step_gustFromTheLeft_blowsScarfRight() {
        val r = Fake(listOf(Man(1))); val c = Cast(Kit.rigs); c.run(r, 0.5f); val o = Bone.Scarf3.ordinal * 12 + 3; val was = c.figures[1].bones[o]
        r.gust = Gust(GustStage.Blow, 0f, -1, 1f); c.run(r, 1.5f); assertTrue(c.figures[1].bones[o] > was + 0.001f)
    }
}
