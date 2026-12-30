package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber

/**
 * The Page (design/small-stories.md, B 1): Ada wants to finish what she is writing, Fitz wants her to drink her tea while it is hot. In the camp he holds the tin out to her and she does not look up.
 * She throws her pencil, he the tin. On her ledge she writes, counts heads and writes on, and he drinks the tea himself; on his he sets the tin down on the open book, and they sit down with it.
 * From then on she has the [pencil] in her hood, or her diary has a [ring] on its cover. See [Story].
 */
internal class ThePage(t: Tales, toys: Toys) : Story(t, toys, Figure.ADA, Figure.FITZ) {
    /** The pencil in her hood and the ring on her diary while it is told, null when it is not: as they are worn then. */
    var pencil: Boolean? = null; private set
    var ring: Boolean? = null; private set

    /** The ledge they have their places on for the camp's scene. */
    private var on: Anchor? = null
    override fun fresh() { on = null }

    override val shown get() = 2.6f
    override fun dress() { pencil = if (!tells) null else made && taken != 2; ring = if (!tells) null else made && taken == 2 }
    override fun thing(n: Int) = if (n == 0) toys.pencil else toys.tin
    override fun yarn(n: Int) = if (n == 0) toys.thread else toys.string
    override fun size(n: Int) = if (n == 0) PENCIL else TIN
    override fun high(n: Int) = if (n == 0) 0.0060f else 0.0005f
    /** The pencil lies with its end away from the player and a little up; the tin has landed on its foot, and nothing is spilled. */
    override fun lies(n: Int) = if (n == 0) -0.80f else 0f

    // ---- the camp

    override fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        if (at !== on) { on = at; val s = side(); spots(all, at, -s * CAMP_U, s * (APART - CAMP_U), CAMP_V, APART) }
        val y = at.at.y; val x = t.atX(spots[0], spots[1]); val z = t.atZ(spots[0], spots[1]); val x2 = t.atX(spots[2], spots[3]); val z2 = t.atZ(spots[2], spots[3]); val k = c.id; val j = e.id
        val one = t.go(c, x, y, z, 0.11f, dt); val two = t.go(e, x2, y, z2, 0.13f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, x, z, 1.0f)
        if (clock < 0f) { t.play(k, if (one) Deed.Write else null, dt, 1); t.play(j, null, dt); if (one && two) { clock = 0f; t.since[k] = 0f } }
        else { clock += dt; t.play(k, Deed.Write, dt, 1); t.play(j, if (clock < GIVES_UP) Deed.Proffer else Deed.Shrug, dt, 1); if (clock > GIVES_UP + 1.5f) over() }
        room(all, c, e, x, z, x2, z2, dt)
    }

    // ---- on the ledge that was chosen

    override fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        // She on the player's left, so that the hand she writes with is on her free side.
        val s = side(); val y = at.at.y; val w = if (taken == 2) NEAR_U else PAIR_U; val cx = t.atX(-s * w, PAIR_V); val cz = t.atZ(-s * w, PAIR_V); val x = t.atX(s * w, PAIR_V); val z = t.atZ(s * w, PAIR_V)
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 2.4f); t.toward(e, cx, cz, 1.2f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) { clock = 0f; this.one.none(); this.two.none() } }
        else { clock += dt; val u = clock
            if (taken != 2) { if (u >= WRITTEN) made = true
                t.play(k, if (u < COUNTS) Deed.Write else if (u < COUNTED) Deed.Tally else if (u < WRITTEN - TUCKS) Deed.Write else if (u < WRITTEN + 0.5f) Deed.Tuck else Deed.Hooray, dt)
                t.play(j, if (u < COUNTS) Deed.Proffer else Deed.Sip, dt) }
            else { if (u >= SITS) made = true
                t.play(k, if (u < SETS + LANDS) Deed.Write else if (u < SITS) Deed.Halt else Deed.Sup, dt, 0); t.play(j, if (u < SETS) Deed.Proffer else if (u < SITS) Deed.Settle else Deed.Sup, dt, if (u < SITS) 0 else 1) }
            if (u > (if (taken != 2) WRITTEN + 1.8f else SITS + 3.6f)) over() }
        room(all, c, e, cx, cz, x, z, dt)
    }

    // ---- and at the flag

    override fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val cx = t.atX(-s * PAIR_U, PAIR_V); val cz = t.atZ(-s * PAIR_U, PAIR_V); val x = t.atX(s * PAIR_U, PAIR_V); val z = t.atZ(s * PAIR_U, PAIR_V); val his = taken == 2
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, t.eyeX, t.eyeZ, 1f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; t.play(k, Deed.Leaf, dt, if (his) 1 else 0); t.play(j, if (his) Deed.Cheers else Deed.Drained, dt); if (clock > TOP_LONG) over() }
        room(all, c, e, cx, cz, x, z, dt)
    }

    companion object {
        /** The camp, seconds: he has held it out for long enough. */
        private const val GIVES_UP = 3.6f
        /** Ada's ledge: she looks up to count; has them all; and the pencil is in the hood, so long after she has begun to put it there. */
        private const val COUNTS = 1.5f; private const val COUNTED = 3.3f; const val WRITTEN = 5.2f; const val TUCKS = 0.45f
        /** Fitz's ledge: he reaches over; the tin is on the book, so long after; they sit down. The flag: how long. */
        private const val SETS = 1.0f; const val LANDS = 0.60f; const val SITS = 4.0f; private const val TOP_LONG = 4.4f
        /** Metres for a millimetre of the pencil and of the tin. */
        private const val PENCIL = 0.0016f; private const val TIN = 0.0024f
        /** On a ledge, metres: the two beside each other, and near enough for him to reach her book. In the camp: she; and he from her. */
        private const val PAIR_U = 0.0140f * Figure.MAN; private const val NEAR_U = 0.0120f * Figure.MAN; private const val PAIR_V = 0.022f
        private const val CAMP_U = 0.006f; private const val CAMP_V = 0.016f; private const val APART = 0.028f * Figure.MAN
    }
}
