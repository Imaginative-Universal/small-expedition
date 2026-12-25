package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Run

/**
 * Expedition 1: Evan's first rope is behind him. On the ledge he throws himself on the rock and hugs it, hearts and all; the others laugh; then he sees that he is being watched, is up in one leap
 * and has done nothing. Once a mountain, and it holds nobody up: over in the frame he is wanted. Pose: [Deed.Ground] in [Plays]. No allocation. Main thread only.
 * Example, once a frame: `if (landfall.step(run, dt, climbers, nobodyInNeed)) noOtherStory()`.
 */
internal class Landfall(private val t: Tales) {
    /** Seconds since he is on the ledge, below 0 while the story is not on. */
    var clock = -1f; private set
    private var seen: Level? = null; private var goes = false; private var side = 1f

    fun step(run: Run, dt: Float, all: List<Climber>, may: Boolean): Boolean {
        val level = run.level; if (level == null || level.id != 1 || seen === level) { clock = -1f; goes = false; return false }
        val evan = t.find(all, Figure.EVAN); val a = if (evan == null) null else under(run, evan)
        if (!may || evan == null || a == null) { if (clock > 0.6f) seen = level; clock = -1f; goes = false; return false }
        t.stage(run, a)
        if (clock < 0f) { // Out to the front edge, where nobody stands before him; there he lies along it, toward the ledge's middle.
            if (!goes) { goes = true; side = if ((evan.at.x - a.at.x) * (t.atX(1f, 0f) - a.at.x) + (evan.at.z - a.at.z) * (t.atZ(1f, 0f) - a.at.z) < 0f) 1f else -1f }
            if (!t.go(evan, t.atX(-side * BACK, OUT), a.at.y, t.atZ(-side * BACK, OUT), 0.14f, dt)) { t.play(evan.id, null, dt); return true }
            goes = false; clock = 0f }
        clock += dt; if (clock > LONG) { seen = level; clock = -1f; return false }
        if (clock < UP) t.toward(evan, t.atX(side, OUT), t.atZ(side, OUT), 0f) else t.toward(evan, t.eyeX, t.eyeZ, 0f); t.play(evan.id, Deed.Ground, dt, if (side > 0f) 0 else 1)
        val fun0 = if (clock < 0.8f) null else if (clock < UP + 0.3f) Deed.Laugh else Deed.Shrug; val x = t.atX(0f, OUT); val z = t.atZ(0f, OUT); t.clear(all, x, z, ROOM, dt, fun0)
        if (fun0 != null) for (i in all.indices) { val c = all[i]; if (c.id >= Figure.HOB || t.on[c.id] || !t.free(c) || t.arrives(c.id) || t.far(c.at, a.at) > 0.12f) continue
            t.toward(c, x, z, if (fun0 == Deed.Laugh) 1.0f else 3f); t.play(c.id, fun0, dt, c.id) }
        return true
    }
    /** The ledge he stands on, if it is one he came to by rope. */
    private fun under(run: Run, c: Climber): Anchor? {
        if (c.state != ClimberState.Wait || c.rope >= 0 || t.arrives(c.id)) return null
        val l = run.anchors; for (i in 1 until l.size) if (t.near(l[i], c)) return l[i]; return null
    }

    companion object { /** Up again, seconds; all of it. */ const val UP = 2.2f; const val LONG = 3.6f
        /** Where he lies: so far out from the ledge's middle, his boots so far to one side, and the room the others leave him. Metres. */
        private const val OUT = 0.030f; private const val BACK = 0.018f; private const val ROOM = 0.034f }
}
