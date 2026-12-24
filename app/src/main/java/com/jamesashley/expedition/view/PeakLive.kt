package com.jamesashley.expedition.view

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Idea
import com.jamesashley.expedition.sim.LedgeSpec
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Target
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All that moves on and round a mountain, drawn anew each frame with one [Pen]: pennants, the signs on the
 * ledges, cracks in the ice, the haul's ropes, wind and snow, and last the ropes, which take what is left of [budget] quads.
 * It also moves and tints the climbers of [cast], whom the owner then draws. Knows nothing of meshes or entities. [level] stands in the root's frame; [rims] are the edges of its ledges by key
 * ([Cutter.rim]), turned like the mountain.
 */
internal class PeakLive(budget: Int, private val stand: Stand, private val level: Level, private val rims: Map<String, FloatArray>, private val top: Float, private var cast: Cast, private val clear: (String, String) -> Boolean = { _, _ -> true }) {
    val cords = Cords(budget).also { it.lively = true; it.zips = Idea.Zip in level.ideas }
    private val signs = Signs(cords).also { it.yaw = stand.yaw }
    val scraps = Scraps(40)
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private var t = 0f; private var fade = 1f; private var eye = Vector3(0f, 0f, 0f)
    private var wind = 0f; private var side = 1
    /** At night, how much of the lantern's pool a place gets. */
    var night = false
    var lit: (Float, Float, Float) -> Float = { _, _, _ -> 1f }
    /** Snow blows by itself (the Storm sky). */
    var storm = false
    private val v = FloatArray(3)
    private val waist: (Int, FloatArray, Int) -> Unit = { id, to, o -> cast.figures[id].waist(to, o) }
    /** Everything as before the first frame, with the climbers of [fresh]. */
    fun reset(fresh: Cast) { cast = fresh; cords.clear(); scraps.clear(); raised.fill(0f); flown.fill(0f); wind = 0f; side = 1 }

    /** The sky's tint for the climbers, and the dark they have outside the lantern's light. */
    val tint = floatArrayOf(1f, 1f, 1f)
    /** That tint at a height, for the time in which one sky follows another ([Front]). */
    var tintAt: (Float, FloatArray) -> Unit = { _, _ -> }

    /**
     * Moves everything on by [dt] and draws it. [rise]: seconds since the mountain began to rise; nothing of the
     * party or the signs shows before its time in [Rise].
     */
    fun draw(pen: Pen, run: Run, events: List<Event>, dt: Float, eye: Vector3, fade: Float, rise: Float) {
        t += dt; this.eye = eye; this.fade = fade
        pen.count = 0; pen.eye(eye); pen.reset()
        val gust = run.gust
        if (gust.stage != GustStage.None) side = gust.side
        val force = if (gust.stage == GustStage.Blow) 0.6f + 0.4f * gust.strength else if (gust.stage == GustStage.Warn) 0.35f else 0f
        wind += (force - wind) * (dt / 0.35f).coerceAtMost(1f)
        cords.begin(t, fade)
        for (i in events.indices) react(events[i])

        cast.step(run, dt, eye.x, eye.y, eye.z, Rise.party(rise) * fade)
        for (i in cast.figures.indices) { val f = cast.figures[i]; tintAt(f.y, tint); val l = if (night) lit(f.x, f.y + 0.012f, f.z) else 0f; val g = Tint.GLOW; f.tintR = tint[0] + (g[0] - tint[0]) * l; f.tintG = tint[1] + (g[1] - tint[1]) * l; f.tintB = tint[2] + (g[2] - tint[2]) * l }
        for (i in run.climbers.indices) {
            val k = run.climbers[i]; val f = cast.figures[k.id]
            if (f.landed) scraps.puff(f.x, f.y + 0.004f, f.z, 6, 0.09f, Paint.SNOW)
            if (k.state == ClimberState.Dangle) signs.ring(pen, eye, f.x, f.y - 0.013f, f.z, k.left, t, fade)
        }
        pen.reset(); cords.line(pen, run, waist)
        for (i in run.anchors.indices) { val a = run.anchors[i]; if (a.flag > 0) pennant(pen, a, dt, Rise.flag(rise)); if (a.crack > 0f && a.crack < 1f) cracks(pen, a) }
        if (rise >= Rise.LONG) { places(pen, run); signs.cue(pen, eye, run.cue, dt, fade) }
        pen.reset(); palm(pen, run); haul(pen, run)
        // Wind from the left (side -1) blows to the player's right.
        val wx = -side * wind * 0.6f
        scraps.draw(pen, eye, dt, wx * c, -wx * s, fade)
        if (wind > 0.02f) streaks(pen)
        if (storm) snow(pen)
        pen.reset()
        cords.watch(run, dt); cords.draw(pen, run, dt)
    }

