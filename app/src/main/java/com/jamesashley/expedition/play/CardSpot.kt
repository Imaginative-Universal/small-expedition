package com.jamesashley.expedition.play

import com.jamesashley.expedition.sim.AnchorKind
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * A mountain as one eye sees it: how far away the nearest drawn rock, snow or cloud is in each direction. Made from the triangles
 * that are drawn ([pos], nine numbers each, in the mountain's frame, its foot at [foot], turned [yaw]), so it knows ledges, trimming and
 * cloud too. [posts], in the room's frame: where flags, climbers and tents stand up from the rock. [things], in the room's frame:
 * whatever else is drawn and must not be before a card ([CardSpot.strung]). Some milliseconds to make: never on the main thread every
 * frame. No SDK; any thread.
 */
internal class Sight(pos: FloatArray, foot: P3, yaw: Float, val eye: P3, posts: List<P3> = emptyList(), things: List<CardSpot.Ball> = emptyList()) {
    /** The way to the foot, level: radians, 0 is -z, positive to the left. */
    val ahead = atan2(-(foot.x - eye.x), -(foot.z - eye.z))
    private val rx = cos(ahead); private val rz = -sin(ahead); private val fx = -sin(ahead); private val fz = -cos(ahead)
    private val far = FloatArray(ACROSS * UP) { NONE }

    init {
        val c = cos(yaw); val s = sin(yaw); val u = FloatArray(3); val v = FloatArray(3); val w = FloatArray(3)
        var i = 0
        while (i + 8 < pos.size) {
            var gone = false
            for (k in 0..2) {
                val x = pos[i + k * 3]; val z = pos[i + k * 3 + 2]
                val dx = foot.x + c * x + s * z - eye.x; val dz = foot.z - s * x + c * z - eye.z
                w[k] = dx * fx + dz * fz; if (w[k] < 0.05f) gone = true
                u[k] = ((dx * rx + dz * rz) / w[k] + WIDE) / CELL; v[k] = ((foot.y + pos[i + k * 3 + 1] - eye.y) / w[k] + LOW) / CELL
            }
            if (!gone) fill(u, v, w)
            i += 9
        }
        for (p in posts) box(p, POST, 0f, TALL, u, v, w)
        for (b in things) box(b.at, b.r, -b.r, b.r, u, v, w)
    }

    /** A flat box that faces the eye, [half] to each side of [p] and from [low] to [high] of it, [half] nearer than [p]. */
    private fun box(p: P3, half: Float, low: Float, high: Float, u: FloatArray, v: FloatArray, w: FloatArray) {
        val dx = p.x - eye.x; val dz = p.z - eye.z; val n = dx * fx + dz * fz - half; if (n < 0.05f) return
        val a = dx * rx + dz * rz; val b = p.y - eye.y; w.fill(n)
        for (k in 0..1) {
            u[0] = ((a - half) / n + WIDE) / CELL; v[0] = ((b + low) / n + LOW) / CELL; u[1] = ((a + half) / n + WIDE) / CELL; v[1] = ((b + high) / n + LOW) / CELL
            u[2] = if (k == 0) u[1] else u[0]; v[2] = if (k == 0) v[0] else v[1]; fill(u, v, w)
        }
    }

    /**
     * One triangle, its rim half a cell wider than it is. A cell is told the nearest the triangle's plane comes within it (never
     * nearer than the nearest corner), so the answer errs to the near side, and by little also where a face runs far back.
     */
    private fun fill(u: FloatArray, v: FloatArray, w: FloatArray) {
        val i0 = max(0, (min(u[0], min(u[1], u[2])) - 0.5f).toInt()); val i1 = min(ACROSS - 1, (max(u[0], max(u[1], u[2])) + 0.5f).toInt())
        val j0 = max(0, (min(v[0], min(v[1], v[2])) - 0.5f).toInt()); val j1 = min(UP - 1, (max(v[0], max(v[1], v[2])) + 0.5f).toInt())
        val near = min(w[0], min(w[1], w[2])); val area = (u[1] - u[0]) * (v[2] - v[0]) - (u[2] - u[0]) * (v[1] - v[0]); val turn = if (area < 0f) -1f else 1f
        // One over the depth goes evenly across the picture: so much more for a cell to the side, and for a cell up.
        val q = 1f / w[0]; var across = 0f; var up = 0f
        if (abs(area) > 0.01f) { val b = 1f / w[1] - q; val c = 1f / w[2] - q; across = (b * (v[2] - v[0]) - c * (v[1] - v[0])) / area; up = (c * (u[1] - u[0]) - b * (u[2] - u[0])) / area }
        val flat = abs(area) <= 0.01f; val margin = 0.75f * (abs(across) + abs(up))
        for (j in j0..j1) for (i in i0..i1) {
            val o = j * ACROSS + i; if (far[o] <= near) continue
            var within = true
            for (k in 0..2) { val n = (k + 1) % 3; val ex = u[n] - u[k]; val ey = v[n] - v[k]
                if (turn * (ex * (j + 0.5f - v[k]) - ey * (i + 0.5f - u[k])) < -0.75f * hypot(ex, ey)) { within = false; break } }
            if (!within) continue
            val d = if (flat) near else { val z = q + across * (i + 0.5f - u[0]) + up * (j + 0.5f - v[0]) + margin; if (z * near < 1f && z > 0f) 1f / z else near }
            if (d < far[o]) far[o] = d
        }
    }

    /** How much further than the point [x], [y], [z] the first drawn thing in its direction is, metres: negative before it, [NONE] when there is nothing. */
    fun behind(x: Float, y: Float, z: Float): Float {
        val dx = x - eye.x; val dz = z - eye.z; val w = dx * fx + dz * fz; if (w < 0.05f) return NONE
        val i = (((dx * rx + dz * rz) / w + WIDE) / CELL).toInt(); val j = (((y - eye.y) / w + LOW) / CELL).toInt()
        if (i !in 0 until ACROSS || j !in 0 until UP) return NONE
        val d = far[j * ACROSS + i]; return if (d == NONE) NONE else d - w
    }

    companion object {
        const val NONE = 1e6f
        /** What stands on a ledge: so far to each side and toward the eye, and so high, metres (a flag's pole is 0.08). */
        private const val POST = 0.045f; private const val TALL = 0.10f
        /** The picture's half width, how far it goes down, and its cells: tangents of the angles from the level way ahead. */
        private const val WIDE = 2.2f; private const val LOW = 2.4f; private const val CELL = 0.025f
        private const val ACROSS = 176; private const val UP = 140
    }
}

/**
 * Where a card may stand beside a mountain: nearer to the eye than anything drawn behind it, not over what must be seen ([keep]), the
 * whole of it within [TURN] of what the player looks at, and as far beside the mountain's outline as that leaves room for; if there is
 * no such place beside it, below, in front of the foot. No SDK.
 */
internal object CardSpot {
    /** A ball that no card may cover. */
    class Ball(val at: P3, val r: Float)
    /** The card's middle; [turn]: from the point looked at to its furthest corner, radians; [over]: how much of it has rock behind it, 0..1; [covers]: balls of `keep` it hides. */
    class Spot(val at: P3, val turn: Float, val over: Float, val covers: Int, val cost: Float)

    /** The most a player should have to turn from the summit to the far corner of the card, radians. */
    const val TURN = 0.96f
    /** How much nearer than the rock a card stands, metres. */
    const val NEARER = 0.03f
    /** As [NEARER] and [RIM] for the result card's last resorts: a high table and a near, turned mountain leave no more room. */
    private const val TIGHT_NEARER = 0.015f; private const val TIGHT_RIM = 0.004f
    /** From the eye to a card's middle, level: a seated arm reaches all of it. And its middle under the eye. */
    private val AWAY = floatArrayOf(0.46f, 0.50f, 0.42f, 0.54f, 0.38f, 0.58f); private const val HIGH = -0.06f; private const val DEEP = 0.42f
    /** The heights [find] tries, against the eye, the likeliest first: what is found early spares looking at most of the rest. */
    private val HEIGHTS: FloatArray = generateSequence(-HIGH) { it - 0.04f }.takeWhile { it >= -DEEP - 0.001f }.toList().sortedBy { abs(it + 0.12f) }.toFloatArray()

    /** Where [find] has no place as usual (a high table and a near mountain): closer or further, and then over the usual heights. */
    private val FURTHER = floatArrayOf(0.36f, 0.62f, 0.66f, 0.70f)
    private val HIGHER = floatArrayOf(-0.02f, 0.02f, 0.06f, 0.10f, 0.14f, 0.18f)

    /** For a card [w] x [h] metres; [look]: what the player looks at; [side]: 1 rather to the left, -1 rather to the right. */
    fun find(sight: Sight, w: Float, h: Float, look: P3, keep: List<Ball>, side: Float, away: FloatArray = AWAY): Spot? =
        around(sight, w, h, look, keep, side, away, HEIGHTS) ?: around(sight, w, h, look, keep, side, FURTHER, HEIGHTS)
            ?: around(sight, w, h, look, keep, side, away, HIGHER) ?: around(sight, w, h, look, keep, side, FURTHER, HIGHER)

    private fun around(sight: Sight, w: Float, h: Float, look: P3, keep: List<Ball>, side: Float, away: FloatArray, heights: FloatArray): Spot? {
        val e = sight.eye; val mid = atan2(-(look.x - e.x), -(look.z - e.z)); var best: Spot? = null
        for (d in away) for (n in 0..2 * STEPS) {
            // From straight ahead outwards.
            val i = if (n % 2 == 0) n / 2 else -(n + 1) / 2
            val a = mid + i * STEP
            for (y in heights) {
                val cost0 = 0.6f * abs(-y - 0.12f) + 0.6f * abs(d - 0.46f) + if (i * side < 0f) 0.10f else 0f
                if (best == null || cost0 < best.cost) judge(sight, P3(e.x - sin(a) * d, e.y + y, e.z - cos(a) * d), w, h, look, keep, cost0, best?.cost ?: 1e9f)?.let { best = it }
            }
        }
        return best
    }

    // ---- the result card

    /**
     * What the result card of [level] stands beside, for [card]: the ledge [goal] of its last leg. On an expedition that ends at home, down at the tent, as high over
     * that as the last flag stands, so that the card is as high as on the others, but no higher than [OVER_HOME], for the eye that looks at them there must have all of it in view.
     */
    fun beside(level: Level, goal: P3, eye: P3): P3 {
        if (level.legs.last().flag) return goal; val key = level.legs.lastOrNull { it.flag }?.goal; val high = level.ledges.firstOrNull { it.key == key }?.at?.y ?: return goal
        val off = max(0.1f, hypot(goal.x - eye.x, goal.z - eye.z)); return P3(goal.x, max(goal.y, min(high, eye.y + off * tan(atan2(goal.y - eye.y, off) + OVER_HOME))), goal.z)
    }
    /** The most the card's middle is over a party at home, for the eye, radians: 25 degrees, and half the card above that keeps within 40. */
    private const val OVER_HOME = 0.44f

    /** The most from the summit to the far corner of the result card, radians (47 degrees). */
    const val CARD_TURN = 0.82f
    /** As far as the far corner goes while there is a clear place nearer to the summit, radians (40 degrees). */
    private const val EASY_TURN = 0.70f
    /**
     * The view assumed of the headset while the player looks at the party: 45 degrees to each side, 40 up and down, as tangents.
     * Not measured; well inside the lenses' field as it is published.
     */
    private const val VIEW_ACROSS = 1f; private const val VIEW_UP = 0.839f
    /** [CARD_TURN] again, but with no regard to the view. */
    private const val ANY_TURN = CARD_TURN + 0.001f
    /** And the most when there is no place within that, radians (66 degrees). */
    private const val LAST_TURN = 1.15f
    /** The highest a last resort goes over the eye, metres. */
    private const val ABOVE = 0.38f
    /**
     * As far round, level, from the line to the mountain's middle as the card's side edges should be, radians (27 degrees): a film
     * from a head that does not turn then has the whole card.
     */
    private const val CENTRE = 0.47f
    /**
     * From the eye to the result card's middle, level: one distance, so that the card is one size on every mountain. The others only
     * where something drawn is so near that there is no other place.
     */
    private val CARD_AWAY = floatArrayOf(0.46f, 0.43f, 0.40f)
    /**
     * At home beside the summit: the distances tried (a little further off it needs less room there), the step round from the
     * summit that is wanted and the most that still counts, radians (25 and 31 degrees), and how far over or under the summit's
     * own height its middle may be, metres.
     */
    private val AWAY_HOME = floatArrayOf(0.46f, 0.50f, 0.54f, 0.43f)
    private const val HOME = 0.44f; private const val HOME_MOST = 0.55f; private const val HOME_HEIGHT = 0.07f
    /** The last flag's cloth, as balls no card covers: so far to each side of the summit and over it, metres. */
    private const val CLOTH_OUT = 0.09f; private const val CLOTH_UP = 0.11f; private const val CLOTH_R = 0.025f
    private const val NOWHERE = 1e9f
    private val CARD_FARTHER = floatArrayOf(0.46f, 0.43f, 0.40f, 0.50f, 0.54f, 0.58f)
    /** Where none of those has a place within [CARD_TURN] (a near mountain, much turned, or on a high table): closer than them, or behind them. */
    private val CARD_BEYOND = floatArrayOf(0.38f, 0.62f, 0.36f, 0.66f, 0.70f)

    /**
     * The result card, upright and turned to the eye, with nothing that [sight] knows before it, and nobody of [keep] and not the
     * flag behind it. Its home is beside the [summit], at its height, on the side with more free room. Only where there is no such
     * place: the clear one nearest to the line from the eye to the mountain's middle, which is before the mountain and low, over
     * plain rock, under the party; [side] only breaks a tie. Its far corner within [CARD_TURN] of the
     * summit, past 40 degrees only if still wholly [inView], and none of it below [floor], the height of the mountain's foot, where
     * the table is. Where there is no such place: further off, higher, or turned further, rather than anything in front of the card.
     */
    fun card(sight: Sight, w: Float, h: Float, summit: P3, keep: List<Ball>, side: Float, floor: Float): Spot? {
        val e = sight.eye; val dx = summit.x - e.x; val dz = summit.z - e.z; val rise = (summit.y - e.y) / max(0.1f, hypot(dx, dz))
        // How far round, level, from the line to the mountain's middle the card's further side edge is, [i] steps from the summit.
        val summitward = atan2(-dx, -dz)
        fun off(i: Int, d: Float): Float { val r = summitward + i * STEP - sight.ahead; return abs(atan2(sin(r), cos(r))) + atan2(w / 2, d) }
        // The flag's cloth reaches further than the pole, to whichever side the wind turns it: not to be covered either.
        val across = max(0.1f, hypot(dx, dz)); val rx = -dz / across; val rz = dx / across
        val clear = keep + listOf(-CLOTH_OUT, CLOTH_OUT).map { Ball(summit + P3(rx * it, CLOTH_UP, rz * it), CLOTH_R) }
        // Its home (the art director's rule): beside the summit, on the side with more free room, its middle at about the summit's
        // height and a hand's width or so from the party. Everywhere else only where that would cover somebody, the find or the flag.
        var best: Spot? = null
        for (d in AWAY_HOME) {
            val home = { i: Int, y: Float, _: Float, over: Float ->
                val beside = abs(i * STEP); val height = abs(y - rise * d)
                if (beside > HOME_MOST || height > HOME_HEIGHT) NOWHERE
                else beside + 3f * max(0f, beside - HOME) + 1.5f * height / d + 0.5f * over + 0.1f * off(i, d) + abs(d - AWAY_HOME[0]) + if (i * side < 0f) 0.02f else 0f
            }
            search(sight, d, w, h, summit, clear, floor, min(ABOVE, rise * d + HOME_HEIGHT), CARD_TURN, home, limit = best?.cost ?: NOWHERE)?.let { best = it }
        }
        best?.let { return it }
        for (d in CARD_AWAY) {
            // Its top just under the party as the eye sees them; its middle never over the summit.
            val low = (rise * d - h / 2 - 0.03f).coerceIn(-0.55f, -0.16f)
            val near = { i: Int, y: Float, turn: Float, over: Float ->
                val round = off(i, d)
                round + 3f * max(0f, round - CENTRE) + 0.3f * turn + 0.4f * abs(y - max(low, -0.22f)) + 0.05f * over + 2f * (CARD_AWAY[0] - d) + if (i * side < 0f) 0.02f else 0f
            }
            search(sight, d, w, h, summit, clear, floor, rise * d, CARD_TURN, near, limit = best?.cost ?: 1e9f)?.let { best = it }
        }
        best?.let { return it }
        // Nothing clear and in view under the party (a high table): over the summit, a little further off (smaller to the eye), and
        // only then a longer turn, rather than anything in front of the card.
        fun resort(away: FloatArray, most: Float, keep: List<Ball>, blind: Boolean = false): Spot? {
            for (d in away) search(sight, d, w, h, summit, keep, floor, ABOVE, most, { i, y, turn, _ -> turn + 0.3f * off(i, d) + 0.2f * abs(y + 0.2f) }, tight = true, blind = blind)?.let { return it }
            return null
        }
        // Never no card: at the last the flag's cloth may be covered, and then what is drawn may stand before the card. Nobody of
        // [keep] is ever behind it.
        return resort(CARD_FARTHER, ANY_TURN, clear) ?: resort(CARD_BEYOND, ANY_TURN, clear) ?: resort(CARD_AWAY, LAST_TURN, clear)
            ?: resort(CARD_BEYOND, LAST_TURN, clear) ?: resort(CARD_FARTHER, LAST_TURN, keep) ?: resort(CARD_AWAY, PI.toFloat(), keep, blind = true)
    }

    /**
     * The cheapest clear place [d] from the eye; [price] of the step to the side, the height under the eye, the turn and the share with
     * rock behind. [top]: the highest its middle may be, under the eye.
     */
    private inline fun search(sight: Sight, d: Float, w: Float, h: Float, look: P3, keep: List<Ball>, floor: Float, top: Float, most: Float, price: (Int, Float, Float, Float) -> Float, /** With less to spare before and round what is drawn. */ tight: Boolean = false, /** Only a place cheaper than this. */ limit: Float = 1e9f, /** Whatever is drawn there. */ blind: Boolean = false): Spot? {
        val e = sight.eye; val mid = atan2(-(look.x - e.x), -(look.z - e.z)); var best: Spot? = null
        for (n in 0..2 * STEPS) {
            // From straight at the summit outwards.
            val i = if (n % 2 == 0) n / 2 else -(n + 1) / 2
            val a = mid + i * STEP
            // The lowest place of all has its lower edge on the floor itself: on a high table, centimetres count.
            val bottom = floor + h / 2 - e.y + 0.001f
            for (k in 0..34) {
                val step = ABOVE - 0.03f * k; val y = max(step, bottom); if (y > top) continue; if (step <= bottom - 0.03f) break
                val c = P3(e.x - sin(a) * d, e.y + y, e.z - cos(a) * d)
                val turn = turn(e, c, w, h, look); val under = best?.cost ?: limit
                if (turn > most || price(i, y, turn, 0f) >= under || covers(e, c, w, h, keep) > 0) continue
                if (most == CARD_TURN && turn > EASY_TURN && !inView(e, c, w, h, look)) continue
                val over = if (blind) 0f else over(sight, c, w, h, nearer = if (tight) TIGHT_NEARER else NEARER, rim = if (tight) TIGHT_RIM else RIM); if (over < 0f) continue
                val cost = price(i, y, turn, over); if (cost < under) best = Spot(c, turn, over, 0, cost)
            }
        }
        return best
    }

    /** What the result card may not cover: the [party], half as big again as on the way, the ledge of the last flag [top], its flag and who stands three high there with a lantern. */
    fun guard(party: List<P3>, top: P3?): List<Ball> = party.map { Ball(it + P3(0f, 0.025f, 0f), 0.035f) } +
        (top?.let { listOf(Ball(it + P3(0f, 0.03f, 0f), 0.08f), Ball(it + P3(0f, 0.09f, 0f), 0.05f), Ball(it + P3(0f, 0.15f, 0f), 0.04f)) } ?: emptyList())

    /**
     * All that is drawn on the mountain besides its rock, as balls in the room's frame, for [Sight]: ropes with their knots, pegs,
     * the flags' cloth (to both sides, as the wind turns it), home's banner, the tent, the basket with its pulley and gallows, and
     * the climbers. A copy: read on the thread that steps [run], then used on any. Sizes as view/PeakLive and view/PeakView draw them.
     */
    fun strung(run: Run, eye: P3): List<Ball> {
        val out = ArrayList<Ball>(600)
        fun line(a: P3, b: P3, r: Float) { val n = max(1, (a.to(b) / THREAD).toInt()); for (k in 0..n) out += Ball(a + (b - a) * (k / n.toFloat()), r) }
        for (rope in run.ropes) { val n = max(8, (rope.length / THREAD).toInt()); for (k in 0..n) out += Ball(rope.at(k / n.toFloat()), ROPE) }
        for (c in run.climbers) out += Ball(c.at + P3(0f, 0.025f, 0f), 0.03f)
        for (a in run.anchors) if (a.kind == AnchorKind.Peg) out += Ball(a.at, 0.045f)
        val level = run.level ?: return out
        val at = level.ledges.associate { it.key to it.at }
        /** A flag [half] wide to each side of a pole at [p], [high] in all. */
        fun flag(p: P3, half: Float, high: Float) {
            val x = eye.x - p.x; val z = eye.z - p.z; val l = max(0.01f, hypot(x, z)); val right = P3(z / l, 0f, -x / l)
            var y = 0.02f
            while (y <= high) { line(p + right * -half + P3(0f, y, 0f), p + right * half + P3(0f, y, 0f), 0.02f); y += 0.03f }
            line(p, p + P3(0f, high, 0f), 0.008f)
        }
        val goal = level.legs.indexOfLast { it.flag }
        for ((i, leg) in level.legs.withIndex()) if (leg.flag) at[leg.goal]?.let { if (i == goal) flag(it, 0.13f, 0.15f) else flag(it, 0.07f, 0.08f) }
        if (!level.legs.last().flag) at[level.legs.last().goal]?.let { flag(it, 0.07f, 0.14f) }
        out += Ball(level.camp.at + P3(0f, 0.035f, 0f), 0.07f)
        run.basket?.let { b -> out += Ball(b.at + P3(0f, 0.03f, 0f), 0.035f); out += Ball(b.pulley, 0.03f); out += Ball(b.handle, 0.015f); line(b.at, b.pulley, ROPE); line(b.pulley, b.handle, ROPE) }
        level.haul?.let { haul -> level.ledges.firstOrNull { it.key == haul.top }?.let { l ->
            val post = l.at + P3(l.out.z, 0f, -l.out.x) * -0.066f + l.out * -0.03f; val hook = l.at + l.out * 0.085f + P3(0f, 0.13f, 0f)
            line(post, post + P3(0f, 0.15f, 0f), 0.012f); line(post + P3(0f, 0.14f, 0f), hook, 0.012f)
        } }
        return out
    }
    /** Half the breadth that is kept clear round a rope (it is 4 mm thick, and sways), and the step its points are taken at, metres. */
    private const val ROPE = 0.012f; private const val THREAD = 0.008f

    // ---- judging a place

    /** From [look] to the furthest corner of the card at [c], radians. */
    private fun turn(e: P3, c: P3, w: Float, h: Float, look: P3): Float {
        val a = atan2(e.x - c.x, e.z - c.z); val rx = cos(a); val rz = -sin(a)
        val lx = look.x - e.x; val ly = look.y - e.y; val lz = look.z - e.z; val ll = hypot(hypot(lx, ly), lz); var turn = 0f
        for (k in 0..3) { val u = if (k < 2) -w / 2 else w / 2; val v = if (k % 2 == 0) -h / 2 else h / 2; val x = c.x + rx * u - e.x; val y = c.y + v - e.y; val z = c.z + rz * u - e.z
            turn = max(turn, acos(((x * lx + y * ly + z * lz) / (ll * hypot(hypot(x, y), z))).coerceIn(-1f, 1f))) }
        return turn
    }

    /** Whether the whole card at [c] is in that view of an eye that looks at [look], its head level. */
    fun inView(e: P3, c: P3, w: Float, h: Float, look: P3): Boolean {
        val f = (look - e).unit(); val right = f.cross(P3.UP).unit(); val up = right.cross(f); val a = atan2(e.x - c.x, e.z - c.z); val rx = cos(a); val rz = -sin(a)
        for (k in 0..3) {
            val u = if (k < 2) -w / 2 else w / 2; val v = if (k % 2 == 0) -h / 2 else h / 2; val p = P3(c.x + rx * u - e.x, c.y + v - e.y, c.z + rz * u - e.z); val z = p dot f
            if (z <= 0f || abs(p dot right) > z * VIEW_ACROSS || abs(p dot up) > z * VIEW_UP) return false
        }
        return true
    }

    /** How many balls of [keep] the card at [c] hides. */
    private fun covers(e: P3, c: P3, w: Float, h: Float, keep: List<Ball>): Int {
        val a = atan2(e.x - c.x, e.z - c.z); val rx = cos(a); val rz = -sin(a); val nx = sin(a); val nz = cos(a)
        var covers = 0
        for (b in keep) {
            val x = b.at.x - e.x; val y = b.at.y - e.y; val z = b.at.z - e.z; val toward = x * nx + z * nz; if (toward > -0.02f) continue
            val t = ((c.x - e.x) * nx + (c.z - e.z) * nz) / toward; if (t <= 0f) continue
            val u = (e.x + x * t - c.x) * rx + (e.z + z * t - c.z) * rz; val v = e.y + y * t - c.y; val r = b.r * min(t, 1.5f)
            if (abs(u) < w / 2 + r && abs(v) < h / 2 + r) covers++
        }
        return covers
    }

    /** The share of the card at [c] that has something drawn behind it within a metre, 0..1; -1 when something is before it or too near behind. */
    private fun over(sight: Sight, c: P3, w: Float, h: Float, /** More than this need not be counted: -1 then too. */ most: Float = 1f, nearer: Float = NEARER, rim: Float = RIM): Float {
        val a = atan2(sight.eye.x - c.x, sight.eye.z - c.z); val rx = cos(a); val rz = -sin(a)
        var over = 0; val n = (w / GRAIN).toInt() + 1; val m = (h / GRAIN).toInt() + 1
        val enough = most * ((n + 1) * (m + 1)) + 0.5f
        for (j in 0..m) for (i in 0..n) {
            val u = (w + 2 * rim) * (i.toFloat() / n - 0.5f); val v = (h + 2 * rim) * (j.toFloat() / m - 0.5f)
            val b = sight.behind(c.x + rx * u, c.y + v, c.z + rz * u); if (b < nearer) return -1f
            if (b < 1f && ++over > enough) return -1f
        }
        return over.toFloat() / ((n + 1) * (m + 1))
    }

    /** Whether nothing that [sight] knows is before the card [w] x [h] that stands at [c]: less is asked of it than of a new place, so that what was just found is clear for a while. */
    fun clear(sight: Sight, c: P3, w: Float, h: Float) = over(sight, c, w, h, nearer = SHOWN, rim = 0f) >= 0f
    private const val SHOWN = 0.005f

    /** Where a line [w] x [h] that belongs to the thing at [at] can be read whole: under it, else over it, and as far before it as it must. */
    fun line(sight: Sight, at: P3, w: Float, h: Float): P3? {
        val on = P3(sight.eye.x - at.x, 0f, sight.eye.z - at.z).unit()
        for (out in LINE_OUT) for (up in LINE_UP) { val c = P3(at.x + on.x * out, at.y + up, at.z + on.z * out); if (over(sight, c, w, h, nearer = TIGHT_NEARER) >= 0f) return c }
        // A ledge in a deep corner: then anywhere near it, as other cards stand.
        return find(sight, w, h, at, emptyList(), 1f)?.at
    }
    private val LINE_OUT = floatArrayOf(0.06f, 0.09f, 0.13f, 0.18f, 0.24f, 0.30f); private val LINE_UP = floatArrayOf(-0.07f, -0.10f, 0.10f, 0.14f, -0.14f, 0.19f)

    /**
     * As [line], for a line about what is played on the ledge at [at]: seen from the eye it is under the ledge, else beside or over it, and covers neither the climbers there nor a ring in [rings].
     * Where there is no such place, as [line].
     */
    fun caption(sight: Sight, at: P3, w: Float, h: Float, rings: List<P3>): P3? = apart(sight, at, w, h, rings) ?: line(sight, at, w, h)
    /** The place of [caption] that covers nobody, or null. */
    internal fun apart(sight: Sight, at: P3, w: Float, h: Float, rings: List<P3>): P3? {
        val e = sight.eye; val mid = at + P3(0f, 0.02f, 0f); val a = atan2(e.x - mid.x, e.z - mid.z); val rx = cos(a); val rz = -sin(a); val scene = listOf(Ball(mid, SCENE))
        // Up as the eye sees it: across the line of sight, not straight up, or a line under a ledge that is looked down on would stand before it.
        val to = (e - mid).unit(); val flat = hypot(to.x, to.z).coerceAtLeast(0.2f); val ux = -to.x / flat * to.y; val uz = -to.z / flat * to.y
        val down = SCENE + h / 2 + 0.012f; val aside = SCENE + w / 2 + 0.012f
        for ((side, up) in listOf(0f to -down, 0.06f to -down, -0.06f to -down, 0.12f to -down, -0.12f to -down, 0f to -down - 0.05f, aside to 0f, -aside to 0f, aside to -0.06f, -aside to -0.06f, 0f to down, 0.08f to down, -0.08f to down, 0f to down + 0.05f)) {
            val q = P3(mid.x + rx * side + ux * up, mid.y + flat * up, mid.z + rz * side + uz * up); val d = q.to(e)
            for (out in NAME_OUT) { if (out > d - 0.25f) break; val c = q + (e - q) * (out / d); if (covers(e, c, w, h, scene) > 0 || rings.any { hides(e, c, w, h, it) }) break
                if (over(sight, c, w, h, nearer = TIGHT_NEARER) >= 0f) return c } }
        return null
    }
    /** How far from the middle of a ledge a scene is played, metres. */
    private const val SCENE = 0.08f

    /**
     * Where the name [w] x [h] of the ledge at [at] stands: seen from the eye it is just over the ledge, else beside that, else under it, and as far toward the eye on that same
     * line of sight as the rock makes it. It covers the ring of no ledge in [rings] (the ledge's own is one of them). Null: nowhere near it.
     */
    fun name(sight: Sight, at: P3, w: Float, h: Float, rings: List<P3>): P3? {
        val e = sight.eye; val a = atan2(e.x - at.x, e.z - at.z); val rx = cos(a); val rz = -sin(a)
        for ((side, up) in NAME_AT) { val q = P3(at.x + rx * side, at.y + up, at.z + rz * side); val d = q.to(e)
            for (out in NAME_OUT) { val c = q + (e - q) * (out / d); if (rings.any { hides(e, c, w, h, it) }) break
                if (over(sight, c, w, h, nearer = TIGHT_NEARER) >= 0f) return c } }
        return null
    }
    /** Whether the card at [c] is before the point [p], or so near that a pinch at it would meet the card. */
    private fun hides(e: P3, c: P3, w: Float, h: Float, p: P3): Boolean {
        val a = atan2(e.x - c.x, e.z - c.z); val nx = sin(a); val nz = cos(a); val dx = p.x - e.x; val dz = p.z - e.z; val n = dx * nx + dz * nz; if (n > -0.05f) return false
        val k = ((c.x - e.x) * nx + (c.z - e.z) * nz) / n; val x = e.x + dx * k - c.x; val y = e.y + (p.y - e.y) * k - c.y; val z = e.z + dz * k - c.z
        return k < 1f && abs(x * nz - z * nx) < w / 2 + RING && abs(y) < h / 2 + RING
    }
    private const val RING = 0.012f
    private val NAME_AT = listOf(0f to 0.065f, 0f to 0.080f, 0.05f to 0.065f, -0.05f to 0.065f, 0f to 0.100f, 0.08f to 0.05f, -0.08f to 0.05f, 0.09f to 0.02f, -0.09f to 0.02f, 0f to -0.05f, 0.05f to -0.05f, -0.05f to -0.05f, 0f to -0.07f)
    private val NAME_OUT = floatArrayOf(0.02f, 0.04f, 0.06f, 0.09f, 0.12f, 0.16f, 0.20f)

    /** How big a line that was made for [LINE_FAR] metres is at [c], so that it always looks as big to the [eye]. */
    fun shrink(eye: P3, c: P3) = (hypot(c.x - eye.x, c.z - eye.z) / LINE_FAR).coerceIn(0.25f, 1f)
    private const val LINE_FAR = 1.5f

    /** The same for a line that stands ahead of the player at [at], [w] x [h] at [LINE_FAR] metres and smaller where it is nearer ([shrink]): before the rock on the same line of sight, then higher, then to a side. */
    fun nearer(sight: Sight, at: P3, w: Float, h: Float): P3? {
        val e = sight.eye
        val x = at.x - e.x; val z = at.z - e.z
        for (turn in floatArrayOf(0f, 0.25f, -0.25f, 0.5f, -0.5f, 0.75f, -0.75f)) for (up in floatArrayOf(0f, 0.12f, 0.24f)) for (k in floatArrayOf(1f, 0.85f, 0.72f, 0.6f, 0.5f, 0.42f, 0.34f, 0.27f)) {
            val c = P3(e.x + (x * cos(turn) + z * sin(turn)) * k, e.y + (at.y + up - e.y) * k, e.z + (z * cos(turn) - x * sin(turn)) * k); val z = shrink(e, c); if (over(sight, c, w * z, h * z, nearer = TIGHT_NEARER, rim = RIM * z) >= 0f) return c }
        return null
    }

    private fun judge(sight: Sight, c: P3, w: Float, h: Float, look: P3, keep: List<Ball>, cost0: Float, limit: Float): Spot? {
        // The far corner first: it costs least to know.
        val turn = turn(sight.eye, c, w, h, look); var cost = cost0 + 0.7f * turn + 30f * max(0f, turn - TURN); if (cost >= limit) return null
        val covers = covers(sight.eye, c, w, h, keep); cost += 20f * covers; if (cost >= limit) return null
        val share = over(sight, c, w, h, (limit - cost) / 0.8f); if (share < 0f) return null
        cost += 0.8f * share
        return if (cost < limit) Spot(c, turn, share, covers, cost) else null
    }
    private const val STEPS = 26; private const val STEP = (PI / 90).toFloat()
    /** How finely a card is looked at, and how far round it, metres. */
    private const val GRAIN = 0.02f; private const val RIM = 0.01f
}
