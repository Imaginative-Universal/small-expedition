package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Run
import kotlin.math.min
import kotlin.math.sqrt

/**
 * What a gust does to those who stand on a ledge (4, 8, and where Free Climb has wind): the heavy one plants both feet and holds the light one by the mittens, who streams out from
 * there like a flag; all others lean and are pushed along, a little at a time. Over in the frame the gust is, or either is wanted. Parts are handed out through [Tales]; the poses are
 * [Deed.Hold] and [Deed.Stream] in [Plays]. No allocation. Main thread only.
 */
internal class Squall(private val t: Tales) {
    private var clock = -1f; private var holder = -1; private var flag = -1; private var fx = 0f; private var fy = 0f; private var fz = 0f; private var dx = 1f; private var dz = 0f

    fun step(run: Run, dt: Float, all: List<Climber>) {
        val g = run.gust; if (g.stage != GustStage.Blow || run.result != null) { clock = -1f; holder = -1; flag = -1; return }
        if (clock < 0f) { clock = 0f; choose(all) }; clock += dt
        val h = if (holder < 0) null else t.find(all, holder); val f = if (flag < 0) null else t.find(all, flag)
        if (h != null && f != null && stands(h) && stands(f)) {
            across(h, g.side); val hx = h.at.x; val hz = h.at.z; t.go(h, hx, h.at.y, hz, 0.1f, dt); val k = soft((clock - 0.15f) / 0.40f); val flap = 0.0025f * kotlin.math.sin(clock * 11f)
            if (clock <= dt * 1.5f) { fx = f.at.x + t.offX[f.id]; fy = f.at.y + t.offY[f.id]; fz = f.at.z + t.offZ[f.id] }
            // Her soles are the far end of the flag; her mittens end in his.
            t.put(f, fx + (hx + dx * REACH - fx) * k, fy + (h.at.y + HIGH + flap - fy) * k, fz + (hz + dz * REACH - fz) * k)
            t.toward(f, hx, hz, 0f); val ax = t.aimX[f.id]; val az = t.aimZ[f.id]; t.toward(f, t.eyeX, t.eyeZ, 0f); t.aimX[f.id] = ax; t.aimZ[f.id] = az; t.play(f.id, if (k > 0.05f) Deed.Stream else null, dt)
            t.toward(h, t.eyeX, t.eyeZ, 0f); t.aimX[h.id] = hx + dx * REACH; t.aimZ[h.id] = hz + dz * REACH; t.play(h.id, Deed.Hold, dt)
            if (t.stageAt(run, h)) t.clear(all, hx + dx * REACH * 0.6f, hz + dz * REACH * 0.6f, 0.044f, dt)
        } else { holder = -1; flag = -1 }
        // The others: pushed, a hand's breadth of theirs in all, one jerk after the other.
        for (i in all.indices) { val c = all[i]; val k = c.id; if (k >= Tales.N || !stands(c)) continue; if (t.on[k]) { if (t.deed[k] == null) { t.pushed[k] = true; t.turned[k] = false }; continue }; across(c, g.side); val s = SLIDES * min(1f, (clock + 0.12f * kotlin.math.sin(clock * 9f + k)) / 2.6f); t.pushed[k] = true; t.go(c, c.at.x + dx * s, c.at.y, c.at.z + dz * s, 0.03f, dt); t.play(k, null, dt); t.turned[k] = false }
    }
    private fun stands(c: Climber) = c.state == ClimberState.Wait && c.rope < 0 && !t.arrives(c.id)
    /** Down the wind at [c]: across the player's view. */
    private fun across(c: Climber, side: Int) { val x = c.at.x - t.eyeX; val z = c.at.z - t.eyeZ; val l = sqrt(x * x + z * z).coerceAtLeast(0.05f); dx = z / l * side; dz = -x / l * side }

    /** The heaviest who stands with a lighter one on the same ledge; nobody who is after a cap. */
    private fun choose(all: List<Climber>) {
        holder = -1; flag = -1
        for (h in HEAVY) { val a = t.find(all, h) ?: continue; if (!stands(a) || t.on[h] || h == t.catcher && t.air >= 0f) continue
            for (l in LIGHT) { if (l == h || l == t.catcher && t.air >= 0f) continue; val b = t.find(all, l) ?: continue; if (!stands(b) || t.on[l] || t.far(a.at, b.at) > 0.13f || kotlin.math.abs(a.at.y - b.at.y) > 0.01f) continue; holder = h; flag = l; return } }
    }

    companion object {
        /** From his feet to hers, along the wind and up; how far the others are pushed, m. */
        const val REACH = 0.0402f * Figure.MAN; const val HIGH = 0.0125f * Figure.MAN; const val SLIDES = 0.014f
        private val HEAVY = intArrayOf(Figure.BRAM, Figure.CORA, Figure.FITZ, Figure.ADA); private val LIGHT = intArrayOf(Figure.DOT, Figure.EVAN, Figure.ADA, Figure.CORA)
    }
}
