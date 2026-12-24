package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import kotlin.math.abs

/**
 * The whole party as figures, following a [Run], with what they do for each other: look at a friend, give a hand over a
 * rim. Draws nothing. Main thread only. Example: `cast.step(run, dt, eye.x, eye.y, eye.z)`, then for each of
 * [figures] `draw.add(it)`.
 */
class Cast(rigs: List<Rig>) {
    val figures = List(rigs.size) { Figure(rigs[it]) }
    /** Who helps whom, and where their hands meet. */
    private var wind = 0f; private var clock = 0f; private var helper = -1; private var helped = -1; private var meet: P3? = null

    /** Takes over the run's climbers and moves all of them on; [fade] 0..1 is the chapter coming in. */
    fun step(run: Run, dt: Float, eyeX: Float, eyeY: Float, eyeZ: Float, fade: Float = 1f) {
        clock += dt
        val gust = run.gust; val hover = run.hover; val steady = run.palm?.steady ?: 1f; val all = run.climbers
        val force = when (gust.stage) { GustStage.Blow -> 0.35f + 0.35f * gust.strength; GustStage.Warn -> 0.14f; else -> 0f }
        // Side -1 blows from the left, so toward the right as the player looks.
        wind += (-gust.side * force - wind) * (dt / 0.35f).coerceAtMost(1f)
        hand(all)
        for (i in all.indices) {
            val c = all[i]; val f = figures.getOrNull(c.id) ?: continue
            f.follow(c); f.fade = fade; f.steady = steady; f.windy = gust.stage != GustStage.None
            // Across the player's view, whichever way they stand to the mountain.
            val dx = c.at.x - eyeX; val dz = c.at.z - eyeZ; val l = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f)
            f.windX = -dz / l * wind; f.windZ = dx / l * wind
            f.hover = hover != null && hover.target == Target.Climber && hover.id == c.id
            f.friend = friend(all, c)
            f.help = if (c.id == helper || c.id == helped) meet else null
            f.step(dt, eyeX, eyeY, eyeZ)
        }
        for (f in figures) { var there = false; for (i in all.indices) if (all[i].id == f.id) there = true; if (!there) { f.state = ClimberState.Tent; f.step(dt, eyeX, eyeY, eyeZ) } }
    }

    /** Whom they look at when nothing else goes on: who hangs or tugs, else the one next to them, a head's height up. */
    private fun friend(all: List<Climber>, c: Climber): P3? {
        var best: Climber? = null; var least = 0.35f
        for (i in all.indices) { val o = all[i]; if (o === c || o.state == ClimberState.Tent) continue
            val d = c.at.to(o.at) * (if (o.state == ClimberState.Dangle || o.state == ClimberState.Tug || o.state == ClimberState.Zip) 0.3f else 1f); if (d < least) { least = d; best = o } }
        return best?.at
    }

    /** A climber close to the end of a rope that goes up is given a hand by whoever stands nearest up there. */
    private fun hand(all: List<Climber>) {
        var up: Climber? = null; var on: Climber? = null; var least = REACH
        for (i in all.indices) { val c = all[i]; if (c.state != ClimberState.Walk || c.rope < 0 || c.slope < STEEP) continue
            for (j in all.indices) { val o = all[j]; if (o.state != ClimberState.Wait || o.rope >= 0) continue
                val d = c.at.to(o.at); val rise = o.at.y - c.at.y; val dx = o.at.x - c.at.x; val dz = o.at.z - c.at.z
                // Up there, ahead of them, and near.
                if (d < least && rise > 0.002f && dx * c.facing.x + dz * c.facing.z > 0f) { least = d; up = c; on = o } } }
        if (up == null || on == null) { helper = -1; helped = -1; meet = null; return }
        helper = on.id; helped = up.id
        val a = up.at; val b = on.at; val o = meet; val x = (a.x + b.x) / 2f; val y = (a.y + b.y) / 2f + 0.010f; val z = (a.z + b.z) / 2f
        if (o == null || abs(o.x - x) + abs(o.y - y) + abs(o.z - z) > 0.0008f) meet = P3(x, y, z)
    }

    private companion object {
        /** How near a hand is given, m, and from which slope on. */
        const val REACH = 0.036f; const val STEEP = 0.3f
    }
}
