package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The first pull: until a rope is tied Ada holds the rope's free end up to the player and waves it, on Bram's shoulders, for one alone does not reach so high. On expedition 1 from the
 * moment the mountain stands, elsewhere once nothing has happened for [IDLE] seconds. Her mittens are where play/Grabber.raised says the end can be taken: [UP] over the coil's ledge
 * and [NEAR] toward the player. Changes nothing in the rules; both are free in the frame a rope is pulled. Draws the strand from the coil to her hand, with her ([Figure.offer]).
 * No allocation in [step] or [strand]. Main thread only.
 */
internal class Offer(private val t: Tales, private val toys: Toys) {
    /** Seconds they have been at it, below 0 while not; how much of the strand is there, 0..1. */
    var clock = -1f; private set
    private var out = 0f; private var idle = 0f; private var up = 0f; private var x = 0f; private var y = 0f; private var z = 0f; private var fromX = 0f; private var fromY = 0f; private var fromZ = 0f; private var time = 0f
    private val mat = Mat(); private val m = FloatArray((LINKS + TAIL) * 12); private val hand = FloatArray(3); private val a = FloatArray(3); private val b = FloatArray(3)
    val visible get() = out > 0.02f
    /** Is the end held up now, where it can be taken? */
    val raised get() = clock >= 0f && up >= 1f

