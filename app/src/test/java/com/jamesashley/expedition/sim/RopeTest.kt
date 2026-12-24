package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/** Criterion 11, and the pull's end and meter (rules 3 to 5). */
class RopeTest {
    private val tu = Tuning()
    private val camp = P3(0f, 0f, 0f); private val f1 = P3(.42f, .08f, 0f); private val stone = P3(.468f, .25f, -.246f)
    private val f2 = P3(.22f, .42f, -.21f); private val far = P3(.32f, .58f, -.70f); private val f3 = P3(.68f, .74f, -1.047f)

    private fun row(a: P3, b: P3, d: Float, h: Float, m: Float, l: Float, red: Float, e: Float?) {
        assertEquals("d", d, Hang.run(a, b, tu), 0.01f); assertEquals("h", h, b.y - a.y, 0.01f)
        assertEquals("m", m, Hang.steepest(a, b, tu), 0.01f); assertEquals("L", l, Hang.length(a, b, tu), 0.01f)
        assertEquals("red", red, red(a, b), 0.01f); if (e != null) assertEquals("e", e, Hang.exposure(Hang.length(a, b, tu), tu), 0.01f)
    }

    @Test fun workedTable_everyRow_matches() {
        row(camp, f1, .42f, .08f, .61f, .44f, 0f, .46f)
        row(f1, f2, .29f, .34f, 1.46f, .45f, .64f, null)
        row(f1, stone, .25f, .17f, .93f, .30f, 0f, .01f); row(stone, f2, .25f, .17f, .93f, .30f, 0f, .01f)
        row(f2, f3, .96f, .32f, 1.29f, 1.12f, .13f, null)
        row(f2, far, .50f, .16f, .82f, .54f, 0f, .81f); row(far, f3, .50f, .16f, .82f, .54f, 0f, .81f)
    }

    @Test fun coils_emptyRoom_matchTheDesign() {
        assertEquals(0.75f, Expedition(NoSurfaces, EYE, 0f, 1).coil, 1e-4f)
        assertEquals(0.79f, Expedition(NoSurfaces, EYE, 0f, 1, startAt = Phase.Second).coil, 0.01f)
        assertEquals(1.25f, Expedition(NoSurfaces, EYE, 0f, 1, startAt = Phase.Third).coil, 0.01f)
    }

    @Test fun length_againstManySmallPieces_isExact() {
        for ((a, b) in listOf(camp to f1, f1 to f2, f2 to f3, camp to P3(0f, .5f, 0f))) {
            val c = Curve(tu); c.set(a, b); var s = 0.0; val n = 4000
            for (i in 0 until n) { val k = c.slope((i + .5f) / n); s += Math.sqrt(1.0 + k * k) * c.d / n }
            assertEquals(s, c.length.toDouble(), 0.0005)
        }
    }

    @Test fun oneAboveTheOther_isTooSteepButFinite() {
        val c = Curve(tu); c.set(camp, P3(0f, .3f, 0f)); assertFalse(c.climbable); assertTrue(c.length in .3f..0.32f); assertEquals(0f, c.redFrom(1), 0f)
    }

    @Test fun redStart_onTheDirectRope_isWhereTheSlopePassesTheLimit() {
        val c = Curve(tu); c.set(f1, f2); val t = c.redFrom(1); assertEquals(tu.climbLimit, c.slope(t), 1e-3f); assertTrue(t in .1f..0.9f)
    }

    @Test fun nearPull_overAPeg_costsLengthAndPeg() {
        val p = Player(first()); val a = p.run.anchors[0]; val to = a.at + P3(0f, 0f, -.3f); val l = Hang.length(a.at, to, tu)
        val r = p.tie(a.at, to)!!
        assertEquals(AnchorKind.Peg, r.b.kind); assertTrue(r.b.at.to(to) < 1e-4f); assertEquals(.75f - l - .15f, p.run.meter, 1e-3f)
    }

    @Test fun pullBeyondTheMeter_isTautAndNeverOverspends() {
        val p = Player(first()); val a = p.run.anchors[0]; p.at[1] = a.at; p.grab(1); p.slide(1, a.at + P3(-1.2f, 0f, 0f)); p.wait(.2f)
        val q = p.run.pull!!; assertTrue(q.taut); assertEquals(Tie.Peg, q.tie); assertEquals(.60f, q.length, 1e-3f); assertEquals(.15f, p.run.meter, 1e-3f)
        p.release(1); p.frame(); assertEquals(1, p.run.ropes.size); assertEquals(0f, p.run.meter, 1e-3f); assertTrue(p.run.meter >= 0f)
    }

    @Test fun letGoNearTheStart_recoilsForFree() {
        val p = Player(first()); val a = p.run.anchors[0]
        assertNull(p.tie(a.at, a.at + P3(-.07f, 0f, 0f))); assertEquals(.75f, p.run.meter, 0f); assertEquals(1, p.all<Event.Recoiled>().size)
    }

    @Test fun pinchBesideTheCoil_openedAtOnce_makesNoPeg() {
        val p = Player(first()); val a = p.run.anchors[0]; p.at[1] = a.at + P3(-.12f, 0f, 0f); assertEquals(Grab.Pull, p.grab(1)); p.wait(.3f); p.release(1); p.frame()
        assertEquals(0, p.run.ropes.size); assertEquals(.75f, p.run.meter, 0f)
    }

    @Test fun samePairTwice_recoils() {
        val p = Player(first()); assertTrue(p.string(1)); assertFalse(p.string(1)); assertEquals(1, p.run.ropes.size)
    }

    @Test fun openingJerk_isUndoneByReleaseBack() {
        val p = Player(first()); val a = p.run.anchors[0]; val to = a.at + P3(0f, 0f, -.3f)
        p.at[1] = a.at; p.grab(1); p.slide(1, to); p.wait(.3f); repeat(5) { p.at[1] = p.at[1] + P3(.01f, .01f, 0f); p.frame() }; p.release(1); p.frame()
        assertTrue(p.run.ropes[0].b.at.to(to) < 1e-4f)
    }

    @Test fun meterWhilePulling_runsOffAndComesBack() {
        val p = Player(first()); val a = p.run.anchors[0]; p.at[1] = a.at; p.grab(1); p.slide(1, a.at + P3(0f, 0f, -.3f))
        assertTrue(abs(.75f - p.run.pull!!.length - p.run.meter) < 1e-4f); p.run.cancel(); assertEquals(.75f, p.run.meter, 0f); assertNull(p.run.pull)
    }

    private fun first() = Expedition(NoSurfaces, EYE, 0f, 1).also { r -> Player(r).until(5f) { r.phase == Phase.First } }
}
