package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Basket
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Run
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Expedition 7, why the basket has to go up: Fitz comes out of the tent with his eyes on the player, falls over the lantern, sits there holding his foot, stars round his head; a
 * bandage as big as his boot; two take him between them, hop with him to the basket and lift him in, and there he sits with the foot up and a cup of tea until he is at the top. There he is
 * lifted out, tries the foot, and it has never been better. Works whether the rules have him standing in the camp or riding in the basket (as they have Hob); touches nothing in them.
 * As soon as somebody pulls at the basket he sits in it. Parts are handed out through [Tales]; the poses are in [Plays]. Main thread only.
 */
internal class Patient(private val t: Tales) {
    /** Seconds since he came out of the tent, below 0 before; since he was lifted out at the top, below 0 before. */
    var clock = -1f; private set
    var cure = -1f; private set
    /** The bandage: 0 none .. 1 all of it. It stays on for the whole expedition. */
    var bandage = 0f; private set
    private var over = false; private var rode = false; private val by = IntArray(2) { -1 }; private var fx = 0f; private var fz = 0f; private var inAt = -1f; private var sided = false

    fun step(run: Run, dt: Float, all: List<Climber>, b: Basket, calm: Boolean, gust: Boolean) {
        val c = t.find(all, Figure.FITZ) ?: return; val k = c.id; if (c.state == ClimberState.Tent) return
        val boxed = c.state == ClimberState.Ride && sq(c.at.x - b.at.x) + sq(c.at.z - b.at.z) < 0.05f * 0.05f && run.palm == null
        if (clock >= HURTS + 1.0f || over) bandage = min(1f, bandage + dt / 0.18f)
        if (b.up >= 1f) { top(run, dt, all, c, b, calm); return }
        if (boxed) rode = true
        // Pulled already, or called away: in with him, or let him go.
        if (over || gust || run.leg > 0 && !boxed || b.up > 0f || b.held && clock > 0f || !boxed && (c.state != ClimberState.Wait || c.rope >= 0)) { over = true; if (clock < 0f) clock = 0f; return }
        val camp = run.anchors.firstOrNull() ?: return; t.stage(run, camp)
        if (clock < 0f) { clock = 0f; t.put(c, t.atX(DOOR_U, DOOR_V), camp.at.y, t.atZ(DOOR_U, DOOR_V)) }
        clock += dt; val q = clock
        val lx = t.atX(LAMP_U - 0.012f, LAMP_V + 0.004f); val lz = t.atZ(LAMP_U - 0.012f, LAMP_V + 0.004f); val sx = t.atX(SEAT_U, SEAT_V); val sz = t.atZ(SEAT_U, SEAT_V)
        when {
            // Out with a wave, and no eye for what stands in the way.
            q < TRIPS -> { t.go(c, lx, camp.at.y, lz, 0.055f, dt); t.play(k, null, dt); t.hail[k] = true }
            // Over it, flat, and a good way further.
            q < HURTS -> { val p = soft((q - TRIPS) / 0.30f); if (t.deed[k] != Deed.Sprawl) { fx = c.at.x + t.offX[k]; fz = c.at.z + t.offZ[k] }; t.put(c, fx + (sx - fx) * p, camp.at.y + 0.024f * 4f * p * (1f - p), fz + (sz - fz) * p); t.toward(c, sx + (sx - lx), sz + (sz - lz), 0.45f); t.play(k, Deed.Sprawl, dt) }
            q < HELP || !carry(all, calm, dt, camp, sx, sz, false) && q < HELP + 2.5f -> { t.put(c, sx, camp.at.y, sz); t.toward(c, t.eyeX, t.eyeZ, 1f); t.play(k, Deed.Ouch, dt) }
            // Between the two, on one leg, to the basket; and in.
            inAt < 0f -> { fx = c.at.x + t.offX[k]; fz = c.at.z + t.offZ[k]; val dx = b.at.x - fx; val dz = b.at.z - fz; val l = sqrt(dx * dx + dz * dz); val near = l < EDGE
                if (near) { inAt = 0f; t.play(k, Deed.Limp, dt) } else { t.go(c, b.at.x, camp.at.y, b.at.z, 0.042f, dt); t.toward(c, b.at.x, b.at.z, 1.3f); t.play(k, Deed.Limp, dt) }; carry(all, calm, dt, camp, fx, fz, near) }
            else -> { inAt += dt; val p = min(1f, inAt / 0.38f); val s = soft(p); t.put(c, fx + (b.at.x - fx) * s, camp.at.y + (b.at.y + Tales.ON_LOAD - camp.at.y) * s + 0.022f * 4f * p * (1f - p), fz + (b.at.z - fz) * s); t.toward(c, t.eyeX, t.eyeZ, 1f)
                t.play(k, if (p < 1f) Deed.Limp else Deed.Patient, dt); if (inAt < 0.8f) carry(all, calm, dt, camp, fx, fz, true) else if (boxed && inAt > 1.6f) over = true }
        }
        if (q >= TRIPS && inAt < 0f) t.clear(all, c.at.x + t.offX[k], c.at.z + t.offZ[k], STAGE, dt, if (q < HELP) Deed.Gape else null)
    }

