package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * Judges a level by geometry alone (docs/architecture/full-game.md, decisions 1 and 4; design/levels/). Plain Kotlin: Free
 * Climb asks it while the app runs, the tests ask it for the eight. It gives reasons, not a score: an empty list is a pass.
 */

/** A way other than the page's: in leg [leg] (from 0), over [way] (the start left out, the goal last). */
data class Other(val leg: Int, val way: List<String>)

/** A level and what its page says about it beyond the ledges. */
class Page(
    val level: Level,
    /** Ropes a player will try and must see fail: too steep by [Bounds.steepBy] at least. */
    val red: List<Pair<String, String>> = emptyList(),
    /** Other ropes of the page's wrong ways: they can be tied, and lead nowhere good. */
    val wrong: List<Pair<String, String>> = emptyList(),
    /** Ropes nobody can walk, or the page's way would have a way round it; no margin to see. */
    val shut: List<Pair<String, String>> = emptyList(),
    /** Ropes so long that a gust shakes somebody off them unless they are held: the lesson of the wind. */
    val windy: List<Pair<String, String>> = emptyList(),
    /** Hops of a way ridden down as a zip line. */
    val zips: Set<Pair<String, String>> = emptySet(),
    /** Hops of a way made on the player's palm: no rope. */
    val palms: Set<Pair<String, String>> = emptySet(),
    /** Ledges on a way that are strung by looking, so need not be in reach of a hand. */
    val far: Set<String> = emptySet(),
    /** Other ways that must work and be paid for by the coil. Any way with fewer ropes than the page's must be named here. */
    val pays: List<Other> = emptyList(),
    /** Other ways that must cost more than the coil. */
    val dear: List<Other> = emptyList(),
    /** Least and most coil, as a multiple of the rope a way needs. */
    val slack: ClosedFloatingPointRange<Float> = 1.08f..2f,
) {
    /** Every rope the page speaks of: its ways, the other ways, and those meant to fail. A player must be able to tie each. */
    val ropes: Set<Pair<String, String>> get() =
        (level.legs.indices.flatMap { hops(it, level.legs[it].way) } + pays.flatMap { hops(it.leg, it.way) }).filter { it !in palms }.toSet() + red + wrong
    private fun hops(leg: Int, way: List<String>) = (listOf(level.start(leg)) + way).zipWithNext()
    /** The same wishes for other numbers. */
    fun with(ledges: List<LedgeSpec>, legs: List<Leg>, peaks: List<Peak> = level.peaks, seed: Int = level.seed): Page {
        val v = level
        return Page(Level(v.id, v.name, v.ideas, v.sky, seed, ledges, peaks, legs, v.day, v.find, v.haul, v.diary), red, wrong, shut, windy, zips, palms, far, pays, dear, slack)
    }
}

