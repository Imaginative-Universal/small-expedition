package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Cue
import com.jamesashley.expedition.sim.CueKind
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Run
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Where only the open palm leads on they say so with their bodies. As long as the run's [Cue] is an open ghost palm ([Cue.flat]): a rope that springs back gets six shaken heads; then they turn
 * to the player and hold out their own mittens, flat, palm up, white as the guide hand; one tries the empty air with a boot; and when that does not help either, the strong one carries the
 * small one on his flat mittens: like this! How many do it, and how much, follows [Cue.strength]. At strength 0 an open hand is near, and all of them cheer it on. Nobody here holds up a rope meanwhile
 * ([Offer]) or begins another story. It is over in the frame anybody is wanted: they stand where the rules have them, only drawn elsewhere. Poses: [Deed.Please], [Deed.Nope], [Deed.Void] in [Plays].
 * No allocation. Main thread only.
 * Example, once a frame, before the other stories: `if (plea.step(run, dt, climbers, nobodyInNeed, player)) noOtherStory()`.
 */
internal class Plea(private val t: Tales) {
    /** Seconds since only the palm was wanted, below 0 while it is not; since the last rope sprang back; since an open hand is near, below 0 while none is. */
    var clock = -1f; private set
    var nope = 99f; private set
    var near = -1f; private set
    val on: Boolean get() = clock >= 0f
    /** 0..1, eased, and never less while it lasts: how urgently they ask. */
    var power = 0f; private set
    private var pulled = false; private var ropes = 0; private var gone = 0f; private var at = P3.ZERO; private var to = P3.ZERO

    fun step(run: Run, dt: Float, all: List<Climber>, may: Boolean, player: Player): Boolean {
        val c = run.cue; val asks = c != null && c.kind == CueKind.GhostHand && c.flat && c.to != null; val p = run.palm
        val pulls = run.pull != null; if (pulled && !pulls && run.ropes.size <= ropes) nope = 0f else nope += dt; pulled = pulls; if (!pulls) ropes = run.ropes.size
        if (asks) { gone = 0f; at = c!!.at; to = c.to!! } else gone += dt
        // The hint may blink while a rope is pulled; what it asks for is still so.
        if (!may || run.result != null || run.phase != Phase.Climb || p != null && p.aboard > 0 && !p.wooden || gone > (if (pulls || nope < 1.5f) 3f else 0.3f) || clock < 0f && !asks) { clock = -1f; near = -1f; power = 0f; return false }
        clock = if (clock < 0f) 0f else clock + dt
        val s = if (asks) c!!.strength else power; near = if (if (asks) s <= 0f else near >= 0f) max(0f, near) + dt else -1f; if (s > power) power = min(s, power + dt / 0.5f)
        var ledge: Anchor? = null; var least = 0.06f; val l = run.anchors; for (i in l.indices) { val d = t.far(l[i].at, at); if (d < least) { least = d; ledge = l[i] } }
        val a = ledge ?: return true; t.stage(run, a); first = l[0]
        if (near >= 0f) cheer(all, a, player, dt)
        else if (nope < SHAKES) for (i in all.indices) { val m = all[i]; if (!here(m, a)) continue; val h = nope - 0.05f * m.id; t.toward(m, t.eyeX, t.eyeZ, 1f); t.play(m.id, if (h > 0f) Deed.Nope else null, dt, m.id); t.since[m.id] = max(0f, h) }
        else ask(all, a, dt)
        return true
    }
    private fun here(c: Climber, a: Anchor) = c.id < Figure.HOB && c.state == ClimberState.Wait && c.rope < 0 && t.far(a.at, c.at) < ROOM && !t.arrives(c.id)
    /** The first of [who] that stands here and has no part yet. */
    private fun pick(all: List<Climber>, a: Anchor, who: IntArray): Climber? { for (k in who) { val c = t.find(all, k); if (c != null && !t.on[k] && here(c, a)) return c }; return null }

