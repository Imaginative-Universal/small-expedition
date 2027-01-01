package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import kotlin.math.abs

/**
 * The Knot (design/small-stories.md, B 5): Evan wants everybody to know his knot, Ada wants to go on while there is light. In the camp he pulls at one short rope twice, and she points at the sky. He
 * throws such a rope, she the map. On his ledge all six tie; Bram's comes apart, and Evan ties it with him. On hers there is no time to test it: he pushes his goggles up and looks down. At the flag six
 * ropes with six knots are held up; or he looks over the edge and stays standing. From then on each of them has a small gray [knot] on the coat, or he crosses with his goggles up ([high]). See [Story].
 */
internal class TheKnot(t: Tales, toys: Toys) : Story(t, toys, Figure.EVAN, Figure.ADA) {
    /** The knot on every coat, and that Evan crosses with open eyes, while it is told; null when it is not: as they are worn then. */
    var knot: Boolean? = null; private set
    var high: Boolean? = null; private set
    /** He has his goggles before his eyes now, rope or not: on the way to her ledge, until he pushes them up. */
    var shut = false; private set

    /** The ledge they have their places on for the camp's scene; and the others, from the lead's end of a ledge on, by climber id. */
    private var on: Anchor? = null; private val row = IntArray(Tales.N); private var many = 0
    override fun fresh() { on = null; many = 0 }

    override val shown get() = 2.6f
    override fun dress() { knot = if (!tells) null else made && taken != 2; high = if (!tells) null else made && taken == 2; shut = tells && taken == 2 && !made }
    override fun thing(n: Int) = if (n == 0) toys.short else toys.map
    override fun yarn(n: Int) = if (n == 0) toys.pine else toys.red
    override fun size(n: Int) = if (n == 0) SHORT else MAP
    override fun high(n: Int) = if (n == 0) 0.0105f else 0.0085f
    override fun lies(n: Int) = 0f

    // ---- the camp