    /** The two who help, one on each side of ([x], [z]) as the player sees it; [lift]: up with him. True once both are there. */
    private fun carry(all: List<Climber>, calm: Boolean, dt: Float, camp: Anchor, x: Float, z: Float, lift: Boolean): Boolean {
        for (i in 0..1) { val c = if (by[i] < 0) null else t.find(all, by[i]); if (c == null || !ready(c, calm)) { by[i] = -1; for (id in ASK) if (id != by[1 - i]) { val o = t.find(all, id); if (o != null && ready(o, calm)) { by[i] = id; break } } } }
        // Each to the side they are on: nobody crosses before him.
        if (!sided && by[0] >= 0 && by[1] >= 0) { sided = true; val p = t.find(all, by[0])!!; val q = t.find(all, by[1])!!; if ((p.at.x - q.at.x) * (t.eyeZ - z) - (p.at.z - q.at.z) * (t.eyeX - x) < 0f) { val o = by[0]; by[0] = by[1]; by[1] = o } }
        val vx = t.eyeX - x; val vz = t.eyeZ - z; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); var there = true
        for (i in 0..1) { val c = (if (by[i] < 0) null else t.find(all, by[i])) ?: continue; val s = if (i == 0) SIDE else -SIDE
            val gx = x + vz / v * s; val gz = z - vx / v * s; val at = t.go(c, gx, camp.at.y, gz, 0.15f, dt); if (!at) there = false; if (at || lift) { t.toward(c, x, z, 0.9f); t.play(c.id, if (lift) Deed.Shove else Deed.Aid, dt, i) } else t.play(c.id, null, dt) }
        return there && (by[0] >= 0 || by[1] >= 0)
    }
    private fun ready(c: Climber, calm: Boolean) = calm && c.state == ClimberState.Wait && c.rope < 0 && !t.arrives(c.id) && (!t.on[c.id] || c.id == by[0] || c.id == by[1])

    /** Out of the basket, on one leg, a careful step; and then he jumps for joy, and those who carried him look at each other. */
    private fun top(run: Run, dt: Float, all: List<Climber>, c: Climber, b: Basket, calm: Boolean) {
        val k = c.id; if (!rode || c.state == ClimberState.Ride) return
        if (cure < 0f) { cure = 0f; fx = b.at.x; fz = b.at.z }
        if (cure > CURED) return
        if (!calm || !stands(c)) { cure = CURED + 1f; return }
        cure += dt; val p = min(1f, cure / 0.45f); val s = soft(p); if (p < 1f) t.put(c, fx + (c.at.x - fx) * s, c.at.y + Tales.ON_LOAD * (1f - s) + 0.024f * 4f * p * (1f - p), fz + (c.at.z - fz) * s) else t.put(c, c.at.x, c.at.y, c.at.z)
        t.toward(c, t.eyeX, t.eyeZ, 1f); t.play(k, if (cure < 1.5f) Deed.Limp else Deed.Cured, dt)
        // Whoever is next to him lends an arm; then they look at him.
        for (i in all.indices) { val o = all[i]; if (o.id == k || o.id >= Tales.N || t.on[o.id] || !stands(o)) continue; val d = o.at.to(c.at); if (d > 0.07f) continue
            t.toward(o, c.at.x, c.at.z, 0.6f); if (cure < 1.5f) t.play(o.id, Deed.Shove, dt) else if (cure > 2.1f) t.play(o.id, Deed.Shrug, dt) }
    }
    /** The rules' cheer for the basket would hide it. */
    private fun stands(c: Climber) = (c.state == ClimberState.Wait || c.state == ClimberState.Cheer) && c.rope < 0
    private fun sq(x: Float) = x * x

    companion object {
        /** Seconds after he came out: he trips; sits, and it hurts; they come. At the top: all is over. */
        const val TRIPS = 0.75f; const val HURTS = 1.55f; const val HELP = 3.6f; const val CURED = 3.3f
        /** On the camp's ledge, metres to the right and outward: the door, the lantern as the view stands it, where he comes to sit. */
        private const val DOOR_U = -0.040f; private const val DOOR_V = 0.014f; private const val LAMP_U = 0.004f; private const val LAMP_V = 0.008f; private const val SEAT_U = 0.041f; private const val SEAT_V = 0.027f; /** The room he gets, m. */ private const val STAGE = 0.046f
        /** Beside him; from the basket's middle to where they lift him, metres. */
        private const val SIDE = 0.020f * Figure.MAN; private const val EDGE = 0.034f
        private val ASK = intArrayOf(Figure.BRAM, Figure.CORA, Figure.DOT, Figure.EVAN, Figure.ADA)
    }
}
