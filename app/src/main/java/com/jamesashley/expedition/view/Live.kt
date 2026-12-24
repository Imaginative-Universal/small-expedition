package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Line
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Pull
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.sim.Tuning
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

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

    // ---- the ropes

    /** A rope as the view knows it: how long it has been still, and what is left of the twang of being tied. */
    private class Strand(val rope: Rope) { var calm = 0f; var twang = 1f; var seen = true; var settled = false; var fresh = false }
    private val strands = ArrayList<Strand>()
    /** Count of changes to the set of settled ropes: draw [settled] again when it differs. */
    var changes = 0
        private set
    /** Set by the owner once the settled ropes have surely reached the screen: until then new ones are drawn here too. */
    fun shown() { for (i in strands.indices) strands[i].fresh = false }

    private val pts = FloatArray((MAX_PIECES + 1) * 3)
    private val tone = ByteArray(MAX_PIECES)
    private val tones = FloatArray(TONES * 6)
    /** The last shape of the rope being pulled, for its recoil. */
    private val pulled = FloatArray((GONE_PIECES + 1) * 3)
    private var pulling = false
    /** Ropes on their way out: they run back to their start and are gone. */
    private class Gone { val pts = FloatArray((GONE_PIECES + 1) * 3); var age = 9f }
    private val gone = Array(3) { Gone() }

    init {
        fun tones(i: Int, c: Paint, dark: Float, snow: Float) {
            for (k in 0..1) { val d = if (k == 0) 1f else dark; val o = i * 6 + k * 3
                tones[o] = (c.r + (Paint.SNOW.r - c.r) * snow) * d; tones[o + 1] = (c.g + (Paint.SNOW.g - c.g) * snow) * d; tones[o + 2] = (c.b + (Paint.SNOW.b - c.b) * snow) * d }
        }
        tones(LAID, Paint.ROPE, Props.DARK, 0f); tones(STEEP, Paint.RED, 0.75f, 0f); tones(BAR, Paint.SNOW, 0.9f, 0f)
        tones(GHOST, Paint.ROPE, 0.85f, 0.5f); tones(GHOST_STEEP, Paint.RED, 0.85f, 0.5f)
    }

    /** Samples [l] into [pts] in pieces of about [piece] metres and paints them by the steep rule; returns the points. */
    private fun sample(l: Line, piece: Float, ghost: Boolean): Int {
        val n = ceil(l.length / piece).toInt().coerceIn(3, MAX_PIECES)
        for (i in 0..n) l.point(i.toFloat() / n, pts, i * 3)
        for (i in 0 until n) {
            val steep = abs(l.slope((i + 0.5f) / n)) > knobs.climbLimit
            tone[i] = (if (ghost) { if (i % 3 == 2) -1 else if (steep) GHOST_STEEP else GHOST } else if (steep) { if (i % 3 == 2) BAR else STEEP } else LAID).toByte()
        }
        return n + 1
    }

    private fun knot(pen: Pen, o: Int, rad: Float) { pen.paint(Paint.ROPE, 0.85f); pen.ball(pts[o], pts[o + 1], pts[o + 2], rad, rad, rad, 5, 2) }

    /** The ropes that hang still, for a mesh of their own that is sent only when [changes] moves. Seen from any side. */
    fun settled(pen: Pen) {
        pen.reset()
        var all = 0f
        for (i in strands.indices) if (strands[i].settled) all += strands[i].rope.length
        val piece = max(PIECE, all * SIDES / (budget - strands.size * 26f - 20f).coerceAtLeast(50f))
        for (i in strands.indices) {
            val s = strands[i]; if (!s.settled) continue
            val c = sample(s.rope, piece, false)
            pen.cord(pts, c, ROPE_R, SIDES, LAY, tone, tones); knot(pen, 0, KNOT); knot(pen, (c - 1) * 3, KNOT)
        }
    }

    private fun watch(run: Run, dt: Float) {
        val hover = run.hover
        for (i in strands.indices) strands[i].seen = false
        for (i in run.ropes.indices) {
            val r = run.ropes[i]; var s: Strand? = null
            for (j in strands.indices) if (strands[j].rope.id == r.id) { s = strands[j]; break }
            if (s == null) { s = Strand(r); strands.add(s) }
            s.seen = true; s.twang = max(0f, s.twang - dt / 0.6f)
            val still = !r.held && !r.loose && r.tug < 0.01f && abs(r.sway) < 0.0004f && s.twang == 0f && fade >= 1f && !(hover != null && hover.target == Target.Rope && hover.id == r.id)
            // A swaying rope passes the middle often: calm only when it has stayed there.
            s.calm = if (still) s.calm + dt else 0f
            val now = s.calm > 0.35f
            if (now != s.settled) { s.settled = now; s.fresh = now; changes++ }
        }
        var i = 0
        while (i < strands.size) {
            val s = strands[i]
            if (s.seen) { i++; continue }
            if (s.settled) changes++
            for (k in 0..GONE_PIECES) s.rope.point(k.toFloat() / GONE_PIECES, pts, k * 3)
            leave(pts); strands.removeAt(i)
        }
    }

    private fun leave(from: FloatArray) {
        var g = gone[0]; for (h in gone) if (h.age > g.age) g = h
        from.copyInto(g.pts, 0, 0, g.pts.size); g.age = 0f
    }

    private fun isLive(s: Strand) = !s.settled || s.fresh

    private fun ropes(pen: Pen, run: Run, dt: Float) {
        val pull = run.pull; val ghost = pull?.ghost
        var all = (pull?.length ?: 0f) + (ghost?.length ?: 0f)
        for (i in strands.indices) if (isLive(strands[i])) all += strands[i].rope.length
        val left = (budget - pen.count - 40).coerceAtLeast(60)
        val piece = max(PIECE, all * SEEN_SIDES / left)
        for (i in strands.indices) {
            val s = strands[i]; if (!isLive(s)) continue
            val r = s.rope; val c = sample(r, piece, false)
            // The twang of tying, a climber's tug, a rope about to come off: all shakes, on top of the simulation's sway.
            val shake = 0.006f * s.twang * s.twang * sin(t * 48f) + 0.005f * r.tug * sin(t * 40f); val writhe = if (r.loose) 0.005f else 0f
            if (shake != 0f || writhe != 0f) for (k in 1 until c - 1) {
                val u = k.toFloat() / (c - 1); val env = 4f * u * (1f - u)
                pts[k * 3 + 1] += env * (shake + writhe * sin(t * 21f + u * 14f)); pts[k * 3] += env * writhe * cos(t * 17f + u * 11f)
            }
            val h = run.hover
            val fat = if (h != null && h.target == Target.Rope && h.id == r.id) 1.6f else if (r.held) 1.35f else 1f
            pen.cord(pts, c, ROPE_R * fat * fade, SIDES, LAY, tone, tones); knot(pen, 0, KNOT * fade); knot(pen, (c - 1) * 3, KNOT * fade)
        }
        if (pull != null) {
            for (k in 0..GONE_PIECES) pull.point(k.toFloat() / GONE_PIECES, pulled, k * 3)
            val c = sample(pull, piece, false)
            if (pull.taut) for (k in 1 until c - 1) pts[k * 3 + 1] += 0.0012f * sin(t * 90f + k * 2f)
            pen.cord(pts, c, ROPE_R * fade, SIDES, LAY, tone, tones); knot(pen, 0, KNOT * fade); knot(pen, (c - 1) * 3, KNOT * 1.25f * fade)
            if (ghost != null) { val g = sample(ghost, max(piece, 0.012f), true); pen.cord(pts, g, GHOST_R * fade, 4, 0f, tone, tones) }
        }
        if (pull == null && pulling && !tied) leave(pulled)
        pulling = pull != null
        for (g in gone) {
            if (g.age >= GONE_TIME) continue
            g.age += dt
            val k = 1f - smooth(g.age / GONE_TIME); val c = GONE_PIECES + 1
            // Runs home to its start, whipping.
            for (i in 0 until c) {
                val u = i.toFloat() / GONE_PIECES * k * GONE_PIECES; val a = min(u.toInt(), GONE_PIECES - 1); val f = u - a
                for (q in 0..2) pts[i * 3 + q] = g.pts[a * 3 + q] + (g.pts[a * 3 + 3 + q] - g.pts[a * 3 + q]) * f
                pts[i * 3 + 1] += 0.02f * (1f - k) * sin(i * 0.9f + t * 30f) * i / GONE_PIECES
            }
            tone.fill(LAID.toByte(), 0, GONE_PIECES)
            pen.cord(pts, c, ROPE_R * (0.4f + 0.6f * k) * fade, 4, LAY, tone, tones)
        }
    }
    private var tied = false

    /** Rule 8: those close together on one rope are joined, waist to waist. */
    private fun line(pen: Pen, run: Run) {
        val cs = run.climbers
        for (i in cs.indices) {
            val a = cs[i]; if (!roped(a)) continue
            var best: Climber? = null; var gap = 2f * knobs.spacing
            for (j in cs.indices) {
                val b = cs[j]; if (j == i || b.rope != a.rope || !roped(b)) continue
                val ahead = b.ropeT > a.ropeT || b.ropeT == a.ropeT && j < i
                val dx = b.at.x - a.at.x; val dy = b.at.y - a.at.y; val dz = b.at.z - a.at.z; val d = sqrt(dx * dx + dy * dy + dz * dz)
                if (ahead && d <= gap) { gap = d; best = b }
            }
            val b = best ?: continue
            puppets[a.id].waist(pts, 0); puppets[b.id].waist(pts, 12)
            for (k in 1..3) { val u = k / 4f; for (q in 0..2) pts[k * 3 + q] = pts[q] + (pts[12 + q] - pts[q]) * u; pts[k * 3 + 1] -= 0.016f * u * (1f - u) }
            tone.fill(LAID.toByte(), 0, 4)
            pen.cord(pts, 5, LINE_R * fade, 4, 0f, tone, tones)
        }
    }
    private fun roped(c: Climber) = c.rope >= 0 && (c.state == ClimberState.Walk || c.state == ClimberState.Crouch)

    // ---- the frame

    /** Moves everything on by [dt] and draws it. */
    fun draw(pen: Pen, run: Run, events: List<Event>, dt: Float, eye: Vector3, fade: Float) {
        t += dt; this.eye = eye; this.fade = fade
        pen.count = 0; pen.eye(eye); pen.reset()
        val gust = run.gust; val blows = gust.stage == GustStage.Blow
        if (gust.stage != GustStage.None) windSide = gust.side
        val force = if (blows) 0.6f + 0.4f * gust.strength else if (gust.stage == GustStage.Warn) 0.35f else 0f
        wind += (force - wind) * (dt / 0.35f).coerceAtMost(1f)

        tied = false
        for (i in events.indices) react(events[i])
        val hover = run.hover
        for (i in run.climbers.indices) {
            val c = run.climbers[i]; val p = puppets[c.id]
            p.follow(c); p.windy = gust.stage != GustStage.None
            p.hover = hover != null && hover.target == Target.Climber && hover.id == c.id
            p.step(t, dt, eye)
            if (p.landed) puff(p.x, p.y + 0.004f, p.z, 6, 0.09f, Paint.SNOW)
            p.draw(pen, t, eye, fade)
            if (c.state == ClimberState.Dangle) ring(pen, c)
        }
        pen.reset()
        line(pen, run)
        for (i in run.anchors.indices) if (run.anchors[i].flag > 0) pennant(pen, run.anchors[i], dt)
        lit(pen, run.pull)
        run.cue?.let { cue(pen, it, dt) } ?: run { cueClock = 0f }
        puffs(pen, dt)
        if (wind > 0.02f) streaks(pen)
        pen.reset()
        watch(run, dt)
        ropes(pen, run, dt)
    }

    private fun react(e: Event) {
        val a = e.at
        when (e) {
            is Event.Tied -> { tied = true; puff(a.x, a.y, a.z, 6, 0.10f, Paint.SNOW) }
            is Event.Grabbed -> puff(a.x, a.y, a.z, 3, 0.05f, Paint.SNOW)
            is Event.TakenBack -> puff(a.x, a.y, a.z, 5, 0.08f, Paint.SNOW)
            is Event.Slipped -> puff(a.x, a.y, a.z, 4, 0.08f, Paint.SNOW)
            is Event.Rescued -> puff(a.x, a.y, a.z, 6, 0.10f, Paint.YELLOW)
            is Event.FlagShown -> puff(a.x, a.y + 0.05f, a.z, 5, 0.10f, Paint.RED)
            is Event.FlagPlanted -> { puff(a.x, a.y + 0.10f, a.z, 5, 0.16f, Paint.YELLOW); puff(a.x, a.y + 0.10f, a.z, 5, 0.20f, Paint.RED) }
            else -> {}
        }
    }

    /** Time runs out for a climber hanging: the ring closes on them and turns red. */
    private fun ring(pen: Pen, c: Climber) {
        val p = puppets[c.id]; val k = c.left.coerceIn(0f, 1f)
        face(pen, p.x, p.y - 0.013f, p.z)
        val rad = 0.024f + 0.05f * k; val beat = if (k < 0.35f) 1f + 0.12f * sin(t * 18f) else 1f
        pen.paint(if (k < 0.35f) Paint.RED else Paint.YELLOW)
        pen.band(0f, 0f, 0f, (rad - 0.0032f * beat) * fade, rad * fade, 20)
    }

    /** The pen's frame at a place, turned to the eye. */
    private fun face(pen: Pen, x: Float, y: Float, z: Float, s: Float = 1f) {
        val dx = eye.x - x; val dy = eye.y - y; val dz = eye.z - z; val l = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
        pen.aim(x, y, z, dx * l, dy * l, dz * l, s)
    }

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
        if (at != null) halo(pen, at.x, at.y, at.z)
        if (g != null) { g.point(1f, pts, 0); halo(pen, pts[0], pts[1], pts[2]) }
    }
    private fun halo(pen: Pen, x: Float, y: Float, z: Float) {
        val r = 0.052f + 0.004f * sin(t * 9f)
        pen.aim(x, y + 0.0025f, z, 0f, 1f, 0f); pen.paint(Paint.YELLOW); pen.band(0f, 0f, 0f, (r - 0.007f) * fade, r * fade, 20)
    }

    private var cueClock = 0f
    private fun cue(pen: Pen, c: Cue, dt: Float) {
        cueClock += dt
        val to = c.to
        if (c.kind == CueKind.GhostHand && to != null) { ghostHand(pen, c.at, to); return }
        // "Hand here": a snow ring with an ink edge closes on the place, twice in 1.3 s, and a small one waits there.
        val up = if (c.kind == CueKind.Coil) 0.015f else 0f
        face(pen, c.at.x, c.at.y + up, c.at.z); pen.shift(0f, 0f, 0.03f)
        val k = (cueClock / 0.65f) % 1f; val r = 0.072f - 0.046f * smooth(k); val w = 0.0045f * sin(PI.toFloat() * min(1f, k * 1.15f + 0.1f)).coerceAtLeast(0f) * fade
        pen.paint(Paint.SNOW); pen.band(0f, 0f, 0f, r - w, r, 18); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, r, r + w * 0.45f, 18)
    }

    /** Shows how: reach, pinch, draw the rope across, let go. Then it goes, and comes again. */
    private fun ghostHand(pen: Pen, at: P3, to: P3) {
        val c = cueClock % 3.6f
        val come = smooth(c / 0.4f) * (1f - smooth((c - 3.0f) / 0.35f)); val pinch = smooth((c - 0.55f) / 0.25f) * (1f - smooth((c - 2.4f) / 0.2f))
        val go = smooth((c - 0.95f) / 1.35f); val up = 0.05f * (1f - smooth((c - 0.1f) / 0.45f)) + 0.05f * smooth((c - 2.55f) / 0.5f)
        val x = at.x + (to.x - at.x) * go; val y = at.y + (to.y - at.y) * go + up + 0.03f * sin(PI.toFloat() * go); val z = at.z + (to.z - at.z) * go
        if (come > 0.02f) { pen.frame(x, y, z, sin(yaw0 + HAND_TURN), cos(yaw0 + HAND_TURN), 0.0006f * come * fade); Mitts.ghost(pen, pinch) }
        if (c in 0.9f..3.2f) {
            // The rope it would pull, dashed. A picture only: the real droop is the simulation's.
            val n = 18; val y1 = if (c > 2.45f) to.y else y
            for (i in 0..n) { val u = i.toFloat() / n; pts[i * 3] = at.x + (x - at.x) * u; pts[i * 3 + 1] = at.y + (y1 - at.y) * u - 0.16f * go * u * (1f - u); pts[i * 3 + 2] = at.z + (z - at.z) * u }
            for (i in 0 until n) tone[i] = if (i % 3 == 2) -1 else GHOST.toByte()
            pen.reset(); pen.cord(pts, n + 1, GHOST_R * come.coerceAtMost(1f) * fade, 4, 0f, tone, tones)
        }
    }

    // ---- chalk and wind

    private val px = FloatArray(PUFFS * 7); private val age = FloatArray(PUFFS) { 9f }; private val hue = arrayOfNulls<Paint>(PUFFS); private var next = 0; private var dice = 1
    private fun roll(): Float { dice = dice * 1103515245 + 12345; return ((dice ushr 16) and 0x7FFF) / 32767f }

    /** [n] scraps of chalk thrown out from a place at about [speed] metres a second; they fall, shrink and are gone. */
    fun puff(x: Float, y: Float, z: Float, n: Int, speed: Float, c: Paint) {
        for (i in 0 until n) {
            val o = next * 7; val a = TAU * (i + roll()) / n; val s = speed * (0.6f + 0.8f * roll())
            px[o] = x; px[o + 1] = y; px[o + 2] = z; px[o + 3] = cos(a) * s; px[o + 4] = s * (0.5f + 0.7f * roll()); px[o + 5] = sin(a) * s; px[o + 6] = 0.004f + 0.004f * roll()
            age[next] = 0f; hue[next] = c; next = (next + 1) % PUFFS
        }
    }
    private fun puffs(pen: Pen, dt: Float) {
        for (i in 0 until PUFFS) {
            if (age[i] >= 1f) continue
            age[i] += dt / 0.8f
            val o = i * 7; val drag = exp(-dt * 2.4f)
            px[o + 3] *= drag; px[o + 4] = px[o + 4] * drag - 0.12f * dt; px[o + 5] *= drag
            if (wind > 0.1f) px[o + 3] -= windSide * wind * 0.6f * dt
            px[o] += px[o + 3] * dt; px[o + 1] += px[o + 4] * dt; px[o + 2] += px[o + 5] * dt
            val k = age[i].coerceAtMost(1f); val r = px[o + 6] * min(1f, k * 6f) * (1f - k * k) * fade
            if (r < 2e-4f) continue
            face(pen, px[o], px[o + 1], px[o + 2]); pen.paint(hue[i] ?: Paint.SNOW); pen.disc(0f, 0f, 0f, r, r, 6)
        }
        pen.reset()
    }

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

    companion object {
        const val ROPE_R = Puppet.ROPE_R
        private const val GHOST_R = 0.0013f; private const val LINE_R = 0.00075f; private const val KNOT = 0.0042f
        /** Shortest piece of rope, its sides, how many of those face the eye, and its turn a piece: half a side, so the two colours cross. */
        private const val PIECE = 0.010f; private const val SIDES = 5; private const val SEEN_SIDES = 3.4f; private const val LAY = TAU / 10
        private const val MAX_PIECES = 96; private const val GONE_PIECES = 16; private const val GONE_TIME = 0.32f
        /** The ghost hand reaches in from the right, so that it reads from the side and does not cover the camp. */
        private const val HAND_TURN = 1.1f
        private const val PUFFS = 24; private const val STREAKS = 16
        private const val LAID = 0; private const val STEEP = 1; private const val BAR = 2; private const val GHOST = 3; private const val GHOST_STEEP = 4; private const val TONES = 5
    }
}
