package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.Anchor
import com.jamesashley.expedition.sim.Climber
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The Strap (design/small-stories.md, B 2): Bram's pack is coming apart. He wants to mend it and go on carrying everything, Dot wants to carry some of it. In the camp a strap goes and a bedroll falls
 * out; he stuffs it back, and she has seen it. He throws his needle, she an empty sack. On his ledge he sews, lifts and sways; on hers he offers her a spoon, and she waits for the bedroll. From then on
 * he wears the [strapped] strap or she the [rolled] bedroll. See [Story].
 */
internal class Strap(t: Tales, toys: Toys) : Story(t, toys, Figure.BRAM, Figure.DOT) {
    /** Bram's strap and Dot's bedroll while it is told, null when it is not: as they are worn then. */
    var strapped: Boolean? = null; private set
    var rolled: Boolean? = null; private set
    /** The bedroll on the ground: seconds since it fell, below 0 it has not; where from and to, metres. */
    private var fell = -1f; private var fx = 0f; private var fy = 0f; private var fz = 0f; private var gx = 0f; private var gy = 0f; private var gz = 0f; private val bed = FloatArray(12)

    override val shown get() = STUFFS + 2.4f
    override fun dress() { strapped = if (!tells) null else made && taken != 2; rolled = if (!tells) null else made && taken == 2; if (part != Part.Camp || !plays && clock < 0f) fell = -1f }
    override fun fresh() { fell = -1f }
    override fun thing(n: Int) = if (n == 0) toys.darn else toys.sack
    override fun yarn(n: Int) = if (n == 0) toys.thread else toys.string
    override fun size(n: Int) = if (n == 0) NEEDLE else SACK
    override fun high(n: Int) = if (n == 0) 0.0065f else 0.0045f
    /** Both lie with their tops away from the player and a little up. */
    override fun lies(n: Int) = if (n == 0) -0.75f else -0.85f

    // ---- the camp

