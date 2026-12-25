package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.CastTest.Fake
import com.jamesashley.expedition.figure.CastTest.Man
import com.jamesashley.expedition.sim.*
import org.junit.Assert.*
import org.junit.Test

/** Evan hugs the first ledge he reaches on 1, once, and is off it in the frame he is wanted. */
class LandfallTest {
    private val dt = 1f / 72f
    private fun ledge(id: Int, at: P3, key: String) = object : Anchor { override val id = id; override val at = at; override val kind = if (id == 0) AnchorKind.Camp else AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false; override val key = key }
    private inner class Party(level: Int = 1, on: P3 = KNEE) {
        val men = List(6) { Man(it, at = if (it == Figure.EVAN) on + P3(-0.03f, 0f, 0.02f) else if (it == Figure.CORA) on + P3(0.03f, 0f, 0.02f) else P3(0.02f * it - 0.05f, 0f, 0f)) }; val r = Fake(men); val c = Cast(Kit.rigs); val seen = LinkedHashSet<Deed>()
        init { val l = listOf(ledge(0, P3.ZERO, "camp"), ledge(1, KNEE, "knee")); r.anchors = l; r.tied = l[0]; r.level = Level(level, "", emptySet(), Sky.Dawn, 1, listOf(LedgeSpec("camp", P3.ZERO), LedgeSpec("knee", KNEE)), emptyList(), listOf(Leg("knee", 1f, emptyList()))) }
        fun run(s: Float) { for (i in 0 until (s / dt).toInt().coerceAtLeast(1)) { r.time += dt; c.step(r, dt, 0.1f, 0.35f, 0.6f); c.tale(Figure.EVAN)?.let { seen += it } } }
    }
    private val KNEE = P3(0.3f, 0.2f, 0f)

    @Test fun step_evanSafeOnTheLedge_hugsItOnceAndCoraLaughs() { val p = Party(); p.run(1.5f); assertEquals(Deed.Ground, p.c.tale(Figure.EVAN)); assertEquals(Deed.Laugh, p.c.tale(Figure.CORA)); p.run(3f); assertNotEquals(Deed.Ground, p.c.tale(Figure.EVAN)); p.seen.clear(); p.run(15f); assertFalse(Deed.Ground in p.seen) }
    @Test fun step_hisTurnComes_upInThatFrame() { val p = Party(); p.run(1.2f); p.men[Figure.EVAN].state = ClimberState.Walk; p.men[Figure.EVAN].rope = 1; p.run(dt); assertNull(p.c.tale(Figure.EVAN)) }
    @Test fun step_atTheCampOrElsewhere_nothing() { val a = Party(on = P3.ZERO); a.run(5f); assertFalse(Deed.Ground in a.seen); val b = Party(4); b.run(5f); assertFalse(Deed.Ground in b.seen) }
}