/** The mountain's box, the player's reach and the margins (full-game.md, "The mountain's size"). Metres, degrees. */
data class Bounds(
    val x: ClosedFloatingPointRange<Float> = -0.42f..0.42f,
    val y: ClosedFloatingPointRange<Float> = 0.04f..0.70f,
    val z: ClosedFloatingPointRange<Float> = -0.20f..0.27f,
    /** The highest a goal may be: from the seated eye the rim of anything higher hides the party that cheers there. */
    val top: Float = 0.62f,
    /** How much of whoever stands in the middle of a ledge its own rim may hide from [eye]: their middle stays to be seen. */
    val lip: Float = 0.0105f,
    /** Least distance between two ledges; never under 2 x Tuning.catchR. */
    val apart: Float = 0.20f,
    /** The seated player's eye over a table top, and how far a hand goes from it. */
    val eye: P3 = P3(0f, 0.45f, 0.75f),
    val reach: Float = 0.75f,
    /** How much higher the eye is when the player stands up at the same mountain. */
    val rise: Float = 0.35f,
    /** Ledges a player must pick by eye are this far apart, seen from [eye] (rope-and-party.md, `gazeWide`). */
    val look: Float = 11f,
    /** A hop of a way is no steeper than this share of what they can climb; of another way, [otherShare]. */
    val climbShare: Float = 0.9f,
    val otherShare: Float = 0.98f,
    /** A rope that must fail is steeper than the limit by this factor at least (Tuning.directMin / climbLimit). */
    val steepBy: Float = 1.12f,
    val shutBy: Float = 1.02f,
    /** A rope the wind takes: over the 0.454 m at which grip lasts one blow (rope-and-party.md, "Grip"). */
    val windyFrom: Float = 0.48f,
    /** Fall over run from which a rope is a zip line; a zip of a way has [zipShare] times that. */
    val zipFall: Float = 0.2f,
    val zipShare: Float = 1.2f,
    /** The shortest and longest ride for a palm, and the longest rope that can be a stub (no way at all with it). */
    val carry: ClosedFloatingPointRange<Float> = 0.20f..0.60f,
    /** With ropes taken back behind the party, the coil is at least this times the longest single rope. */
    val iceSlack: Float = 1.08f,
    /** No rope of a way hangs lower than this over the foot of the mountain. */
    val clear: Float = 0.015f,
    /** The least height a basket is hauled. */
    val lift: Float = 0.10f,
    /** From the seat the climb is seen without turning the head: degrees to the side of the mountain's middle at most, for the goals and for every ledge of a way; and degrees under the eye. */
    val aside: Float = 25f, val wide: Float = 30f, val low: Float = 30f,
    /** Whoever cheers at the last flag is looked down on, or the rim hides their feet and what lies there: its ledge is this far under the eye. */
    val below: ClosedFloatingPointRange<Float> = 0.08f..0.15f,
    /** How far under the eye the foot of a mountain may be put where no real top says it (play/CampPlacer.kt, Camps.IDEAL and DEEPEST), and the least a goal is under the eye if it can be helped. */
    val foot: ClosedFloatingPointRange<Float> = 0.45f..0.72f, val under: Float = 0.03f,
    /** Free Climb ends on top: the last goal is higher than every other ledge by [over], and a peak at most [beside] to its side goes up behind it by [peak]. */
    val over: Float = 0.02f, val beside: Float = 0.10f, val peak: Float = 0.08f,
    /** The two ways of a fork differ by at most this share in rope and in steepness. */
    val even: Float = 0.10f,
)

/** The goal of the last leg with a flag: where the party cheers. After it they only go home. */
internal val Level.summit: LedgeSpec get() = ledge(legs.last { it.flag }.goal)
/** The eye over a mountain that is fitted to it, as a cloud or a wall is: the highest goal a little under it, and [Level.summit] by [Bounds.below]. */
internal fun Bounds.fitted(v: Level): P3 {
    val y = v.summit.at.y; val high = v.legs.maxOf { v.ledge(it.goal).at.y }
    return P3(eye.x, (high + under).coerceIn(y + below.start, y + below.endInclusive).coerceIn(foot), eye.z)
}

private fun degrees(up: Float, on: Float) = Math.toDegrees(kotlin.math.atan2(up, on).toDouble()).toFloat()
/** How far [p] is to the side of the mountain's middle, and how far under the seated eye, degrees. */
internal fun Bounds.away(p: P3) = degrees(abs(p.x - eye.x), eye.z - p.z)
internal fun Bounds.under(p: P3) = degrees(eye.y - p.y, kotlin.math.hypot(p.x - eye.x, eye.z - p.z))

/** Metres of whoever stands in the middle of [l] that its own rim hides from the eye. */
internal fun Bounds.hides(l: LedgeSpec, camp: Boolean, tu: Tuning): Float = (l.at.y - eye.y) / max(Hang.run(l.at, eye, tu), 0.1f) * Hang.run(l.at, rim(l.at, l.out, camp, eye, tu), tu)

/** One thing wrong: in words, and by how much (in units of about a centimetre or a degree, for the nudging tool). */
class Fault(words: () -> String, val by: Float, /** Only that somebody led astray lacks rope for the way on. */ val stray: Boolean = false) {
    /** Made when it is read: Free Climb's maker throws thousands of levels away and reads none of their faults. */
    val text by lazy(LazyThreadSafetyMode.NONE, words)
    override fun toString() = text
}

