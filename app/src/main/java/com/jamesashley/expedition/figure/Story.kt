package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Fork
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Pull
import com.jamesashley.expedition.sim.Run
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A small story with a choice (design/small-stories.md): [lead] and [mate] want two different things on a mountain with a fork ([Fork]). In the camp it is shown what is wrong (with a quick player on
 * the ledge before the fork, while no rope is pulled there); before the fork each throws something of their own, [lead] to the ledge [Fork.one] and [mate] to [Fork.two], each on its yarn; whoever's
 * ledge a rope is pulled to hops, the other's arms sink; on the ledge that is tied to the thing is done; and at that leg's flag it is shown to the player. Which way it went is kept by play/Lives.kt.
 * One class a story has the three scenes and the two things: [TwoLeft], [Strap], [ThePage], [InFront], [TheKnot]. Decides through [Tales], whose rules hold here too: whoever is wanted is let go in that frame.
 * [step] first, [strand] once they are posed, then [write]. No allocation. Main thread only.
 */
internal abstract class Story(protected val t: Tales, protected val toys: Toys, /** Whose story it is, and who wants the other thing: climber ids. */ val lead: Int, val mate: Int) {
    /** This mountain tells it; somebody plays in it just now. */
    var tells = false; private set
    var plays = false; private set
    /** The scene that is on. For logs, pictures and tests. */
    enum class Part { None, Camp, Open, Ledge, Top }
    var part = Part.None; private set
    /** Told when another scene is due, and when one begins to play. */
    var said: (String) -> Unit = {}
    private var of: Level? = null; private var leg = -1; private var camp = false; private var ledge = false; private var top = false; private var tries = 0
    /** Seconds into the scene that is on, below 0 while they go to their places; the thing that was wanted is done; which way the rope went, 0 neither yet. */
    protected var clock = -1f; protected var made = false; protected var taken = 0; private set
    /** What [lead] throws, and [mate]. */
    protected val one = Thing(); protected val two = Thing()

    // ---- what each story has of its own

