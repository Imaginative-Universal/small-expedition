package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Idea
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What a mountain of Free Climb has to tell: one of them each, drawn by its seed ([Larks.of]). */
enum class Lark {
    /** Dot has Bram's cap, and he does not get it back; six of them on each other's hands; Evan pushed to the edge, as in expedition 2; two with one map. */
    Keep, Tower, Brink, Argue,
    /** Fitz in the basket, as in 7, where there is one; the cap that the wind takes, as in 4, where there is wind. */
    King, Cap,
    /** Somebody else lives in the tent: see [Guest]. */
    Guest
}

/**
 * The stories that need no idea of a certain expedition: the slower one up and mittens together; two who want the same map where the way forks; the lantern shared at
 * night; and Free Climb's own. Decides only, through [Tales], whose rules hold here too: whoever is wanted is let go in that frame. A story for several ends for all
 * of them when one is wanted, and is tried again on the next ledge. No allocation while nothing is played. Main thread only.
 */
internal class Larks(private val t: Tales) {
    /** What this mountain tells; null on the eight expeditions. */
    var kind: Lark? = null; private set
    private var of: Level? = null
    private var ledge = -1; private var here = 0f; private var clock = -1f; private var told = false; private var tries = 0; private var what = Lark.Argue
    private val cast = IntArray(Tales.N) { -1 }; private var count = 0; private var midU = 0f; private var throws = 0; private var held = 0f
    private var lamp = -1f; private var dim = 0f; private val near = IntArray(2) { -1 }
    private var helper = -1; private var helped = -1; private var clasp = -1f

    /** Two are at the rim, or about to be. */
    val busy get() = rim >= 0f || rimmed
    /** [calm]: nothing they are needed for; also while the last of them are still on the way out of the tent. [helper] and [helped]: whose mittens meet over a rim just now, -1 nobody's. */
    fun step(run: Run, dt: Float, all: List<Climber>, calm: Boolean, helper: Int, helped: Int, figures: List<Figure>) {
        if (run.level !== of) { of = run.level; kind = if (t.story?.tells == true) null else of?.let { of(it) }; if (kind == Lark.Keep) t.dress(Figure.BRAM) }
        if (!calm) { if (rim >= 0f) { rim = -1f; t.find(all, helped0())?.let { t.put(it, it.at.x, it.at.y, it.at.z) } }; rimmed = false; drop(); lamp = -1f; clasp = -1f; this.helper = -1; return }
        if (t.story?.plays != true) thanks(run, dt, all, helper, helped)
        for (i in 0 until count) if (clock >= 0f && cast[i] == helper) drop() // a hand for a friend comes first
        if (clock >= 0f || helper < 0) together(run, dt, all, figures)
        if (clock < 0f) light(run, dt, all) else lamp = -1f
    }
    private fun drop() { if (clock > 2.6f) told = true; if (clock >= 0f) here = -1.5f; clock = -1f; count = 0 }

    // ---- over the rim

    /** The last on a rope is helped up; once there, both mittens together. */
    private fun thanks(run: Run, dt: Float, all: List<Climber>, up: Int, on: Int) {
        if (on >= 0 && up >= 0) { val c = t.find(all, on); if (c != null) { var last = true; for (i in all.indices) { val o = all[i]; if (o.id != on && o.rope == c.rope && o.rope >= 0) last = false }; if (last) { if (helper != up || helped != on) rimmed = false; helper = up; helped = on; clasp = 0f; rim = -1f; edge(all, up, c) } }; return }
        if (helper < 0) return
        if (rimmed || rim >= 0f) { over(run, dt, t.find(all, helper), t.find(all, helped)); return }
        val a = t.find(all, helper); val b = t.find(all, helped); clasp += dt
        if (a == null || b == null || a.id >= Tales.N || b.id >= Tales.N || clasp > 3.5f || a.state != ClimberState.Wait || t.on[a.id] || t.on[b.id]) { helper = -1; return }
        if (!t.free(a) || !t.free(b)) return // still on the way to their places
        val dx = b.at.x - a.at.x; val dz = b.at.z - a.at.z; val l = sqrt(dx * dx + dz * dz); if (l < 0.012f || l > 0.12f || abs(a.at.y - b.at.y) > 0.01f) { helper = -1; return }
        // Side by side for the player, not one behind the other: across the look, on the side the helper comes from.
        val lx = t.eyeX - b.at.x; val lz = t.eyeZ - b.at.z; val e = sqrt(lx * lx + lz * lz).coerceAtLeast(0.01f); val s = (if (dx * lz - dz * lx > 0f) -0.021f else 0.021f) * Figure.MAN; val gx = b.at.x + lz / e * s; val gz = b.at.z - lx / e * s
        val there = t.go(a, gx, a.at.y, gz, 0.16f, dt); t.toward(b, gx, gz, 0.45f)
        if (!there) { t.play(a.id, null, dt); t.play(b.id, Deed.Await, dt); return }
        t.toward(a, b.at.x, b.at.z, 0.45f); t.play(a.id, Deed.Clasp, dt); t.play(b.id, Deed.Clasp, dt); if (t.since[a.id] > 1.0f) helper = -1
    }

