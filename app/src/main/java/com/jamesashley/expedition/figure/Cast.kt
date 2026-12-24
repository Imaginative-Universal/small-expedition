package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import kotlin.math.abs

/**
 * The whole party as figures, following a [Run], with what they do for each other: look at a friend, give a hand over a
 * rim, pull along at the basket, send a cheer round the summit; and hold their hats when the player leans in ([Lean]). Draws nothing. Main thread only. Example: `cast.step(run, dt, eye.x, eye.y, eye.z)`, then for each of
 * [figures] `draw.add(it)`.
 */
class Cast(rigs: List<Rig>) {
    val figures = List(rigs.size) { Figure(rigs[it]) }
    /** Who helps whom, and where their hands meet. */
    private var wind = 0f; private var clock = 0f; private var helper = -1; private var helped = -1; private var meet: P3? = null
    private val lean = Lean()
    /** Seconds since the summit was won. */
    private var party = 0f

    /** Takes over the run's climbers and moves all of them on; [fade] 0..1 is the chapter coming in. */
    fun step(run: Run, dt: Float, eyeX: Float, eyeY: Float, eyeZ: Float, fade: Float = 1f) {
        clock += dt
        val gust = run.gust; val hover = run.hover; val steady = run.palm?.steady ?: 1f; val all = run.climbers
        val force = when (gust.stage) { GustStage.Blow -> 0.35f + 0.35f * gust.strength; GustStage.Warn -> 0.14f; else -> 0f }
        // Side -1 blows from the left, so toward the right as the player looks.
        wind += (-gust.side * force - wind) * (dt / 0.35f).coerceAtMost(1f)
        hand(all)
        lean.begin(P3(eyeX, eyeY, eyeZ)); for (i in all.indices) if (all[i].state != ClimberState.Tent) lean.near(all[i].at); lean.end(dt)
        val won = run.result?.takeIf { !it.dusk }; party = if (won != null) party + dt else 0f; val load = run.basket
        for (i in all.indices) {
            val c = all[i]; val f = figures.getOrNull(c.id) ?: continue
            f.follow(c); f.fade = fade; f.steady = steady; f.windy = gust.stage != GustStage.None
            // Across the player's view, whichever way they stand to the mountain.
            val dx = c.at.x - eyeX; val dz = c.at.z - eyeZ; val l = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f)
            f.windX = -dz / l * wind; f.windZ = dx / l * wind
            val b = lean.on(c.at); if (b > 0.2f) { f.windy = true; f.windX += dx / l * 0.45f * b; f.windZ += dz / l * 0.45f * b }
            f.crack = crack(run, c); f.boxed = load != null && c.state == ClimberState.Ride && c.at.to(load.at) < 0.05f
            f.hauling = load != null && pulls(load, c); if (load != null) f.hauled = load.up
            f.glad = won != null && won.there.getOrElse(c.id) { false }
            if (f.glad && turn(all, c, dx / l, dz / l, eyeX, eyeZ)) f.cheer = 1f
            f.hover = hover != null && hover.target == Target.Climber && hover.id == c.id
            f.friend = friend(all, c)
            f.help = if (c.id == helper || c.id == helped) meet else null
            f.step(dt, eyeX, eyeY, eyeZ)
        }
        for (f in figures) { var there = false; for (i in all.indices) if (all[i].id == f.id) there = true; if (!there) { f.state = ClimberState.Tent; f.step(dt, eyeX, eyeY, eyeZ) } }
    }

    /** The summit's cheer after the first one: it runs along the row from the player's left to the right, each starting a little after the one beside them. */
    private fun turn(all: List<Climber>, c: Climber, wx: Float, wz: Float, eyeX: Float, eyeZ: Float): Boolean {
        var before = 0; for (i in all.indices) { val o = all[i]; if (o !== c && -wz * (o.at.x - eyeX) + wx * (o.at.z - eyeZ) < 0f) before++ }
        val t = party - FIRST - before * AFTER; if (t < 0f) return false
        return (if (t < LONG) t % ROUND else (t - LONG) % (ROUND * 2f)) < CHEER
    }

    /** How far the ice under them has gone, 0 on anything else. */
    private fun crack(run: Run, c: Climber): Float {
        if (c.state != ClimberState.Wait) return 0f
        val l = run.anchors; for (i in l.indices) { val a = l[i]; if (a.crack <= 0f || kotlin.math.abs(a.at.y - c.at.y) > 0.02f) continue
            val x = a.at.x - c.at.x; val z = a.at.z - c.at.z; if (x * x + z * z < ON_IT * ON_IT) return a.crack }
        return 0f
    }

    /** The player pulls, and they stand on the ledge the basket goes to, right under its pulley. */
    private fun pulls(b: Basket, c: Climber): Boolean {
        if (!b.held || b.up >= 1f || c.state != ClimberState.Wait) return false
        val x = b.pulley.x - c.at.x; val y = b.pulley.y - c.at.y; val z = b.pulley.z - c.at.z
        return y in 0.05f..0.20f && x * x + z * z < BY_IT * BY_IT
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
        /** The summit, seconds: the first round, how much later the next in the row starts, a round, how long each cheers; after LONG of it half as often, for whoever reads the card. */
        const val FIRST = 2.8f; const val AFTER = 0.24f; const val ROUND = 5f; const val CHEER = 1.9f; const val LONG = 30f
        /** As far from the middle of a ledge as anyone stands; as far from under the pulley as they help, m. */
        const val ON_IT = 0.075f; const val BY_IT = 0.17f
    }
}