    /** The scene in the camp at [at], on the ledge that was chosen, and at the flag, with [c] the lead and [e] the mate; each calls [over] when it has been told. */
    protected abstract fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float)
    protected abstract fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float)
    protected abstract fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float)
    /** So far into the camp's scene it counts as told when it is broken off, seconds. */
    protected abstract val shown: Float
    /** Every frame: before the scenes, with [made] and [taken] as they are, and with [tells] false too. */
    protected abstract fun dress()
    /** After them: whatever else moves. */
    protected open fun move(dt: Float) {}
    protected open fun fresh() {}
    /** The thing [n], 0 the lead's, 1 the mate's, and a millimeter of what it hangs on; its size, metres for one of its millimeters; how far its middle is over the ground, metres; and how it lies there, radians about the player's right. */
    protected abstract fun thing(n: Int): Flesh
    protected abstract fun yarn(n: Int): Flesh
    protected abstract fun size(n: Int): Float
    protected abstract fun high(n: Int): Float
    protected abstract fun lies(n: Int): Float

    /** What was thrown: where it is, metres, and how much of it and of its yarn is there. */
    class Thing {
        /** 0 nowhere, 1 in the mitten, 2 in the air, 3 on its ledge, 4 on the way back. */
        var mode = 0; var time = 0f; var x = 0f; var y = 0f; var z = 0f; var fx = 0f; var fy = 0f; var fz = 0f; var tx = 0f; var ty = 0f; var tz = 0f; var size = 0f; var yarn = 0f; var tied = true
        /** The mitten that has the yarn's end. */
        val end = FloatArray(3)
        val lies get() = mode == 3
        fun none() { mode = 0 }
        fun gone() { mode = 0; size = 0f; yarn = 0f }
        fun held() { if (mode == 0) { mode = 1; time = 0f; tied = true } }
        /** To (x, y, z), out of the mitten. */
        fun fly(x: Float, y: Float, z: Float) { mode = 2; time = 0f; tx = x; ty = y; tz = z; fx = end[0]; fy = end[1]; fz = end[2]; tied = true }
        fun back() { if (mode == 2 || mode == 3) { mode = 4; time = 0f; fx = this.x; fy = this.y; fz = this.z; tied = true } else none() }
        /** Its yarn is let go of; it stays where it is. */
        fun left() { if (mode == 2) { mode = 3; x = tx; y = ty; z = tz }; if (mode == 3) tied = false else none() }
        fun step(dt: Float) {
            time += dt; val on = mode != 0; size = if (on) min(1f, size + dt / 0.16f) else max(0f, size - dt / 0.12f); val y1 = mode >= 2 && tied; yarn = if (y1) min(1f, yarn + dt / 0.10f) else max(0f, yarn - dt / 0.20f)
            when (mode) {
                1 -> { x = end[0]; y = end[1] + 0.004f; z = end[2] }
                2 -> { val u = min(1f, time / AIR); val dx = tx - fx; val dz = tz - fz; val high = 0.035f + 0.22f * sqrt(dx * dx + dz * dz); x = fx + dx * u; z = fz + dz * u; y = fy + (ty - fy) * u + high * 4f * u * (1f - u); if (u >= 1f) { mode = 3; time = 0f } }
                3 -> { val h = if (time < 0.34f) 0.010f * 4f * (time / 0.34f) * (1f - time / 0.34f) else 0f; x = tx; y = ty + h; z = tz }
                4 -> { val u = min(1f, time / BACK); val k = u * u * (1.6f - 0.6f * u); x = fx + (end[0] - fx) * k; y = fy + (end[1] - fy) * k + 0.030f * 4f * k * (1f - k); z = fz + (end[2] - fz) * k; if (u >= 1f) mode = 0 }
            }
        }
    }

    /** Before [Larks], which are quiet on this mountain. [still]: no gust, nobody in need, no other story of all of them; [due]: whose turn it is, a lead, asked once a mountain; [busy]: one of the two is in another story. */
    fun step(run: Run, dt: Float, all: List<Climber>, still: Boolean, due: () -> Int, busy: Boolean) {
        val v = run.level; if (v !== of) { of = v; leg = v?.legs?.indexOfFirst { it.fork != null } ?: -1; tells = leg >= 0 && due() == lead; reset() }
        val was = plays; plays = false; if (!tells || v == null) { dress(); part = Part.None; return }
        if (run.chose > 0) { made = true; taken = run.chose }; dress()
        val c = t.find(all, lead); val e = t.find(all, mate); val f = run.fork
        if (f != null && f.taken != taken && !made) { turned(f.taken); taken = f.taken }
        if (f != null && run.pull != null) camp = true // the choice is being made: that is not kept waiting
        val now = if (run.result != null) Part.None else if (!camp && (run.leg == 0 && (untied(run) || part == Part.Camp && was) || f != null && f.taken == 0)) Part.Camp else if (f != null && f.taken == 0) Part.Open else if (f != null && !ledge) Part.Ledge else if (run.leg == leg + 1 && run.chose > 0 && !top) Part.Top else Part.None
        if (now != part) { said("${javaClass.simpleName}: $now is due, leg ${run.leg}, way $taken, done $made"); part = now; clock = -1f; tries = 0 }
        val at = when (now) { Part.None -> null; Part.Camp -> f?.from ?: run.anchors.firstOrNull(); Part.Open -> f!!.from; Part.Ledge -> if (f!!.taken == 1) f.one else f.two; Part.Top -> goal(run, v) }
        if (at != null && c != null && e != null && still && (was || !busy) && here(at, c) && here(at, e)) { t.stage(run, at); load = run.basket; plays = true; if (!was) said("$now plays")
            when (now) { Part.Camp -> camp(all, at, c, e, dt); Part.Open -> open(run, all, f!!, c, e, dt); Part.Ledge -> ledge(all, at, c, e, dt); else -> top(all, at, c, e, dt) } }
        else { if (now == Part.Open) { one.none(); two.none() }; if (clock > (if (now == Part.Camp) shown else SAID)) when (now) { Part.Camp -> camp = true; Part.Top -> top = true; Part.Ledge -> if (made || ++tries > 2) ledge = true; else -> {} }; clock = -1f }
        one.step(dt); two.step(dt); move(dt)
    }
    /** The scene that is on has been told. */
    protected fun over() { when (part) { Part.Camp -> camp = true; Part.Ledge -> ledge = true; Part.Top -> top = true; else -> {} }; clock = -1f }
    private fun reset() { camp = false; ledge = false; top = false; made = false; taken = 0; clock = -1f; part = Part.None; one.gone(); two.gone(); seated.fill(false); fresh() }
    private fun untied(run: Run): Boolean { val l = run.ropes; for (i in l.indices) if (!l[i].fixed) return false; return true }
    private fun goal(run: Run, v: Level): Anchor? { val k = v.legs[leg].goal; val l = run.anchors; for (i in l.indices) if (l[i].key == k) return l[i]; return null }
    private fun here(a: Anchor, c: Climber) = c.state == ClimberState.Wait && t.free(c) && !t.arrives(c.id) && t.near(a, c)
    /** The rope hangs to the ledge of [way], or does not any more: the other thing is pulled back, and this one waits there for whom it is for. */
    private fun turned(way: Int) { if (way == 0) { one.none(); two.none() } else { val won = if (way == 1) one else two; val lost = if (way == 1) two else one; won.left(); lost.back() } }

    // ---- before the fork

    private fun open(run: Run, all: List<Climber>, f: Fork, c: Climber, e: Climber, dt: Float) {
        // Each on the side of their own ledge.
        val s = if (aside(f.one, f.from) >= aside(f.two, f.from)) 1f else -1f
        val a = stand(c, s * RIM_U, f.from.at.y, dt); val b = stand(e, -s * RIM_U, f.from.at.y, dt); val was = clock
        if (clock < 0f) clock = if (a && b) min(0f, clock + dt) else -FIRST else clock += dt
        if (a || clock >= 0f) one.held(); if (b || clock >= 0f) two.held()
        if (was < GOES && clock >= GOES) throws(one, f.one, high(0)); if (was < GOES + LATER && clock >= GOES + LATER) throws(two, f.two, high(1))
        val to = toward(run.pull, f); say(c, a, clock, one, f.one, if (to == 0) 0 else if (to == 1) 1 else -1, 0, dt); say(e, b, clock - LATER, two, f.two, if (to == 0) 0 else if (to == 2) 1 else -1, 1, dt)
        // Nobody has looked, or nobody has made up their mind: once more.
        if (clock > AGAIN && to == 0) { one.back(); two.back(); clock = -BACK - 0.6f }
        room(all, c, e, t.atX(s * RIM_U, RIM_V), t.atZ(s * RIM_U, RIM_V), t.atX(-s * RIM_U, RIM_V), t.atZ(-s * RIM_U, RIM_V), dt)
    }
    private fun aside(a: Anchor, from: Anchor): Float = (a.at.x - from.at.x) * (t.atX(1f, 0f) - t.atX(0f, 0f)) + (a.at.z - from.at.z) * (t.atZ(1f, 0f) - t.atZ(0f, 0f))
    private fun stand(c: Climber, u: Float, y: Float, dt: Float) = t.go(c, t.atX(u, RIM_V), y, t.atZ(u, RIM_V), 0.11f, dt)
    private fun throws(a: Thing, l: Anchor, up: Float) { val x = t.eyeX - l.at.x; val z = t.eyeZ - l.at.z; val d = sqrt(x * x + z * z).coerceAtLeast(0.01f); a.fly(l.at.x + x / d * LIES, l.at.y + up, l.at.z + z / d * LIES) }
    /** [want] 1: the rope is on its way to their ledge, -1: to the other one, 0: to none. */
    private fun say(c: Climber, there: Boolean, s: Float, a: Thing, l: Anchor, want: Int, n: Int, dt: Float) {
        if (!there && s < 0f) { t.play(c.id, null, dt); return }
        if (s >= 0f && s < GOES + 0.30f) { t.toward(c, l.at.x, l.at.z, 0.7f); t.play(c.id, Deed.Lob, dt) }
        else if (want != 0 && a.mode >= 2) { t.toward(c, l.at.x, l.at.z, 1.6f); t.play(c.id, if (want > 0) Deed.Hop else Deed.Sink, dt) }
        else { t.toward(c, l.at.x, l.at.z, 1.0f); t.play(c.id, if (s < 0f) null else Deed.Tug, dt, n) }
    }
    /** Which of the two ledges the rope that is being pulled goes to: 1, 2, or 0. */
    private fun toward(p: Pull?, f: Fork): Int {
        if (p == null || p.from !== f.from) return 0; if (p.target === f.one) return 1; if (p.target === f.two) return 2
        val q: P3 = p.end; if (q.to(f.from.at) < 0.07f) return 0; val a = q.to(f.one.at); val b = q.to(f.two.at); return if (a < b - 0.03f) 1 else if (b < a - 0.03f) 2 else 0
    }

    // ---- helpers for the scenes

    /** Whoever stands where [c] or [e] plays, at (x, z) and (x2, z2), takes the place one of the two has left; when there is none, they step back as in every story. */
    protected fun room(all: List<Climber>, c: Climber, e: Climber, x: Float, z: Float, x2: Float, z2: Float, dt: Float) {
        if (part == Part.Camp) { var any = false; for (i in all.indices) { val o = all[i]; if (o.id >= Tales.N || !seated[o.id]) continue; any = true; if (!t.free(o) || t.arrives(o.id) || kotlin.math.abs(o.at.y - c.at.y) > 0.02f) continue
            if (t.go(o, t.atX(seats[o.id * 2], seats[o.id * 2 + 1]), o.at.y, t.atZ(seats[o.id * 2], seats[o.id * 2 + 1]), 0.13f, dt)) t.toward(o, (x + x2) / 2, (z + z2) / 2, 0.8f); t.play(o.id, null, dt) }; if (any) return }
        var used = 0
        for (i in all.indices) { val o = all[i]; if (o === c || o === e || !t.free(o) || t.arrives(o.id) || kotlin.math.abs(o.at.y - c.at.y) > 0.02f || min(far(o.at, x, z), far(o.at, x2, z2)) > NEAR) continue
            var to: P3? = null; for (n in 0..1) { val h = if (n == 0) e.at else c.at; if (to == null && used and (1 shl n) == 0 && min(far(h, x, z), far(h, x2, z2)) > NEAR) { to = h; used = used or (1 shl n) } }
            if (to != null) { if (t.go(o, to.x, o.at.y, to.z, 0.13f, dt)) t.toward(o, (x + x2) / 2, (z + z2) / 2, 0.8f); t.play(o.id, null, dt) } }
        t.clear(all, x, z, NEAR, dt); t.clear(all, x2, z2, NEAR, dt)
    }
    private var load: Basket? = null
    /** Where the two stand in the camp, metres along the ledge and out: the lead's, then the mate's. */
    protected val spots = FloatArray(4)
    /** And where the others wait meanwhile, by climber id, if the basket is there: not before the two. */
    private val seats = FloatArray(Tales.N * 2); private val seated = BooleanArray(Tales.N)
    /**
     * Fills [spots] with ([u], [v]) and ([u2], [v]); where the basket stands on that ledge, with the nearest places from which it hides neither of them, nor the tent, and they are beside each other
     * as the player sees them, [gap] metres apart; [line]: the mate behind the lead instead, from ([u2], [v2]). Once a scene: who has a place keeps it, whatever the player's head does.
     */
    protected fun spots(all: List<Climber>, at: Anchor, u: Float, u2: Float, v: Float, gap: Float, v2: Float = v, line: Boolean = false) {
        spots[0] = u; spots[1] = v; spots[2] = u2; spots[3] = v2; seated.fill(false); val b = load?.at ?: return; if (kotlin.math.abs(b.y - at.at.y) > 0.03f || far(b, at.at.x, at.at.z) > 0.09f) return
        // The basket, and the way to the eye, along the ledge and out.
        val x0 = t.atX(0f, 0f); val z0 = t.atZ(0f, 0f); val ax = t.atX(1f, 0f) - x0; val az = t.atZ(1f, 0f) - z0; val ox = t.atX(0f, 1f) - x0; val oz = t.atZ(0f, 1f) - z0
        val bu = (b.x - x0) * ax + (b.z - z0) * az; val bv = (b.x - x0) * ox + (b.z - z0) * oz; var nu = (t.eyeX - b.x) * ax + (t.eyeZ - b.z) * az; var nv = (t.eyeX - b.x) * ox + (t.eyeZ - b.z) * oz; val l = sqrt(nu * nu + nv * nv).coerceAtLeast(0.01f); nu /= l; nv /= l
        /** ([x], [y]) is on the ledge, not in what stands at ([cu], [cv]) nor behind it: [wide] beside its middle, or [deep] before it. */
        fun clear(x: Float, y: Float, cu: Float, cv: Float, wide: Float, deep: Float): Boolean { val du = x - cu; val dv = y - cv; return du * du + dv * dv >= deep * deep && (kotlin.math.abs(du * nv - dv * nu) >= wide || du * nu + dv * nv >= deep * 0.8f) }
        fun good(x: Float, y: Float) = (x / HALF_U) * (x / HALF_U) + (y / HALF_V) * (y / HALF_V) <= 1f && clear(x, y, bu, bv, LOAD, LOAD) && clear(x, y, TENT_U, TENT_V, 0.030f, 0.034f)
        // The haul rope runs up from the basket to one side: who stands behind somebody there has it across the face, unless both are before the basket.
        val q = load!!.pulley; val pu = (q.x - b.x) * ax + (q.z - b.z) * az; val pv = (q.x - b.x) * ox + (q.z - b.z) * oz; val aside = pu * nv - pv * nu; val ropes = if (!line || kotlin.math.abs(aside) < 0.05f) 0f else if (aside > 0f) 1f else -1f
        var least = 9f
        for (i in -18..18) for (j in -9..12) { val x = i * 0.004f; val y = j * 0.004f; if (!good(x, y)) continue
            for (k in 0..15) { val w = k * PI / 8f; val x2 = x + gap * cos(w); val y2 = y + gap * sin(w); val beside = kotlin.math.abs((x2 - x) * nv - (y2 - y) * nu); if ((if (line) (x2 - x) * nu + (y2 - y) * nv > -gap * 0.9f else beside < gap * 0.75f) || !good(x2, y2)) continue
                val cost = sqrt((x - u) * (x - u) + (y - v) * (y - v)) + sqrt((x2 - u2) * (x2 - u2) + (y2 - v2) * (y2 - v2)) + 1.5f * max(0f, (x2 - x) * nu + (y2 - y) * nv) + (if (((x2 - bu) * nv - (y2 - bv) * nu) * ropes > 0f && (x2 - bu) * nu + (y2 - bv) * nv < BEFORE) 0.2f else 0f); if (cost < least) { least = cost; spots[0] = x; spots[1] = y; spots[2] = x2; spots[3] = y2 } } }
        if (least == 9f) return
        for (o in all.indices) { val c = all[o]; val n = c.id; if (n >= Tales.N || n == lead || n == mate || far(c.at, at.at.x, at.at.z) > 0.09f) continue
            val cu = (c.at.x - x0) * ax + (c.at.z - z0) * az; val cv = (c.at.x - x0) * ox + (c.at.z - z0) * oz; least = 9f; var su = 0f; var sv = 0f
            for (i in -18..18) for (j in -9..12) { val x = i * 0.004f; val y = j * 0.004f; val cost = (x - cu) * (x - cu) + (y - cv) * (y - cv); if (cost >= least || (x / HALF_U) * (x / HALF_U) + (y / HALF_V) * (y / HALF_V) > 1f) continue
                if ((x - bu) * (x - bu) + (y - bv) * (y - bv) < LOAD * LOAD || (x - TENT_U) * (x - TENT_U) + (y - TENT_V) * (y - TENT_V) < 0.034f * 0.034f) continue
                var free = true; for (k in 0..1) { val du = x - spots[k * 2]; val dv = y - spots[k * 2 + 1]; if (du * du + dv * dv < NEAR * NEAR * 0.7f || du * nu + dv * nv > -0.004f && kotlin.math.abs(du * nv - dv * nu) < (if (line) 0.040f else 0.024f)) free = false }
                for (k in 0 until Tales.N) if (seated[k]) { val du = x - seats[k * 2]; val dv = y - seats[k * 2 + 1]; if (du * du + dv * dv < 0.022f * 0.022f) free = false }
                if (free) { least = cost; su = x; sv = y } }
            if (least < 9f) { seated[n] = true; seats[n * 2] = su; seats[n * 2 + 1] = sv } }
    }
    private fun far(p: P3, x: Float, z: Float) = sqrt((p.x - x) * (p.x - x) + (p.z - z) * (p.z - z))
    /** 1 when the ledge's right is the player's right. */
    protected fun side(): Float { val x = t.atX(0f, 0f); val z = t.atZ(0f, 0f); val vx = t.eyeX - x; val vz = t.eyeZ - z; return if ((t.atX(1f, 0f) - x) * vz - (t.atZ(1f, 0f) - z) * vx > 0f) 1f else -1f }

    // ---- the two things and their yarn

    protected val mat = Mat(); private val m = FloatArray((2 * LINKS + 2) * 12); private val a = FloatArray(3); private val b = FloatArray(3)
    open val visible get() = one.size > 0.02f || two.size > 0.02f
    /** Once they are posed: whose mitten holds which yarn. */
    open fun strand(lead: Figure?, mate: Figure?, fade: Float) {
        lead?.takeIf { it.visible }?.mitten(true, one.end, 0); mate?.takeIf { it.visible }?.mitten(true, two.end, 0); if (!visible) return
        lay(one, 0, size(0) * fade); lay(two, 1, size(1) * fade)
    }
    private fun lay(g: Thing, n: Int, big: Float) {
        val o = (2 * LINKS + n) * 12; mat.one(m, o); m[o + 3] = g.x; m[o + 7] = g.y; m[o + 11] = g.z; val spin = if (g.mode == 2) g.time * 9f else if (g.mode == 4) -g.time * 9f else 0f
        mat.turnY(m, o, atan2(t.eyeX - g.x, t.eyeZ - g.z)); mat.turnX(m, o, if (g.mode != 3) spin else lies(n)); val s = big * g.size * (if (g.mode == 1) 0.7f else 1f); mat.scale(m, o, s, s, s)
        val e = g.end; val dx = g.x - e[0]; val dz = g.z - e[2]; val far = sqrt(dx * dx + dz * dz); val sag = if (g.mode == 3) 0.012f + 0.10f * far else 0.01f + 0.04f * far; val reach = g.yarn; val w = YARN * min(1f, g.yarn * 2f)
        // Let go of, it runs after what it hangs on.
        point(g, if (g.tied) 0f else 1f - reach, sag, a); for (i in 0 until LINKS) { val from = if (g.tied) 0f else 1f - reach; point(g, from + (1f - from) * (i + 1f) / LINKS, sag, b); link(n * LINKS + i, w); b.copyInto(a) }
    }
    private fun point(g: Thing, q: Float, sag: Float, o: FloatArray) { val e = g.end; o[0] = e[0] + (g.x - e[0]) * q; o[1] = e[1] + (g.y - e[1]) * q - sag * 4f * q * (1f - q); o[2] = e[2] + (g.z - e[2]) * q }
    private fun link(i: Int, w: Float) {
        val dx = b[0] - a[0]; val dy = b[1] - a[1]; val dz = b[2] - a[2]; val h = sqrt(dx * dx + dz * dz); val l = sqrt(h * h + dy * dy); val o = i * 12
        mat.one(m, o); m[o + 3] = a[0]; m[o + 7] = a[1]; m[o + 11] = a[2]; mat.turnY(m, o, atan2(dx, dz)); mat.turnX(m, o, atan2(h, dy)); mat.scale(m, o, w, l * 1.04f, w)
    }
    open fun write(to: Batch, r: Float, g: Float, bl: Float) {
        if (one.size > 0.02f) to.add(thing(0), m, 2 * LINKS * 12, r, g, bl); if (two.size > 0.02f) to.add(thing(1), m, (2 * LINKS + 1) * 12, r, g, bl)
        for (n in 0..1) if ((if (n == 0) one else two).let { it.yarn > 0.02f && it.size > 0.02f }) for (i in 0 until LINKS) to.add(yarn(n), m, (n * LINKS + i) * 12, r, g, bl)
    }

    companion object {
        const val PI = 3.1415927f; private const val LINKS = 9
        /** Seconds a throw is in the air, and the way back; from the first look to the throw; into the throw it leaves the mitten; the second one after the first; and until both are thrown again. */
        const val AIR = 0.95f; const val BACK = 0.55f; private const val FIRST = 0.7f; const val GOES = 0.34f; private const val LATER = 0.5f; const val AGAIN = 20f
        /** So far into a scene it counts as told when it is broken off, seconds. */ private const val SAID = 1.2f
        /** Metres: half a millimetre of yarn; where the things lie before a ledge's middle, toward the player; on a ledge, at the rim, each to one side. */
        private const val YARN = 0.0009f; private const val LIES = 0.022f; private const val RIM_U = 0.043f; private const val RIM_V = 0.024f
        /** So far beside the basket's middle nobody is hidden; the middle of the tent (PeakView.TENT_U, TENT_V); and half of the room on a ledge, along it and out: metres. */
        private const val LOAD = 0.029f; private const val BEFORE = 0.010f; private const val TENT_U = -0.040f; private const val TENT_V = -0.032f; private const val HALF_U = 0.074f; private const val HALF_V = 0.050f
        /** Nobody else stands so near to one who plays, metres. */ private const val NEAR = 0.028f
    }
}
