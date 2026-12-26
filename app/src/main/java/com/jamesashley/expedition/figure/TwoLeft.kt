package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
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
 * Two Left (design/small-stories.md, B 3): Evan has lost his right mitten. Cora wants to knit one, he wants to take his spare, which is a left one. Told on a mountain with a fork
 * ([Fork]) as long as he still has his own: in the camp she goes round him to see the hand (with a quick player on the ledge before the fork, while no rope is pulled there); before the fork she throws her wool to the ledge [Fork.one] and he his mitten to
 * [Fork.two], each on its yarn; whoever's ledge a rope is pulled to hops, the other's arms sink; on the ledge that is tied to the thing is done; and at that leg's flag the thumb goes up.
 * What he has on his hand from then on is [hand]; play/Choices.kt keeps it. Decides through [Tales], whose rules hold here too: whoever is wanted is let go in that frame.
 * [step] first, [strand] once they are posed, then [write]. No allocation. Main thread only.
 */
class TwoLeft internal constructor(private val t: Tales, private val toys: Toys) {
    /** This mountain tells it; somebody plays in it just now. */
    var tells = false; private set
    var plays = false; private set
    /** Evan's right hand while it is told, null when it is not; and how it is held, for [Figure.handBig] and [Figure.handRoll]. */
    var hand: Hand? = null; private set
    var big = 1f; private set
    var roll = 0f; private set
    /** The scene that is on. For logs, pictures and tests. */
    enum class Part { None, Camp, Open, Ledge, Top }
    var part = Part.None; private set
    /** Told when another scene is due, and when one begins to play. */
    var said: (String) -> Unit = {}
    private var of: Level? = null; private var leg = -1; private var clock = -1f; private var camp = false; private var ledge = false; private var top = false; private var made = false; private var taken = 0; private var tries = 0
    private val wool = Thing(); private val spare = Thing()

    /** What was thrown: where it is, metres, and how much of it and of its yarn is there. */
    private class Thing {
        /** 0 nowhere, 1 in the mitten, 2 in the air, 3 on its ledge, 4 on the way back. */
        var mode = 0; var time = 0f; var x = 0f; var y = 0f; var z = 0f; var fx = 0f; var fy = 0f; var fz = 0f; var tx = 0f; var ty = 0f; var tz = 0f; var size = 0f; var yarn = 0f; var tied = true
        /** The mitten that has the yarn's end. */
        val end = FloatArray(3)
        val lies get() = mode == 3
        fun none() { mode = 0 }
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