    override fun camp(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val y = at.at.y; val x = t.atX(CAMP_U, CAMP_V); val z = t.atZ(CAMP_U, CAMP_V); val x2 = t.atX(CAMP_U + APART, CAMP_V); val z2 = t.atZ(CAMP_U + APART, CAMP_V); val k = c.id; val j = e.id
        val one = t.go(c, x, y, z, 0.11f, dt); val two = t.go(e, x2, y, z2, 0.13f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, x, z, 0.9f); fell = -1f
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; val s = clock
            if (s >= FALLS && s < STUFFS + Plays.TAKES) { if (s - dt < FALLS) { val px = t.eyeX - x; val pz = t.eyeZ - z; val l = sqrt(px * px + pz * pz).coerceAtLeast(0.01f); fx = x - px / l * 0.008f; fy = y + 0.024f; fz = z - pz / l * 0.008f; gx = x + px / l * REACH; gy = y; gz = z + pz / l * REACH }; fell = s - FALLS }
            t.play(k, if (s < SEES) Deed.Snap else if (s < STUFFS) Deed.Gape else if (s < STUFFS + 2.4f) Deed.Stuff else Deed.Shrug, dt)
            t.play(j, if (s < FALLS + 0.5f) null else if (s < STUFFS + 0.5f) Deed.Gape else if (s < STUFFS + 2.4f) Deed.Peek else Deed.Want, dt)
            if (s > STUFFS + 4.2f) over() }
        room(all, c, e, x, z, x2, z2, dt)
    }

    // ---- on the ledge that was chosen

    override fun ledge(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        // He on the player's left, whichever way the ledge looks, and room on his other side for the pack.
        val s = side(); val y = at.at.y; val cx = t.atX(-s * PAIR_U, PAIR_V); val cz = t.atZ(-s * PAIR_U, PAIR_V); val x = t.atX(s * PAIR_U, PAIR_V); val z = t.atZ(s * PAIR_U, PAIR_V)
        val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.11f, dt); t.toward(c, x, z, 2.4f); t.toward(e, cx, cz, 1.2f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) { clock = 0f; this.one.none(); this.two.none() } }
        else { clock += dt; val u = clock
            if (taken != 2) { if (u >= MENDED) made = true
                t.play(k, if (u < MENDED) Deed.Sew else Deed.Hoist, dt); t.play(j, if (u < MENDED + 1.05f) Deed.Await else if (u < MENDED + 2.75f) Deed.Gape else Deed.Hooray, dt) }
            else { if (u >= HANDED) made = true
                t.play(k, if (u < HANDED) Deed.Give else Deed.Idle, dt, if (u < KEEPS) 0 else 1); if (u >= KEEPS && u - dt < KEEPS) t.since[k] = 0f
                t.play(j, if (u < TINY) Deed.Await else if (u < HANDED) Deed.Want else Deed.Hooray, dt, if (u < HANDED) 1 else 0) }
            if (u > (if (taken != 2) MENDED + 4.4f else HANDED + 2.2f)) over() }
        room(all, c, e, cx, cz, x, z, dt)
    }

    // ---- and at the flag

    override fun top(all: List<Climber>, at: Anchor, c: Climber, e: Climber, dt: Float) {
        val s = side(); val y = at.at.y; val hers = taken == 2
        // His way: in front of everybody, and she behind him has to jump to see anything. Hers: side by side.
        val cu = if (hers) -s * PAIR_U else 0f; val cv = if (hers) PAIR_V else FRONT_V; val u2 = if (hers) s * PAIR_U else 0f; val v2 = if (hers) PAIR_V else BEHIND_V
        val cx = t.atX(cu, cv); val cz = t.atZ(cu, cv); val x = t.atX(u2, v2); val z = t.atZ(u2, v2); val one = t.go(c, cx, y, cz, 0.11f, dt); val two = t.go(e, x, y, z, 0.13f, dt); t.toward(c, t.eyeX, t.eyeZ, 1f); t.toward(e, t.eyeX, t.eyeZ, 1f); val k = c.id; val j = e.id
        if (clock < 0f) { t.play(k, null, dt); t.play(j, null, dt); if (one && two) clock = 0f }
        else { clock += dt; val u = clock
            if (hers) { t.play(k, Deed.Idle, dt); t.play(j, Deed.Perch, dt); rolled = false } else { t.play(k, Deed.Rest, dt); t.play(j, if (u < 0.6f) Deed.Gape else Deed.Hop, dt) }
            if (u > TOP_LONG) over() }
        room(all, c, e, cx, cz, x, z, dt)
    }

    // ---- the bedroll on the ground

    override val visible get() = super.visible || fell >= 0f
    override fun strand(lead: Figure?, mate: Figure?, fade: Float) {
        super.strand(lead, mate, fade); if (fell < 0f) return; val u = min(1f, fell / DROPS); val q = fell - DROPS; val hop = if (q in 0f..0.3f) 0.005f * sin(q / 0.3f * PI) else 0f; val big = BED * fade
        mat.one(bed, 0); bed[3] = fx + (gx - fx) * u; bed[7] = fy + (gy + 4.2f * BED - fy) * u * u + 0.020f * 4f * u * (1f - u) + hop; bed[11] = fz + (gz - fz) * u
        mat.turnY(bed, 0, kotlin.math.atan2(t.eyeX - bed[3], t.eyeZ - bed[11]) + 0.18f); mat.turnX(bed, 0, 7f * u); mat.scale(bed, 0, big, big, big)
    }
    override fun write(to: Batch, r: Float, g: Float, bl: Float) { super.write(to, r, g, bl); if (fell >= 0f) to.add(toys.bedroll, bed, 0, r, g, bl) }

    companion object {
        /** The camp, seconds: the bedroll is out; he sees it; he picks it up; and how long it falls. */
        private const val FALLS = 0.30f; private const val SEES = 1.2f; private const val STUFFS = 2.3f; private const val DROPS = 0.5f
        /** Bram's ledge: it is sewn. Dot's: she has the spoon; he takes the bedroll out; she has that. The flag: how long. */
        const val MENDED = 3.8f; private const val TINY = 1.0f; private const val KEEPS = 2.4f; const val HANDED = 4.0f; private const val TOP_LONG = 4.6f
        /** Metres for a millimetre of the needle, the sack and the bedroll; the bedroll lies so far before him. */
        private const val NEEDLE = 0.0017f; private const val SACK = 0.00135f; private const val BED = 0.001f * Figure.MAN; private const val REACH = 0.0135f * Figure.MAN
        /** On a ledge, metres: the two beside each other; he in front and she behind him. In the camp: he; and she from him. */
        private const val PAIR_U = 0.0140f * Figure.MAN; private const val PAIR_V = 0.022f; private const val FRONT_V = 0.032f; private const val BEHIND_V = 0.002f
        private const val CAMP_U = -0.012f; private const val CAMP_V = 0.016f; private const val APART = 0.035f * Figure.MAN
    }
}
