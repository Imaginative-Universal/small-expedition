package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Two Left (design/small-stories.md, B 3): Evan has lost his right mitten. Cora wants to knit one, he wants to take his spare, which is a left one. In the camp she goes round him to see the hand;
 * she throws her wool, he his mitten; at the flag the thumb goes up. What he has on his hand from then on is [hand]. See [Story].
 */
internal class TwoLeft(t: Tales, toys: Toys) : Story(t, toys, Figure.CORA, Figure.EVAN) {
    /** Evan's right hand while it is told, null when it is not; and how it is held, for [Figure.handBig] and [Figure.handRoll]. */
    var hand: Hand? = null; private set
    var big = 1f; private set
    var roll = 0f; private set
    override val shown get() = SHOWN
    override fun dress() { big = 1f; roll = 0f; hand = if (!tells) null else if (!made) Hand.Bare else if (taken == 2) Hand.Left else Hand.Knitted }
    override fun thing(n: Int) = if (n == 0) toys.woolBall else toys.spare
    override fun yarn(n: Int) = if (n == 0) toys.yarn else toys.string
    override fun size(n: Int) = if (n == 0) WOOL else SPARE
    override fun high(n: Int) = if (n == 0) WOOL * 0.95f else 0.004f
    /** The mitten lies on its back, its fingers up to the player. */
    override fun lies(n: Int) = if (n == 0) 0f else -0.95f

    // ---- the camp

    override fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val y = at.at.y; val x = t.atX(CAMP_U, CAMP_V); val z = t.atZ(CAMP_U, CAMP_V); var px = t.eyeX - x; var pz = t.eyeZ - z; val l = sqrt(px * px + pz * pz).coerceAtLeast(0.01f); px /= l; pz /= l
        // From his one side behind his back to the other: what he hides from her is then turned to the player.
        val q = soft((clock - ROUND) / (SEEN - ROUND)); val a = -1.25f - q * 3.78f; val gx = x + ROUND_R * (cos(a) * px - sin(a) * pz); val gz = z + ROUND_R * (cos(a) * pz + sin(a) * px)
        val one = t.go(e, x, y, z, 0.11f, dt); val two = t.go(c, gx, y, gz, 0.17f, dt); val k = c.id; val j = e.id
        if (clock < 0f) { if (one) { t.toward(e, gx, gz, 1.4f); t.play(j, Deed.Hide, dt) } else t.play(j, null, dt); if (two) { t.toward(c, x, z, 0.6f); t.play(k, Deed.Peek, dt) } else t.play(k, null, dt); if (one && two) clock = 0f }
        else { clock += dt; val s = clock
            if (s < ROUND) { t.toward(c, x, z, 0.6f); t.play(k, Deed.Peek, dt) } else if (s < SEEN) t.play(k, null, dt) else { t.toward(c, x, z, 0.9f); t.play(k, if (s < SEEN + 1.5f) Deed.Gape else Deed.Await, dt) }
            t.toward(e, gx, gz, if (s < ROUND) 1.4f else if (s < SEEN) 0f else 1.6f); t.play(j, if (s < SEEN) Deed.Hide else if (s < SEEN + 1.3f) Deed.Look else Deed.Shrug, dt)
            if (s > SEEN + 2.8f) over() }
        t.clear(all, x, z, 0.050f, dt)
    }

    // ---- on the ledge that was chosen

    override fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        // He on the player's right, so that his right hand is between the two.
        val s = side(); val y = at.at.y; val cx = t.atX(-s * PAIR_U, PAIR_V); val cz = t.atZ(-s * PAIR_U, PAIR_V); val x = t.atX(s * PAIR_U, PAIR_V); val z = t.atZ(s * PAIR_U, PAIR_V)
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 1.1f); t.toward(e, cx, cz, 1.1f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) { clock = 0f; this.one.none(); this.two.none() } }
        else { clock += dt; val u = clock
            if (taken != 2) { if (u >= KNITTED) made = true
                t.play(k, if (u < FITS) Deed.Fit else if (u < KNITTED) Deed.Stitch else Deed.Hooray, dt, 0); t.play(j, if (u < FITS) Deed.Fit else if (u < KNITTED) Deed.Await else Deed.Look, dt, 1); if (u >= KNITTED) big = 1f + 0.45f * hump(u - KNITTED - 0.2f, 0.05f, 0.25f) }
            else { if (u >= PUTS) made = true
                t.play(k, if (u < PUTS + 0.2f) Deed.Await else Deed.Gape, dt, 0); t.play(j, if (u < PUTS) Deed.Don else if (u < PUTS + 1.6f) Deed.Look else Deed.Shrug, dt, 0); if (u >= PUTS) big = 1f + 0.45f * hump(u - PUTS - 0.2f, 0.05f, 0.25f) }
            if (u > (if (taken != 2) KNITTED + 1.7f else PUTS + 2.8f)) over() }
        room(all, c, e, cx, cz, x, z, dt)
    }

    // ---- and at the flag

    override fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val cx = t.atX(-s * TOP_U, PAIR_V); val cz = t.atZ(-s * TOP_U, PAIR_V); val x = t.atX(s * TOP_U, PAIR_V); val z = t.atZ(s * TOP_U, PAIR_V); val left = taken == 2
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 1.2f); t.toward(e, t.eyeX, t.eyeZ, 1f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; val u = clock; big = 1f + 0.55f * soft(u / 0.3f) * soft((TOP_LONG - u) / 0.3f); t.play(j, Deed.Thumb, dt, if (left) 1 else 0)
            // Down it points. She looks at it, and turns it over.
            if (left) { roll = PI * soft((u - TURNS - 0.35f) / 0.6f) * soft((TOP_LONG - u) / 0.25f); t.play(k, if (u < 0.5f) Deed.Await else if (u < TURNS) Deed.Gape else if (u < TURNS + 1.3f) Deed.Turn else Deed.Laugh, dt) } else t.play(k, if (u < 0.4f) Deed.Await else Deed.Hooray, dt)
            if (u > TOP_LONG) { over(); roll = 0f; big = 1f } }
        room(all, c, e, cx, cz, x, z, dt)
    }

    companion object {
        /** The camp, seconds: she sets out round him; she has seen it; and it counts as told. */
        private const val ROUND = 1.2f; private const val SEEN = 3.2f; private const val SHOWN = SEEN + 1.3f
        /** Cora's ledge: the wool fits; it is knitted. Evan's: it is on. The flag: how long; she turns it. */
        private const val FITS = 2.0f; const val KNITTED = 4.4f; const val PUTS = 1.9f; private const val TOP_LONG = 3.9f; private const val TURNS = 1.3f
        /** Metres: the ball's radius; for a millimetre of the mitten. */
        private const val WOOL = 0.0075f; private const val SPARE = 0.00125f
        /** On a ledge, metres: the two of them together; with an arm between them. In the camp: he; and how far from him she goes round. */
        private const val PAIR_U = 0.0115f * Figure.MAN; private const val PAIR_V = 0.022f; private const val TOP_U = 0.0135f * Figure.MAN
        private const val CAMP_U = 0.014f; private const val CAMP_V = 0.020f; private const val ROUND_R = 0.0225f * Figure.MAN
    }
}
