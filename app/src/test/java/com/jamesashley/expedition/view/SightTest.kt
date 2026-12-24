package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.*
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** GDD rule 11: whoever hangs is in the player's sight. Checked against the stones as they are drawn, not the outline the simulation uses. */
class SightTest {
    /** The drawn stones of a run, four corners of 3 numbers a quad. */
    private fun stones(run: Expedition): List<FloatArray> {
        val quads = ArrayList<FloatArray>(); val pen = Pen { p, _ -> quads.add(p.copyOf()) }; val live = Live(8, com.pico.spatial.core.math.Vector3(EYE.x, EYE.y, EYE.z), 0f)
        for (a in run.anchors) if (a.kind != AnchorKind.Peg) {
            val wall = live.onWall(false, a.real, a.normal); val dx = if (wall) a.normal.x else 0f; val dz = if (wall) a.normal.z else 1f
            pen.reset(); pen.frame(a.at.x, a.at.y, a.at.z, dx, dz, 0.001f)
            Props.ledge(pen, when { a.kind == AnchorKind.Camp -> if (a.real) Props.CAMP_FLAT else Props.CAMP_FLOAT; !a.real -> Props.FLOAT; wall -> Props.WALL; else -> Props.FLAT })
        }
        return quads
    }

    /** Whether the segment from the eye to [to] meets the triangle of corners [i], [j], [k] of [q]. */
    private fun meets(q: FloatArray, i: Int, j: Int, k: Int, to: P3): Boolean {
        fun c(n: Int) = P3(q[n * 3], q[n * 3 + 1], q[n * 3 + 2])
        val a = c(i); val u = c(j) - a; val v = c(k) - a; val d = to - EYE
        val h = d.cross(v); val det = u dot h; if (abs(det) < 1e-12f) return false
        val s = EYE - a; val x = (s dot h) / det; if (x < 0f || x > 1f) return false
        val e = s.cross(u); val y = (d dot e) / det; if (y < 0f || x + y > 1f) return false
        return (v dot e) / det in 0f..0.999f
    }
    private fun hidden(quads: List<FloatArray>, p: P3) = quads.any { meets(it, 0, 1, 2, p) || meets(it, 0, 2, 3, p) }

    /** Head and waist are never hidden; returns whether the boots ever were. */
    private fun check(seed: Int): Boolean { var boots = false
        val run = Expedition(if (seed == 0) NoSurfaces else randomRoom(seed, 2000), EYE, 0f, seed, startAt = Phase.Third); val p = Player(run)
        assertTrue("seed $seed", p.string(3)); assertTrue("seed $seed", p.until(60f) { p.all<Event.Slipped>().isNotEmpty() })
        val c = run.climbers.first { it.state == ClimberState.Dangle }; val quads = stones(run); assertTrue(quads.size > 100)
        p.wait(0.5f) // the skid
        repeat(12) { // to six seconds after the slip: the blow ends and the rope hangs still again
            if (run.gust.stage == GustStage.None) for (side in floatArrayOf(-0.008f, 0f, 0.008f)) {
                for (down in floatArrayOf(0f, 0.022f))
                    assertTrue("seed $seed, ${it / 2f + 0.5f} s after the slip, $down m below the rope, $side aside", !hidden(quads, c.at + P3(side, -down, 0f)))
                boots = boots || hidden(quads, c.at + P3(side, -0.045f, 0f))
            }
            p.wait(0.5f)
        }
        assertTrue(c.state == ClimberState.Dangle); return boots
    }

    @Test fun whoeverSlips_emptyRoom_isNotHiddenByAnyDrawnStone() = assertTrue(!check(0))
    @Test fun whoeverSlips_anyRoom_isNotHiddenByAnyDrawnStone() { val n = (1..60).count { check(it) }; println("boots hidden in $n of 60 rooms"); assertTrue("$n", n <= 10) }
}
