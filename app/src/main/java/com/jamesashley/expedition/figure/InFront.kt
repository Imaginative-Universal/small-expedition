package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * In Front (design/small-stories.md, B 4): Dot wants nobody before her, Evan wants her to have a light. In the camp she bars his way to the left and to the right, and all he wants is to hand her the lamp.
 * She throws a snowball, he the lamp. On her ledge she stands alone at the rim, looks back once, and then does not; on his she takes the lamp, and the others line up behind it. At the flag her arms are
 * out and everybody is behind her; or she lights each face in turn, the player's last. From then on she waits at the [front] rim of ledges ([Tales]), or has the [lamp] on her coat. See [Story].
 */
internal class InFront(t: Tales, toys: Toys) : Story(t, toys, Figure.DOT, Figure.EVAN) {
    /** That she waits in front, and the lamp on her coat, while it is told; null when it is not: as they are worn then. */
    var front: Boolean? = null; private set
    var lamp: Boolean? = null; private set
    /** How much of the lamp's light is on each of them, 0..1, by climber id. */
    val lit = FloatArray(Tales.N); private var aim = -1

    /** The ledge they have their places on for the camp's scene; and the others in the order she comes to them, by climber id. */
    private var on: Anchor? = null; private val row = IntArray(Tales.N); private var many = 0
    override fun fresh() { on = null; many = 0; lit.fill(0f) }

    override val shown get() = 2.8f
    override fun dress() { front = if (!tells) null else made && taken != 2; lamp = if (!tells) null else made && taken == 2; aim = -1 }
    override fun move(dt: Float) { for (i in lit.indices) lit[i] = if (i == aim) kotlin.math.min(1f, lit[i] + dt / 0.15f) else kotlin.math.max(0f, lit[i] - dt / 0.3f) }
    override fun thing(n: Int) = if (n == 0) toys.snowball else toys.light
    override fun yarn(n: Int) = if (n == 0) toys.plum else toys.string
    override fun size(n: Int) = if (n == 0) BALL else LIGHT
    override fun high(n: Int) = if (n == 0) 0.0060f else 0.0085f
    override fun lies(n: Int) = 0f

    // ---- the camp

