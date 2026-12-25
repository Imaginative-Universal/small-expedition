package com.jamesashley.expedition.sim

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** Where they stand in the camp (full-game-rules.md), seen from the player's seat, on every expedition. The sizes are the drawn models': art/props.py, view/PeakView.kt. */
class CampTest {
    private val tu = Tuning()
    /** Right of the camp's middle and out from it. */
    private fun P3.inCamp(c: Ledge): Pair<Float, Float> { val d = this - c.at; val k = hypot(c.normal.x, c.normal.z); val x = c.normal.x / k; val z = c.normal.z / k; return (d.x * z - d.z * x) to (d.x * x + d.z * z) }

    @Test fun allSeven_standBeforeOrBesideTheTent_inSight_andTheRingIsFree() {
        assumeTrue(try { Class.forName("com.jamesashley.expedition.levels.Levels"); Class.forName("com.jamesashley.expedition.terrain.Massif"); true } catch (_: ClassNotFoundException) { false })
        for (l in Real.levels) for (side in listOf(-.10f, 0f, .10f)) for (up in listOf(-.10f, 0f, .10f)) {
            val p = trek(l.placed(FOOT, 0f), Real.rock(l, Stand(FOOT, 0f, Base.Top))); p.eye = EYE + P3(side, up, 0f); p.look = p.away
            if (p.trek.party.all.size < 7) p.trek.party.all += Walker(6, 3).also { p.trek.party.stand(it, p.trek.w.camp, ClimberState.Wait) }
            p.wait(3f); val c = p.trek.w.camp; val eye = p.eye; val name = "level ${l.id} seat $side $up"
            val at = p.trek.party.all.map { it.at }; val uv = at.map { it.inCamp(c) }; assertEquals(7, uv.size)
            for ((i, q) in uv.withIndex()) {
                val (u, v) = q; assertTrue("$name $i on the ledge: $q", abs(u) < .076f && v > -.046f && v < .046f)
                assertFalse("$name $i in the tent: $q", u in -.084f..-.000f && v < .0135f)
                assertTrue("$name $i in the lamp", hypot(u - .004f, v - .008f) > .015f); assertTrue("$name $i in the coil", hypot(u - .062f, v + .036f) > .024f); assertTrue("$name $i in the guy", hypot(u + .031f, v - .024f) > .010f)
                if (p.run.basket != null && p.trek.hoist!!.bottom === c && !(l.id == 7 && i == 5)) assertTrue("$name $i in the basket: $q", abs(u) > .023f || abs(v - .036f) > .018f)
                for (j in 0 until i) assertTrue("$name $i and $j touch", at[i].to(at[j]) > .015f)
            }
            // A body is 38 mm high and 15 mm wide: nobody hides the ring, and everybody's head and breast show past the others.
            fun hides(b: P3, t: P3, half: Float): Boolean { val d = t - eye; val k = ((b.x - eye.x) * d.x + (b.z - eye.z) * d.z) / (d.x * d.x + d.z * d.z); if (k >= 1f) return false
                val x = eye.x + d.x * k - b.x; val z = eye.z + d.z * k - b.z; val y = eye.y + d.y * k - b.y; return hypot(x, z) < half && y in 0f..(.038f) }
            for ((i, b) in at.withIndex()) { assertFalse("$name $i before the ring", hides(b, c.at + P3(0f, .009f, 0f), .0125f)); for ((j, o) in at.withIndex()) if (i != j && !(l.id == 7 && i == 5 && j == 6)) /* Fitz in the basket; there is no Hob in that camp */ assertFalse("$name $i before $j", hides(b, o + P3(0f, .026f, 0f), .0075f)) }
            // The tent hides nobody: from the door's corner to the back it is 34 mm to each side of its middle and 55 mm high.
            for (o in at) for (k in 0..6) { val n = c.normal.unit(); val t = c.at + P3(n.z, 0f, -n.x) * (-.040f) + n * (-.064f + k * .064f / 6); assertFalse("$name the tent before one", hides(t, o + P3(0f, .026f, 0f), .030f)) }
        }
    }
}