    private fun react(e: Event) {
        val a = e.at
        fun puff(n: Int, speed: Float, p: Paint, up: Float = 0f) = scraps.puff(a.x, a.y + up, a.z, n, speed, p)
        when (e) {
            is Event.Tied -> { cords.tied = true; puff(6, 0.10f, Paint.SNOW) }
            is Event.Grabbed -> puff(3, 0.05f, Paint.SNOW)
            is Event.TakenBack -> puff(5, 0.08f, Paint.SNOW)
            is Event.Slipped -> puff(4, 0.08f, Paint.SNOW)
            is Event.Rescued, is Event.Caught -> puff(6, 0.10f, Paint.YELLOW)
            is Event.FlagShown -> puff(5, 0.10f, Paint.RED, 0.05f)
            is Event.FlagPlanted -> { puff(6, 0.16f, Paint.YELLOW, 0.08f); puff(6, 0.20f, Paint.RED, 0.08f) }
            is Event.Found -> puff(6, 0.12f, Paint.SNOW, 0.01f)
            is Event.Ice -> puff(if (e.stage == 2) 10 else 4, if (e.stage == 2) 0.14f else 0.06f, Paint.ICE)
            is Event.Hauled -> if (e.up) puff(3, 0.05f, Paint.BRASS)
            else -> {}
        }
    }

    // ---- ledges

    /** The ledge of the level that [a] is, or null for a peg. */
    fun spec(a: Anchor): LedgeSpec? { if (a.key.isEmpty()) return null; for (l in level.ledges) if (l.key == a.key) return l; return null }
    /** Which way a ledge faces, radians about +y. */
    fun yawOf(a: Anchor): Float { val o = spec(a)?.out; return if (o != null) atan2(o.x, o.z) else if (abs(a.normal.x) + abs(a.normal.z) > 0.3f) atan2(a.normal.x, a.normal.z) else stand.yaw }

    // Whom a rope from the ledge it is pulled from could reach through the rock: asked once a pull, a ledge a frame, for it is dear.
    private var asked = -1; private var next = 0; private val open = BooleanArray(MOST)
    private fun ask(run: Run, from: Anchor) {
        if (asked != from.id) { asked = from.id; next = 0; open.fill(false) }
        if (next < run.anchors.size && next < MOST) { val a = run.anchors[next]; open[next++] = from.key.isEmpty() || a.key.isEmpty() || a.key == from.key || clear(from.key, a.key) }
    }
    private fun joined(run: Run, a: Anchor, b: Anchor): Boolean { for (i in run.ropes.indices) { val r = run.ropes[i]; if (r.a.id == a.id && r.b.id == b.id || r.a.id == b.id && r.b.id == a.id) return true }; return false }

    /**
     * Where a rope may go: a thin pale line on the ledges it can really reach (long enough, no rock between, not roped
     * already), the full yellow lip and a ring only on the one it would tie to. And what a pinch would grab.
     */
    private fun places(pen: Pen, run: Run) {
        val p = run.pull; val h = run.hover
        if (p != null) {
            val have = run.meter + p.length; val f = p.from.at
            ask(run, p.from)
            for (i in run.anchors.indices) {
                val a = run.anchors[i]; if (p.target?.id == a.id) { lip(pen, a, 1.6f); continue }
                if (i >= MOST || !open[i] || a.id == p.from.id || spec(a)?.ground == Ground.Snow || a.crack >= 1f || a.at.to(f) * SLACK > have || joined(run, p.from, a)) continue
                lip(pen, a, 0f)
            }
            val to = p.target; if (to != null) signs.here(pen, to.at.x, to.at.y, to.at.z, t, fade)
            p.ghost?.let { it.point(1f, v, 0); if (to == null) signs.here(pen, v[0], v[1], v[2], t, fade) }
        } else { asked = -1; if (h != null && h.target == Target.Anchor) for (i in run.anchors.indices) { val a = run.anchors[i]; if (a.id == h.id) { lip(pen, a, 1.6f); signs.here(pen, a.at.x, a.at.y, a.at.z, t, fade) } } }
    }

