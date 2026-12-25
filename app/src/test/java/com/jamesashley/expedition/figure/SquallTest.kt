package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Gust
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SquallTest {
    private val men = listOf(CastTest.Man(1, ClimberState.Wait, P3(0f, 0f, 0f)), CastTest.Man(3, ClimberState.Wait, P3(0.04f, 0f, 0f)), CastTest.Man(2, ClimberState.Wait, P3(-0.04f, 0f, 0f)))
    private val run = CastTest.Fake(men); private val cast = Cast(Kit.rigs)
    private fun go(s: Float) { for (i in 0 until (s * 72).toInt()) { run.time += 1f / 72f; cast.step(run, 1f / 72f, 0f, 0.4f, 0.6f) } }

    /** Side -1 is from the left: she streams out to the player's right, off the ground, and her mittens are where his are. */
    @Test fun step_gust_theLightOneFliesFromTheHeavyOnesHands() {
        go(0.5f); run.gust = Gust(GustStage.Blow, 0f, -1, 1f); go(1.5f); assertEquals(Deed.Hold, cast.tale(1)); assertEquals(Deed.Stream, cast.tale(3))
        val dot = cast.figures[3]; val bram = cast.figures[1]; assertTrue("${dot.x}", dot.x > bram.x + 0.045f); assertTrue(dot.y > 0.010f); val head = Bone.Head.ordinal * 12; assertTrue("lies on the wind", abs(dot.bones[head + 7] - dot.y) < 0.010f)
        val a = FloatArray(3); val b = FloatArray(3); dot.mitten(true, a, 0); bram.mitten(true, b, 0); assertTrue("${P3(a[0], a[1], a[2]).to(P3(b[0], b[1], b[2])) * 1000} mm between their mittens", P3(a[0], a[1], a[2]).to(P3(b[0], b[1], b[2])) < 0.009f)
        assertTrue("the third is pushed along", cast.figures[2].x + 0.04f in 0.003f..Squall.SLIDES + 0.001f)
    }
    @Test fun step_gustIsOver_allBackOnTheirFeetAndPlaces() {
        go(0.5f); run.gust = Gust(GustStage.Blow, 0f, 1, 1f); go(2f); run.gust = Gust(GustStage.None, 0f, 1, 0f); go(1f / 72f); assertNull(cast.tale(1)); assertNull(cast.tale(3)); go(1.5f)
        for (m in men) { val f = cast.figures[m.id]; assertTrue("${m.id}", P3(f.x, f.y, f.z).to(m.at) < 0.002f) }
    }
    @Test fun step_eitherIsWanted_bothFreeInThatFrame() { go(0.5f); run.gust = Gust(GustStage.Blow, 0f, -1, 1f); go(1f); men[0].state = ClimberState.Walk; men[0].rope = 1; go(1f / 72f); assertNull(cast.tale(1)); assertTrue(cast.tale(3) != Deed.Stream) }
}