    /** Before [Larks], which are quiet on this mountain. [still]: no gust, nobody in need, no other story of all of them; [own]: Evan has both his mittens yet; [busy]: one of the two is in another story. */
    fun step(run: Run, dt: Float, all: List<Climber>, still: Boolean, own: Boolean, busy: Boolean) {
        val v = run.level; if (v !== of) { of = v; leg = v?.legs?.indexOfFirst { it.fork != null } ?: -1; tells = leg >= 0 && own; reset() }
        val was = plays; plays = false; big = 1f; roll = 0f; if (!tells || v == null) { hand = null; part = Part.None; return }
        if (run.chose > 0) { made = true; taken = run.chose }; hand = if (!made) Hand.Bare else if (taken == 2) Hand.Left else Hand.Knitted
        val c = t.find(all, Figure.CORA); val e = t.find(all, Figure.EVAN); val f = run.fork
        if (f != null && f.taken != taken && !made) { turned(f.taken); taken = f.taken }
        if (f != null && run.pull != null) camp = true // the choice is being made: that is not kept waiting
        val now = if (run.result != null) Part.None else if (!camp && (run.leg == 0 && (untied(run) || part == Part.Camp && was) || f != null && f.taken == 0)) Part.Camp else if (f != null && f.taken == 0) Part.Open else if (f != null && !ledge) Part.Ledge else if (run.leg == leg + 1 && run.chose > 0 && !top) Part.Top else Part.None
        if (now != part) { said("$now is due, leg ${run.leg}, way $taken, hand $hand"); part = now; clock = -1f; tries = 0 }
        val at = when (now) { Part.None -> null; Part.Camp -> f?.from ?: run.anchors.firstOrNull(); Part.Open -> f!!.from; Part.Ledge -> if (f!!.taken == 1) f.one else f.two; Part.Top -> goal(run, v) }
        if (at != null && c != null && e != null && still && (was || !busy) && here(at, c) && here(at, e)) { t.stage(run, at); plays = true; if (!was) said("$now plays")
            when (now) { Part.Camp -> camp(all, at, c, e, dt); Part.Open -> open(run, all, f!!, c, e, dt); Part.Ledge -> ledge(all, at, c, e, dt); else -> top(all, at, c, e, dt) } }
        else { if (now == Part.Open) { wool.none(); spare.none() }; if (clock > (if (now == Part.Camp) SHOWN else SAID)) when (now) { Part.Camp -> camp = true; Part.Top -> top = true; Part.Ledge -> if (made || ++tries > 2) ledge = true; else -> {} }; clock = -1f }
        wool.step(dt); spare.step(dt)
    }
    private fun reset() { camp = false; ledge = false; top = false; made = false; taken = 0; clock = -1f; part = Part.None; wool.none(); spare.none() }
    private fun untied(run: Run): Boolean { val l = run.ropes; for (i in l.indices) if (!l[i].fixed) return false; return true }
    private fun goal(run: Run, v: Level): Anchor? { val k = v.legs[leg].goal; val l = run.anchors; for (i in l.indices) if (l[i].key == k) return l[i]; return null }
    private fun here(a: Anchor, c: Climber) = c.state == ClimberState.Wait && t.free(c) && !t.arrives(c.id) && t.near(a, c)
    /** The rope hangs to the ledge of [way], or does not any more: the other thing is pulled back, and this one waits there for whom it is for. */
    private fun turned(way: Int) { if (way == 0) { wool.none(); spare.none() } else { val won = if (way == 1) wool else spare; val lost = if (way == 1) spare else wool; won.left(); lost.back() } }

    // ---- the camp

    private fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val y = at.at.y; val x = t.atX(CAMP_U, CAMP_V); val z = t.atZ(CAMP_U, CAMP_V); var px = t.eyeX - x; var pz = t.eyeZ - z; val l = sqrt(px * px + pz * pz).coerceAtLeast(0.01f); px /= l; pz /= l
        // From his one side behind his back to the other: what he hides from her is then turned to the player.
        val q = soft((clock - ROUND) / (SEEN - ROUND)); val a = -1.25f - q * 3.78f; val gx = x + ROUND_R * (cos(a) * px - sin(a) * pz); val gz = z + ROUND_R * (cos(a) * pz + sin(a) * px)
        val one = t.go(e, x, y, z, 0.11f, dt); val two = t.go(c, gx, y, gz, 0.17f, dt); val k = c.id; val j = e.id
        if (clock < 0f) { if (one) { t.toward(e, gx, gz, 1.4f); t.play(j, Deed.Hide, dt) } else t.play(j, null, dt); if (two) { t.toward(c, x, z, 0.6f); t.play(k, Deed.Peek, dt) } else t.play(k, null, dt); if (one && two) clock = 0f }
        else { clock += dt; val s = clock
            if (s < ROUND) { t.toward(c, x, z, 0.6f); t.play(k, Deed.Peek, dt) } else if (s < SEEN) t.play(k, null, dt) else { t.toward(c, x, z, 0.9f); t.play(k, if (s < SEEN + 1.5f) Deed.Gape else Deed.Await, dt) }
            t.toward(e, gx, gz, if (s < ROUND) 1.4f else if (s < SEEN) 0f else 1.6f); t.play(j, if (s < SEEN) Deed.Hide else if (s < SEEN + 1.3f) Deed.Look else Deed.Shrug, dt)
            if (s > SEEN + 2.8f) { camp = true; clock = -1f } }
        t.clear(all, x, z, 0.050f, dt)
    }

