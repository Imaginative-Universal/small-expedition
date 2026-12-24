package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Pull
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.sim.Tuning
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Everything of a run that moves, drawn anew each frame with one [Pen]: the six, the ropes, pennants, wind, puffs and
 * pulses. Knows nothing of meshes or entities. The ropes come last and take the quads that are left of [budget], in
 * shorter or longer pieces, so the upload has a fixed ceiling whatever happens.
 */
internal class Live(private val budget: Int, private val eye0: Vector3, private val yaw0: Float) {
    private val knobs = Tuning()
    val puppets = Array(6) { Puppet(it) }
    private var t = 0f
    private var fade = 1f
    private var eye = eye0
    private var wind = 0f; private var windSide = 1

    private val cords = Cords(budget)
    private val signs = Signs(cords).also { it.yaw = yaw0 }
    private val scraps = Scraps()
    /** Count of changes to the ropes that hang still: draw [settled] again when it differs, and say [shown] once they are on the screen. */
    val changes get() = cords.changes
    fun settled(pen: Pen) = cords.settled(pen)
    fun shown() = cords.shown()

    // ---- the frame

    /** Moves everything on by [dt] and draws it. */
    fun draw(pen: Pen, run: Run, events: List<Event>, dt: Float, eye: Vector3, fade: Float) {
        t += dt; this.eye = eye; this.fade = fade
        pen.count = 0; pen.eye(eye); pen.reset()
        val gust = run.gust; val blows = gust.stage == GustStage.Blow
        if (gust.stage != GustStage.None) windSide = gust.side
        val force = if (blows) 0.6f + 0.4f * gust.strength else if (gust.stage == GustStage.Warn) 0.35f else 0f
        wind += (force - wind) * (dt / 0.35f).coerceAtMost(1f)

        cords.begin(t, fade)
        for (i in events.indices) react(events[i])
        val hover = run.hover
        for (i in run.climbers.indices) {
            val c = run.climbers[i]; val p = puppets[c.id]
            p.follow(c); p.windy = gust.stage != GustStage.None
            p.hover = hover != null && hover.target == Target.Climber && hover.id == c.id
            p.step(t, dt, eye)
            if (p.landed) puff(p.x, p.y + 0.004f, p.z, 6, 0.09f, Paint.SNOW)
            p.draw(pen, t, eye, fade)
            if (c.state == ClimberState.Dangle) signs.ring(pen, eye, p.x, p.y - 0.013f, p.z, c.left, t, fade)
        }
        pen.reset()
        cords.line(pen, run) { id, to, o -> puppets[id].waist(to, o) }
        for (i in run.anchors.indices) if (run.anchors[i].flag > 0) pennant(pen, run.anchors[i], dt)
        lit(pen, run.pull)
        signs.cue(pen, eye, run.cue, dt, fade)
        scraps.draw(pen, eye, dt, if (wind > 0.1f) -windSide * wind * 0.6f else 0f, 0f, fade)
        if (wind > 0.02f) streaks(pen)
        pen.reset()
        cords.watch(run, dt)
        cords.draw(pen, run, dt)
    }

    private fun react(e: Event) {
        val a = e.at
        when (e) {
            is Event.Tied -> { cords.tied = true; puff(a.x, a.y, a.z, 6, 0.10f, Paint.SNOW) }
            is Event.Grabbed -> puff(a.x, a.y, a.z, 3, 0.05f, Paint.SNOW)
            is Event.TakenBack -> puff(a.x, a.y, a.z, 5, 0.08f, Paint.SNOW)
            is Event.Slipped -> puff(a.x, a.y, a.z, 4, 0.08f, Paint.SNOW)
            is Event.Rescued -> puff(a.x, a.y, a.z, 6, 0.10f, Paint.YELLOW)
            is Event.FlagShown -> puff(a.x, a.y + 0.05f, a.z, 5, 0.10f, Paint.RED)
            is Event.FlagPlanted -> { puff(a.x, a.y + 0.10f, a.z, 5, 0.16f, Paint.YELLOW); puff(a.x, a.y + 0.10f, a.z, 5, 0.20f, Paint.RED) }
            else -> {}
        }
    }

    private fun puff(x: Float, y: Float, z: Float, n: Int, speed: Float, c: Paint) = scraps.puff(x, y, z, n, speed, c)

    // ---- pennants