    override fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        if (at !== on) { on = at; val s = side(); spots(all, at, -s * CAMP_U, s * (APART - CAMP_U), CAMP_V, APART) }
        val y = at.at.y; val x = t.atX(spots[0], spots[1]); val z = t.atZ(spots[0], spots[1]); val x2 = t.atX(spots[2], spots[3]); val z2 = t.atZ(spots[2], spots[3]); val k = c.id; val j = e.id
        val one = t.go(c, x, y, z, 0.11f, dt); val two = t.go(e, x2, y, z2, 0.13f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, x, z, 1.6f)
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; t.play(k, Deed.Test, dt); t.play(j, if (clock < FIRST) null else Deed.Hurry, dt); if (clock > CAMP_LONG) over() }
        room(all, c, e, x, z, x2, z2, dt)
    }

    // ---- on the ledge that was chosen

    override fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) { if (taken == 2) look(all, at, c, e, dt) else lesson(all, at, c, dt) }

    /** Evan and Bram before the others, and each has a rope. */
    private fun lesson(all: List<Climber>, at: Anchor, c: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val b = t.find(all, Figure.BRAM)?.takeIf { may(it, y) }; if (clock < 0f) line(all, y, c, b, s)
        val x = t.atX(-s * PAIR_U, PAIR_V); val z = t.atZ(-s * PAIR_U, PAIR_V); val x2 = t.atX(s * PAIR_U, PAIR_V); val z2 = t.atZ(s * PAIR_U, PAIR_V)
        val one = t.go(c, x, y, z, 0.11f, dt); t.toward(c, x2, z2, 1.5f); val two = b == null || t.go(b, x2, y, z2, 0.11f, dt); if (b != null) t.toward(b, x, z, 1.9f); val back = behind(all, y, s, dt)
        if (clock < 0f) { t.play(c.id, null, dt); if (b != null) t.play(b.id, null, dt); if (one && two && back) { clock = 0f; this.one.none(); this.two.none() } }
        else { clock += dt; if (clock >= HOLDS) made = true; t.play(c.id, Deed.Teach, dt); if (b != null) t.play(b.id, Deed.Undone, dt); if (clock > LESSON_LONG) over() }
    }
    /** The others in a bow at the back of the ledge, in the order they stood. True once they are there. */
    private fun behind(all: List<Climber>, y: Float, s: Float, dt: Float): Boolean {
        var there = true; val lesson = part == Part.Ledge && taken != 2
        for (i in 0 until many) { val o = t.find(all, row[i]) ?: continue; if (!may(o, y)) continue; val q = i - (many - 1) / 2f; val u = s * (if (many == 4) (if (abs(q) < 1f) q * 2f * GAP_U else q / 1.5f * END_U) else q * BOW_U); val v = BOW_V + 0.0035f * q * q
            val here = t.go(o, t.atX(u, v), y, t.atZ(u, v), 0.13f, dt); if (here) t.toward(o, t.atX(0f, RIM_V), t.atZ(0f, RIM_V), 1.6f) else there = false
            val d = if (!here || clock < 0f) null else if (lesson) Deed.Tie else if (part == Part.Top && taken != 2) Deed.Knots else if (clock > GLAD + 0.13f * i) Deed.Hooray else null
            t.play(o.id, d, dt, i) }
        return there
    }

    /** He at the rim, she beside him with the map, and the others keep back. */
    private fun look(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; if (clock < 0f) line(all, y, c, e, s)
        val x = t.atX(-s * LOOK_U, LOOK_V); val z = t.atZ(-s * LOOK_U, LOOK_V); val x2 = t.atX(s * LOOK_U, PAIR_V); val z2 = t.atZ(s * LOOK_U, PAIR_V)
        val one = t.go(c, x, y, z, 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); val two = t.go(e, x2, y, z2, 0.11f, dt); t.toward(e, x, z, 1.9f); behind(all, y, s, dt)
        if (clock < 0f) { t.play(c.id, null, dt); t.play(e.id, null, dt); if (one && two) { clock = 0f; this.one.none(); this.two.none() } }
        else { clock += dt; if (clock >= LIFTS) made = true; t.play(c.id, Deed.Raise, dt); t.play(e.id, Deed.Onward, dt); if (clock > LOOK_LONG) over() }
    }

    private fun may(o: Climber, y: Float) = o.id < Tales.N && t.free(o) && !t.arrives(o.id) && abs(o.at.y - y) < 0.02f && o.state == ClimberState.Wait
    /** Who is on this ledge besides [c] and [e], from the lead's end of it on: into [row]. */
    private fun line(all: List<Climber>, y: Float, c: Climber, e: Climber?, s: Float) {
        many = 0; val ax = (t.atX(1f, 0f) - t.atX(0f, 0f)) * s; val az = (t.atZ(1f, 0f) - t.atZ(0f, 0f)) * s
        fun u(o: Climber) = (o.at.x + t.offX[o.id]) * ax + (o.at.z + t.offZ[o.id]) * az
        for (i in all.indices) { val o = all[i]; if (o === c || o === e || many >= MOST || !may(o, y)) continue; var n = many++; while (n > 0 && u(t.find(all, row[n - 1])!!) > u(o)) { row[n] = row[n - 1]; n-- }; row[n] = o.id }
    }

    // ---- and at the flag

    override fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y
        if (taken == 2) { if (clock < 0f) line(all, y, c, null, s); val one = t.go(c, t.atX(0f, RIM_V), y, t.atZ(0f, RIM_V), 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); val back = behind(all, y, s, dt)
            if (clock < 0f) { t.play(c.id, null, dt); if (one && back) clock = 0f } else { clock += dt; t.play(c.id, Deed.Stand, dt); if (clock > STAND_LONG) over() }; return }
        val b = t.find(all, Figure.BRAM)?.takeIf { may(it, y) }; if (clock < 0f) line(all, y, c, b, s)
        val one = t.go(c, t.atX(-s * PAIR_U, PAIR_V), y, t.atZ(-s * PAIR_U, PAIR_V), 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); val two = b == null || t.go(b, t.atX(s * PAIR_U, PAIR_V), y, t.atZ(s * PAIR_U, PAIR_V), 0.11f, dt); if (b != null) t.toward(b, t.eyeX, t.eyeZ, 1f); val back = behind(all, y, s, dt)
        if (clock < 0f) { t.play(c.id, null, dt); if (b != null) t.play(b.id, null, dt); if (one && two && back) clock = 0f }
        else { clock += dt; t.play(c.id, Deed.Knots, dt, 4); if (b != null) t.play(b.id, Deed.Knots, dt, 5); if (clock > TOP_LONG) over() }
    }

    companion object {
        /** The camp, seconds: he has pulled once, and she points; and how long. */
        private const val FIRST = 1.1f; private const val CAMP_LONG = 4.3f
        /** Evan's ledge: the knots are pulled tight, and Bram's comes apart; Evan helps him; that one holds. */
        const val TIGHT = 1.9f; const val HELPS = 3.2f; const val HOLDS = 5.2f; private const val LESSON_LONG = 7.0f
        /** Ada's: no time for the rope; the goggles go up; and he looks. The flag: they breathe again, and how long each takes. */
        const val LATE = 1.15f; const val LIFTS = 2.0f; const val LOOKS = 2.6f; const val ENOUGH = 4.4f; private const val LOOK_LONG = 6.0f; private const val GLAD = 2.9f; private const val STAND_LONG = 5.2f; private const val TOP_LONG = 4.6f
        /** Metres for a millimetre of the short rope, and of the map. */
        private const val SHORT = 0.0014f; private const val MAP = 0.0012f
        /** On a ledge, metres: two beside each other; the bow behind them, of five, and of four, where the middle two look out between the pair; he at the rim with her beside him; and alone. */
        private const val PAIR_U = 0.0155f * Figure.MAN; private const val PAIR_V = 0.022f; private const val BOW_U = 0.026f; private const val GAP_U = 0.0105f; private const val END_U = 0.042f; private const val BOW_V = -0.016f; private const val LOOK_U = 0.0160f * Figure.MAN; private const val LOOK_V = 0.032f; private const val RIM_V = 0.036f
        private const val MOST = 5
        private const val CAMP_U = 0.006f; private const val CAMP_V = 0.016f; private const val APART = 0.030f * Figure.MAN
    }
}