    // Over the rim: where the rope comes up over the edge, the way it goes there, and how high the ledge is, metres.
    private var rimmed = false; private var rim = -1f; private var rx = 0f; private var ry = 0f; private var rz = 0f; private var dx = 0f; private var dz = 0f; private var fx = 0f; private var fy = 0f; private var fz = 0f
    private fun edge(all: List<Climber>, up: Int, c: Climber) {
        val h = t.find(all, up) ?: return; if (c.slope < RIM_STEEP || h.at.y - c.at.y < 0.008f) return
        rimmed = true; rx = c.at.x; rz = c.at.z; ry = h.at.y; dx = c.facing.x; dz = c.facing.z
    }
    private var gx = 0f; private var gy = 0f; private var gz = 0f
    private fun helped0() = helped
    /** Nearly up, a boot slips: [b] hangs by one mitten below the edge, [a] throws himself down, heaves, and both land on their seats. If [a] is called away [b] comes up alone; if [b] is, that is all. */
    private fun over(run: Run, dt: Float, a: Climber?, b: Climber?) {
        val m = Figure.MAN; val hers = b != null && b.id < Tales.N && b.state == ClimberState.Wait && b.rope < 0; val his = a != null && a.id < Tales.N && a.state == ClimberState.Wait && a.rope < 0
        if (rim < 0f) {
            // Still on the last of the rope: the edge is where she comes up to it.
            if (b != null && b.state == ClimberState.Walk && b.rope >= 0 && clasp < 1.5f) { clasp += dt; if (ry - b.at.y >= 0.004f) { rx = b.at.x; rz = b.at.z; dx = b.facing.x; dz = b.facing.z }; return }
            rimmed = false; if (a == null || b == null || !hers || !his || t.on[a.id] || t.on[b.id] || abs(b.at.y - ry) > 0.006f || abs(a.at.y - ry) > 0.006f || run.gust.stage != com.jamesashley.expedition.sim.GustStage.None) return
            rim = 0f; fx = b.at.x + t.offX[b.id]; fy = b.at.y + t.offY[b.id]; fz = b.at.z + t.offZ[b.id]
        }
        if (b == null || !hers) { if (b != null && b.id < Tales.N) t.put(b, b.at.x, b.at.y, b.at.z); helper = -1; rim = -1f; return }
        val was = rim; rim += dt; if (!his && rim < POP) rim = POP
        val hx = rx - dx * 0.004f; val hz = rz - dz * 0.004f; val low = ry - 0.034f * m; val ax = rx + dx * 0.013f * m; val az = rz + dz * 0.013f * m
        // Aside from each other, across the way they came, and further in.
        val side = 0.0125f * m; val sx = ax + dx * 0.008f - dz * side; val sz = az + dz * 0.008f + dx * side; val bx = ax + dx * 0.008f + dz * side; val bz = az + dz * 0.008f - dx * side
        if (was < POP && rim >= POP) { gx = b.at.x + t.offX[b.id]; gy = b.at.y + t.offY[b.id]; gz = b.at.z + t.offZ[b.id] }
        val pop = ((rim - POP) / 0.30f).coerceIn(0f, 1f); val q = soft(pop)
        if (rim < SLIP) { val k = soft(rim / SLIP); t.put(b, fx + (hx - fx) * k, fy + (low - fy) * k * k, fz + (hz - fz) * k) }
        else if (rim < POP) { val k = soft((rim - HEAVE) / (POP - HEAVE)); t.put(b, hx, low + 0.010f * m * k + (if (rim > HEAVE) 0.0008f * kotlin.math.sin(rim * 34f) else 0f), hz) }
        else t.put(b, gx + (bx - gx) * q, gy + (ry - gy) * q + 0.022f * m * 4f * pop * (1f - pop), gz + (bz - gz) * q)
        // The rules have them walk to their places meanwhile; [Figure] shows no step of it in this deed.
        t.toward(b, ax, az, if (rim < POP) 0.8f else 3f); t.play(b.id, Deed.Rim, dt, 1); t.since[b.id] = rim
        if (a != null && his) {
            if (rim < POP) { val k = min(1f, dt / 0.05f); t.put(a, a.at.x + t.offX[a.id] + (ax - a.at.x - t.offX[a.id]) * k, ry, a.at.z + t.offZ[a.id] + (az - a.at.z - t.offZ[a.id]) * k) } else t.put(a, ax + (sx - ax) * q, ry, az + (sz - az) * q)
            t.toward(a, hx, hz, if (rim < POP) 0.35f else 3f); t.play(a.id, Deed.Rim, dt, 0); t.since[a.id] = rim
        }
        if (rim > RIM_LONG) { helper = -1; rim = -1f }
    }