    // ---- before the fork

    private fun open(run: Run, all: List<Climber>, f: Fork, c: Climber, e: Climber, dt: Float) {
        // Each on the side of their own ledge.
        val s = if (aside(f.one, f.from) >= aside(f.two, f.from)) 1f else -1f
        val one = stand(c, s * RIM_U, f.from.at.y, dt); val two = stand(e, -s * RIM_U, f.from.at.y, dt); val was = clock
        if (clock < 0f) clock = if (one && two) min(0f, clock + dt) else -FIRST else clock += dt
        if (one || clock >= 0f) wool.held(); if (two || clock >= 0f) spare.held()
        if (was < GOES && clock >= GOES) throws(wool, f.one, WOOL * 0.95f); if (was < GOES + LATER && clock >= GOES + LATER) throws(spare, f.two, 0.004f)
        val to = toward(run.pull, f); say(c, one, clock, wool, f.one, if (to == 0) 0 else if (to == 1) 1 else -1, 0, dt); say(e, two, clock - LATER, spare, f.two, if (to == 0) 0 else if (to == 2) 1 else -1, 1, dt)
        // Nobody has looked, or nobody has made up their mind: once more.
        if (clock > AGAIN && to == 0) { wool.back(); spare.back(); clock = -BACK - 0.6f }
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

    // ---- on the ledge that was chosen

    private fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        // He on the player's right, so that his right hand is between the two.
        val s = side(); val y = at.at.y; val cx = t.atX(-s * PAIR_U, PAIR_V); val cz = t.atZ(-s * PAIR_U, PAIR_V); val x = t.atX(s * PAIR_U, PAIR_V); val z = t.atZ(s * PAIR_U, PAIR_V)
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 1.1f); t.toward(e, cx, cz, 1.1f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) { clock = 0f; wool.none(); spare.none() } }
        else { clock += dt; val u = clock
            if (taken != 2) { if (u >= KNITTED) made = true
                t.play(k, if (u < FITS) Deed.Fit else if (u < KNITTED) Deed.Stitch else Deed.Hooray, dt, 0); t.play(j, if (u < FITS) Deed.Fit else if (u < KNITTED) Deed.Await else Deed.Look, dt, 1); if (u >= KNITTED) big = 1f + 0.45f * hump(u - KNITTED - 0.2f, 0.05f, 0.25f) }
            else { if (u >= PUTS) made = true
                t.play(k, if (u < PUTS + 0.2f) Deed.Await else Deed.Gape, dt, 0); t.play(j, if (u < PUTS) Deed.Don else if (u < PUTS + 1.6f) Deed.Look else Deed.Shrug, dt, 0); if (u >= PUTS) big = 1f + 0.45f * hump(u - PUTS - 0.2f, 0.05f, 0.25f) }
            if (u > (if (taken != 2) KNITTED + 1.7f else PUTS + 2.8f)) { ledge = true; clock = -1f } }
        room(all, c, e, cx, cz, x, z, dt)
    }

    // ---- and at the flag

    private fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val cx = t.atX(-s * TOP_U, PAIR_V); val cz = t.atZ(-s * TOP_U, PAIR_V); val x = t.atX(s * TOP_U, PAIR_V); val z = t.atZ(s * TOP_U, PAIR_V); val left = taken == 2
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 1.2f); t.toward(e, t.eyeX, t.eyeZ, 1f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; val u = clock; big = 1f + 0.55f * soft(u / 0.3f) * soft((TOP_LONG - u) / 0.3f); t.play(j, Deed.Thumb, dt, if (left) 1 else 0)
            // Down it points. She looks at it, and turns it over.
            if (left) { roll = PI * soft((u - TURNS - 0.35f) / 0.6f) * soft((TOP_LONG - u) / 0.25f); t.play(k, if (u < 0.5f) Deed.Await else if (u < TURNS) Deed.Gape else if (u < TURNS + 1.3f) Deed.Turn else Deed.Laugh, dt) } else t.play(k, if (u < 0.4f) Deed.Await else Deed.Hooray, dt)
            if (u > TOP_LONG) { top = true; clock = -1f; roll = 0f; big = 1f } }
        room(all, c, e, cx, cz, x, z, dt)
    }
    /** Whoever stands where [c] or [e] plays, at (x, z) and (x2, z2), takes the place one of the two has left; when there is none, they step back as in every story. */
    private fun room(all: List<Climber>, c: Climber, e: Climber, x: Float, z: Float, x2: Float, z2: Float, dt: Float) {
        var used = 0
        for (i in all.indices) { val o = all[i]; if (o === c || o === e || !t.free(o) || t.arrives(o.id) || kotlin.math.abs(o.at.y - c.at.y) > 0.02f || min(far(o.at, x, z), far(o.at, x2, z2)) > NEAR) continue
            var to: P3? = null; for (n in 0..1) { val h = if (n == 0) e.at else c.at; if (to == null && used and (1 shl n) == 0 && min(far(h, x, z), far(h, x2, z2)) > NEAR) { to = h; used = used or (1 shl n) } }
            if (to != null) { if (t.go(o, to.x, o.at.y, to.z, 0.13f, dt)) t.toward(o, (x + x2) / 2, (z + z2) / 2, 0.8f); t.play(o.id, null, dt) } }
        t.clear(all, x, z, NEAR, dt); t.clear(all, x2, z2, NEAR, dt)
    }
    private fun far(p: P3, x: Float, z: Float) = sqrt((p.x - x) * (p.x - x) + (p.z - z) * (p.z - z))
    /** 1 when the ledge's right is the player's right. */
    private fun side(): Float { val x = t.atX(0f, 0f); val z = t.atZ(0f, 0f); val vx = t.eyeX - x; val vz = t.eyeZ - z; return if ((t.atX(1f, 0f) - x) * vz - (t.atZ(1f, 0f) - z) * vx > 0f) 1f else -1f }

    // ---- wool, mitten and yarn

    private val mat = Mat(); private val m = FloatArray((2 * LINKS + 2) * 12); private val a = FloatArray(3); private val b = FloatArray(3)
    val visible get() = wool.size > 0.02f || spare.size > 0.02f
    /** Once they are posed: whose mitten holds which yarn. */
    fun strand(cora: Figure?, evan: Figure?, fade: Float) {
        cora?.takeIf { it.visible }?.mitten(true, wool.end, 0); evan?.takeIf { it.visible }?.mitten(true, spare.end, 0); if (!visible) return
        lay(wool, 0, WOOL * fade); lay(spare, 1, SPARE * fade)
    }
    private fun lay(g: Thing, n: Int, big: Float) {
        val o = (2 * LINKS + n) * 12; mat.one(m, o); m[o + 3] = g.x; m[o + 7] = g.y; m[o + 11] = g.z; val spin = if (g.mode == 2) g.time * 9f else if (g.mode == 4) -g.time * 9f else 0f
        // The mitten lies on its back, its fingers up to the player.
        mat.turnY(m, o, atan2(t.eyeX - g.x, t.eyeZ - g.z)); mat.turnX(m, o, if (n == 0 || g.mode != 3) spin else -0.95f); val s = big * g.size * (if (g.mode == 1) 0.7f else 1f); mat.scale(m, o, s, s, s)
        val e = g.end; val dx = g.x - e[0]; val dz = g.z - e[2]; val far = sqrt(dx * dx + dz * dz); val sag = if (g.mode == 3) 0.012f + 0.10f * far else 0.01f + 0.04f * far; val reach = g.yarn; val w = YARN * min(1f, g.yarn * 2f)
        // Let go of, it runs after what it hangs on.
        point(g, if (g.tied) 0f else 1f - reach, sag, a); for (i in 0 until LINKS) { val from = if (g.tied) 0f else 1f - reach; point(g, from + (1f - from) * (i + 1f) / LINKS, sag, b); link(n * LINKS + i, w); b.copyInto(a) }
    }
    private fun point(g: Thing, q: Float, sag: Float, o: FloatArray) { val e = g.end; o[0] = e[0] + (g.x - e[0]) * q; o[1] = e[1] + (g.y - e[1]) * q - sag * 4f * q * (1f - q); o[2] = e[2] + (g.z - e[2]) * q }
    private fun link(i: Int, w: Float) {
        val dx = b[0] - a[0]; val dy = b[1] - a[1]; val dz = b[2] - a[2]; val h = sqrt(dx * dx + dz * dz); val l = sqrt(h * h + dy * dy); val o = i * 12
        mat.one(m, o); m[o + 3] = a[0]; m[o + 7] = a[1]; m[o + 11] = a[2]; mat.turnY(m, o, atan2(dx, dz)); mat.turnX(m, o, atan2(h, dy)); mat.scale(m, o, w, l * 1.04f, w)
    }
    fun write(to: Batch, r: Float, g: Float, bl: Float) {
        if (!visible) return; if (wool.size > 0.02f) to.add(toys.woolBall, m, 2 * LINKS * 12, r, g, bl); if (spare.size > 0.02f) to.add(toys.spare, m, (2 * LINKS + 1) * 12, r, g, bl)
        for (n in 0..1) if ((if (n == 0) wool else spare).let { it.yarn > 0.02f && it.size > 0.02f }) for (i in 0 until LINKS) to.add(if (n == 0) toys.yarn else toys.string, m, (n * LINKS + i) * 12, r, g, bl)
    }

    companion object {
        private const val PI = 3.1415927f; private const val LINKS = 9
        /** Seconds a throw is in the air, and the way back; from the first look to the throw; into the throw it leaves the mitten; the second one after the first; and until both are thrown again. */
        const val AIR = 0.95f; const val BACK = 0.55f; private const val FIRST = 0.7f; const val GOES = 0.34f; private const val LATER = 0.5f; const val AGAIN = 20f
        /** The camp, seconds: she sets out round him; she has seen it. */
        private const val ROUND = 1.2f; private const val SEEN = 3.2f
        /** Cora's ledge: the wool fits; it is knitted. Evan's: it is on. The flag: how long; she turns it. */
        private const val FITS = 2.0f; const val KNITTED = 4.4f; const val PUTS = 1.9f; private const val TOP_LONG = 3.9f; private const val TURNS = 1.3f
        /** So far into a scene it counts as told when it is broken off, seconds; and the camp's: she has seen the hand. */ private const val SAID = 1.2f; private const val SHOWN = SEEN + 1.3f
        /** Metres: the ball's radius; for a millimetre of the mitten and half a millimetre of yarn; where they lie before a ledge's middle, toward the player. */
        private const val WOOL = 0.0075f; private const val SPARE = 0.00125f; private const val YARN = 0.0009f; private const val LIES = 0.022f
        /** On a ledge, metres: at the rim, each to one side; the two of them together; with an arm between them. In the camp: he; and how far from him she goes round. */
        private const val RIM_U = 0.043f; private const val RIM_V = 0.024f; private const val PAIR_U = 0.0115f * Figure.MAN; private const val PAIR_V = 0.022f; private const val TOP_U = 0.0135f * Figure.MAN
        /** Nobody else stands so near to one who plays, metres. */ private const val NEAR = 0.028f
        private const val CAMP_U = 0.014f; private const val CAMP_V = 0.020f; private const val ROUND_R = 0.0225f * Figure.MAN
    }
}
