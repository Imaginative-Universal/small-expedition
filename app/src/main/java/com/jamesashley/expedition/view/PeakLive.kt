package com.jamesashley.expedition.view

import com.jamesashley.expedition.figure.Aboard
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All that moves on and round a mountain, drawn anew each frame with one [Pen]: pennants, the signs on the
 * ledges, cracks in the ice, the haul's ropes, wind and snow, and last the ropes, which take what is left of [budget] quads.
 * It also moves and tints the climbers of [cast], whom the owner then draws. Knows nothing of meshes or entities. [level] stands in the root's frame; [rims] are the edges of its ledges by key
 * ([Cutter.rim]), turned like the mountain.
 */
internal class PeakLive(budget: Int, private val stand: Stand, private val level: Level, private val rims: Map<String, FloatArray>, private val top: Float, private var cast: Cast, tips: List<P3> = emptyList(), private val clear: (String, String) -> Boolean = { _, _ -> true }) {
    val cords = Cords(budget).also { it.lively = true; it.zips = Idea.Zip in level.ideas }
    private val signs = Signs(cords).also { it.yaw = stand.yaw }
    val scraps = Scraps(40)
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private var t = 0f; private var fade = 1f; private var eye = Vector3(0f, 0f, 0f)
    /** How hard it blows 0..1, and the same with its way in it: over 0 to the player's right. */
    private val wind get() = abs(gale); private var gale = 0f; private var lift = 0f; private var side = 1
    private val windy = Idea.Wind in level.ideas; private val blow = Gale(level, stand, rims, tips)
    /** Snow in light and in shade under the sky of now ([Gale.tones]); the mountain is on its way out. */
    val snow = FloatArray(9) { 1f }; var leaving = false
    /** How far the mountain is under its place, metres, 0 or less: a flag is gone when its ledge comes to the ground. */
    var drop = 0f
    private var eyeNow = Vector3(0f, 0f, 0f)
    /** At night, how much of the lantern's pool a place gets. */
    var night = false
    var lit: (Float, Float, Float) -> Float = { _, _, _ -> 1f }
    /** Snow blows by itself (the Storm sky). */
    var storm = false
    private val v = FloatArray(3)
    private val waist: (Int, FloatArray, Int) -> Unit = { id, to, o -> cast.figures[id].waist(to, o) }
    /** Everything as before the first frame, with the climbers of [fresh]. */
    fun reset(fresh: Cast) { cast = fresh; cords.clear(); scraps.clear(); raised.fill(0f); flown.fill(0f); gale = 0f; lift = 0f; side = 1; leaving = false }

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
        // Where wind is the idea there is always some; a gust announces itself: the plumes turn, grow and rise, then it blows.
        val warn = if (gust.stage == GustStage.Warn) (gust.strength / 0.3f).coerceIn(0f, 1f) else 0f
        val force = if (gust.stage == GustStage.Blow) 0.75f + 0.25f * gust.strength else if (gust.stage == GustStage.Warn) 0.30f + 0.35f * warn else if ((windy || storm) && rise >= Rise.LONG) 0.30f else 0f
        // The rules know of it a second before: the plumes begin to turn.
        val soon = if (gust.stage == GustStage.None && run.gustIn < 1f) 1f - run.gustIn.coerceAtLeast(0f) else 0f; if (soon > 0f && run.gustSide != 0) side = run.gustSide
        gale += (-side * force - gale) * (dt / 0.35f).coerceAtMost(1f); lift += (max(warn, 0.35f * soon) - lift) * (dt / 0.25f).coerceAtMost(1f)
        eyeNow = eye; cords.gale = gale; cords.begin(t, if (leaving) 0.999f else fade)
        for (i in events.indices) react(events[i])