    // ---- several, on a ledge where they wait

    private fun together(run: Run, dt: Float, all: List<Climber>, figures: List<Figure>) {
        val k = kind; val lark = k == Lark.Keep || k == Lark.Tower || k == Lark.Argue
        if (clock < 0f) {
            if (told || tries > 3 || of?.id == null || t.story?.tells == true) return // a mountain with a story tells that one
            // Where most of them stand with nothing to do.
            var at = -1; var n = 0; val l = run.anchors; for (i in l.indices) { var m = 0; for (j in all.indices) { val c = all[j]; if (c.id < Tales.N && !t.on[c.id] && !t.arrives(c.id) && t.free(c) && t.near(l[i], c)) m++ }; if (m > n) { n = m; at = i } }
            val whole = if (k == Lark.Keep) 4 else 3
            if (at < 0 || n < whole || l[at].crack > 0f) { here = 0f; ledge = -1; return }
            if (at != ledge) { ledge = at; here = 0f }; here += dt
            if (lark) { if (here < 0.15f) return; what = k!! } else { if (k != null || run.leg < 1 || run.coilOn !== l[at] || here < 1.1f || !forks(run, l[at])) return; what = Lark.Argue }
            count = 0; for (j in all.indices) { val c = all[j]; if (c.id < Figure.HOB && t.free(c) && !t.on[c.id] && t.near(l[at], c)) cast[count++] = c.id }
            if (!choose(whole)) { count = 0; return }
            val b = run.basket; tries++; clock = 0f; throws = 0; held = 0f; midU = if (at != 0) 0f else 0.024f; if (b != null && t.far(b.at, l[at].at) < 0.09f && abs(b.at.y - l[at].at.y) < 0.06f) { t.stage(run, l[at]); val side = (b.at.x - l[at].at.x) * (t.atX(1f, 0f) - t.atX(0f, 0f)) + (b.at.z - l[at].at.z) * (t.atZ(1f, 0f) - t.atZ(0f, 0f)); midU = if (side > 0f && at != 0) -0.043f else 0.043f }
             if (what == Lark.Keep) t.dress(Figure.BRAM)
        }
        for (i in 0 until count) { val c = t.find(all, cast[i]); if (c == null || c.state != ClimberState.Wait || c.rope >= 0) { drop(); return } }
        val a = run.anchors.getOrNull(ledge) ?: run { drop(); return }; clock += dt; t.stage(run, a)
        when (what) { Lark.Keep -> keep(all, dt, figures); Lark.Tower -> tower(all, dt); else -> argue(all, dt) }
        if (clock > (if (what == Lark.Argue) 5.2f else if (what == Lark.Keep) 7.2f else 5.9f)) { told = true; clock = -1f; count = 0 }
    }
    /** Puts those the story is about first: false if one of them is not there. */
    private fun choose(n: Int): Boolean {
        val want = if (what == Lark.Keep) KEEP else if (what == Lark.Tower) TOWER else null; if (want != null) { for (i in 0 until n) { var at = -1; for (j in i until count) if (cast[j] == want[i]) at = j; if (at < 0) return false; val q = cast[i]; cast[i] = cast[at]; cast[at] = q }; count = n; return true }
        count = n; return true
    }
    /** Two more ledges could be reached from [a]: an opinion each. */
    private fun forks(run: Run, a: Anchor): Boolean {
        val l = run.level?.ledges ?: return false; var n = 0; val ropes = run.ropes; for (i in ropes.indices) if (ropes[i].a === a) return false // the way is found
        for (i in l.indices) { val b = l[i].at; val dx = b.x - a.at.x; val dz = b.z - a.at.z; val r = sqrt(dx * dx + dz * dz); if (r < 0.05f || r > FAR || b.y < a.at.y - 0.02f || abs(b.y - a.at.y) / r > STEEP) continue; n++ }; return n >= 2
    }