class Check(private val tu: Tuning = Tuning(), private val b: Bounds = Bounds(),
            /** Leave the palm out when looking for dead ends, except where a leg's own way uses it. */ private val handsOff: Boolean = false,
            /** Whether a rope between two ledges, by name, hangs clear of the rock; heavy to know, so only the tests ask. */ private val clear: (String, String) -> Boolean = { _, _ -> true },
            /** Whether the player sees who stands on a ledge, by name, past the rock; as heavy. */ private val seen: (String) -> Boolean = { true },
            /** Whether a rope of a way is in sight all along, by its ends: never behind rock; as heavy. */ private val shown: (String, String) -> Boolean = { _, _ -> true },
            /** False for the first legs of a mountain that is being made: its end and its picture are not asked for. */ private val whole: Boolean = true) {
    /** Everything wrong with [page]'s level; empty when it stands. */
    fun faults(page: Page): List<Fault> {
        val out = ArrayList<Fault>()
        names(page, out); if (out.isNotEmpty()) return out
        places(page, out)
        val s = Search(page, tu, b, clear)
        for (i in page.level.legs.indices) leg(page, i, s, out)
        for ((p, q) in page.red) {
            val m = steep(page.level, p, q); val least = tu.climbLimit * b.steepBy
            if (m < least) out += Fault({ "$p-$q should be too steep and has ${m.s} (needs ${least.s})" }, (least - m) * 50)
        }
        for ((p, q) in page.windy) { val l = Hang.length(page.level.ledge(p).at, page.level.ledge(q).at, tu); if (l < b.windyFrom) out += Fault({ "$p-$q is ${l.s} long, too short for the wind (needs ${b.windyFrom.s})" }, (b.windyFrom - l) * 100) }
        for ((p, q) in page.shut) {
            val m = steep(page.level, p, q); val least = tu.climbLimit * b.shutBy
            if (m < least) out += Fault({ "$p-$q should be shut and has ${m.s} (needs ${least.s})" }, (least - m) * 50)
        }
        return out
    }

    /** For the maker, whose names are right by themselves: the first thing wrong that is not [Fault.stray]; else what is; null when [page] passes. */
    fun first(page: Page): Fault? {
        val out = ArrayList<Fault>(); places(page, out); out.firstOrNull()?.let { return it }
        val s = Search(page, tu, b, clear)
        for (i in page.level.legs.indices) { leg(page, i, s, out); out.firstOrNull { !it.stray }?.let { return it } }
        for ((p, q) in page.red) if (steep(page.level, p, q) < tu.climbLimit * b.steepBy) return Fault({ "$p-$q should be too steep" }, 5f)
        return out.firstOrNull()
    }

    private fun steep(v: Level, p: String, q: String) = Hang.steepest(v.ledge(p).at, v.ledge(q).at, tu)

    private fun names(page: Page, out: MutableList<Fault>) {
        val v = page.level; val keys = v.ledges.map { it.key }
        fun bad(s: String) { out += Fault({ s }, 100f) }
        fun known(k: String, what: String) { if (k !in keys) bad("$what names no ledge: $k") }
        if (keys.toSet().size != keys.size) bad("two ledges share a name")
        if (v.legs.isEmpty()) bad("no legs")
        var from = keys[0]
        for ((i, l) in v.legs.withIndex()) {
            known(l.goal, "leg ${i + 1}"); l.way.forEach { known(it, "the way of leg ${i + 1}") }
            if (l.way.lastOrNull() != l.goal) bad("the way of leg ${i + 1} does not end at its goal")
            if (from in l.way || l.way.toSet().size != l.way.size) bad("the way of leg ${i + 1} comes twice to a ledge")
            if (l.basket && v.haul == null) bad("leg ${i + 1} waits for a basket and there is no haul")
            from = l.goal
        }
        for ((p, q) in page.red + page.wrong + page.shut + page.windy + page.zips + page.palms) { known(p, "a wish"); known(q, "a wish") }
        for (o in page.pays + page.dear) { o.way.forEach { known(it, "another way") }; if (o.leg !in v.legs.indices || o.way.last() != v.legs[o.leg].goal) bad("another way ends at no goal: $o") }
        v.find?.let { known(it.ledge, "the find") }; v.haul?.let { known(it.top, "the haul"); known(it.bottom, "the haul") }
        if (v.diary.split(' ').count { it.isNotBlank() } > 12) bad("the diary line has more than twelve words")
    }

    private fun ClosedFloatingPointRange<Float>.miss(v: Float) = max(0f, max(start - v, v - endInclusive))

    private fun places(page: Page, out: MutableList<Fault>) {
        val v = page.level; val needed = (listOf(v.camp.key) + v.legs.flatMap { it.ways.flatten() }).toSet(); val least = max(b.apart, 2 * tu.catchR)
        for ((i, p) in v.ledges.withIndex()) {
            val look = (p.at - b.eye).unit()
            val off = b.x.miss(p.at.x) + b.y.miss(p.at.y) + b.z.miss(p.at.z)
            if (off > 1e-4f) out += Fault({ "${p.key} is outside the mountain: ${p.at.s}" }, off * 100)
            if (abs(p.out.len() - 1) > 0.01f || abs(p.out.y) > 0.01f) out += Fault({ "${p.key} faces no level way" }, 100f)
            for (q in v.ledges.drop(i + 1)) {
                val d = p.at.to(q.at); if (d < least - 1e-4f) out += Fault({ "${p.key} and ${q.key} are ${d.s} apart (needs ${least.s})" }, (least - d) * 100)
                if (p.key in needed || q.key in needed) {
                    val g = angle(b.eye, look, q.at)
                    if (g < b.look) out += Fault({ "${p.key} and ${q.key} are ${g.s} degrees apart from the eye (needs ${b.look.s})" }, b.look - g)
                }
            }
        }
        for (k in needed) if (k !in page.far) { val d = b.eye.to(v.ledge(k).at); if (d > b.reach) out += Fault({ "$k is out of reach: ${d.s} from the eye" }, (d - b.reach) * 100) }
        val goals = v.legs.map { it.goal }.toSet()
        for (k in needed) {
            val at = v.ledge(k).at; val most = if (k in goals && k != v.camp.key) b.aside else b.wide; val a = b.away(at); val under = b.under(at)
            if (a > most + 0.01f) out += Fault({ "$k is ${a.s} degrees aside (at most ${most.s})" }, a - most)
            if (under > b.low + 0.01f) out += Fault({ "$k is ${under.s} degrees under the eye (at most ${b.low.s})" }, under - b.low)
        }
        for (k in goals) { val y = v.ledge(k).at.y; if (y > b.top + 1e-4f) out += Fault({ "$k is a goal and ${y.s} high (at most ${b.top.s})" }, (y - b.top) * 100) }
        for (k in needed) {
            val l = v.ledge(k); val hid = b.hides(l, l === v.camp, tu)
            if (hid > b.lip) out += Fault({ "the rim of $k hides %.0f mm of those on it".format(hid * 1000) }, (hid - b.lip) * 1000) else if (!seen(k)) out += Fault({ "$k is hidden from the eye by rock" }, 10f)
        }
        if (whole) { picture(page, out); end(v, out) }
        v.haul?.let {
            val h = v.ledge(it.top).at.y - v.ledge(it.bottom).at.y; if (h < b.lift) out += Fault({ "the basket rises ${h.s} only" }, (b.lift - h) * 100)
            if (v.legs.none { l -> l.basket && it.top in l.way }) out += Fault({ "no leg brings the party and the basket to ${it.top}" }, 100f)
        }
    }

    /** The way is read at a glance: no two of its ropes cross in the picture, seated or standing, and none runs behind rock. */
    private fun picture(page: Page, out: MutableList<Fault>) {
        for (x in b.eyes.flatMap { crossings(page, tu, it) }.distinct()) out += Fault({ "the ropes $x cross in the picture" }, 8f)
        for ((p, q) in lines(page)) if (!shown(p, q)) out += Fault({ "the rope $p-$q runs behind rock" }, 8f)
    }

    /** Where the climb ends: in sight, looked down on a little, and in Free Climb on top. */
    private fun end(v: Level, out: MutableList<Fault>) {
        val end = v.ledge(v.legs.last().goal)
        val low = b.fitted(v).y - v.summit.at.y; val off = b.below.miss(low); if (off > 1e-4f) out += Fault({ "${v.summit.key}, the last flag, is ${low.s} under the eye (needs ${b.below.start.s} to ${b.below.endInclusive.s})" }, off * 100)
        if (v.id != 0) return
        for (l in v.ledges) if (l !== end && l.at.y > end.at.y - b.over + 1e-4f) out += Fault({ "${l.key} is as high as ${end.key}, the end" }, (l.at.y - end.at.y + b.over) * 100)
        val down = v.legs.indices.filter { v.ledge(v.legs[it].goal).at.y < v.ledge(v.start(it)).at.y - 1e-4f }; if (down.size > 1) out += Fault({ "legs ${down.map { it + 1 }} all go down (one at most)" }, 20f)
        if (v.peaks.none { abs(it.tip.x - end.at.x) <= b.beside && it.tip.y >= end.at.y + b.peak - 1e-4f && it.tip.z < end.at.z }) out += Fault({ "no peak goes up behind ${end.key}, the end" }, 5f)
    }

    private fun leg(page: Page, i: Int, s: Search, out: MutableList<Fault>) {
        val v = page.level; val l = v.legs[i]; val n = "leg ${i + 1}"; val start = v.start(i); val ropes = ArrayList<Float>()
        var at = start
        for (to in l.way) {
            val from = at; val p = v.ledge(from).at; val q = v.ledge(to).at; val hop = from to to
            if (hop in page.palms) { val d = b.carry.miss(p.to(q)); if (d > 0) out += Fault({ "$n: $from-$to is ${p.to(q).s} for a palm" }, d * 100) }
            else {
                ropes += Hang.length(p, q, tu)
                if (!clear(from, to)) out += Fault({ "$n: $from-$to goes through rock" }, 10f)
                val low = lowest(p, q); if (low < b.clear) out += Fault({ "$n: $from-$to hangs down to ${low.s}" }, (b.clear - low) * 100)
                if (v.ledge(to).ground == Ground.Snow) out += Fault({ "$n: $to is snow and takes no rope" }, 100f)
                if (hop in page.zips) {
                    val need = b.zipFall * b.zipShare * Hang.run(p, q, tu); if (p.y - q.y < need) out += Fault({ "$n: $from-$to falls ${(p.y - q.y).s}, a zip line needs ${need.s}" }, (need - p.y + q.y) * 100)
                } else {
                    val most = tu.climbLimit * b.climbShare; val m = Hang.steepest(p, q, tu); if (m > most) out += Fault({ "$n: $from-$to is ${m.s} steep (at most ${most.s})" }, (m - most) * 50)
                }
            }
            at = to
        }
        val ice = v.iceOn(i); val rope = ropes.sum()
        if (ropes.isNotEmpty()) {
            val least = if (ice) ropes.max() * b.iceSlack else rope * page.slack.start
            if (l.coil < least - 1e-4f) out += Fault({ "$n: a coil of ${l.coil.s} is short (needs ${least.s})" }, (least - l.coil) * 100)
            val most = if (ice && ropes.size > 1) rope else rope * page.slack.endInclusive
            if (l.coil > most) out += Fault({ "$n: a coil of ${l.coil.s} is too much for ${rope.s} of rope" }, (l.coil - most) * 100)
        }
        // Fewer ropes than the page's: only where the page says so.
        for (w in s.ways(start, l.goal, l.coil, l.way.size - 1, ice)) if (Other(i, w) !in page.pays) out += Fault({ "$n: a way with fewer ropes: $start-${w.joinToString("-")}" }, 5f)
        for (o in page.pays) if (o.leg == i) other(v, start, o.way) { m, len, most ->
            if (m > tu.climbLimit * b.otherShare) out += Fault({ "$n: by ${o.way} is ${m.s} steep and should work" }, (m - tu.climbLimit * b.otherShare) * 50)
            (listOf(start) + o.way).zipWithNext().firstOrNull { (a, z) -> !clear(a, z) }?.let { (a, z) -> out += Fault({ "$n: by ${o.way}, $a-$z goes through rock" }, 10f) }
            val r = if (ice) most else len; if (r > l.coil) out += Fault({ "$n: by ${o.way} costs ${r.s} and should be paid for by ${l.coil.s}" }, (r - l.coil) * 100)
        }
        if (l.fork != null) fork(page, i, s, out)
        for (o in page.dear) if (o.leg == i) other(v, start, o.way) { _, len, most ->
            val r = if (ice) most else len; if (r < l.coil + DEAR) out += Fault({ "$n: by ${o.way} costs ${r.s} only, against ${l.coil.s}" }, (l.coil + DEAR - r) * 100)
        }
        // No dead end: from every ledge the party can be led to, the goal can still be reached.
        val palm = Idea.Palm in v.ideas && !(handsOff && from(page, i).none { it in page.palms })
        for (x in s.stray(start, l.coil, i, palm)) if (!s.on(x, l.goal, l.coil, i, palm)) out += Fault({ "$n: no way on from $x" }, 20f, stray = true)
    }

    /** A fork offers two ways that are as good as each other, one to each side, and no third (design/small-stories.md, A). */
    private fun fork(page: Page, i: Int, s: Search, out: MutableList<Fault>) {
        val v = page.level; val l = v.legs[i]; val n = "leg ${i + 1}"; val start = v.start(i); val a = l.way[0]; val z = l.fork!!; val two = l.ways
        if (l.way.size != 2 || i == 0 || Other(i, two[1]) !in page.pays) { out += Fault({ "$n: no place for a fork" }, 100f); return }
        if (l.way.any { v.ledge(it).ground != Ground.Rock } || v.ledge(z).ground != Ground.Rock) out += Fault({ "$n: a fork on other ground than rock" }, 100f)
        if (setOf(Idea.Palm, Idea.Ice, Idea.Night).any { it in v.ideas }) out += Fault({ "$n: a fork beside ${v.ideas}" }, 100f)
        val len = two.map { w -> (listOf(start) + w).zipWithNext().sumOf { (p, q) -> Hang.length(v.ledge(p).at, v.ledge(q).at, tu).toDouble() }.toFloat() }
        val steep = two.map { w -> (listOf(start) + w).zipWithNext().maxOf { (p, q) -> steep(v, p, q) } }
        fun odd(x: List<Float>) = x.max() / x.min() - 1f
        if (odd(len) > b.even) out += Fault({ "$n: one way of the fork takes ${len.max().s} of rope, the other ${len.min().s}" }, odd(len) * 100)
        if (odd(steep) > b.even) out += Fault({ "$n: one way of the fork is ${steep.max().s} steep, the other ${steep.min().s}" }, odd(steep) * 100)
        for (w in two) for ((p, q) in (listOf(start) + w).zipWithNext()) {
            val m = steep(v, p, q); if (m > tu.climbLimit * b.climbShare) out += Fault({ "$n: $p-$q of the fork is ${m.s} steep" }, (m - tu.climbLimit * b.climbShare) * 50)
            val low = lowest(v.ledge(p).at, v.ledge(q).at); if (low < b.clear) out += Fault({ "$n: $p-$q hangs down to ${low.s}" }, (b.clear - low) * 100)
        }
        if (l.coil < len.max() * page.slack.start - 1e-4f) out += Fault({ "$n: a coil of ${l.coil.s} is short for the longer way, ${len.max().s}" }, (len.max() * page.slack.start - l.coil) * 100)
        val from = v.ledge(start).at; if ((v.ledge(a).at.x - from.x) * (v.ledge(z).at.x - from.x) >= 0f) out += Fault({ "$n: both ways of the fork go to one side" }, 20f)
        for (w in s.ways(start, l.goal, l.coil, 2, false)) if (w !in two) out += Fault({ "$n: a third way at the fork: $start-${w.joinToString("-")}" }, 5f)
    }

    private fun lowest(p: P3, q: P3): Float {
        val d = Hang.run(p, q, tu); val h = q.y - p.y; var y = min(p.y, q.y)
        for (i in 1..15) { val t = i / 16f; y = min(y, p.y + h * t - 4 * tu.droop * d * d * t * (1 - t)) }
        return y
    }

    private fun from(page: Page, i: Int) = (listOf(page.level.start(i)) + page.level.legs[i].way).zipWithNext()

    /** Hands on the steepest climb, the whole rope and the longest single rope of the way [w] from [start]. */
    private fun other(v: Level, start: String, w: List<String>, say: (Float, Float, Float) -> Unit) {
        var m = 0f; var len = 0f; var most = 0f; var p = v.ledge(start).at
        for (k in w) {
            val q = v.ledge(k).at; val r = Hang.length(p, q, tu); len += r; most = max(most, r)
            if (p.y - q.y < b.zipFall * Hang.run(p, q, tu)) m = max(m, Hang.steepest(p, q, tu))
            p = q
        }
        say(m, len, most)
    }

    private val Float.s get() = "%.2f".format(java.util.Locale.ROOT, this)
    private val P3.s get() = "(${x.s}, ${y.s}, ${z.s})"
    private companion object { /** How clearly a way must be too dear, metres. */ const val DEAR = 0.02f }
}

