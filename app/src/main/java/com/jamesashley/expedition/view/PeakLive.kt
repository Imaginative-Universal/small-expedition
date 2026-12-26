package com.jamesashley.expedition.view

import com.jamesashley.expedition.figure.Aboard
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.smooth
import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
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
    private val signs = Signs()
    val scraps = Scraps(40); /** What lies and runs on the real table, where the mountain stands on one. */ var litter: Litter? = null
    private val c = cos(stand.yaw); private val s = sin(stand.yaw)
    private var t = 0f; private var fade = 1f; private var eye = Vector3(0f, 0f, 0f)
    /** How hard it blows 0..1, and the same with its way in it: over 0 to the player's right. */
    private val wind get() = abs(gale); private var gale = 0f; private var lift = 0f; private var side = 1
    private val windy = Idea.Wind in level.ideas; private val blow = Gale(level, stand, rims, tips)
    /** Snow in light and in shade under the sky of now ([Gale.tones]); the mountain is on its way out. */
    val snow = FloatArray(9) { 1f }; var leaving = false
    /** How much of the weather is left while the mountain goes, 1..0; and climbers under this number have left it: they still cheer in the rules, but throw up no snow. */
    var wane = 1f; var left = 0
    /** How far the mountain is under its place, metres, 0 or less: a flag is gone when its ledge comes to the ground. */
    var drop = 0f
    /** The haul as it is this frame: the rules make a new one each time they are asked. */
    var basket: com.jamesashley.expedition.sim.Basket? = null
    private var eyeNow = Vector3(0f, 0f, 0f)
    /** At night, how much of the lantern's pool a place gets. */
    var night = false
    /** Of plain floats: a Kotlin function type would box them. */
    fun interface Light { fun at(x: Float, y: Float, z: Float): Float }
    fun interface Tinting { fun at(y: Float, to: FloatArray) }
    var lit = Light { _, _, _ -> 1f }
    /** Snow blows by itself (the Storm sky). */
    var storm = false
    private val v = FloatArray(3); /** For a measurement: before and after the cast's step. */ internal var lap: ((Int) -> Unit)? = null
    private val waist: (Int, FloatArray, Int) -> Unit = { id, to, o -> cast.figures[id].waist(to, o) }
    /** Everything as before the first frame, with the climbers of [fresh]. */
    fun reset(fresh: Cast) { cast = fresh; cords.clear(); scraps.clear(); litter?.clear(); rifts.clear(); raised.fill(0f); dulled.fill(0f); markAt = null; markK = 0f; flown.fill(0f); gale = 0f; lift = 0f; side = 1; leaving = false }

    /** The sky's tint for the climbers, and the dark they have outside the lantern's light. */
    val tint = floatArrayOf(1f, 1f, 1f)
    /** That tint at a height, for the time in which one sky follows another ([Front]). */
    var tintAt = Tinting { _, _ -> }

    /**
     * Moves everything on by [dt] and draws it. [rise]: seconds since the mountain began to rise; nothing of the
     * party or the signs shows before its time in [Rise].
     */
    fun draw(pen: Pen, run: Run, events: List<Event>, dt: Float, eye: Vector3, fade: Float, rise: Float) {
        t += dt; this.eye = eye; this.fade = fade
        pen.count = 0; pen.eye(eye); pen.reset()
        val gust = run.gust
        if (gust.stage != GustStage.None) side = gust.side
        // While all stand still for Hob, and while somebody hauls, only that is to be seen. A gust of the rules is drawn all the same: nobody is taken by a wind one does not see.
        val rests = run.calm
        // Where wind is the idea there is always some; a gust announces itself: the plumes turn, grow and rise, then it blows.
        val warn = if (gust.stage == GustStage.Warn) (gust.strength / 0.3f).coerceIn(0f, 1f) else 0f
        val force = if (gust.stage == GustStage.Blow) 0.75f + 0.25f * gust.strength else if (gust.stage == GustStage.Warn) 0.30f + 0.35f * warn else if ((windy || storm) && !rests && rise >= Rise.LONG) 0.30f else 0f
        // The rules know of it a second before: the plumes begin to turn.
        val soon = if (gust.stage == GustStage.None && run.gustIn < 1f) 1f - run.gustIn.coerceAtLeast(0f) else 0f; if (soon > 0f && run.gustSide != 0) side = run.gustSide
        gale += (-side * force - gale) * (dt / 0.35f).coerceAtMost(1f); lift += (max(warn, 0.35f * soon) - lift) * (dt / 0.25f).coerceAtMost(1f)
        eyeNow = eye; cords.gale = gale; cords.begin(t, if (leaving) 0.999f else fade)
        for (i in events.indices) react(events[i])

        lap?.invoke(6); cast.step(run, dt, eye.x, eye.y, eye.z, Rise.party(rise) * fade); lap?.invoke(8); cords.load(run); lean(run)
        for (i in cast.figures.indices) { val f = cast.figures[i]; tintAt.at(f.y, tint); val l = if (night) lit.at(f.x, f.y + 0.012f, f.z) else 0f; val g = Tint.GLOW; f.tintR = tint[0] + (g[0] - tint[0]) * l; f.tintG = tint[1] + (g[1] - tint[1]) * l; f.tintB = tint[2] + (g[2] - tint[2]) * l
            if (praise > 0f) { val b = 1f - Praise.BACK * praise * Praise.away(f.x - px, f.y + 0.012f - py, f.z - pz); f.tintR *= b; f.tintG *= b; f.tintB *= b } }
        if (praise > 0f) rays(pen, run)
        for (i in run.climbers.indices) {
            val k = run.climbers[i]; val f = cast.figures[k.id]
            if (f.landed && k.id >= left) scraps.puff(f.x, f.y + 0.004f, f.z, 6, 0.09f, Paint.SNOW)
            if (k.state == ClimberState.Dangle) signs.ring(pen, eye, f.x, f.y - 0.013f, f.z, k.left, t, fade)
        }
        pen.reset(); cords.line(pen, run, waist)
        for (i in run.anchors.indices) { val a = run.anchors[i]; val f = flagOf(a); if (f > 0) pennant(pen, a, f, dt, Rise.flag(rise)); cracks(pen, a, dt) }
        home(pen, run, dt, Rise.flag(rise))
        if (rise >= Rise.LONG) { places(pen, run); marked(pen, run, dt); signs.cue(pen, eye, run.cue.takeIf { it?.kind != CueKind.Coil || !cast.showing }, dt, fade); guide(run, dt) }
        pen.reset(); palm(pen, run); if (rise >= HAUL) haul(pen, run, smooth((rise - HAUL) / 0.3f))
        // Wind from the left (side -1) blows to the player's right.
        val wx = gale * 0.6f
        scraps.draw(pen, eye, dt, wx * c, -wx * s, fade * wane)
        blow.draw(pen, eye, t, gale, lift, fade * wane, snow, 1f - praise)
        clockStep = dt; stormy = (stormy + (if (storm && !rests) dt else -dt) / 0.9f).coerceIn(0f, 1f); if (stormy > 0f) snow(pen); if (night && lamp[3] > 0.03f) motes(pen)
        litter?.let { it.wind(gale, (windy || storm) && !rests && rise >= Rise.LONG && !leaving, dt); it.draw(pen, snow, dt, if (leaving) 0f else 1f) }
        pen.reset(); pulls = run.pull != null || basket?.held == true; blows = gust.stage == GustStage.Blow || gust.stage == GustStage.Warn; falls = false; for (i in run.anchors.indices) { val f = rifts[run.anchors[i].key]; if (f != null && f.fell < FALL) falls = true }
        cords.watch(run, dt); cords.draw(pen, run, dt)
    }

    /** How much of the light is on the find, 0..1 ([Praise]), and where that is; [hob]: it is he, not a thing. */
    var praise = 0f; private var px = 0f; private var py = 0f; private var pz = 0f; private var big = 1f; private var hob = false
    fun praised(x: Float, y: Float, z: Float, size: Float, hob: Boolean) { px = x; py = y; pz = z; big = size; this.hob = hob }
    /**
     * Behind it a pale disc of paper with an ink edge, as on its card, and rays as the lantern has, long and short, turning slowly. Behind the
     * find when that is held up; when it is no higher than the heads round it, over their middle like a sun coming up behind them all. Never before
     * anybody, never behind the goal's flag, and no ray goes lower than the heads.
     */
    private fun rays(pen: Pen, run: Run) {
        val ax = eye.x - px; val ay = eye.y - py; val az = eye.z - pz; val al = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.05f)
        fun behind(x: Float, y: Float, z: Float) = -((x - px) * ax + (y - py) * ay + (z - pz) * az) / al // from the find
        var top = -9f; var others = -9f; var deep = 0f; var sx = 0f; var sz = 0f; var n = 0
        for (i in cast.figures.indices) { val f = cast.figures[i]; if (!f.visible) continue; val dx = f.x - px; val dz = f.z - pz; val d = dx * dx + dz * dz; if (d > NEAR * NEAR || abs(f.y - py) > NEAR) continue
            val head = f.y + HEAD * f.big; top = max(top, head); if (d > 0.010f * 0.010f) others = max(others, head); deep = max(deep, behind(f.x, f.y + 0.02f, f.z)); sx += f.x; sz += f.z; n++ }
        val low = if (n == 0) 0f else 1f - smooth((py + 0.004f - top) / 0.012f); val line = if (n == 0) -9f else if (low > 0.5f) top else others
        var x = px; var y = py; var z = pz; if (n > 0) { if (!hob) { x += (sx / n - px) * low; z += (sz / n - pz) * low }; y += (max(py, top - 0.006f) - py) * low }
        // Held up it is over the others already, and may stand right behind the find: farther back the flag would cut into it.
        val off = behind(x, y, z); var back = 0.012f + (max(0.012f, deep - off + 0.014f) - 0.012f) * low
        for (i in run.anchors.indices) { val a = run.anchors[i]; if (flagOf(a) == goal && goal > 0 && a.at.to(P3(px, a.at.y, pz)) < NEAR) { val w = yawOf(a); val v = POLE_Z * 0.001f; back = min(back, max(0.004f, behind(a.at.x + sin(w) * v, y, a.at.z + cos(w) * v) - off - 0.012f)) } }
        pen.reset(); pen.face(eye, x, y, z); pen.shade = false; pen.shift(0f, 0f, -back)
        val big = big.coerceIn(1.25f, 1.6f) * (1f + 0.45f * low); val turn = t * 0.5f; val r = 0.0185f * big * praise
        pen.paint(Paint.INK); pen.disc(0f, 0f, -0.0006f, r + 0.0012f, r + 0.0012f, 24); pen.paint(Paint.SNOW); pen.disc(0f, 0f, 0f, r, r, 24)
        for (i in 0 until 12) { val a = TAU * i / 12 + turn; val c = cos(a); val s = sin(a); val r0 = 0.021f * big; val free = smooth((y + s * r0 - line) / 0.010f); if (free < 0.05f) continue
            val r1 = r0 + (if (i % 2 == 0) 0.020f else 0.012f) * big * praise * free; val w = 0.0024f * big * praise * free
            pen.paint(Paint.INK); ray(pen, c, s, r0 - 0.0010f, r1 + 0.0016f, w + 0.0012f, -0.0006f); pen.paint(Paint.YELLOW); ray(pen, c, s, r0, r1, w, 0f) }
        pen.shade = true; pen.reset()
    }
    private fun ray(pen: Pen, x: Float, y: Float, r0: Float, r1: Float, w: Float, z: Float) = pen.quad(x * r0 + y * w * 0.5f, y * r0 - x * w * 0.5f, z, x * r1 + y * w, y * r1 - x * w, z, x * r1 - y * w, y * r1 + x * w, z, x * r0 - y * w * 0.5f, y * r0 + x * w * 0.5f, z, 0f, 0f, 1f)

    /** A gust pushes a rope and those on it aside together: feet and rope by the same way ([Cords.push]), only in the drawing. */
    private fun lean(run: Run) {
        for (i in run.climbers.indices) {
            val k = run.climbers[i]; if (k.rope < 0) continue; var r: com.jamesashley.expedition.sim.Rope? = null; for (j in run.ropes.indices) if (run.ropes[j].id == k.rope) r = run.ropes[j]
            val high = cords.push(r ?: continue); if (high < 1e-4f) continue; val e = 4f * k.ropeT * (1f - k.ropeT) * high; val b = cast.figures[k.id].bones; val x = cords.along * e; val y = e + cords.buck(r, k.ropeT)
            var o = 0; while (o < b.size) { b[o + 3] += x; b[o + 7] += y; b[o + 11] += e; o += 12 }
        }
    }
    /** Where the paper sun is, in the mountain's frame: no plume hangs in front of it. */
    fun sun(stand: Stand, x: Float, y: Float, z: Float, there: Boolean) { if (!there) { blow.sun = null; return }; if (blow.sun != null && x == sunX && y == sunY && z == sunZ) return; sunX = x; sunY = y; sunZ = z; blow.sun = toRoot(P3(x, y, z), stand) }
    private var sunX = 0f; private var sunY = 0f; private var sunZ = 0f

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
            is Event.Ice -> { puff(if (e.stage == 2) 12 else if (e.stage == 1) 9 else 4, if (e.stage == 0) 0.06f else 0.15f, Paint.ICE); if (e.stage > 0) puff(5, 0.10f, Paint.SNOW) }
            is Event.Hauled -> if (e.up) puff(3, 0.05f, Paint.BRASS)
            else -> {}
        }
    }

    // ---- ledges

    /** The ledge of the level that [a] is, or null for a peg. */
    fun spec(a: Anchor): LedgeSpec? { if (a.key.isEmpty()) return null; val all = level.ledges; for (i in all.indices) if (all[i].key == a.key) return all[i]; return null }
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
                if (i >= MOST || !open[i] || a.id == p.from.id || spec(a)?.ground == Ground.Snow || a.crack >= 1f || far(a.at, f) * SLACK > have || joined(run, p.from, a)) continue
                lip(pen, a, 0f)
            }
            val to = p.target; if (to != null) signs.here(pen, to.at.x, to.at.y, to.at.z, t, fade)
            p.ghost?.let { it.point(1f, v, 0); if (to == null) signs.here(pen, v[0], v[1], v[2], t, fade) }
        } else { asked = -1; if (h != null && h.target == Target.Anchor) for (i in run.anchors.indices) { val a = run.anchors[i]; if (a.id == h.id) { lip(pen, a, 1.6f); signs.here(pen, a.at.x, a.at.y, a.at.z, t, fade) } } }
    }

    private var markAt: P3? = null; private var markK = 0f
    /**
     * The bright ring on the ledge the rules mean ([Run.mark]), with a cue or without one; it opens and closes in a quarter of a second. None where the player's own rope or hand
     * has lit that ledge already. And what answers the first look of a night.
     */
    private fun marked(pen: Pen, run: Run, dt: Float) {
        val m = if (leaving) null else run.mark?.at; val at = markAt; val same = m != null && at != null && m.to(at) < 0.001f
        if (at == null || same) { if (m != null) markAt = m; markK = (markK + (if (m != null) dt else -dt) / 0.25f).coerceIn(0f, 1f) } else { markK -= dt / 0.25f; if (markK <= 0f) { markK = 0f; markAt = m } }
        val p = markAt
        if (p != null && markK > 0f) { val lit = run.pull?.target?.at ?: run.hover?.takeIf { it.target == Target.Anchor }?.at; if (lit == null || lit.to(p) > 0.03f) signs.here(pen, p.x, p.y, p.z, t, fade * smooth(markK)) }
        pen.reset(); run.lantern?.let { l -> l.answer?.let { signs.spark(pen, eye, it.x, it.y, it.z, l.since, fade) } }
    }

    private fun far(a: P3, b: P3): Float { val x = a.x - b.x; val y = a.y - b.y; val z = a.z - b.z; return sqrt(x * x + y * y + z * z) }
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

    /** What is drawn of a ledge's ice: how far it has cracked, which jumps after the rules' steps, and since when it falls. */
    private class Rift { var shown = 0f; var fell = 9f }
    private val rifts = HashMap<String, Rift>()
    /**
     * Ice giving way in three jumps, as the rules have them: two short cracks, then five to the rim and down over its edge, then all of them wide with a ring
     * between, so that one sees the pieces it will go in. Dark blue wedges, widest at the middle. Then it goes: [shards].
     */
    private fun cracks(pen: Pen, a: Anchor, dt: Float) {
        val r = rims[a.key] ?: return; val f = rifts[a.key] ?: (if (a.crack > 0f) Rift().also { rifts[a.key] = it } else return)
        if (a.crack >= 1f) { if (f.shown > 0f) { f.shown = 0f; f.fell = 0f; litter?.smash(a.at.x, a.at.y, a.at.z) }; if (f.fell < FALL) { f.fell += dt; shards(pen, a, r, f.fell) }; return }
        f.fell = 9f; val to = if (a.crack <= 0f) 0f else if (a.crack < 0.3f) 1f else if (a.crack < 0.7f) 2f else 3f
        // A jump takes a tenth of a second; frozen back it is whole at once.
        f.shown = if (to < f.shown) to else min(to, f.shown + dt * 10f); if (f.shown <= 0f) return
        // As the plate tips ([PeakView]), or its back would rise over them.
        tip = 0.07f * smooth((a.crack - 0.5f) * 4f)
        val n = r.size / 2; val y = a.at.y + 0.0014f; val two = (f.shown - 1f).coerceIn(0f, 1f); val three = (f.shown - 2f).coerceIn(0f, 1f); pen.shade = false; pen.paint(Paint.BLUE, 0.22f)
        for (i in 0 until PLATES) {
            val out = if (i % 3 == 0) 0.45f * min(1f, f.shown) + 0.55f * two else two; if (out <= 0.02f) continue
            val e = edge(i, n); val rx = r[e * 2]; val rz = r[e * 2 + 1]; val l = 1f / sqrt(rx * rx + rz * rz).coerceAtLeast(1e-3f); val w = 0.0013f + 0.0010f * two + 0.0016f * three; val side = if (i % 2 == 0) 0.008f else -0.008f
            // Bent once on its way out.
            val mx = rx * 0.5f * out - rz * l * side * out; val mz = rz * 0.5f * out + rx * l * side * out; val ex = rx * out; val ez = rz * out
            slit(pen, a, y, 0f, 0f, mx, mz, w * 1.25f, w); slit(pen, a, y, mx, mz, ex, ez, w, w * (if (two >= 1f) 0.9f else 0.15f))
            // Over the edge and down its front, on the side the player sees.
            if (two > 0f && rz > 0f) { val h = (0.010f + 0.012f * three) * two; val px = -rz * l * w; val pz = rx * l * w; val y = y - tip * (s * rx + c * rz); val gx = a.at.x + rx * 1.02f; val gz = a.at.z + rz * 1.02f + 0.001f
                pen.quad(gx - px, y, gz - pz, gx - px * 0.2f, y - h, gz - pz * 0.2f, gx + px * 0.2f, y - h, gz + pz * 0.2f, gx + px, y, gz + pz, rx * l, 0f, rz * l) }
            if (three > 0f) { val o = edge((i + 1) % PLATES, n); val q = if (i % 2 == 0) 0.52f else 0.66f; val q1 = if (i % 2 == 0) 0.66f else 0.52f; slit(pen, a, y, rx * q, rz * q, rx * q + (r[o * 2] * q1 - rx * q) * three, rz * q + (r[o * 2 + 1] * q1 - rz * q) * three, w * 0.8f, w * 0.5f) }
        }
        pen.shade = true
    }
    private var tip = 0f
    private fun edge(i: Int, n: Int) = (i * n / PLATES + 1) % n
    /** A wedge on the ice from one place to another beside the ledge's middle, its half widths there. */
    private fun slit(pen: Pen, a: Anchor, y: Float, x0: Float, z0: Float, x1: Float, z1: Float, w0: Float, w1: Float) {
        val dx = x1 - x0; val dz = z1 - z0; val l = 1f / sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f); val nx = -dz * l; val nz = dx * l
        val y0 = y - tip * (s * x0 + c * z0); val y1 = y - tip * (s * x1 + c * z1)
        pen.quad(a.at.x + x0 + nx * w0, y0, a.at.z + z0 + nz * w0, a.at.x + x1 + nx * w1, y1, a.at.z + z1 + nz * w1, a.at.x + x1 - nx * w1, y1, a.at.z + z1 - nz * w1, a.at.x + x0 - nx * w0, y0, a.at.z + z0 - nz * w0, 0f, 1f, 0f)
    }
    /** The plate gone to pieces along its cracks, [since] seconds ago: each falls, turns outward and shrinks away at last. */
    private fun shards(pen: Pen, a: Anchor, r: FloatArray, since: Float) {
        val n = r.size / 2; pen.shade = true
        for (i in 0 until PLATES) {
            val e0 = edge(i, n); val e1 = edge((i + 1) % PLATES, n); val em = (e0 + ((e1 - e0 + n) % n) / 2) % n; val cx = (r[e0 * 2] + r[e1 * 2] + r[em * 2]) / 4; val cz = (r[e0 * 2 + 1] + r[e1 * 2 + 1] + r[em * 2 + 1]) / 4
            val late = (since - 0.05f * ((i * 2) % PLATES)).coerceAtLeast(0f); val drop = 0.9f * late * late; val away = 1f + 1.1f * late; val k = (1f - smooth((since - FALL + 0.3f) / 0.3f)) * fade; if (k <= 0.01f) continue
            pen.reset(); pen.shift(a.at.x + cx * away, a.at.y - drop, a.at.z + cz * away); pen.turnX(late * (1.6f + 0.5f * i) * (if (cz >= 0f) 1f else -1f)); pen.turnZ(late * (if (cx >= 0f) -1.8f else 1.8f))
            fun x(o: Int) = (if (o < 0) 0f else r[o * 2]) * k - cx * k
            fun z(o: Int) = (if (o < 0) 0f else r[o * 2 + 1]) * k - cz * k
            val d = -0.022f * k
            pen.paint(Paint.ICE); pen.quad(x(-1), 0f, z(-1), x(e1), 0f, z(e1), x(em), 0f, z(em), x(e0), 0f, z(e0), 0f, 1f, 0f)
            pen.paint(Paint.ICE, 0.62f)
            fun wall(p: Int, q: Int) { val ux = x(q) - x(p); val uz = z(q) - z(p); val l = 1f / sqrt(ux * ux + uz * uz).coerceAtLeast(1e-4f); pen.quad(x(p), 0f, z(p), x(q), 0f, z(q), x(q) * 0.7f, d, z(q) * 0.7f, x(p) * 0.7f, d, z(p) * 0.7f, uz * l, 0f, -ux * l) }
            wall(-1, e0); wall(e0, em); wall(em, e1); wall(e1, -1)
        }
        pen.reset()
    }

    // ---- pennants

    /** The flag of the last stretch that has one: the goal of all. */
    val goal = level.legs.indexOfLast { it.flag } + 1
    private val goalKey = if (goal > 0) level.legs[goal - 1].goal else ""
    /** The number of the flag to draw at [a], 0 for none: the goal's stands from the first moment, long before the rules show it. */
    fun flagOf(a: Anchor): Int = if (goalKey.isNotEmpty() && a.key == goalKey) goal else a.flag
    private val raised = FloatArray(FLAGS); private val dulled = FloatArray(FLAGS); private val flown = FloatArray(FLAGS)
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
        // While the light is on a find the goal's cloth is furled to the pole: nothing red behind what they hold up. Then it runs out again.
        val turn = atan2(sin(stand.yaw) * SEAT - dx, cos(stand.yaw) * SEAT - dz); pen.frame(a.at.x + sin(out) * POLE_Z * k, a.at.y, a.at.z + cos(out) * POLE_Z * k, sin(turn), cos(turn), if (n == goal) k * GOAL else k)
        // Out of reach yet: dimmer, so that the eye goes to the marked ledge first.
        dulled[f] = (dulled[f] + (if (a.distant && a.flag == n) dt else -dt) / 0.4f).coerceIn(0f, 1f)
        flag(pen, raised[f], way, wind, t, f, n == goal, if (n == goal) smooth(praise) else 0f, 1f - DULL * smooth(dulled[f])); pen.reset()
    }

    /** An expedition that ends without a flag ends at home: this ledge, the tent's on 8. */
    private val homeKey = level.legs.last().let { if (it.flag) null else it.goal }
    private var homing = 0f
    private fun named(run: Run, key: String): Anchor? { for (i in run.anchors.indices) if (run.anchors[i].key == key) return run.anchors[i]; return null }
    /**
     * Home's own sign: a small banner with the tent on it, there from the first moment, so that a picture tells that the way ends here and
     * not on the summit. On the way home ([Run.home]) it grows as big as the summit's.
     */
    private fun home(pen: Pen, run: Run, dt: Float, risen: Float) {
        val key = homeKey ?: return; val a = (if (key == level.camp.key) run.anchors.firstOrNull() else named(run, key)) ?: return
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

    /** Set by the view once the mountain stands. */
    var guide: Guide? = null
    /** Whether the hand is to show this: what the player can do already it leaves alone ([com.jamesashley.expedition.play.Learned]). */
    var teaches: (Cue) -> Boolean = { true }
    private var due = 0f; private val way = Way(); private var askedT = -9f; private var own = false
    /** The hand of light, for whatever the rules want a hand to do. */
    private fun guide(run: Run, dt: Float) {
        val g = guide ?: return; val q = run.cue?.takeIf(teaches); var from: Anchor? = null; var goal: Anchor? = null
        if (q != null) for (i in run.anchors.indices) { val k = run.anchors[i]; if (k.at.to(q.at) < 0.03f) from = k; if (q.to != null && k.at.to(q.to) < 0.03f) goal = k }
        val act = if (leaving) null else Signs.act(q, (run.palm?.aboard ?: 0) > 0, from != null); due = if (act == null) 0f else due + dt
        // The first rope's end, while Ada holds it up, is what the hand should take.
        var a = q?.at ?: P3.ZERO; val b = q?.to ?: a; val up = act == Act.Tie && cast.offers && from === run.coilOn
        if (up) { val x = eye.x - a.x; val z = eye.z - a.z; val l = sqrt(x * x + z * z).coerceAtLeast(1e-3f); a += P3(x / l * END_NEAR, END_UP, z / l * END_NEAR) }
        // The rules draw it back while the player does the right thing; and it is gone as soon as a hand of theirs is there. While they carry somebody theirs is at the start.
        own = act != null && (if (own) AWAY else CLOSE).let { mine(a, b, act, it) || up && mine(q!!.at, b, act, it) }
        val need = q?.strength ?: 0f; val on = act != null && need > 0f && !own && Signs.free(cast.aboard, due)
        // Which way it comes is thought out while it is not seen, and anew before each round.
        val r = rock; if (on && r != null && !way.thinking && (way.differs(act!!, a, b) || g.renews && t - askedT > 1f)) {
            askedT = t; val e = P3(eye.x, eye.y, eye.z); val flat = act == Act.Carry || act == Act.Bring || act == Act.Fetch; val moves = act != Act.Hold && act != Act.Offer; val things = seen(run, a, b)
            val rope = q!!.kind == CueKind.Rope; val ball = basket?.let { it.handle.to(a) < 0.03f } == true
            // What it takes goes with it: the end of a pull is no other thing.
            val ta = if (!up && from != null && act != Act.Pull) Reach.Touch(a, LEDGE, rims[from!!.key]) else Reach.Touch(a, if (up || rope) ROPE else if (ball) KNOB else if (act == Act.Pull) MAN else LEDGE)
            val tb = if (act == Act.Pull) Reach.Touch(b, if (rope) ROPE else if (ball) KNOB else MAN) else if (goal != null) Reach.Touch(b, LEDGE, rims[goal!!.key]) else Reach.Touch(b, LEDGE)
            way.ask(act, a, b, atOnce) { Reach.plan(flat, moves, ta, tb, if (act == Act.Pull) 0f else Guide.ARC, e, Guide.HAND, things, Reach.Front(r, stand.foot, stand.yaw, e)) }
        }
        g.draw(if (on && (r == null || way.plan != null && !way.differs(act!!, a, b))) act else null, a, b, eye, dt, fade, need, 1f, plan = way.plan)
    }
    /** A hand of the player's is within [near] metres of what [act] is about. */
    private fun mine(a: P3, b: P3, act: Act, near: Float): Boolean {
        val p = cast.player; for (h in 0..1) if (p.tipOn[h]) { val at = P3(p.tip[h * 3], p.tip[h * 3 + 1], p.tip[h * 3 + 2]); if (act != Act.Bring && at.to(a) < near || at.to(b) < near) return true }
        return false
    }
    /** The triangles drawn of the mountain, in its own frame, for the way the hand of light comes ([Reach]); null: it asks nobody. */
    var rock: FloatArray? = null
    /** Milliseconds the last search took; what it found. */
    internal val took get() = way.took; internal val thought get() = way.plan
    /** What the hand should not cover, as it stands now: faces, flags, the basket, and the ledges it goes to. */
    private fun seen(run: Run, a: P3, b: P3): List<Reach.Thing> {
        val l = ArrayList<Reach.Thing>(48); for (f in cast.figures) l += Reach.Thing(P3(f.x, f.y + 0.026f, f.z), 0.009f, Reach.FACE)
        for (k in run.anchors) { val x = eye.x - k.at.x; val z = eye.z - k.at.z; val out = 1f / sqrt(x * x + z * z).coerceAtLeast(0.05f); val side = P3(z * out, 0f, -x * out); val n = flagOf(k)
            if (n > 0) { val s = if (n == goal) GOAL else 1f; for (w in -1..1 step 2) l += Reach.Thing(k.at + side * (0.022f * s * w) + P3(0f, 0.064f * s, 0f), 0.014f * s, 1.5f) }
            if (k.at.to(a) < 0.03f || k.at.to(b) < 0.03f) for (w in -1..1) l += Reach.Thing(k.at + side * (0.026f * w) + P3(0f, 0.003f, 0f), 0.006f, 2f) }
        basket?.let { l += Reach.Thing(it.at + P3(0f, 0.02f, 0f), 0.022f, 4f) }
        return l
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

    /** From the basket up over the pulley and down to the handle, which has a big red knob with a white band to pinch; its size is only for the eye. The rest are props. */
    private fun haul(pen: Pen, run: Run, k: Float) {
        val b = basket ?: return; val y = b.pulley.y - 0.024f; fun d(to: Float, at: Float) = at + (to - at) * k
        cords.plain(pen, d(b.at.x, b.pulley.x), d(b.at.y + 0.052f * fade, y), d(b.at.z, b.pulley.z), b.pulley.x - 0.010f * c, y, b.pulley.z + 0.010f * s, eyeNow)
        cords.plain(pen, b.pulley.x + 0.010f * c, y, b.pulley.z - 0.010f * s, d(b.handle.x, b.pulley.x), d(b.handle.y, y), d(b.handle.z, b.pulley.z), eyeNow)
        if (k < 1f) { pen.reset(); return }
        val hot = !b.held && run.hover.let { it != null && it.target == Target.Basket }
        val r = KNOB * fade * if (b.held) 1.2f else if (hot) 1.4f else 1f + 0.08f * sin(t * 5f)
        // Within reach it lights up as a ledge does: yellow with an ink edge.
        if (hot) { pen.face(eyeNow, b.handle.x, b.handle.y, b.handle.z); pen.shade = false; val o = r + 0.0045f + 0.001f * sin(t * 6f); pen.paint(Paint.YELLOW); pen.band(0f, 0f, 0f, o, o + 0.0045f, 18); pen.paint(Paint.INK); pen.band(0f, 0f, 0f, o + 0.0045f, o + 0.0065f, 18); pen.shade = true; pen.reset() }
        pen.paint(if (hot) Paint.YELLOW else Paint.RED); pen.ball(b.handle.x, b.handle.y, b.handle.z, r, r, r, 12, 5)
        pen.paint(Paint.SNOW); pen.tube(b.handle.x, b.handle.y - 0.18f * r, b.handle.z, b.handle.x, b.handle.y + 0.18f * r, b.handle.z, 1.03f * r, 1.03f * r, 12); pen.reset()
    }

    // ---- wind and snow

    /** A place in the mountain's frame, in the root's: [v]. */
    private fun put(x: Float, y: Float, z: Float) { v[0] = stand.foot.x + c * x + s * z; v[1] = stand.foot.y + y; v[2] = stand.foot.z - s * x + c * z }

    private var bx = 0f; private var by = 0f; private var bz = 0f; private val lamp = FloatArray(4)
    /** Where the night's light comes from, the eyes, and where it falls and how wide ([Pool.spot]). */
    fun beam(x: Float, y: Float, z: Float, spot: FloatArray) { bx = x; by = y; bz = z; spot.copyInto(lamp) }
    /** Fine snow that glitters where the light goes through it, from an arm's length before the eyes to the rock: so one sees that it comes from the eyes. */
    private fun motes(pen: Pen) {
        val dx = lamp[0] - bx; val dy = lamp[1] - by; val dz = lamp[2] - bz; val l = sqrt(dx * dx + dy * dy + dz * dz); if (l < 0.3f) return
        val q = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f); val rx = -dz / q; val rz = dx / q; pen.shade = false; pen.paint(Paint.YELLOW, 0.95f)
        for (i in 0 until MOTES) {
            val h = (i * 0.618034f) % 1f; val g = (i * 0.754878f + t * (0.05f + 0.03f * h)) % 1f; val u = 0.45f + 0.48f * h; val r = lamp[3] * u * 0.85f; val a = 2.4f * i + 0.35f * sin(t * 0.5f + i)
            val x = r * sqrt((i + 0.5f) / MOTES) * cos(a); val y = r * (1f - 2f * g); val s = 0.0016f * sin(PI.toFloat() * g) * fade * wane; if (s < 2e-4f || x * x + y * y > r * r) continue
            pen.face(eyeNow, bx + dx * u + rx * x, by + dy * u + y, bz + dz * u + rz * x); pen.quad(-s, 0f, 0f, 0f, -s, 0f, s, 0f, 0f, 0f, s, 0f, 0f, 0f, 1f)
        }
        pen.shade = true; pen.reset()
    }
    /** How much a streak at ([x], [y], [z]) may be seen, 0..1: not before one of the party, Hob or the basket. */
    private fun bare(x: Float, y: Float, z: Float): Float {
        val dx = x - eye.x; val dy = y - eye.y; val dz = z - eye.z; val l = dx * dx + dy * dy + dz * dz; var k = 1f
        fun keep(ax: Float, ay: Float, az: Float) { val fx = ax - eye.x; val fy = ay - eye.y; val fz = az - eye.z; val q = (fx * dx + fy * dy + fz * dz) / l; if (q < 0.98f) return; val gx = fx - dx * q; val gy = fy - dy * q; val gz = fz - dz * q
            k = min(k, ((sqrt(gx * gx + gy * gy + gz * gz) - 0.045f) / 0.02f).coerceIn(0f, 1f)) }
        for (i in cast.figures.indices) { val f = cast.figures[i]; if (f.visible) keep(f.x, f.y + 0.02f, f.z) }; basket?.let { keep(it.at.x, it.at.y + 0.02f, it.at.z) }
        return k
    }
    /** Storm: scraps of snow, all one way, round the mountain, and none before anybody. */
    private fun snow(pen: Pen) {
        // Driven across the whole mountain from the left, before it and behind it: long streaks, faster and flatter the harder it blows.
        pen.shade = false; drive += clockStep * (0.75f + 0.9f * wind)
        for (i in 0 until Thrift.some(FLAKES)) {
            val h = (i * 0.618034f) % 1f; val d = (i * 0.754878f) % 1f; val w = (i * 0.569840f) % 1f; val u = (drive * (0.8f + 0.5f * d) + h * 7f) % 1f
            put(-0.68f + 1.36f * u, 0.03f + (top + 0.22f) * d - 0.20f * (u - 0.5f) + 0.012f * sin(t * 3f + i), -0.24f + 0.60f * w)
            val k = sin(PI.toFloat() * u) * fade * wane * stormy * bare(v[0], v[1], v[2]); if (k < 0.05f) continue
            val long = (0.012f + 0.018f * w) * k; val thin = (0.0009f + 0.0011f * d) * k;
            pen.face(eye, v[0], v[1], v[2])
            pen.paint(Paint.SNOW); pen.quad(-long, 0.16f * long - thin, 0f, long, -0.16f * long - thin, 0f, long, -0.16f * long + thin, 0f, -long, 0.16f * long + thin, 0f, 0f, 0f, 1f)
        }
        pen.shade = true; pen.reset()
    }
    /** Something here is too fast for every second frame: a rope that is pulled, flies back or shakes, the storm, a gust, falling ice, the haul in a hand. */
    val quick get() = pulls || stormy > 0f || blows || falls || cords.hurried
    private var pulls = false; private var blows = false; private var falls = false
    private var drive = 0f; private var clockStep = 0f; /** How much of the storm is there, 0..1. */ private var stormy = 0f

    companion object {
        /** Millimetres behind a ledge's middle: the pennant's pole. */
        /** Right of this a flag flies to the left; how far before the foot the chair stands, metres. */
        const val EDGE = 0.24f; private const val SEAT = 0.75f
        /** How much of its light a flag loses while no rope gets there yet. */ private const val DULL = 0.45f
        const val POLE_Z = -26f
        /** Home's sign, between tent and coil at the back of the ledge, metres. */
        private const val HOME_U = 0.014f; private const val HOME_V = -0.046f
        /** Anchors asked about; how much longer than the straight way a rope is at least. */
        const val MOST = 32; const val SLACK = 1.02f
        const val FLAGS = 8
        /** For the hand of light, half the size of what it touches, metres: a ledge without an edge of its own, a rope, somebody who hangs. */
        private const val LEDGE = 0.030f; private const val ROPE = 0.002f; private const val MAN = 0.012f
        /** Where the first rope's end is held up: play/Grabber's END_UP and END_NEAR. */ private const val END_UP = 0.072f; private const val END_NEAR = 0.03f
        /** A hand of the player's this near what the hand of light shows sends it away, and it comes back when that hand is this far off, metres. */ private const val CLOSE = 0.12f; private const val AWAY = 0.17f
        /** For pictures and tests, whose time is not the clock's: the hand's way is found within the frame. */ internal var atOnce = false
        /** The goal's flag is this much bigger than the others, pole and all. */
        const val GOAL = 1.9f
        private const val FLAKES = 42; private const val MOTES = 26; /** How far round the find somebody belongs to it, and how high a head is at size 1, metres. */ private const val NEAR = 0.10f; private const val HEAD = 0.036f; /** The pieces an ice ledge goes in, and how long they fall, seconds. */ private const val PLATES = 6; private const val FALL = 0.95f; /** The haul's knob, metres. */ private const val KNOB = 0.024f; /** The haul's ropes come when their ledge and pulley stand, seconds after the start. */ private const val HAUL = 2.45f
        /** A peg's small ledge, 7 x 5 cm. */
        private val PEG_RIM = FloatArray(20) { i -> val a = TAU * (i / 2) / 10; if (i % 2 == 0) cos(a) * 0.035f else sin(a) * 0.025f }
        /** The cloth in the pole's frame, millimetres. [up] 0 waiting .. 1 planted; [way] 1 to the right; [t] and [f] move it. */
        /** Snow bands on a flag's ink pole [tall] high, as on a surveyor's rod: in a dark room the ink alone is not seen, and the flag would hang in the air. */
        fun bands(pen: Pen, tall: Float, r: Float) { pen.paint(Paint.SNOW); for (i in 0..3) { val y = tall * (0.08f + 0.24f * i); pen.tube(0f, y, 0f, 0f, y + 0.12f * tall, 0f, r, r, 6, 2) } }
        fun flag(pen: Pen, up: Float, way: Float, wind: Float, t: Float, f: Int, goal: Boolean = false, furl: Float = 0f, light: Float = 1f) {
            val open = 1f - furl; if (open < 0.04f) return; val was = pen.shade; pen.shade = false
            val size = 1f + 0.25f * up; val rim = 2.6f * open; val tall = 14f * size * (0.35f + 0.65f * open); val long = 11f * size * (1f + 0.30f * wind) * open
            var x0 = way * 1.6f; var y0 = 46f + 16f * up; var z0 = 0f
            // The goal's is a banner with two tails and the mountain on it: snow, and a yellow sun over its shoulder.
            val thin = if (goal) 0.05f else 1f / 5; val px = foldX; val pz = foldZ
            for (i in 0..CLOTH) {
                // A band of snow along the pole, five pieces of red, and a tip of snow.
                val band = i == 0; val q = i - 1
                val sag = if (band) 0f else 0.10f * (1f - up) * (1f - wind).coerceAtLeast(0f)
                val wave = if (band) 0f else ((0.16f + 0.16f * up) * (1f - 0.6f * wind) + 0.10f * wind) * sin(t * (2.6f + 4f * up + 11f * wind) - q * 1.1f + f)
                val len = if (band) 3f * open else long; val a = LEAN + wave
                val x1 = x0 + way * len * cos(a); val y1 = y0 - len * sin(sag); val z1 = z0 + len * sin(a)
                val h0 = if (band) tall else tall * (1f - q * thin); val h1 = if (band) tall else tall * (1f - (q + 1) * thin)
                if (!band) { px[q] = x0; pz[q] = z0; px[q + 1] = x1; pz[q + 1] = z1 }
                // Paper folds: the pieces that turn away are a shade darker, and nothing is lost in the dark.
                pen.paint(if (band) Paint.SNOW else Paint.RED, (if (wave > 0.12f) 0.80f else 1f) * light)
                if (goal && i == CLOTH) { pen.quad(x0, y0 + h0, z0, x1, y1 + h1, z1, x1, y1 + h1 * 0.55f, z1, x0, y0, z0, 0f, 0f, 1f); pen.quad(x0, y0, z0, x1, y1 - h1 * 0.55f, z1, x1, y1 - h1, z1, x0, y0 - h0, z0, 0f, 0f, 1f) }
                else pen.quad(x0, y0 + h0, z0, x1, y1 + h1, z1, x1, y1 - h1, z1, x0, y0 - h0, z0, 0f, 0f, 1f)
                pen.paint(Paint.SNOW, light)
                pen.quad(x0, y0 + h0 + rim, z0, x1, y1 + h1 + rim, z1, x1, y1 + h1, z1, x0, y0 + h0, z0, 0f, 0f, 1f)
                pen.quad(x0, y0 - h0, z0, x1, y1 - h1, z1, x1, y1 - h1 - rim, z1, x0, y0 - h0 - rim, z0, 0f, 0f, 1f)
                x0 = x1; y0 = y1; z0 = z1
            }
            if (goal) { emblem(pen, 46f + 16f * up, tall, light); pen.shade = was; return }
            val x1 = x0 + way * 6f * cos(LEAN); val z1 = z0 + 6f * sin(LEAN)
            pen.quad(x0, y0 + rim, z0, x1, y0, z1, x1, y0, z1, x0, y0 - rim, z0, 0f, 0f, 1f)
            pen.shade = was
        }
        private val foldX = FloatArray(6); private val foldZ = FloatArray(6)
        /** Laid on the folds of the cloth, on both its sides: [y] its middle, [h] half its height. */
        private fun emblem(pen: Pen, y: Float, h: Float, light: Float) {
            for (side in 0..1) { val off = if (side == 0) 0.5f else -0.5f
                fun tri(a: Float, ay: Float, b: Float, by: Float, c: Float, cy: Float) { fun x(s: Float): Float { val i = s.toInt().coerceAtMost(4); return foldX[i] + (foldX[i + 1] - foldX[i]) * (s - i) }; fun z(s: Float): Float { val i = s.toInt().coerceAtMost(4); return foldZ[i] + (foldZ[i + 1] - foldZ[i]) * (s - i) + off }
                    pen.quad(x(a), y + ay * h, z(a), x(b), y + by * h, z(b), x(c), y + cy * h, z(c), x(c), y + cy * h, z(c), 0f, 0f, 1f) }
                pen.paint(Paint.YELLOW, light); for (i in 0 until 6) { val a = TAU * i / 6; val b = TAU * (i + 1) / 6; tri(2.85f, 0.36f, 2.85f + 0.36f * cos(a), 0.36f + 0.30f * sin(a), 2.85f + 0.36f * cos(b), 0.36f + 0.30f * sin(b)) }
                // Cut along the folds, so that the cloth never comes through.
                pen.paint(Paint.SNOW, light); tri(0.45f, -0.62f, 1f, -0.62f, 1f, 0.02f); tri(1f, -0.62f, 1.55f, 0.66f, 1f, 0.02f); tri(1f, -0.62f, 2f, -0.62f, 1.55f, 0.66f); tri(2f, -0.62f, 2f, 0.05f, 1.55f, 0.66f)
                tri(2f, -0.62f, 2.45f, 0.10f, 2f, -0.10f); tri(2f, -0.62f, 3f, -0.62f, 2.45f, 0.10f); tri(3f, -0.62f, 3f, -0.45f, 2.45f, 0.10f)
            }
        }
        /** Red pieces of the cloth; and how far it leans out from the rock behind, radians. */
        private const val CLOTH = 5; private const val LEAN = 0.45f
        fun toRoot(p: P3, stand: Stand): P3 { val c = cos(stand.yaw); val s = sin(stand.yaw); return P3(stand.foot.x + c * p.x + s * p.z, stand.foot.y + p.y, stand.foot.z - s * p.x + c * p.z) }
    }
}
