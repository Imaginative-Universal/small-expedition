package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Line
import com.jamesashley.expedition.sim.Phase
import com.jamesashley.expedition.sim.Pull
import com.jamesashley.expedition.sim.Rope
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Tie
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Why a rope is no good: nobody can climb it; there is not enough of it. */
enum class Refusal { Steep, Long }

/**
 * A red rope, and what is wrong with it, without a word: one of those on the ledge it starts from tries it, slides back and shakes his head at the player ([Refusal.Steep]); or he leans out after
 * the end that is not long enough, and shows how much is missing ([Refusal.Long]). Begins while the rope is still in the hand, as soon as that has rested on the red one for a moment, or when it is
 * let go; over within [LASTS] seconds of that. Whom the rules send to tug at such a rope ([ClimberState.Tug]) plays it at the rope's foot, again after a pause as long as they keep him there. Reads the
 * run, changes nothing in it, and holds nobody up: whoever is wanted is let go in that frame. Pose: [Deed.Balk] in [Plays]. No allocation in [step]. Main thread only.
 * Example, once a frame, before the other stories: `if (balk.step(run, dt, climbers, nobodyInNeed)) noOtherStory()`.
 */
internal class Balk(private val t: Tales) {
    /** Who plays it, -1 nobody; why; for how long already, s, the way to the rope included. */
    var who = -1; private set
    var why = Refusal.Steep; private set
    var clock = 0f; private set
    private var red = 0f; private var told = false; private var again = 0f; private var from: Anchor? = null; private var kind = Refusal.Steep; private var act = 0f; private var tugs = -1
    // The rope's foot, on the ledge; the level way it goes from there; how steeply; metres.
    private var sx = 0f; private var sy = 0f; private var sz = 0f; private var dx = 0f; private var dz = 1f; private var rise = 1f
    private val a = FloatArray(3); private val b = FloatArray(3)