/** Where leg [i] (from 0) starts. */
fun Level.start(i: Int) = if (i == 0) camp.key else legs[i - 1].goal
/** Leg [i] crosses ice: ropes are taken back behind the party and used again, so the coil may be shorter than the way. */
fun Level.iceOn(i: Int) = legs[i].way.any { ledge(it).ground == Ground.Ice }

/**
 * The search over ledges. Every rope of the running leg can be taken back in full (decision 4), so whatever a player has
 * strung, the state that matters is where the party stands with a full coil: [stray] finds every ledge it can be led to, and
 * [on] asks for a way from there that the coil pays for. A palm counts as a way between any two ledges where the level has
 * [Idea.Palm]; ice that has fallen comes back. Of the older ropes only this is sure: where ropes stay, the party can go again the way it came,
 * from one flag to the next. Pegs only help and are left out.
 */
internal class Search(page: Page, private val tu: Tuning, private val b: Bounds, private val clear: (String, String) -> Boolean) {
    private val v = page.level; private val n = v.ledges.size; private val ix = v.ledges.indices.associateBy { v.ledges[it].key }
    /** Every rope can be taken back, the old ones too. */
    private val again = Idea.Ice in v.ideas
    /** Rope to get from i to j in one go; [NO] where no rope does it. */
    private val cost = Array(n) { i -> FloatArray(n) { j -> hop(i, j) } }