    private val raised = FloatArray(4); private val flown = FloatArray(4)
    /** Low and limp until the flag is planted; then at the top, and out to one side in the wind. */
    private fun pennant(pen: Pen, a: Anchor, dt: Float) {
        val f = a.flag.coerceIn(0, 3)
        flown[f] = (flown[f] + dt / 0.5f).coerceAtMost(1f)
        raised[f] += ((if (a.planted) 1f else 0f) - raised[f]) * (dt / 0.35f).coerceAtMost(1f)
        val out = (0.45f + 0.15f * raised[f] + wind).coerceAtMost(1.1f)
        // To the right as the player sees it, unless the wind comes from there.
        val way = if (wind > 0.1f && windSide > 0) -1f else 1f
        val s = 0.001f * fade * smooth(flown[f])
        if (s < 1e-5f) return
        val turn = yawOf(a); pen.frame(a.at.x, a.at.y, a.at.z, sin(turn), cos(turn), s); pen.shift(0f, 0f, Props.POLE_Z)
        val top = Props.POLE_H * (0.70f + 0.28f * raised[f]); val n = 5
        var x0 = 0f; var y0 = top; var z0 = 0f
        pen.paint(Paint.RED)
        for (i in 0 until n) {
            // Each piece hangs a little more than the last, less in the wind; a wave runs along it.
            val droop = (1f - out).coerceAtLeast(0f) * (0.5f + 0.35f * i); val flap = (0.25f + 0.5f * wind) * sin(t * (5f + 13f * wind) - i * 1.1f + f)
            val len = 66f / n
            val x1 = x0 + way * len * cos(droop) * cos(flap); val y1 = y0 - len * sin(droop); val z1 = z0 + len * sin(flap) * 0.8f
            val h0 = 19f * (1f - i.toFloat() / n); val h1 = 19f * (1f - (i + 1f) / n)
            pen.quad(x0, y0 + h0, z0, x1, y1 + h1, z1, x1, y1 - h1, z1, x0, y0 - h0, z0, -(z1 - z0) * way, 4f, abs(x1 - x0) + 1f)
            x0 = x1; y0 = y1; z0 = z1
        }
    }

    /** Which way a ledge faces: out of its wall, else toward where the player stood. */
    fun yawOf(a: Anchor) = if (onWall(a.kind == AnchorKind.Peg, a.real, a.normal)) atan2(a.normal.x, a.normal.z) else yaw0
    fun onWall(peg: Boolean, real: Boolean, n: P3) = !peg && real && n.y < knobs.upFacing

    // ---- pulses

    /** The anchor a rope would tie to, near or by a ghost: a bright ring on its ledge. */
    private fun lit(pen: Pen, p: Pull?) {
        val at = p?.target?.at
        val g = p?.ghost
        if (at != null) signs.halo(pen, at.x, at.y, at.z, t, fade)
        if (g != null) { g.point(1f, end, 0); signs.halo(pen, end[0], end[1], end[2], t, fade) }
    }
    private val end = FloatArray(3)

    // ---- wind

    /** White strokes across the mountain, few in the warning, many in the blow. */
    private fun streaks(pen: Pen) {
        val c = cos(yaw0); val s = sin(yaw0)
        val n = min(STREAKS, (STREAKS * (wind + 0.1f)).toInt())
        // Ahead is (-s, -c) and right (c, -s); wind from the left (side -1) goes right.
        val gx = -windSide * c; val gz = windSide * s
        pen.shade = false; pen.paint(Paint.SNOW)
        for (i in 0 until n) {
            val h = (i * 0.618034f) % 1f; val d = (i * 0.381966f + 0.2f) % 1f
            val u = (t * (0.55f + 0.5f * d) + h * 3f + i * 0.13f) % 1f
            val along = -1.1f + 2.2f * u; val ahead = 0.55f + 0.95f * d; val y = eye0.y - 0.5f + 1.0f * h
            val x0 = eye0.x - s * ahead + gx * along; val z0 = eye0.z - c * ahead + gz * along
            val len = (0.10f + 0.12f * d) * (0.5f + wind) * sin(PI.toFloat() * u); val w = 0.0019f * sin(PI.toFloat() * u) * min(1f, wind * 2.5f) * fade
            if (w < 1e-4f) continue
            for (k in 0..1) {
                val a = k / 2f; val b = a + 0.5f; val ya = y + 0.004f * sin(a * 5f + t * 5f + i); val yb = y + 0.004f * sin(b * 5f + t * 5f + i)
                val wa = if (k == 0) 0f else w; val wb = if (k == 0) w else 0f
                pen.quad(x0 + gx * len * a, ya - wa, z0 + gz * len * a, x0 + gx * len * b, yb - wb, z0 + gz * len * b,
                    x0 + gx * len * b, yb + wb, z0 + gz * len * b, x0 + gx * len * a, ya + wa, z0 + gz * len * a, 0f, 0f, 1f)
            }
        }
        pen.shade = true
    }

    private companion object { const val STREAKS = 16 }
}