    /** Dot, Cora and Ada throw it to each other over Bram's head. */
    private fun keep(all: List<Climber>, dt: Float, figures: List<Figure>) {
        val beat = ((clock - 0.9f) / BEAT).toInt(); val on = clock >= 0.9f
        if (on && throws <= beat && throws < 6 && t.air < 0f) { val to = if (throws == 5) Figure.BRAM else KEEP[1 + throws % 3]; throws++; t.toss(to, if (throws == 1) 0.35f else 0.62f, figures) }
        val holder = if (t.air >= 0f) t.catcher else t.wearer
        for (i in 0 until count) { val c = t.find(all, cast[i]) ?: continue; val k = c.id
            if (i == 0) {
                // After it, always a step behind.
                var u = 0f; var v = 0.024f; if (on && throws < 6) for (j in 1..3) if (KEEP[j] == holder) { u = KEEP_AT[j * 2] * 0.55f; v = 0.024f + (KEEP_AT[j * 2 + 1] - 0.024f) * 0.5f }
                val there = t.go(c, t.atX(midU + u, v), c.at.y, t.atZ(midU + u, v), 0.10f, dt); val f = if (holder >= 0 && holder != k) figures.getOrNull(holder) else null
                if (f != null) t.toward(c, f.x, f.z, 0.8f) else t.toward(c, t.eyeX, t.eyeZ, 0f)
                if (!on) t.play(k, null, dt) else if (throws >= 6 && t.air < 0f) t.play(k, Deed.Hooray, dt) else if (there || t.air >= 0f) t.play(k, Deed.Leap, dt) else t.play(k, null, dt)
            } else {
                val beside = i == 1 && abs(midU) > 0.04f; val ku = midU + (if (beside) -0.3f * midU else KEEP_AT[i * 2]); val kv = if (beside) 0.046f else KEEP_AT[i * 2 + 1] // not in the basket
                val there = t.go(c, t.atX(ku, kv), c.at.y, t.atZ(ku, kv), 0.12f, dt)
                if (!there) t.play(k, null, dt) else { val b = figures.getOrNull(Figure.BRAM); if (b != null) t.toward(c, b.x, b.z, 1f); t.play(k, if (t.air >= 0f && t.catcher == k) Deed.Leap else if (t.wearer == k || t.air >= 0f) Deed.Fling else Deed.Laugh, dt, i) }
            } }
    }