    private fun hop(i: Int, j: Int): Float {
        val p = v.ledges[i]; val q = v.ledges[j]
        if (i == j || p.ground == Ground.Snow || q.ground == Ground.Snow) return NO
        val zip = p.at.y - q.at.y >= b.zipFall * Hang.run(p.at, q.at, tu)
        return if ((zip || Hang.climbable(p.at, q.at, tu)) && clear(p.key, q.key)) Hang.length(p.at, q.at, tu) else NO
    }

    /** Rope from i to j in leg [leg]: nothing where the party has gone before. */
    private fun step(i: Int, j: Int, leg: Int): Float {
        if (!again) for (k in 0 until leg) if (v.ledges[i].key == v.start(k) && v.ledges[j].key == v.legs[k].goal) return 0f
        return cost[i][j]
    }

    private val d = FloatArray(n); private val done = BooleanArray(n)
    /** Whether [coil] pays for a way in leg [leg]; with ice, ropes are used again behind the party. */
    fun on(from: String, to: String, coil: Float, leg: Int, palm: Boolean): Boolean {
        val z = ix.getValue(to); d.fill(NO); done.fill(false); d[ix.getValue(from)] = 0f
        while (true) {
            var u = -1; for (i in 0 until n) if (!done[i] && d[i] <= coil && (u < 0 || d[i] < d[u])) u = i
            if (u < 0) return false
            if (u == z) return true
            done[u] = true
            for (j in 0 until n) { val r = step(u, j, leg); val c = if (palm) 0f else if (again) max(d[u], r) else d[u] + r; if (c < d[j]) d[j] = c }
        }
    }