    /** A ledge's lip again in yellow with an ink line under it, seen from above and below. [fat] 0: only a thin line in half yellow, as bright as the sky lets it. */
    private fun lip(pen: Pen, a: Anchor, fat: Float) {
        val r = rims[a.key] ?: PEG_RIM; val n = r.size / 2; val y = a.at.y; val out = 1f + 0.0016f / 0.055f
        val faint = fat <= 0f; val inn = if (faint) 1f - 0.0010f / 0.055f else 1f - 0.0035f * fat / 0.055f; val low = if (faint) 0.0016f else 0.0065f; val dim = if (faint) 0.35f + 0.5f * tint[1] else 1f
        pen.shade = false
        for (i in 0 until n) {
            val j = (i + 1) % n; val x0 = a.at.x + r[i * 2] * out; val z0 = a.at.z + r[i * 2 + 1] * out; val x1 = a.at.x + r[j * 2] * out; val z1 = a.at.z + r[j * 2 + 1] * out
            val nx = r[i * 2] + r[j * 2]; val nz = r[i * 2 + 1] + r[j * 2 + 1]
            pen.paint(Paint.YELLOW, dim, if (faint) 0.45f else 0f)
            if (eye.y > y - 0.05f) pen.quad(x0, y + 0.0009f, z0, x1, y + 0.0009f, z1, a.at.x + r[j * 2] * inn, y + 0.0009f, a.at.z + r[j * 2 + 1] * inn, a.at.x + r[i * 2] * inn, y + 0.0009f, a.at.z + r[i * 2 + 1] * inn, 0f, 1f, 0f)
            if (!pen.faces(x0, y, z0, nx, 0f, nz)) continue
            pen.quad(x0, y + 0.0009f, z0, x1, y + 0.0009f, z1, x1, y - low, z1, x0, y - low, z0, nx, 0f, nz); if (faint) continue
            pen.paint(Paint.INK); pen.quad(x0, y - 0.0065f, z0, x1, y - 0.0065f, z1, x1, y - 0.0085f, z1, x0, y - 0.0085f, z0, nx, 0f, nz)
        }
        pen.shade = true
    }