    override fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        // He behind her, as the player sees them: she is so small that all of him is seen that matters.
        if (at !== on) { on = at; val x0 = t.atX(CAMP_U, CAMP_V); val z0 = t.atZ(CAMP_U, CAMP_V); val ox = t.atX(0f, 0f); val oz = t.atZ(0f, 0f); val vx = t.eyeX - x0; val vz = t.eyeZ - z0; val l = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f)
            val nu = (vx * (t.atX(1f, 0f) - ox) + vz * (t.atZ(1f, 0f) - oz)) / l; val nv = (vx * (t.atX(0f, 1f) - ox) + vz * (t.atZ(0f, 1f) - oz)) / l; spots(all, at, CAMP_U, CAMP_U - nu * APART, CAMP_V, APART, CAMP_V - nv * APART, line = true) }
        val y = at.at.y; val x = t.atX(spots[0], spots[1]); val z = t.atZ(spots[0], spots[1]); val x2 = t.atX(spots[2], spots[3]); val z2 = t.atZ(spots[2], spots[3]); val k = c.id; val j = e.id
        // To the player's right.
        val vx = t.eyeX - x; val vz = t.eyeZ - z; val l = sqrt(vx * vx + vz * vz).coerceAtLeast(0.01f); val rx = vz / l; val rz = -vx / l; val his = way(clock); val hers = way(clock - 0.12f)
        val one = t.go(c, x + rx * hers * 0.45f, y, z + rz * hers * 0.45f, 0.11f, dt); val two = t.go(e, x2 + rx * his, y, z2 + rz * his, if (clock < 0f) 0.13f else 0.10f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, x, z, 1.4f)
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; t.play(k, Deed.Bar, dt); t.play(j, if (clock < GIVES_UP) Deed.Lend else Deed.Sink, dt); if (clock > GIVES_UP + 1.6f) over() }
        room(all, c, e, x, z, x2, z2, dt)
    }
    /** So far to the side he tries it, metres. */
    private fun way(s: Float) = if (s < LEFT) 0f else if (s < RIGHT) -SIDE else SIDE

    // ---- on the ledge that was chosen

    override fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) { if (taken == 2) lamp(all, at, c, e, dt) else alone(all, at, c, e, dt) }

    private fun alone(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val cx = t.atX(0f, RIM_V); val cz = t.atZ(0f, RIM_V); val one = t.go(c, cx, y, cz, 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); val k = c.id
        if (clock < 0f) { t.play(k, null, dt); if (behind(all, y, c, e, s, dt) && one) { clock = 0f; this.one.none(); this.two.none() } }
        else { clock += dt; if (clock >= ALONE) made = true; behind(all, y, c, e, s, dt); t.aimX[k] = t.atX(s * 0.03f, 0f); t.aimZ[k] = t.atZ(s * 0.03f, 0f); t.play(k, Deed.Brave, dt); if (clock > ALONE + 1.8f) over() }
    }
    /** All but her in a wide bow at the back of the ledge, in the order they stood; [e] is there. */
    private fun behind(all: List<Climber>, y: Float, c: Climber, e: Climber, s: Float, dt: Float): Boolean {
        if (clock < 0f) line(all, y, c, s); var there = false; val cx = t.atX(0f, RIM_V); val cz = t.atZ(0f, RIM_V)
        for (i in 0 until many) { val o = t.find(all, row[i]) ?: continue; if (!may(o, y)) continue; val q = i - (many - 1) / 2f; val u = s * q * BOW_U; val v = BOW_V + 0.0035f * q * q
            val here = t.go(o, t.atX(u, v), y, t.atZ(u, v), 0.13f, dt); if (here) t.toward(o, cx, cz, 1.2f); if (o === e) there = here
            val glad = if (part == Part.Ledge) ALONE else 0.8f; t.play(o.id, if (!here || clock < 0f) null else if (o === e && part == Part.Ledge && clock < ALONE) Deed.Lend else if ((o === e || part == Part.Top) && clock > glad + 0.13f * i) Deed.Hooray else null, dt, if (o === e && part == Part.Ledge && clock < ALONE) (if (i < many / 2) 2 else 3) else 0) }
        return there
    }

    private fun lamp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val k = c.id; val j = e.id
        if (clock < HANDED) {
            val cx = t.atX(-s * PAIR_U, PAIR_V); val cz = t.atZ(-s * PAIR_U, PAIR_V); val x = t.atX(s * PAIR_U, PAIR_V); val z = t.atZ(s * PAIR_U, PAIR_V)
            val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 1.2f); t.toward(e, cx, cz, 1.2f)
            if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) { clock = 0f; this.one.none(); this.two.none() } }
            else { clock += dt; t.play(k, Deed.Await, dt); t.play(j, Deed.Lend, dt, 1); if (clock >= HANDED) { made = true; line(all, y, c, s) } }
            room(all, c, e, cx, cz, x, z, dt); return
        }
        // She at the head of it, on the player's left, and the row goes across the ledge.
        clock += dt; val hx = t.atX(-s * 0.4f, LINE_V); val hz = t.atZ(-s * 0.4f, LINE_V)
        t.go(c, t.atX(-s * HEAD_U, LINE_V), y, t.atZ(-s * HEAD_U, LINE_V), 0.11f, dt); t.toward(c, hx, hz, 0.9f); t.play(k, Deed.Bear, dt)
        for (i in 0 until many) { val o = t.find(all, row[i]) ?: continue; if (!may(o, y)) continue; val u = -s * (HEAD_U - (i + 1) * LINE_U); val there = t.go(o, t.atX(u, LINE_V), y, t.atZ(u, LINE_V), 0.15f, dt); if (there) t.toward(o, hx, hz, 0.9f); t.play(o.id, if (there) Deed.File else null, dt, i + 1) }
        if (clock > HANDED + 4.6f) over()
    }
    private fun may(o: Climber, y: Float) = o.id < Tales.N && t.free(o) && !t.arrives(o.id) && abs(o.at.y - y) < 0.02f && o.state == ClimberState.Wait
    /** Who is on this ledge besides [c], from her end of it on: into [row]. */
    private fun line(all: List<Climber>, y: Float, c: Climber, s: Float) {
        many = 0; val ax = (t.atX(1f, 0f) - t.atX(0f, 0f)) * s; val az = (t.atZ(1f, 0f) - t.atZ(0f, 0f)) * s
        fun u(o: Climber) = (o.at.x + t.offX[o.id] - c.at.x) * ax + (o.at.z + t.offZ[o.id] - c.at.z) * az
        for (i in all.indices) { val o = all[i]; if (o === c || many >= MOST || !may(o, y)) continue; var n = many++; while (n > 0 && u(t.find(all, row[n - 1])!!) > u(o)) { row[n] = row[n - 1]; n-- }; row[n] = o.id }
    }

    // ---- and at the flag

    override fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val k = c.id; val j = e.id; val his = taken == 2
        if (!his) { val one = t.go(c, t.atX(0f, RIM_V), y, t.atZ(0f, RIM_V), 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); val two = behind(all, y, c, e, s, dt)
            if (clock < 0f) { t.play(k, null, dt); if (one && two) clock = 0f } else { clock += dt; t.play(k, Deed.Wide, dt); if (clock > TOP_LONG) over() }; return }
        val cx = t.atX(-s * PAIR_U, SHOW_V); val cz = t.atZ(-s * PAIR_U, SHOW_V); val x = t.atX(s * 0.024f, 0.010f); val z = t.atZ(s * 0.024f, 0.010f)
        if (clock < 0f) { val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, cx, cz, 1.2f); t.play(k, null, dt); t.play(j, null, dt); if (one && two) { clock = 0f; line(all, y, c, s) }
            t.clear(all, cx, cz, NEXT, dt); t.clear(all, x, z, NEXT, dt) }
        else { clock += dt; val i = (clock / EACH).toInt(); val whom = if (i < many) t.find(all, row[i]) else null
            // One after the other, and then whoever holds the ropes.
            if (whom != null) { t.toward(c, whom.at.x + t.offX[whom.id], whom.at.z + t.offZ[whom.id], 0.5f); aim = whom.id } else t.toward(c, t.eyeX, t.eyeZ, 1f); t.play(k, Deed.Shine, dt, if (whom != null) 0 else 1)
            for (n in 0 until many) { val o = t.find(all, row[n]) ?: continue; if (!may(o, y)) continue; t.toward(o, cx, cz, 1.0f); t.play(o.id, if (n == i) Deed.Dazzle else if (n < i) Deed.Clear else null, dt) }
            if (clock > many * EACH + 2.0f) over() }
    }

    companion object {
        /** The camp, seconds: he tries it on the left, on the right, and no more. */
        private const val LEFT = 0.9f; private const val RIGHT = 2.1f; private const val GIVES_UP = 3.4f
        /** Dot's ledge: she has looked back, and does not any more. Evan's: she has the lamp. The flag: how long; and for each face. */
        const val ALONE = 3.2f; const val HANDED = 1.5f; private const val TOP_LONG = 4.4f; private const val EACH = 0.75f
        /** Metres for a millimetre of the snowball, which has a radius of one, and of the lamp. */
        private const val BALL = 0.0066f; private const val LIGHT = 0.0017f
        /** On a ledge, metres: she at the rim, the others in a bow behind her, the two beside each other; the row, its head and from one to the next; where she shows the light. */
        private const val RIM_V = 0.038f; private const val BOW_U = 0.026f; private const val BOW_V = -0.014f; private const val PAIR_U = 0.0140f * Figure.MAN; private const val PAIR_V = 0.022f
        private const val LINE_V = 0.020f; private const val HEAD_U = 0.056f; private const val LINE_U = 0.0225f; private const val SHOW_V = 0.030f
        /** Nobody stands so near to the two. */ private const val NEXT = 0.026f; private const val MOST = 5
        /** In the camp: she; he from her; and so far to the side. */
        private const val CAMP_U = 0.014f; private const val CAMP_V = 0.034f; private const val APART = 0.022f * Figure.MAN; private const val SIDE = 0.021f
    }
}