    /** Three below, two on their hands, Dot on top; it stands, it sways, and it was worth it. */
    private fun tower(all: List<Climber>, dt: Float) {
        // The first three are out of the tent first: they stand and hold up their hands until the others are there.
        if (count < 6 && clock >= 0.6f) { var n = 0; for (i in 3 until 6) { val c = t.find(all, TOWER[i]); if (c != null && !t.arrives(c.id) && (t.on[c.id] || t.free(c))) n++ }; if (n == 3) { for (i in 3 until 6) cast[i] = TOWER[i]; count = 6 } else { held += dt; clock = 0.6f; if (held > 4f) { drop(); return } } }
        val q = clock; val sway = 0.0035f * sin(q * 5.2f) * soft((q - 1.8f) / 1.4f) + 0.012f * soft((q - FALLS + 0.35f) / 0.5f); val falls = soft((q - FALLS) / 0.42f)
        for (i in 0 until count) { val k = TOWER[i]; val c = t.find(all, k) ?: continue; val row = if (i < 3) 0 else if (i < 5) 1 else 2; val u = midU + (if (row == 0) (i - 1) * WIDTH else if (row == 1) (i - 3.5f) * WIDTH else 0f)
            if (row == 0 && q < FALLS || row > 0 && q < LEAP[row]) { val there = if (row == 0) t.go(c, t.atX(u, 0.020f), c.at.y, t.atZ(u, 0.020f), 0.13f, dt) else t.go(c, t.atX(u + (if (i == 3) -0.030f else if (i == 4) 0.030f else 0f), 0.036f), c.at.y, t.atZ(u + (if (i == 3) -0.030f else if (i == 4) 0.030f else 0f), 0.036f), 0.13f, dt); t.toward(c, t.eyeX, t.eyeZ, 0f); t.play(k, if (there && row == 0) Deed.Base else null, dt, i) }
            else if (q < FALLS || row > 0 && q < FALLS + 0.45f) {
                // Up in one leap, and with whatever the tower does.
                val up = soft((q - LEAP[row]) / 0.32f); val hop = 0.020f * Figure.MAN * 4f * up * (1f - up); val fu = u + (if (i == 3) -0.030f else if (i == 4) 0.030f else 0f); val du = if (i == 3) -0.030f else if (i == 4) 0.030f else 0f
                val x = (fu + (u - fu) * up + sway * row) * (1f - falls) + (midU + du + (if (i == 5) 0.004f else 0f)) * falls; val v = (0.036f - 0.016f * up) * (1f - falls) + 0.041f * falls; t.put(c, t.atX(x, v), c.at.y + (STOREY * row * up + hop) * (1f - falls * falls) + 0.012f * 4f * falls * (1f - falls), t.atZ(x, v))
                t.toward(c, t.eyeX, t.eyeZ, 0f); t.play(k, if (falls > 0f) Deed.Leap else if (row == 1) Deed.Mid else Deed.Top, dt, i)
            } else { t.toward(c, t.eyeX, t.eyeZ, 0f); t.play(k, Deed.Heap, dt, i) } }
    }

    /** Each has one end of it. */
    private fun argue(all: List<Climber>, dt: Float) {
        val a = t.find(all, cast[0]) ?: return; val b = t.find(all, cast[1]) ?: return; val r = t.find(all, cast[2]) ?: return
        val s = if ((a.at.x - b.at.x) * (t.atX(1f, 0f) - t.atX(0f, 0f)) + (a.at.z - b.at.z) * (t.atZ(1f, 0f) - t.atZ(0f, 0f)) < 0f) -1f else 1f; val v = 0.026f
        val one = t.go(a, t.atX(midU + s * 0.018f * Figure.MAN, v), a.at.y, t.atZ(midU + s * 0.018f * Figure.MAN, v), 0.10f, dt); val two = t.go(b, t.atX(midU - s * 0.018f * Figure.MAN, v), b.at.y, t.atZ(midU - s * 0.018f * Figure.MAN, v), 0.10f, dt)
        // Whoever stands between them and the player steps behind.
        t.go(r, t.atX(midU, 0.001f), r.at.y, t.atZ(midU, 0.001f), 0.12f, dt); t.toward(r, t.eyeX, t.eyeZ, 0f)
        if (!one || !two) { if (clock > 2.5f) { drop(); return }; t.play(a.id, null, dt); t.play(b.id, null, dt); t.play(r.id, null, dt); clock -= dt * 0.5f; return }
        t.toward(a, t.atX(midU - s * 0.018f * Figure.MAN, v), t.atZ(midU - s * 0.018f * Figure.MAN, v), 0.22f); t.toward(b, t.atX(midU + s * 0.018f * Figure.MAN, v), t.atZ(midU + s * 0.018f * Figure.MAN, v), 0.22f)
        t.play(a.id, Deed.Mine, dt, 0); t.play(b.id, Deed.Mine, dt, 1); t.play(r.id, Deed.Between, dt); if (t.since[a.id] > 4.4f) clock = 99f
    }

    // ---- the lantern