    /** [may]: nobody is in need and no other story asks for the player. True while it plays. */
    fun step(run: Run, dt: Float, all: List<Climber>, may: Boolean): Boolean {
        val p = run.pull; again -= dt
        if (!may || run.result != null || run.phase == Phase.Done) { who = -1; red = 0f; told = false; return false }
        if (p != null) {
            val no = refused(p); if (no == null) red = max(0f, red - 2f * dt) else { if (kind != no) red = 0f; kind = no; red += dt; from = p.from; foot(p, true) }
            if (red > RESTS && !told) { told = true; begin(all, kind) }
        } else {
            // Let go at once, and it has gone back or hangs there red.
            if (red > GLANCE && !told) begin(all, kind); red = 0f; told = false
        }
        var tug: Climber? = null; for (i in all.indices) if (all[i].state == ClimberState.Tug && all[i].id < Figure.HOB) tug = all[i]
        if (tug != null) { val r = rope(run, tug.rope); if (r != null && !r.climbable) { val start = near(run, tug, r); foot(r, start === r.a); from = start
            // He whom the rules send is the one who has just tried it: then he goes on where the other was.
            if (tugs != tug.id) { if (who != tug.id) { who = tug.id; if (act > 0f) { act = 0f; clock = 0f }; again = 0f; why = Refusal.Steep }; tugs = tug.id } else if (who < 0 && again <= 0f) { who = tug.id; clock = 0f; act = 0f; why = Refusal.Steep } } } else tugs = -1
        // Between two tries he stands by the rope and looks at the player, wherever the rules have him on it.
        if (who < 0) { if (tug == null || tugs < 0) return false; t.go(tug, sx, sy, sz, RUNS, dt); t.toward(tug, t.eyeX, t.eyeZ, 0f); t.play(tug.id, null, dt); room(run, all, dt); return true }
        val c = t.find(all, who); if (c == null || c.id != tugs && !free(c)) { who = -1; return false }
        clock += dt
        if (act <= 0f) { if (t.go(c, sx - dx * BACK, sy, sz - dz * BACK, RUNS, dt) || clock > HURRY) act = 1e-3f else { t.play(who, null, dt); room(run, all, dt); return true } }
        act += dt; if (act > PLAYS) { again = PAUSE; who = -1; act = 0f; return true }
        val up = if (why == Refusal.Steep) climbed(act) else 0f; val s = sqrt(1f + rise * rise); val far = UP * up / s
        t.put(c, sx - dx * BACK * (1f - up) + dx * far, sy + (if (rise > 0f) rise else 0f) * far, sz - dz * BACK * (1f - up) + dz * far)
        // On the rope from the side as far as that goes, and then the face to the player.
        if (act < TURNS) t.toward(c, c.at.x + t.offX[c.id] + dx, c.at.z + t.offZ[c.id] + dz, OPEN) else t.toward(c, t.eyeX, t.eyeZ, 0f)
        t.play(c.id, Deed.Balk, dt, why.ordinal); t.since[c.id] = act; room(run, all, dt)
        return true
    }
    /** Nobody stands before him. */
    private fun room(run: Run, all: List<Climber>, dt: Float) { val l = from ?: return; t.stage(run, l); t.clear(all, sx, sz, WIDE, dt) }
    private fun refused(p: Pull): Refusal? = if (p.length < LEAST) null else if (!p.climbable && !p.zip) Refusal.Steep else if (p.taut && p.tie == Tie.Recoil) Refusal.Long else null
    private fun free(c: Climber) = c.state == ClimberState.Wait && c.rope < 0 && !t.arrives(c.id)
    private fun rope(run: Run, id: Int): Rope? { val l = run.ropes; for (i in l.indices) if (l[i].id == id) return l[i]; return null }
    private fun near(run: Run, c: Climber, r: Rope): Anchor { var n = 0; var m = 0; val l = run.climbers; for (i in l.indices) if (l[i].rope < 0 && l[i].id != c.id) { if (t.far(l[i].at, r.a.at) < ROOM) n++; if (t.far(l[i].at, r.b.at) < ROOM) m++ }; return if (n != m) (if (n > m) r.a else r.b) else if (c.ropeT <= 0.5f) r.a else r.b }
    /** Where [l] leaves its ledge, at its start or, [first] false, at its end. */
    private fun foot(l: Line, first: Boolean) {
        val s = if (l.length > 0.01f) min(0.4f, 0.02f / l.length) else 0.1f; l.point(if (first) 0f else 1f, a); l.point(if (first) s else 1f - s, b); sx = a[0]; sy = a[1]; sz = a[2]
        val x = b[0] - a[0]; val z = b[2] - a[2]; val h = sqrt(x * x + z * z); if (h > 1e-4f) { dx = x / h; dz = z / h; rise = ((b[1] - a[1]) / h).coerceIn(-1f, STEEPEST) }
    }
    /** The one nearest to the rope's foot who has nothing to do. */
    private fun begin(all: List<Climber>, no: Refusal) {
        val l = from ?: return; if (who >= 0) return; var least = 9f; var best = -1
        for (i in all.indices) { val c = all[i]; if (c.id >= Figure.HOB || !free(c) || t.far(c.at, l.at) > ROOM) continue; val x = c.at.x - sx; val z = c.at.z - sz; val d = sqrt(x * x + z * z); if (d < least) { least = d; best = c.id } }
        if (best >= 0) { who = best; why = no; clock = 0f; act = 0f }
    }

    companion object {
        /** From the first step toward the rope to the end, seconds at most. */
        const val LASTS = 2f
        /** The way there, and what is played, seconds; from when on he looks at the player. */
        const val HURRY = 0.35f; const val PLAYS = 1.6f; const val TURNS = 0.72f
        /** How long a red rope rests in the hand until somebody tries it; let go before that, how long it must have been red; until the next try, s. */
        private const val RESTS = 0.6f; private const val GLANCE = 0.15f; private const val PAUSE = 1.6f
        /** How far up the rope he gets, how far from its foot he begins; how near to a ledge's middle one stands on it; the shortest rope that counts, m. */
        private const val UP = 0.017f; private const val BACK = 0.006f; private const val ROOM = 0.10f; private const val LEAST = 0.05f
        private const val WIDE = 0.034f; private const val RUNS = 0.34f; private const val OPEN = 0.55f; private const val STEEPEST = 2.2f
        /** How much of [UP] he has at [t]: up in three steps, each shorter, and down in one. */
        fun climbed(t: Float): Float = if (t < 0.42f) 0.50f * soft(t / 0.13f) + 0.32f * soft((t - 0.14f) / 0.13f) + 0.18f * soft((t - 0.28f) / 0.12f) else 1f - soft((t - 0.46f) / 0.20f)
    }
}
