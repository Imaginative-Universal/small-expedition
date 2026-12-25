package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.P3
import org.junit.Test

/** Pictures of what stays with the climbers, to look at: shots/figures/worn/. `ONLY="sim figure" SIM_OUT=figure bash tools/studio/simtest.sh figure.MarkSheets`. */
class MarkSheets {
    private val dt = 1f / 72f
    private class Post(override val at: P3, override val key: String) : com.jamesashley.expedition.sim.Anchor { override val id = 0; override val kind = com.jamesashley.expedition.sim.AnchorKind.Camp; override val normal = P3(0f, 0f, 1f); override val real = false; override val flag = 0; override val planted = false }
    /** Belt and patches ([Marks]) from the player's seat, large and at the headset's own scale from 0.65 m: bare, gray belt and one patch, gray and two, orange and two; a rope beside each. */
    @Test fun marks() { val gray = Kit.rigs; Marks.orange = true; val orange = Rig.NAMES.mapIndexed { i, n -> Rig(i, Kit.model(n), Kit.paints) }; Marks.orange = false
        val rows = listOf(Triple("bare", gray, Worn.NONE), Triple("gray, 1", gray, Worn(true, 1)), Triple("gray, 2", gray, Worn(true, 2)), Triple("orange, 2", orange, Worn(true, 2)))
        val big = Shot(7, rows.size, 270); val small = Shot(7, rows.size, 66); val b = Batch(3000)
        for ((r, row) in rows.withIndex()) for (id in 0..6) { val f = Figure(row.second[id]); f.worn = row.third; f.state = ClimberState.Wait; f.faceX = 0.45f * (id % 3 - 1); f.faceZ = 1f; for (i in 0..60 + id * 7) f.step(dt, 0f, 0.18f, 0.6f)
            for (p in listOf(big, small)) { val e = p.open(0.004f, 0.021f, 0f, 0.056f, 0f, 0.28f, 0.65f); p.floor(0f, 0f, 0f, 0.02f); p.rod(0.021f, 0f, 0.004f, 0.026f, 0.052f, -0.010f, 0.0021f, 1f, 0.195f, 0.001f)
                b.begin(); b.eye(e[0], e[1], e[2]); f.write(b); p.draw(b); p.close(r * 7 + id, if (p === big) "${Rig.NAMES[id]} ${row.first}" else "") } }
        big.save("worn/marks"); small.save("worn/marks_small") }
    /** The seven cups, near and at the headset's own scale. */
    @Test fun cups() { val lv = CastTest.camp(); val run = CastTest.Fake(listOf(CastTest.Man(5, at = P3(0.03f, 0f, 0f)))); run.level = lv; run.anchors = listOf(Post(P3.ZERO, lv.camp.key)); val c = Cups(Kit.rigs[0].toys); val b = Batch(900); val p = Shot(4, 1, 300)
        for (i in 0..3) { for (k in 0 until 60) c.step(run, dt, 1f); val e = p.open(if (i == 3) -0.06f else 0f, 0.004f, 0.02f, if (i == 3) 0.06f else 0.2f, if (i == 3) 0.3f else 0f, 0.45f, 0.65f); p.floor(0f, 0f, 0f, 0.09f); b.begin(); b.eye(e[0], e[1], e[2]); c.write(b, 1f, 1f, 1f); p.draw(b); p.close(i, "%.1f s, %d quads".format(c.clock, b.count)) }
        p.save("worn/cups") }
}