    /** After all other stories: who has a part in one keeps it. [still]: no gust, nobody in need. */
    fun step(run: Run, dt: Float, all: List<Climber>, still: Boolean, ex: Float, ez: Float) {
        time += dt; var tied = run.pull != null || run.result != null; val l = run.ropes; for (i in l.indices) if (!l[i].fixed) tied = true
        val first = run.level?.id == 1; // The two are in another story: something does happen.
        val busy = clock < 0f && (t.on[Figure.ADA] || t.on[Figure.BRAM]); idle = if (tied || busy || run.phase == Phase.Camp && !first) 0f else idle + dt
        val ada = t.find(all, Figure.ADA); val go = still && run.level != null && !tied && ada != null && ada.state == ClimberState.Wait && ada.rope < 0 && !t.arrives(ada.id) && !t.on[ada.id] && (if (first) run.time > STANDS && idle > AGAIN else idle > IDLE)
        out = if (go && clock > 0.25f && (!first || run.time > COIL)) min(1f, out + dt / 0.35f) else max(0f, out - dt / 0.10f)
        if (!go || ada == null) { clock = -1f; up = 0f; return }
        clock = if (clock < 0f) 0f else clock + dt
        val c = run.coilOn; t.stage(run, c); val dx = ex - c.at.x; val dz = ez - c.at.z; val d = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-3f)
        x = c.at.x + dx / d * NEAR; y = c.at.y; z = c.at.z + dz / d * NEAR; val u = if (c === run.anchors.firstOrNull()) COIL_U else -0.050f
        fromX = t.atX(u, COIL_V); fromY = c.at.y + 0.012f; fromZ = t.atZ(u, COIL_V); val lies = !first || run.time > COIL
        // Whoever stands just there makes room.
        for (i in all.indices) { val o = all[i]; if (o.id == Figure.ADA || o.id == Figure.BRAM || o.id >= Tales.N || t.on[o.id] || !t.free(o) || t.arrives(o.id)) continue
            val sx = o.at.x + t.offX[o.id] - x; val sz = o.at.z + t.offZ[o.id] - z; if (abs(o.at.y - y) > 0.02f || sx * sx + sz * sz > ROOM * ROOM) continue; val s = sqrt(sx * sx + sz * sz); val r = if (s < 1e-3f) 1f else sx / s; val q = if (s < 1e-3f) 0f else sz / s
            t.go(o, x + r * (ROOM + 0.001f), o.at.y, z + q * (ROOM + 0.001f), 0.09f, dt); t.toward(o, ex, ez, 1f); t.play(o.id, null, dt) }
        val bram = t.find(all, Figure.BRAM); val helps = bram != null && !t.on[bram.id] && bram.state == ClimberState.Wait && bram.rope < 0 && !t.arrives(bram.id)
        var under = false
        if (helps) { under = t.go(bram!!, x, bram.at.y, z, 0.11f, dt); if (under) t.toward(bram, ex, ez, 1f); t.play(bram.id, if (under) Deed.Base else null, dt) }
        // Up on his shoulders in one leap; while he is not there, as high as she reaches from beside him.
        val k = ada.id
        if (lies && under && t.since[bram!!.id] > 0.12f || up > 0f && under) up = min(1f, up + dt / 0.34f) else up = 0f
        if (up > 0f) { if (startX.isNaN()) { startX = ada.at.x + t.offX[k]; startZ = ada.at.z + t.offZ[k] }; val s = soft(up); val sway = 0.0012f * sin(t.since[bram!!.id] * 5.2f)
            t.put(ada, startX + (x + sway - startX) * s, y + STOREY * s + 0.012f * 4f * up * (1f - up), startZ + (z - startZ) * s); t.toward(ada, ex, ez, 1f); t.play(k, Deed.Offer, dt, if (up < 1f) 1 else 0) }
        else { startX = Float.NaN; val sx = if (helps) SIDE else 0f; val gx = x + dz / d * sx; val gz = z - dx / d * sx; val there = t.go(ada, gx, ada.at.y, gz, 0.11f, dt); if (there) t.toward(ada, ex, ez, 1f); t.play(k, if (there) Deed.Offer else null, dt, 1) }
    }
    private var startX = Float.NaN; private var startZ = 0f

    /** The strand, once [ada] has been posed: from the coil along the ground and up to her mittens, and a hand's breadth beyond them, which flaps. */
    fun strand(ada: Figure) {
        if (!visible) return
        ada.mitten(true, hand, 0); val hx = hand[0]; val hy = hand[1]; val hz = hand[2]; ada.mitten(false, hand, 0); val ex = (hx + hand[0]) / 2f; val ey = (hy + hand[1]) / 2f; val ez = (hz + hand[2]) / 2f
        point(0f, ex, ey, ez, a); for (i in 0 until LINKS) { point((i + 1f) / LINKS * out, ex, ey, ez, b); link(i, a, b); b.copyInto(a) }
        val flap = sin(time * 9f); val side = 0.0045f; for (i in 0 until TAIL) { val q = (i + 1f) / TAIL; b[0] = ex + side * 2f * flap * q * q * rx(ada); b[1] = ey + 0.016f * q * out; b[2] = ez + side * 2f * flap * q * q * rz(ada); if (i == 0) { a[0] = ex; a[1] = ey; a[2] = ez }; link(LINKS + i, a, b); b.copyInto(a) }
    }
    // To her side, whichever way she stands.
    private fun rx(f: Figure): Float { val l = sqrt(f.faceX * f.faceX + f.faceZ * f.faceZ).coerceAtLeast(1e-4f); return f.faceZ / l }
    private fun rz(f: Figure): Float { val l = sqrt(f.faceX * f.faceX + f.faceZ * f.faceZ).coerceAtLeast(1e-4f); return -f.faceX / l }
    private fun point(q: Float, ex: Float, ey: Float, ez: Float, o: FloatArray) {
        // Off the coil, in a bow beside her and up: never across a face.
        o[0] = fromX + (ex - fromX) * q; o[2] = fromZ + (ez - fromZ) * q; o[1] = max(y + 0.002f, fromY + (ey - fromY) * q * q - 0.016f * sin(PI.toFloat() * q))
    }
    private fun link(i: Int, p: FloatArray, q: FloatArray) {
        val dx = q[0] - p[0]; val dy = q[1] - p[1]; val dz = q[2] - p[2]; val h = sqrt(dx * dx + dz * dz); val l = sqrt(h * h + dy * dy); val o = i * 12
        mat.one(m, o); m[o + 3] = p[0]; m[o + 7] = p[1]; m[o + 11] = p[2]; mat.turnY(m, o, atan2(dx, dz)); mat.turnX(m, o, atan2(h, dy)); mat.scale(m, o, 0.001f, l * 1.04f, 0.001f)
    }
    fun write(to: Batch, r: Float, g: Float, bl: Float) { if (visible) for (i in 0 until LINKS + TAIL) to.add(if (i == LINKS + TAIL - 1) toys.whip else toys.strand, m, i * 12, r, g, bl) }

    companion object {
        /** Seconds nothing happens before they show it on later expeditions; after a pull that came to nothing; on expedition 1 they go to it and take it up, seconds into the run: the mountain stands and has its coil. */
        const val IDLE = 7f; const val AGAIN = 0.8f; const val STANDS = 1.3f; const val COIL = 2.3f
        /** Where the end is held: play/Grabber's END_UP and END_NEAR, metres. */
        const val UP = 0.072f; const val NEAR = 0.03f
        /** From one's feet to those of whoever stands on the shoulders; beside him; the room the two need; the coil on its ledge as the view lays it, metres. */
        private const val STOREY = 0.0245f * Figure.MAN; private const val SIDE = 0.026f * Figure.MAN; private const val ROOM = 0.027f * Figure.MAN; private const val COIL_U = 0.062f; private const val COIL_V = -0.036f
        private const val LINKS = 11; private const val TAIL = 3
    }
}
