package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import kotlin.math.abs

/**
 * The whole party as figures, following a [Run], with what they do for each other: look at a friend, give a hand over a
 * rim, pull along at the basket, send a cheer round the summit, pass the time ([Pastime]), point at where a rope is wanted ([Hint]); and hold their hats when the player leans in ([Lean]). Draws nothing. Main thread only. Example: `cast.step(run, dt, eye.x, eye.y, eye.z)`, then for each of
 * [figures] `draw.add(it)`.
 */
class Cast(rigs: List<Rig>) {
    val figures = List(rigs.size) { Figure(rigs[it]) }
    /** Who helps whom, and where their hands meet. */
    private var wind = 0f; private var clock = 0f; private var helper = -1; private var helped = -1; private var meet: P3? = null
    private val lean = Lean()
    /** Seconds since the summit was won. */
    private var party = 0f
    private val pastime = Pastime(); private val hint = Hint(); private var place: P3? = null
    private val strides = FloatArray(Pastime.N); private var eyeX = 0f; private var eyeZ = 0f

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
        idle(run, dt, eyeX, eyeZ)
        for (i in all.indices) {
            val c = all[i]; val f = figures.getOrNull(c.id) ?: continue
            f.follow(c); spend(f, c.id); f.fade = fade; f.steady = steady; f.windy = gust.stage != GustStage.None
            // Across the player's view, whichever way they stand to the mountain.
            val dx = c.at.x - eyeX; val dz = c.at.z - eyeZ; val l = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f)
            f.windX = -dz / l * wind; f.windZ = dx / l * wind
            val b = lean.on(c.at); if (b > 0.2f) { f.windy = true; f.windX += dx / l * 0.45f * b; f.windZ += dz / l * 0.45f * b }
            f.crack = crack(run, c); f.boxed = load != null && c.state == ClimberState.Ride && c.at.to(load.at) < 0.05f
            f.hauling = load != null && pulls(load, c); if (load != null) f.hauled = load.up
            f.glad = won != null && won.there.getOrElse(c.id) { false }
            if (f.windy || f.crack > 0f || f.hauling || f.glad) stop(f, c)
            if (f.glad && turn(all, c, dx / l, dz / l, eyeX, eyeZ)) f.cheer = 1f
            f.hover = hover != null && hover.target == Target.Climber && hover.id == c.id
            f.friend = friend(all, c)
            f.help = if (c.id == helper || c.id == helped) meet else null
            f.step(dt, eyeX, eyeY, eyeZ)
        }
        for (f in figures) { var there = false; for (i in all.indices) if (all[i].id == f.id) there = true; if (!there) { f.state = ClimberState.Tent; f.step(dt, eyeX, eyeY, eyeZ) } }
    }

    /** Who has nothing to do, what they do about it, and whether somebody points. */
    private fun idle(run: Run, dt: Float, eyeX: Float, eyeZ: Float) {
        this.eyeX = eyeX; this.eyeZ = eyeZ; val p = pastime; val all = run.climbers; val hover = run.hover; p.free.fill(false); var to: P3? = null
        for (i in all.indices) {
            val c = all[i]; val n = c.id; if (n >= Pastime.N) continue
            p.x[n] = c.at.x; p.y[n] = c.at.y; p.z[n] = c.at.z
            val f = figures.getOrNull(n) ?: continue
            p.free[n] = c.state == ClimberState.Wait && c.rope < 0 && c.walked == strides[n] && c.cheer <= 0f && c.wave <= 0f && c.gazing == null && n != helper && n != helped &&
                !f.windy && !f.hauling && f.crack <= 0f && !(hover != null && hover.target == Target.Climber && hover.id == n)
            strides[n] = c.walked; if (to == null) to = c.pointing
            // The camp's first seconds: out of the tent's door, one after the other.
            if (run.phase == Phase.Camp && c.state == ClimberState.Wait && f.state == ClimberState.Tent) door(run, c)
        }
        // By the ghost hand's end if it plays: that is where the rope has to go. Else what the rules have them point at.
        val cue = run.cue; if (cue != null && cue.kind == CueKind.GhostHand && cue.to != null) to = cue.to else if (cue != null && cue.kind == CueKind.Rope) to = cue.at
        val quiet = run.pull == null && run.result == null && run.phase != Phase.Camp && run.phase != Phase.Done
        if (hint.step(dt, quiet && to != null, p)) place = to
        p.step(dt, eyeX, eyeZ, quiet && hint.who < 0)
    }
    private fun door(run: Run, c: Climber) {
        val a = run.anchors.firstOrNull() ?: return; val o = run.level?.ledges?.firstOrNull { it.key == a.key }?.out ?: return
        val l = kotlin.math.sqrt(o.x * o.x + o.z * o.z); if (l < 0.01f) return
        val s = o.x / l; val k = o.z / l; pastime.enter(c.id, a.at.x + k * DOOR_U + s * DOOR_V - c.at.x, a.at.z - s * DOOR_U + k * DOOR_V - c.at.z)
    }
    /** Hands [f] what [Pastime] and [Hint] say of climber [n]. */
    private fun spend(f: Figure, n: Int) {
        f.pointing = null; f.watch = null; f.deed = null; if (n >= Pastime.N) return
        val p = pastime; f.walked += p.walked[n]
        if (hint.who == n) { f.pointing = place; open(f, n) } else if (f.state == ClimberState.Wait && hint.follows(n)) f.watch = place
        if (f.state != ClimberState.Wait) return
        if (p.offX[n] != 0f || p.offZ[n] != 0f) f.place(p.x[n] + p.offX[n], p.y[n], p.z[n] + p.offZ[n])
        if (p.turned[n]) { f.faceX = p.faceX[n]; f.faceZ = p.faceZ[n] }
        if (p.hello[n]) f.wave = 1f
        val d = p.deed[n] ?: return; val t = p.since[n]; if (t < 0f || t > d.long) return
        f.deed = d; f.deedT = t; if (d == Deed.Goggles && f.watch == null && t in 1f..2.9f) f.watch = place
        val m = p.mate[n]; if (m >= 0) { f.mateX = p.x[m] + p.offX[m]; f.mateZ = p.z[m] + p.offZ[m] }
    }
    /** Whoever points stands half turned to the player: the arm is seen from the side, and the face now and then. */
    private fun open(f: Figure, n: Int) {
        val to = place ?: return; val p = pastime
        val ax = to.x - p.x[n]; val az = to.z - p.z[n]; val bx = eyeX - p.x[n]; val bz = eyeZ - p.z[n]; val a = kotlin.math.sqrt(ax * ax + az * az).coerceAtLeast(0.01f); val b = kotlin.math.sqrt(bx * bx + bz * bz).coerceAtLeast(0.01f)
        val x = ax / a + 1.2f * bx / b; val z = az / a + 1.2f * bz / b; if (x * x + z * z > 0.02f) { f.faceX = x; f.faceZ = z }
    }
    /** Something of the mountain's wants them in this very frame. */
    private fun stop(f: Figure, c: Climber) { if (f.deed == null && !pastime.busy(c.id)) return; pastime.drop(c.id); f.deed = null; f.faceX = c.facing.x; f.faceZ = c.facing.z; f.place(c.at.x, c.at.y, c.at.z) }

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
        /** The tent's door on the camp's ledge, to the right of its middle and out from the face, m: PeakView.TENT_U, TENT_V and half the tent. */
        const val DOOR_U = -0.040f; const val DOOR_V = 0.004f
        /** The summit, seconds: the first round, how much later the next in the row starts, a round, how long each cheers; after LONG of it half as often, for whoever reads the card. */
        const val FIRST = 2.8f; const val AFTER = 0.24f; const val ROUND = 5f; const val CHEER = 1.9f; const val LONG = 30f
        /** As far from the middle of a ledge as anyone stands; as far from under the pulley as they help, m. */
        const val ON_IT = 0.075f; const val BY_IT = 0.17f
    }
}