    /** At night: held out to whoever stands in the dark on a rope; else the two next to it warm their mittens on it. */
    private fun light(run: Run, dt: Float, all: List<Climber>) {
        val v = of ?: return; if (Idea.Night !in v.ideas && v.sky != Sky.Night) return
        val f = t.find(all, Figure.FITZ) ?: return; dim -= dt; if (!t.free(f) || t.on[f.id] || t.arrives(f.id)) { lamp = -1f; return }
        var lost: Climber? = null; var least = 0.40f; for (i in all.indices) { val c = all[i]; if (c.state != ClimberState.Freeze) continue; val d = t.far(c.at, f.at); if (d < least) { least = d; lost = c } }
        if (lost != null) { lamp = -1f; dim = 1.2f; t.toward(f, lost.at.x, lost.at.z, 0.5f); t.play(f.id, Deed.Lamp, dt); return }
        if (lamp < 0f) {
            if (dim > 0f) return; near.fill(-1); for (q in 0..1) { var d0 = 0.075f; for (i in all.indices) { val c = all[i]; if (c.id >= Tales.N || c.id == f.id || c.id == near[0] || !t.free(c) || t.on[c.id] || t.arrives(c.id)) continue; val d = t.far(c.at, f.at); if (d < d0) { d0 = d; near[q] = c.id } } }
            if (near[0] < 0) return; here = 0f; lamp = 0f
        }
        lamp += dt; if (lamp > 6f) { lamp = -1f; dim = 7f; return }
        t.toward(f, t.eyeX, t.eyeZ, 0f); t.play(f.id, Deed.Lamp, dt)
        for (q in 0..1) { val c = t.find(all, near[q]) ?: continue; if (!t.free(c) || t.on[c.id]) { near[q] = -1; if (q == 0) { lamp = -1f; dim = 3f; return }; continue }
            val dx = c.at.x - f.at.x; val dz = c.at.z - f.at.z; val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f); val r = kotlin.math.min(l, 0.020f * Figure.MAN)
            if (t.go(c, f.at.x + dx / l * r, c.at.y, f.at.z + dz / l * r, 0.06f, dt)) { t.toward(c, f.at.x, f.at.z, 0.7f); t.play(c.id, Deed.Warmth, dt, q) } else t.play(c.id, null, dt) }
    }

    companion object {
        /** [Deed.Rim], seconds: slipped by then; the heave begins; up she comes; over. From which slope on a rope has an edge to fall from. */
        const val SLIP = 0.24f; const val HEAVE = 0.62f; const val POP = 1.20f; const val RIM_LONG = 2.45f; const val RIM_STEEP = 0.45f
        private val KEEP = intArrayOf(Figure.BRAM, Figure.DOT, Figure.CORA, Figure.ADA)
        /** Where they stand, metres from the middle: to the right, and out from the rock. */
        private val KEEP_AT = floatArrayOf(0f, 0.024f, -0.030f, 0.034f, 0.030f, 0.036f, 0.002f, 0.001f)
        private val TOWER = intArrayOf(Figure.BRAM, Figure.ADA, Figure.CORA, Figure.EVAN, Figure.FITZ, Figure.DOT)
        /** When each storey leaps up, seconds; how high it is, metres. */
        private val LEAP = floatArrayOf(0f, 0.95f, 1.35f); private const val STOREY = 0.0245f * Figure.MAN; /** Shoulder to shoulder in it. */ private const val WIDTH = 0.0195f * Figure.MAN; private const val FALLS = 3.7f
        private const val BEAT = 0.95f; private const val FAR = 0.34f; private const val STEEP = 1.0f
        /** One mountain in [RARE] has a [Guest]: which one of them. */
        const val RARE = 9; private const val LUCKY = 2
        private val PLAIN = arrayOf(Lark.Keep, Lark.Tower, Lark.Brink, Lark.Argue)

        /** What [v] tells: always the same for the same mountain, never the same as the mountain before it in its row; null for an expedition. */
        fun of(v: Level): Lark? {
            if (v.id != 0) return null; val s = v.seed; if (s.mod(RARE) == LUCKY) return Lark.Guest
            val k = Math.floorDiv(s, 2); val own = if (Idea.Haul in v.ideas && v.legs.firstOrNull()?.basket == true) Lark.King else if (Idea.Wind in v.ideas) Lark.Cap else null
            return if (s.mod(2) == 1) PLAIN[k.mod(4)] else own ?: PLAIN[(k + 2).mod(4)]
        }
    }
}