    /** Every ledge the party can be led to from [from] with [coil] in leg [leg], itself first. */
    fun stray(from: String, coil: Float, leg: Int, palm: Boolean): List<String> {
        val out = ArrayList<String>(n); done.fill(false); var next = 0; out += from; done[ix.getValue(from)] = true
        while (next < out.size) { val i = ix.getValue(out[next++]); for (j in 0 until n) if (!done[j] && (palm && v.ledges[j].ground != Ground.Snow || step(i, j, leg) <= coil)) { done[j] = true; out += v.ledges[j].key } }
        return out
    }

    /** All ways by rope of at most [hops] hops that [coil] pays for. */
    fun ways(from: String, to: String, coil: Float, hops: Int, again: Boolean): List<List<String>> {
        val out = ArrayList<List<String>>(); val z = ix.getValue(to); val way = ArrayList<Int>(); way += ix.getValue(from)
        fun go(left: Float, h: Int) {
            for (j in 0 until n) if (j !in way && cost[way.last()][j] <= left) {
                way += j
                if (j == z) out += way.drop(1).map { v.ledges[it].key } else if (h > 1) go(if (again) left else left - cost[way[way.size - 2]][j], h - 1)
                way.removeAt(way.size - 1)
            }
        }
        if (hops > 0) go(coil, hops)
        return out
    }
    private companion object { const val NO = 1e6f }
}