    private fun ask(all: List<Climber>, a: Anchor, dt: Float) {
        val vx = t.eyeX - a.at.x; val vz = t.eyeZ - a.at.z; val v = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); val nx = vx / v; val nz = vz / v
        held = -1; val side = if ((to.x - a.at.x) * nz - (to.z - a.at.z) * nx < 0f) -1f else 1f; val camp = a === first
        // The empty air: at the rim, on the side they want to go to, toes to the player, where a hand would come.
        if (power > VOID) pick(all, a, TRIES)?.let { c -> // From the middle to the player, a little to that side, as far as there is ground.
            val rx = nx + 0.75f * side * nz; val rz = nz - 0.75f * side * nx; val ux = t.atX(1f, 0f) - a.at.x; val uz = t.atZ(1f, 0f) - a.at.z; val du = rx * ux + rz * uz; val dv = -rx * uz + rz * ux
            val q = min((if (camp) WIDE_CAMP else WIDE) / abs(du).coerceAtLeast(0.01f), (if (dv < 0f) 0.022f else if (camp) RIM_CAMP else RIM) / abs(dv).coerceAtLeast(0.01f)); val u = du * q; val v = dv * q
            if (t.go(c, t.atX(u, v), a.at.y, t.atZ(u, v), HURRIES, dt)) { t.toward(c, c.at.x + t.offX[c.id] + side * nz, c.at.z + t.offZ[c.id] - side * nx, 1.4f); t.play(c.id, Deed.Void, dt) } else t.play(c.id, null, dt) }
        if (power > SHOWS) {
            val strong = pick(all, a, STRONG); val small = if (strong == null) null else { t.on[strong.id] = true; pick(all, a, SMALL).also { t.on[strong.id] = false } }
            if (strong != null && small != null) { held = strong.id
                val x = a.at.x + nx * 0.020f - side * nz * PAIR; val z = a.at.z + nz * 0.020f + side * nx * PAIR; val there = t.go(strong, x, a.at.y, z, HURRIES, dt); if (there) t.toward(strong, t.eyeX, t.eyeZ, 0f); t.play(strong.id, if (there) Deed.Please else null, dt, if (side > 0f) CARRIES else CARRIES + 1)
                val up = if (there) soft((t.since[strong.id] - 0.35f) / 0.35f) else 0f; val k = small.id; val hx = x - side * nz * HELD + nx * 0.006f; val hz = z + side * nx * HELD + nz * 0.006f
                if (up <= 0f) { t.go(small, hx, a.at.y, hz, HURRIES, dt); t.play(k, null, dt); hopX = small.at.x + t.offX[k]; hopZ = small.at.z + t.offZ[k] }
                else { val h = lift(t.since[strong.id]); t.put(small, hopX + (hx - hopX) * up, a.at.y + (HIGH + 0.0024f * h) * up + 0.014f * 4f * up * (1f - up), hopZ + (hz - hopZ) * up); t.toward(small, t.eyeX, t.eyeZ, 0f); t.play(k, Deed.Hooray, dt) }
                t.clear(all, (x + hx) / 2f, (z + hz) / 2f, 0.036f, dt, Deed.Please)
            }
        }
        // The others, more of them the more it is wanted.
        var n = 1 + (power * 7f).toInt(); for (k in ASKS) { val c = t.find(all, k) ?: continue; if (n <= 0) break; if (k == held || t.on[k] && (t.deed[k] != Deed.Please || t.walked[k] > 0f) || !here(c, a)) continue; val since = t.since[k]; val had = t.on[k]
            t.toward(c, t.eyeX, t.eyeZ, 0f); t.play(k, Deed.Please, dt, if (k % 2 == 0) BOTH else PATS); if (had) t.since[k] = since; n-- }
    }
    private var first: Anchor? = null; /** Who carries. */ private var held = -1; private var hopX = 0f; private var hopZ = 0f

    /** It comes! Over here, over here! */
    private fun cheer(all: List<Climber>, a: Anchor, player: Player, dt: Float) {
        var x = t.eyeX; var z = t.eyeZ; var least = 0.6f
        for (h in 0..1) if (player.tipOn[h]) { val o = h * 3; val dx = player.tip[o] - a.at.x; val dy = player.tip[o + 1] - a.at.y; val dz = player.tip[o + 2] - a.at.z; val d = sqrt(dx * dx + dy * dy + dz * dz); if (d < least) { least = d; x = player.tip[o]; z = player.tip[o + 2] } }
        for (i in all.indices) { val c = all[i]; if (!here(c, a) || near < 0.04f * c.id) continue; t.toward(c, x, z, 0.8f); t.play(c.id, if (c.id % 2 == 0) Deed.Hooray else Deed.Come, dt, c.id) }
    }

    companion object {
        /** So long they shake their heads, seconds. */
        const val SHAKES = 1.3f
        /** [Deed.Please]: both mittens; one, and the other pats it; carries somebody on them. */
        const val BOTH = 0; const val PATS = 1; const val CARRIES = 2
        /** From which urgency on one tries the air; one is carried. */
        /** Who is this near to a ledge's middle stands on it, m: the camp is wide. */
        private const val ROOM = 0.10f
        private const val VOID = 0.42f; private const val SHOWS = 0.55f
        private const val WIDE = 0.060f; private const val WIDE_CAMP = 0.082f; private const val RIM = 0.040f; private const val RIM_CAMP = 0.060f; private const val PAIR = 0.018f; private const val HURRIES = 0.12f
        /** Whoever is carried: over the ledge and beside the one who carries, m. */
        private const val HIGH = 0.0145f; private const val HELD = 0.0235f
        private val STRONG = intArrayOf(Figure.BRAM, Figure.ADA, Figure.FITZ, Figure.CORA, Figure.EVAN); private val SMALL = intArrayOf(Figure.DOT, Figure.CORA, Figure.EVAN, Figure.FITZ, Figure.ADA)
        private val TRIES = intArrayOf(Figure.EVAN, Figure.FITZ, Figure.CORA); private val ASKS = intArrayOf(Figure.ADA, Figure.CORA, Figure.FITZ, Figure.DOT, Figure.BRAM, Figure.EVAN)
        /** Up a little, twice, and a rest, 0..1: as a hand lifts somebody. */
        fun lift(t: Float): Float { val c = t % 1.9f; return max(hump(c - 0.45f, 0.06f, 0.24f), hump(c - 1.05f, 0.06f, 0.24f)) }
    }
}