    /** Ice giving way: three ink cracks run out from the middle and reach the rim at half way. */
    private fun cracks(pen: Pen, a: Anchor) {
        val r = rims[a.key] ?: return; val n = r.size / 2; val k = smooth(a.crack * 2f); val y = a.at.y + 0.0012f; val w = 0.0007f
        pen.shade = false; pen.paint(Paint.INK)
        for (i in 0..2) {
            val e = (i * n / 3 + 1) % n; var x0 = 0f; var z0 = 0f
            for (q in 1..3) {
                val u = q / 3f * k; val bend = (if (q == 2) -0.010f else 0.007f) * (if (q == 3) 0f else 1f) * (if (i == 1) -1f else 1f); val l = 1f / sqrt(r[e * 2] * r[e * 2] + r[e * 2 + 1] * r[e * 2 + 1]).coerceAtLeast(1e-3f)
                val x1 = r[e * 2] * u - r[e * 2 + 1] * l * bend * k; val z1 = r[e * 2 + 1] * u + r[e * 2] * l * bend * k
                val dx = x1 - x0; val dz = z1 - z0; val m = w / sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f)
                pen.quad(a.at.x + x0 - dz * m, y, a.at.z + z0 + dx * m, a.at.x + x1 - dz * m, y, a.at.z + z1 + dx * m, a.at.x + x1 + dz * m, y, a.at.z + z1 - dx * m, a.at.x + x0 + dz * m, y, a.at.z + z0 - dx * m, 0f, 1f, 0f)
                x0 = x1; z0 = z1
            }
        }
        pen.shade = true
    }

    // ---- pennants

    private val raised = FloatArray(FLAGS); private val flown = FloatArray(FLAGS)
    /**
     * The cloth, edged in snow so that it stands out from dark rock, and spread at all times. Until the flag is planted it
     * waves slowly at half height; then it runs up to the top, grows by a quarter and flutters. It leans out from the face
     * behind it, so that the rock never swallows it. The pole is a prop.
     */
    private fun pennant(pen: Pen, a: Anchor, dt: Float, risen: Float) {
        val f = a.flag.coerceIn(0, FLAGS - 1)
        if (risen > 0f) flown[f] = (flown[f] + dt / 0.5f).coerceAtMost(1f)
        raised[f] += ((if (a.planted) 1f else 0f) - raised[f]) * (dt / 0.12f).coerceAtMost(1f)
        val dx = a.at.x - stand.foot.x; val dz = a.at.z - stand.foot.z
        // On the far right it flies back over the mountain, not out of the picture.
        val way = if (wind > 0.1f) (if (side > 0) -1f else 1f) else if (cos(stand.yaw) * dx - sin(stand.yaw) * dz > EDGE) -1f else 1f
        val k = 0.001f * fade * smooth(flown[f]) * risen; if (k < 1e-5f) return
        val out = yawOf(a)
        // Spread toward the chair, whichever way its ledge looks: never seen edge on.
        val turn = atan2(sin(stand.yaw) * SEAT - dx, cos(stand.yaw) * SEAT - dz); pen.frame(a.at.x + sin(out) * POLE_Z * k, a.at.y, a.at.z + cos(out) * POLE_Z * k, sin(turn), cos(turn), k)
        flag(pen, raised[f], way, wind, t, f); pen.reset()
    }

    // ---- palm and haul

    /** A real hand that serves as a ledge gets a ledge's sign, a snow lip with an ink edge; unsteady, it shakes and breaks into dashes. */
    private fun palm(pen: Pen, run: Run) {
        val p = run.palm ?: return; if (p.wooden) return
        val shake = (1f - p.steady) * 0.003f; val n = 20
        pen.aim(p.at.x + shake * sin(t * 37f), p.at.y + shake * sin(t * 43f), p.at.z, p.normal.x, p.normal.y, p.normal.z); pen.shade = false
        for (i in 0 until n) {
            if (p.steady < 0.5f && i % 2 == 0) continue
            val a = TAU * i / n
            pen.paint(Paint.SNOW); pen.band(0f, 0f, 0f, 0.040f, 0.0425f, 1, a, TAU / n); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, 0.0425f, 0.0437f, 1, a, TAU / n)
        }
        pen.shade = true; pen.reset()
    }

    /** From the basket up over the pulley and down to the handle, which has a red knob to pinch. The rest are props. */
    private fun haul(pen: Pen, run: Run) {
        val b = run.basket ?: return; val y = b.pulley.y - 0.024f
        cords.plain(pen, b.at.x, b.at.y + 0.052f * fade, b.at.z, b.pulley.x - 0.010f * c, y, b.pulley.z + 0.010f * s)
        cords.plain(pen, b.pulley.x + 0.010f * c, y, b.pulley.z - 0.010f * s, b.handle.x, b.handle.y, b.handle.z)
        val r = 0.0085f * fade * if (b.held) 1.2f else 1f + 0.08f * sin(t * 5f)
        pen.paint(Paint.WOOD); pen.ball(b.handle.x, b.handle.y, b.handle.z, r, r, r, 8, 3); pen.reset()
    }

    // ---- wind and snow

    /** A place in the mountain's frame, in the root's: [v]. */
    private fun put(x: Float, y: Float, z: Float) { v[0] = stand.foot.x + c * x + s * z; v[1] = stand.foot.y + y; v[2] = stand.foot.z - s * x + c * z }

    /** White strokes across the mountain, few in the warning, many in the blow; behind and before it, never thick. */
    private fun streaks(pen: Pen) {
        val n = min(STREAKS, (STREAKS * (wind + 0.1f)).toInt()); val gx = -side.toFloat()
        pen.shade = false; pen.paint(Paint.SNOW)
        for (i in 0 until n) {
            val h = (i * 0.618034f) % 1f; val d = (i * 0.381966f + 0.2f) % 1f; val u = (t * (0.6f + 0.5f * d) + h * 3f + i * 0.13f) % 1f
            val x = gx * (-0.75f + 1.5f * u); val y = 0.06f + (top + 0.12f) * h; val z = if (i % 3 == 0) -0.22f else 0.12f + 0.28f * d
            val len = (0.08f + 0.10f * d) * (0.5f + wind) * sin(PI.toFloat() * u); val w = 0.0017f * sin(PI.toFloat() * u) * min(1f, wind * 2.5f) * fade
            if (w < 1e-4f) continue
            for (k in 0..1) {
                val a = k / 2f; val b = a + 0.5f; val ya = y + 0.004f * sin(a * 5f + t * 5f + i); val yb = y + 0.004f * sin(b * 5f + t * 5f + i); val wa = if (k == 0) 0f else w; val wb = if (k == 0) w else 0f
                put(x + gx * len * a, ya, z); val ax = v[0]; val ay = v[1]; val az = v[2]; put(x + gx * len * b, yb, z)
                pen.quad(ax, ay - wa, az, v[0], v[1] - wb, v[2], v[0], v[1] + wb, v[2], ax, ay + wa, az, 0f, 0f, 1f)
            }
        }
        pen.shade = true
    }

    /** Storm: scraps of snow, all one way, round the mountain. */
    private fun snow(pen: Pen) {
        pen.shade = false; pen.paint(Paint.SNOW)
        for (i in 0 until FLAKES) {
            val h = (i * 0.618034f) % 1f; val d = (i * 0.754878f) % 1f; val u = (t * (0.16f + 0.10f * d) * (1f + wind) + h * 7f) % 1f
            put(-0.6f + 1.2f * u, (top + 0.15f) * (1f - ((u * 0.45f + d) % 1f)), if (i % 3 == 0) -0.2f else 0.10f + 0.28f * h)
            val r = (0.0016f + 0.0014f * d) * sin(PI.toFloat() * u) * fade; if (r < 2e-4f) continue
            pen.face(eye, v[0], v[1], v[2]); pen.turnZ(t * 2f + i); pen.quad(-r, -r, 0f, r, -r, 0f, r, r, 0f, -r, r, 0f, 0f, 0f, 1f)
        }
        pen.shade = true; pen.reset()
    }

    companion object {
        /** Millimetres behind a ledge's middle: the pennant's pole. */
        /** Right of this a flag flies to the left; how far before the foot the chair stands, metres. */
        private const val EDGE = 0.24f; private const val SEAT = 0.75f
        const val POLE_Z = -26f
        /** Anchors asked about; how much longer than the straight way a rope is at least. */
        const val MOST = 32; const val SLACK = 1.02f
        const val FLAGS = 8
        private const val STREAKS = 14; private const val FLAKES = 30
        /** A peg's small ledge, 7 x 5 cm. */
        private val PEG_RIM = FloatArray(20) { i -> val a = TAU * (i / 2) / 10; if (i % 2 == 0) cos(a) * 0.035f else sin(a) * 0.025f }
        /** The cloth in the pole's frame, millimetres. [up] 0 waiting .. 1 planted; [way] 1 to the right; [t] and [f] move it. */
        fun flag(pen: Pen, up: Float, way: Float, wind: Float, t: Float, f: Int) {
            val was = pen.shade; pen.shade = false
            val size = 1f + 0.25f * up; val rim = 2.6f; val tall = 14f * size; val long = 11f * size
            var x0 = way * 1.6f; var y0 = 46f + 16f * up; var z0 = 0f
            for (i in 0..CLOTH) {
                // A band of snow along the pole, five pieces of red, and a tip of snow.
                val band = i == 0; val q = i - 1
                val sag = if (band) 0f else 0.10f * (1f - up) * (1f - wind).coerceAtLeast(0f)
                val wave = if (band) 0f else (0.16f + 0.16f * up + 0.4f * wind) * sin(t * (2.6f + 4f * up + 11f * wind) - q * 1.1f + f)
                val len = if (band) 3f else long; val a = LEAN + wave
                val x1 = x0 + way * len * cos(a); val y1 = y0 - len * sin(sag); val z1 = z0 + len * sin(a)
                val h0 = if (band) tall else tall * (1f - q / 5f); val h1 = if (band) tall else tall * (1f - (q + 1) / 5f)
                // Paper folds: the pieces that turn away are a shade darker, and nothing is lost in the dark.
                pen.paint(if (band) Paint.SNOW else Paint.RED, if (wave > 0.12f) 0.80f else 1f)
                pen.quad(x0, y0 + h0, z0, x1, y1 + h1, z1, x1, y1 - h1, z1, x0, y0 - h0, z0, 0f, 0f, 1f)
                pen.paint(Paint.SNOW)
                pen.quad(x0, y0 + h0 + rim, z0, x1, y1 + h1 + rim, z1, x1, y1 + h1, z1, x0, y0 + h0, z0, 0f, 0f, 1f)
                pen.quad(x0, y0 - h0, z0, x1, y1 - h1, z1, x1, y1 - h1 - rim, z1, x0, y0 - h0 - rim, z0, 0f, 0f, 1f)
                x0 = x1; y0 = y1; z0 = z1
            }
            val x1 = x0 + way * 6f * cos(LEAN); val z1 = z0 + 6f * sin(LEAN)
            pen.quad(x0, y0 + rim, z0, x1, y0, z1, x1, y0, z1, x0, y0 - rim, z0, 0f, 0f, 1f)
            pen.shade = was
        }
        /** Red pieces of the cloth; and how far it leans out from the rock behind, radians. */
        private const val CLOTH = 5; private const val LEAN = 0.45f
        fun toRoot(p: P3, stand: Stand): P3 { val c = cos(stand.yaw); val s = sin(stand.yaw); return P3(stand.foot.x + c * p.x + s * p.z, stand.foot.y + p.y, stand.foot.z - s * p.x + c * p.z) }
    }
}