        cast.step(run, dt, eye.x, eye.y, eye.z, Rise.party(rise) * fade); cords.load(run); lean(run)
        for (i in cast.figures.indices) { val f = cast.figures[i]; tintAt(f.y, tint); val l = if (night) lit(f.x, f.y + 0.012f, f.z) else 0f; val g = Tint.GLOW; f.tintR = tint[0] + (g[0] - tint[0]) * l; f.tintG = tint[1] + (g[1] - tint[1]) * l; f.tintB = tint[2] + (g[2] - tint[2]) * l }
        for (i in run.climbers.indices) {
            val k = run.climbers[i]; val f = cast.figures[k.id]
            if (f.landed) scraps.puff(f.x, f.y + 0.004f, f.z, 6, 0.09f, Paint.SNOW)
            if (k.state == ClimberState.Dangle) signs.ring(pen, eye, f.x, f.y - 0.013f, f.z, k.left, t, fade)
        }
        pen.reset(); cords.line(pen, run, waist)
        for (i in run.anchors.indices) { val a = run.anchors[i]; val f = flagOf(a); if (f > 0) pennant(pen, a, f, dt, Rise.flag(rise)); if (a.crack > 0f && a.crack < 1f) cracks(pen, a) }
        home(pen, run, dt, Rise.flag(rise))
        if (rise >= Rise.LONG) { places(pen, run); val q = run.cue; val wait = glove(run, dt); signs.cue(pen, eye, if (q != null && q.kind == com.jamesashley.expedition.sim.CueKind.GhostHand && !Signs.free(cast.aboard, wait)) null else q, dt, fade, cast.aboard >= Aboard.Greet) }
        pen.reset(); palm(pen, run); if (rise >= HAUL) haul(pen, run, smooth((rise - HAUL) / 0.3f))
        // Wind from the left (side -1) blows to the player's right.
        val wx = gale * 0.6f
        scraps.draw(pen, eye, dt, wx * c, -wx * s, fade)
        blow.draw(pen, eye, t, gale, lift, fade, snow)
        clockStep = dt; stormy = (stormy + (if (storm) dt else -dt) / 0.9f).coerceIn(0f, 1f); if (stormy > 0f) snow(pen)
        pen.reset()
        cords.watch(run, dt); cords.draw(pen, run, dt)
    }

    /** A gust pushes a rope and those on it aside together: feet and rope by the same way ([Cords.push]), only in the drawing. */
    private fun lean(run: Run) {
        for (i in run.climbers.indices) {
            val k = run.climbers[i]; if (k.rope < 0) continue; var r: com.jamesashley.expedition.sim.Rope? = null; for (j in run.ropes.indices) if (run.ropes[j].id == k.rope) r = run.ropes[j]
            val high = cords.push(r ?: continue); if (high < 1e-4f) continue; val e = 4f * k.ropeT * (1f - k.ropeT) * high; val b = cast.figures[k.id].bones; val x = cords.along * e
            var o = 0; while (o < b.size) { b[o + 3] += x; b[o + 7] += e; b[o + 11] += e; o += 12 }
        }
    }
    /** Where the paper sun is, in the mountain's frame: no plume hangs in front of it. */
    fun sun(stand: Stand, x: Float, y: Float, z: Float, there: Boolean) { val at = if (there) toRoot(P3(x, y, z), stand) else null; blow.sun = at }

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

    /** The flag of the last stretch that has one: the goal of all. */
    val goal = level.legs.indexOfLast { it.flag } + 1
    private val goalKey = if (goal > 0) level.legs[goal - 1].goal else ""
    /** The number of the flag to draw at [a], 0 for none: the goal's stands from the first moment, long before the rules show it. */
    fun flagOf(a: Anchor): Int = if (goalKey.isNotEmpty() && a.key == goalKey) goal else a.flag
    private val raised = FloatArray(FLAGS); private val flown = FloatArray(FLAGS)
    /**
     * The cloth, edged in snow so that it stands out from dark rock, and spread at all times. Until the flag is planted it
     * waves slowly at half height; then it runs up to the top, grows by a quarter and flutters. It leans out from the face
     * behind it, so that the rock never swallows it. The pole is a prop.
     */
    private fun pennant(pen: Pen, a: Anchor, n: Int, dt: Float, risen: Float) {
        val f = n.coerceIn(0, FLAGS - 1)
        if (risen > 0f) flown[f] = (flown[f] + dt / 0.5f).coerceAtMost(1f)
        raised[f] += ((if (a.planted && a.flag == n) 1f else 0f) - raised[f]) * (dt / 0.12f).coerceAtMost(1f)
        val dx = a.at.x - stand.foot.x; val dz = a.at.z - stand.foot.z
        // On the far right it flies back over the mountain, not out of the picture.
        val way = if (wind > 0.1f) (if (gale > 0f) 1f else -1f) else if (cos(stand.yaw) * dx - sin(stand.yaw) * dz > EDGE) -1f else 1f
        val k = 0.001f * fade * smooth(flown[f]) * risen * (if (drop < 0f) ((a.at.y - stand.foot.y + drop) / 0.02f).coerceIn(0f, 1f) else 1f); if (k < 1e-5f) return
        val out = yawOf(a)
        // Spread toward the chair, whichever way its ledge looks: never seen edge on.
        val turn = atan2(sin(stand.yaw) * SEAT - dx, cos(stand.yaw) * SEAT - dz); pen.frame(a.at.x + sin(out) * POLE_Z * k, a.at.y, a.at.z + cos(out) * POLE_Z * k, sin(turn), cos(turn), if (n == goal) k * GOAL else k)
        flag(pen, raised[f], way, wind, t, f, n == goal); pen.reset()
    }

    /** An expedition that ends without a flag ends at home: this ledge, the tent's on 8. */
    private val homeKey = level.legs.last().let { if (it.flag) null else it.goal }
    private var homing = 0f
    /**
     * Home's own sign: a small banner with the tent on it, there from the first moment, so that a picture tells that the way ends here and
     * not on the summit. On the way home ([Run.home]) it grows as big as the summit's.
     */
    private fun home(pen: Pen, run: Run, dt: Float, risen: Float) {
        val key = homeKey ?: return; val a = (if (key == level.camp.key) run.anchors.firstOrNull() else run.anchors.firstOrNull { it.key == key }) ?: return
        homing = (homing + (if (run.home != null) dt else -dt) / 0.6f).coerceIn(0f, 1f)
        val k = 0.001f * fade * risen * (1.15f + (GOAL - 1.15f) * smooth(homing)) * (if (drop < 0f) ((a.at.y - stand.foot.y + drop) / 0.02f).coerceIn(0f, 1f) else 1f); if (k < 1e-5f) return
        val out = yawOf(a); val x = a.at.x + cos(out) * HOME_U + sin(out) * HOME_V; val z = a.at.z - sin(out) * HOME_U + cos(out) * HOME_V
        val turn = atan2(sin(stand.yaw) * SEAT - (x - stand.foot.x), cos(stand.yaw) * SEAT - (z - stand.foot.z)); pen.frame(x, a.at.y, z, sin(turn), cos(turn), k)
        val was = pen.shade; pen.shade = false; pen.paint(Paint.INK); pen.tube(0f, 0f, 0f, 0f, 74f, 0f, 1.3f, 1.1f, 5, 2)
        val s = 2.5f * sin(t * 2.2f)
        fun box(x0: Float, y0: Float, x1: Float, y1: Float, z: Float) { val q = x1 / 36f * s; pen.quad(x0, y0, z, x1, y0, z + q, x1, y1, z + q, x0, y1, z, 0f, 0f, 1f) }
        fun tri(x0: Float, x1: Float, xt: Float, y0: Float, y1: Float, z: Float) = pen.quad(x0, y0, z + x0 / 36f * s, x1, y0, z + x1 / 36f * s, xt, y1, z + xt / 36f * s, xt, y1, z + xt / 36f * s, 0f, 0f, 1f)
        pen.paint(Paint.RED); box(1f, 40f, 39f, 72f, 0f)
        for (e in 0..1) { val o = if (e == 0) 1f else -1f; pen.paint(Paint.CANVAS); box(4f, 43f, 36f, 69f, 0.4f * o); pen.paint(Paint.RED); tri(8f, 32f, 20f, 47f, 65f, 0.8f * o); pen.paint(Paint.INK); tri(16f, 24f, 20f, 47f, 57f, 1.2f * o) }
        pen.shade = was; pen.reset()
    }

    // ---- palm and haul

    private var restX = 0f; private var restY = 0f; private var restZ = 0f; private var rested = 0f
    /** Seconds the hand that carries them has kept its place with nobody left off it; 0 otherwise. */
    private fun glove(run: Run, dt: Float): Float {
        val p = run.palm; if (p == null) { rested = 0f; return 0f }
        val dx = p.at.x - restX; val dy = p.at.y - restY; val dz = p.at.z - restZ
        if (dx * dx + dy * dy + dz * dz > STIR * STIR) { restX = p.at.x; restY = p.at.y; restZ = p.at.z; rested = 0f; return 0f }
        for (i in run.climbers.indices) { val s = run.climbers[i].state; if (s != ClimberState.Ride && s != ClimberState.Tent) { rested = 0f; return 0f } }
        rested += dt; return rested
    }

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
    private fun haul(pen: Pen, run: Run, k: Float) {
        val b = run.basket ?: return; val y = b.pulley.y - 0.024f; fun d(to: Float, at: Float) = at + (to - at) * k
        cords.plain(pen, d(b.at.x, b.pulley.x), d(b.at.y + 0.052f * fade, y), d(b.at.z, b.pulley.z), b.pulley.x - 0.010f * c, y, b.pulley.z + 0.010f * s)
        cords.plain(pen, b.pulley.x + 0.010f * c, y, b.pulley.z - 0.010f * s, d(b.handle.x, b.pulley.x), d(b.handle.y, y), d(b.handle.z, b.pulley.z))
        if (k < 1f) { pen.reset(); return }
        val hot = !b.held && run.hover.let { it != null && it.target == Target.Basket }
        val r = 0.0085f * fade * if (b.held) 1.2f else if (hot) 1.4f else 1f + 0.08f * sin(t * 5f)
        // Within reach it lights up as a ledge does: yellow with an ink edge.
        if (hot) { pen.face(eyeNow, b.handle.x, b.handle.y, b.handle.z); pen.shade = false; val o = r + 0.0045f + 0.001f * sin(t * 6f); pen.paint(Paint.YELLOW); pen.band(0f, 0f, 0f, o, o + 0.0045f, 18); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, o + 0.0045f, o + 0.0065f, 18); pen.shade = true; pen.reset() }
        pen.paint(if (hot) Paint.YELLOW else Paint.WOOD); pen.ball(b.handle.x, b.handle.y, b.handle.z, r, r, r, 8, 3); pen.reset()
    }

    // ---- wind and snow

    /** A place in the mountain's frame, in the root's: [v]. */
    private fun put(x: Float, y: Float, z: Float) { v[0] = stand.foot.x + c * x + s * z; v[1] = stand.foot.y + y; v[2] = stand.foot.z - s * x + c * z }

    /** Storm: scraps of snow, all one way, round the mountain. */
    private fun snow(pen: Pen) {
        // Driven across the whole mountain from the left, before it and behind it: long streaks, faster and flatter the harder it blows.
        pen.shade = false; pen.paint(Paint.SNOW); drive += clockStep * (0.75f + 0.9f * wind)
        for (i in 0 until FLAKES) {
            val h = (i * 0.618034f) % 1f; val d = (i * 0.754878f) % 1f; val w = (i * 0.569840f) % 1f; val u = (drive * (0.8f + 0.5f * d) + h * 7f) % 1f
            put(-0.68f + 1.36f * u, 0.03f + (top + 0.22f) * d - 0.20f * (u - 0.5f) + 0.012f * sin(t * 3f + i), -0.24f + 0.60f * w)
            val k = sin(PI.toFloat() * u) * fade * stormy; if (k < 0.05f) continue
            val long = (0.010f + 0.016f * w) * k; val thin = (0.0007f + 0.0009f * d) * k
            pen.face(eye, v[0], v[1], v[2]); pen.quad(-long, 0.16f * long - thin, 0f, long, -0.16f * long - thin, 0f, long, -0.16f * long + thin, 0f, -long, 0.16f * long + thin, 0f, 0f, 0f, 1f)
        }
        pen.shade = true; pen.reset()
    }
    private var drive = 0f; private var clockStep = 0f; /** How much of the storm is there, 0..1. */ private var stormy = 0f

    companion object {
        /** Millimetres behind a ledge's middle: the pennant's pole. */
        /** Right of this a flag flies to the left; how far before the foot the chair stands, metres. */
        const val EDGE = 0.24f; private const val SEAT = 0.75f
        const val POLE_Z = -26f
        /** Home's sign, between tent and coil at the back of the ledge, metres. */
        private const val HOME_U = 0.014f; private const val HOME_V = -0.046f
        /** Anchors asked about; how much longer than the straight way a rope is at least. */
        const val MOST = 32; const val SLACK = 1.02f
        const val FLAGS = 8
        /** A hand that moves less than this, metres, is still. */
        private const val STIR = 0.02f
        /** The goal's flag is this much bigger than the others, pole and all. */
        const val GOAL = 1.9f
        private const val FLAKES = 130; /** The haul's ropes come when their ledge and pulley stand, seconds after the start. */ private const val HAUL = 2.45f
        /** A peg's small ledge, 7 x 5 cm. */
        private val PEG_RIM = FloatArray(20) { i -> val a = TAU * (i / 2) / 10; if (i % 2 == 0) cos(a) * 0.035f else sin(a) * 0.025f }
        /** The cloth in the pole's frame, millimetres. [up] 0 waiting .. 1 planted; [way] 1 to the right; [t] and [f] move it. */
        fun flag(pen: Pen, up: Float, way: Float, wind: Float, t: Float, f: Int, goal: Boolean = false) {
            val was = pen.shade; pen.shade = false
            val size = 1f + 0.25f * up; val rim = 2.6f; val tall = 14f * size; val long = 11f * size * (1f + 0.30f * wind)
            var x0 = way * 1.6f; var y0 = 46f + 16f * up; var z0 = 0f
            // The goal's is a banner with two tails and the mountain on it: snow, and a yellow sun over its shoulder.
            val thin = if (goal) 0.05f else 1f / 5; val px = foldX; val pz = foldZ
            for (i in 0..CLOTH) {
                // A band of snow along the pole, five pieces of red, and a tip of snow.
                val band = i == 0; val q = i - 1
                val sag = if (band) 0f else 0.10f * (1f - up) * (1f - wind).coerceAtLeast(0f)
                val wave = if (band) 0f else ((0.16f + 0.16f * up) * (1f - 0.6f * wind) + 0.10f * wind) * sin(t * (2.6f + 4f * up + 11f * wind) - q * 1.1f + f)
                val len = if (band) 3f else long; val a = LEAN + wave
                val x1 = x0 + way * len * cos(a); val y1 = y0 - len * sin(sag); val z1 = z0 + len * sin(a)
                val h0 = if (band) tall else tall * (1f - q * thin); val h1 = if (band) tall else tall * (1f - (q + 1) * thin)
                if (!band) { px[q] = x0; pz[q] = z0; px[q + 1] = x1; pz[q + 1] = z1 }
                // Paper folds: the pieces that turn away are a shade darker, and nothing is lost in the dark.
                pen.paint(if (band) Paint.SNOW else Paint.RED, if (wave > 0.12f) 0.80f else 1f)
                if (goal && i == CLOTH) { pen.quad(x0, y0 + h0, z0, x1, y1 + h1, z1, x1, y1 + h1 * 0.55f, z1, x0, y0, z0, 0f, 0f, 1f); pen.quad(x0, y0, z0, x1, y1 - h1 * 0.55f, z1, x1, y1 - h1, z1, x0, y0 - h0, z0, 0f, 0f, 1f) }
                else pen.quad(x0, y0 + h0, z0, x1, y1 + h1, z1, x1, y1 - h1, z1, x0, y0 - h0, z0, 0f, 0f, 1f)
                pen.paint(Paint.SNOW)
                pen.quad(x0, y0 + h0 + rim, z0, x1, y1 + h1 + rim, z1, x1, y1 + h1, z1, x0, y0 + h0, z0, 0f, 0f, 1f)
                pen.quad(x0, y0 - h0, z0, x1, y1 - h1, z1, x1, y1 - h1 - rim, z1, x0, y0 - h0 - rim, z0, 0f, 0f, 1f)
                x0 = x1; y0 = y1; z0 = z1
            }
            if (goal) { emblem(pen, 46f + 16f * up, tall); pen.shade = was; return }
            val x1 = x0 + way * 6f * cos(LEAN); val z1 = z0 + 6f * sin(LEAN)
            pen.quad(x0, y0 + rim, z0, x1, y0, z1, x1, y0, z1, x0, y0 - rim, z0, 0f, 0f, 1f)
            pen.shade = was
        }
        private val foldX = FloatArray(6); private val foldZ = FloatArray(6)
        /** Laid on the folds of the cloth, on both its sides: [y] its middle, [h] half its height. */
        private fun emblem(pen: Pen, y: Float, h: Float) {
            for (side in 0..1) { val off = if (side == 0) 0.5f else -0.5f
                fun tri(a: Float, ay: Float, b: Float, by: Float, c: Float, cy: Float) { fun x(s: Float): Float { val i = s.toInt().coerceAtMost(4); return foldX[i] + (foldX[i + 1] - foldX[i]) * (s - i) }; fun z(s: Float): Float { val i = s.toInt().coerceAtMost(4); return foldZ[i] + (foldZ[i + 1] - foldZ[i]) * (s - i) + off }
                    pen.quad(x(a), y + ay * h, z(a), x(b), y + by * h, z(b), x(c), y + cy * h, z(c), x(c), y + cy * h, z(c), 0f, 0f, 1f) }
                pen.paint(Paint.YELLOW); for (i in 0 until 6) { val a = TAU * i / 6; val b = TAU * (i + 1) / 6; tri(2.85f, 0.36f, 2.85f + 0.36f * cos(a), 0.36f + 0.30f * sin(a), 2.85f + 0.36f * cos(b), 0.36f + 0.30f * sin(b)) }
                // Cut along the folds, so that the cloth never comes through.
                pen.paint(Paint.SNOW); tri(0.45f, -0.62f, 1f, -0.62f, 1f, 0.02f); tri(1f, -0.62f, 1.55f, 0.66f, 1f, 0.02f); tri(1f, -0.62f, 2f, -0.62f, 1.55f, 0.66f); tri(2f, -0.62f, 2f, 0.05f, 1.55f, 0.66f)
                tri(2f, -0.62f, 2.45f, 0.10f, 2f, -0.10f); tri(2f, -0.62f, 3f, -0.62f, 2.45f, 0.10f); tri(3f, -0.62f, 3f, -0.45f, 2.45f, 0.10f)
            }
        }
        /** Red pieces of the cloth; and how far it leans out from the rock behind, radians. */
        private const val CLOTH = 5; private const val LEAN = 0.45f
        fun toRoot(p: P3, stand: Stand): P3 { val c = cos(stand.yaw); val s = sin(stand.yaw); return P3(stand.foot.x + c * p.x + s * p.z, stand.foot.y + p.y, stand.foot.z - s * p.x + c * p.z) }
    }
}
