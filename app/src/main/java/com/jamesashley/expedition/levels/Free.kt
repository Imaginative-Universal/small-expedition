package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Shape
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/** How hard a stage of Free Climb is (design/levels/09-free-climb.md, "Getting harder"). */
class Stage(val ideas: Int, val flags: Int, val slack: Float, val decoys: Int, /** Daylight, as a multiple of a slow reckoning (the maker's day()). The film's bot, careful, keeps a quarter of it (bots/BotsTest). */ val day: Float) {
    companion object {
        private val ALL = listOf(Stage(1, 4, 1.35f, 1, 1.5f), Stage(2, 5, 1.25f, 1, 1.35f), Stage(3, 5, 1.18f, 1, 1.25f), Stage(4, 5, 1.10f, 1, 1.25f))
        /** Stages of one step differ in nothing but their dice. */
        fun step(n: Int) = when { n <= 2 -> 0; n <= 4 -> 1; n <= 7 -> 2; else -> 3 }
        fun of(n: Int) = ALL[step(n)]
    }
}

/**
 * Free Climb: chains tried pieces into a mountain (design/levels/09-free-climb.md, "Building one mountain") and keeps the
 * first that [Check] passes. A row climbed from its first mountain on is the same on every device, unless [Patience] runs out of time there.
 */
internal object Free {
    /** Throws before a proven mountain is taken. */
    val TRIES = Patience().throws

    /** The mountain of [seed] at [stage] by itself, however long it takes to find: for tests and tools. The game asks [Levels.free]. */
    fun page(seed: Int, stage: Int): Page = think(seed, stage) { false }.page

    /** What was found, after how many throws, how many of those stood but were too much like one of the row, and whether it is one of the [Proven] because none was found in time. */
    class Thought(val page: Page, val throws: Int, val alike: Int, val proven: Boolean)
    /** Throws until a mountain stands. [late] is asked before each throw but the first whether the time is up: then, or after [throws], a proven one is taken. [before]: the ways of the row's last mountains, which it must not be like. */
    /** With [fork] each throw has a fork for a story (design/small-stories.md, A); the proven one that is taken when none is found has none. */
    fun think(seed: Int, stage: Int, throws: Int = TRIES, before: List<List<P3>> = emptyList(), fork: Boolean = false, late: () -> Boolean): Thought {
        val n = max(1, stage); var k = 0; var alike = 0
        while (k < throws && (k == 0 || !late())) { val p = attempt(seed, n, k++, fork = fork) ?: continue; if (nearest(p, before) >= UNLIKE) return Thought(p, k, alike, false); alike++ }
        return Thought(proven(seed, n, before), k, alike, true)
    }
    /** One player's row from its first mountain on, as [Levels.free] gives it to whoever has time. */
    fun row(seed: Int, stages: Int): List<Thought> { val ways = ArrayList<List<P3>>(); return (1..stages).map { n -> think(seed, n, before = ways.takeLast(BACK)) { false }.also { ways += way(it.page) } } }
    private fun nearest(p: Page, before: List<List<P3>>): Float { val w = way(p); return before.minOfOrNull { apart(w, it) } ?: 1f }
    /** So many mountains back none is like the new one; and nearer than this two are alike, metres a ledge. */
    const val BACK = 9
    const val UNLIKE = 0.035f
    /** One of the mountains known to be good, of this stage's difficulty and under its sky: one throw. Not like those [before] in the row; the least like them when it has had them all. */
    fun proven(seed: Int, stage: Int, before: List<List<P3>> = emptyList()): Page {
        val sky = Skies.of(seed, stage); val of = Proven.of(stage, sky == Sky.Night); var best: Page? = null; var far = -1f
        for (i in of.indices) { val p = of[Math.floorMod(seed + stage + i, of.size)].page(sky) ?: continue; val d = nearest(p, before); if (d >= UNLIKE) return p; if (d > far) { far = d; best = p } }
        return best ?: standIn(seed + stage, sky) // The stand-in is never reached: the tests ask each of them.
    }

    /** One throw; null when it does not stand. */
    fun attempt(seed: Int, stage: Int, k: Int, sky: Sky = Skies.of(seed, stage), fork: Boolean = false): Page? = if (fork && sky == Sky.Night) null else Maker(seed, stage, Random(seed * 7919L + stage * 104729L + k * 1299709L), Random(seed * 6151L + stage * 15013L + k / SAME * 3571L), if (fork) min(1 + k / FORK_EASIER, 2) else k / EASIER, sky, fork).make()

    /** One of the expeditions left to right, as far as its highest ledge, as a mountain of Free Climb; under [sky], and by night the one that is climbed by lantern. */
    fun standIn(seed: Int, sky: Sky? = null): Page {
        val of = if (sky == null) STAND else STAND.filter { (Idea.Night in Pages.all[it.first - 1].level.ideas) == (sky == Sky.Night) }
        val (id, n) = of[Math.floorMod(seed, of.size)]; val p = Pages.all[id - 1]; val v = p.level; fun P3.flip() = P3(-x, y, z)
        val legs = v.legs.take(n); val end = v.ledge(legs.last().goal).at; val near = v.peaks.minByOrNull { kotlin.math.abs(it.tip.x - end.x) }
        val w = Level(0, NAME, v.ideas, sky ?: v.sky, seed, v.ledges.map { LedgeSpec(it.key, it.at.flip(), it.out.flip(), it.ground) },
            v.peaks.map { val t = if (it === near) P3(end.x, max(it.tip.y, end.y + PEAK), it.tip.z) else it.tip; Peak(t.flip(), -it.footX, it.footZ, it.radius) }, legs, 150f, null, v.haul)
        return Page(w, p.red, p.wrong, p.shut, p.windy, p.zips, p.palms, p.far, p.pays.filter { it.leg < n }, p.dear.filter { it.leg < n }, p.slack)
    }
    /** Throws that keep to the ideas the seed drew first: or those easy to place would crowd out the others. */
    private const val SAME = 15
    /** Throws for a mountain with a fork: it is rarer. A mountain with a story starts with one idea less, for the story is its idea; after [FORK_EASIER] throws it has another less and one flag less, and never fewer. */
    /** Rows whose first mountain has a fork at the first throw, and at three or more of the next twenty: a story that is played again must not go without its choice. */
    val STORY = intArrayOf(66680, 26757, 82676, 70083, 26650, 78462)
    const val FORK_THROWS = 300; private const val FORK_EASIER = 60
    /** After so many throws one idea is left out, after twice as many another and a flag: before a stand-in is taken. */
    private const val EASIER = 30
    const val NAME = "Free Climb"
    /** How far a peak goes up over the ledge before it, metres. */
    const val PEAK = 0.12f
    /** Expeditions, and how many of their legs lead to the top. */
    private val STAND = listOf(2 to 4, 5 to 4, 7 to 3, 4 to 4)
}

/** The way's ledges in order, the camp first. */
internal fun way(p: Page) = listOf(p.level.camp.at) + p.level.legs.flatMap { it.way }.map { p.level.ledge(it).at }
/** How far the ledges of two mountains are from each other on average, the one mirrored or not, metres; ways of different length are 1 apart. */
internal fun apart(a: List<P3>, b: List<P3>): Float { if (a.size != b.size) return 1f; return listOf(1f, -1f).minOf { m -> a.indices.map { a[it].to(P3(b[it].x * m, b[it].y, b[it].z)) }.average().toFloat() } }

/**
 * How long Free Climb may look for one mountain before it takes a proven one. Safe: [throws] 60-120, [waited] 2-4, [ahead] 8-20.
 * The rock is made after it, so nobody who waits may wait all of the ten seconds for this.
 */
internal data class Patience(
    val throws: Int = 100,
    /** Seconds while somebody waits, and while it is looked for quietly during the climb before. */
    val waited: Float = 3f, val ahead: Float = 15f,
) {
    fun over(seconds: Float, wanted: Boolean) = seconds >= if (wanted) waited else ahead
}

/**
 * The skies of a row of mountains (one seed, the stages counting up): never the same twice running, one night among the
 * first [FIRST], then one in every [EVERY], and storms from stage [STORM].
 */
internal object Skies {
    const val FIRST = 3; const val EVERY = 4; const val STORM = 8
    private val DAY = listOf(Sky.Dawn, Sky.Noon, Sky.Dusk)
    fun of(seed: Int, stage: Int): Sky {
        var was: Sky? = null; var night = 0; var from = 1
        for (n in 1..max(1, stage)) {
            if (n == from) { val long = if (n == 1) FIRST else EVERY; val last = night; night = from + dice(seed, n, 1).nextInt(long); if (last > 0 && night == last + 1) night++; from += long }
            was = if (n == night) Sky.Night else (if (n >= STORM) DAY + Sky.Storm + Sky.Storm else DAY).filter { it != was }.random(dice(seed, n, 2))
        }
        return was!!
    }
    private fun dice(seed: Int, n: Int, what: Int) = Random(seed * 15485863L + n * 32452843L + what * 49979687L)
}

/** The shape of one piece's rope, metres: how far it runs and rises, and how deep in the face it may end. */
private class Piece(val run: ClosedFloatingPointRange<Float>, val rise: ClosedFloatingPointRange<Float>, val z: ClosedFloatingPointRange<Float> = 0.02f..0.23f) {
    val run0 = run.start; val run1 = run.endInclusive; val rise0 = rise.start; val rise1 = rise.endInclusive; val z0 = z.start; val z1 = z.endInclusive
}

private class Maker(private val seed: Int, private val stage: Int, private val r: Random, /** Draws the ideas only. */ private val mix: Random, /** How much is left out. */ private val less: Int, private val sky: Sky,
                    /** Whether one leg is a [fork]. */ private val forks: Boolean = false) {
    private val tu = Tuning(); private val b = Bounds(); private val s = Stage.of(stage)
    /** A coil as a multiple of the way. A story's choice never fails for want of rope. */
    private val slack = if (forks) max(s.slack, KIND) else s.slack
    private val part = Check(tu, b, whole = false)
    /** Which leg is the fork, from 0; and its other way. */
    private var forkAt = -1; private val pays = ArrayList<Other>()
    private val ledges = ArrayList<LedgeSpec>(); private val legs = ArrayList<Leg>()
    private val red = ArrayList<Pair<String, String>>(); private val zips = HashSet<Pair<String, String>>(); private val palms = HashSet<Pair<String, String>>()
    /** Toward the side the way is winding to. */
    private var side = if (r.nextBoolean()) 1 else -1
    private var haul: Haul? = null
    /** The last goal while its leg is made: the top of the mountain. */
    private var top: String? = null
    /** How high a ledge may be now, so that the legs still to come can climb. */
    private var cap = TOP
    private fun pick(v: ClosedFloatingPointRange<Float>) = pick(v.start, v.endInclusive)
    private fun pick(from: Float, to: Float) = cm(from + r.nextFloat() * (to - from))
    private fun cm(v: Float) = Math.round(v * 100) / 100f

    /** The mountain as far as it is made. */
    private fun page(all: Set<Idea>, sky: Sky, day: Float, peaks: List<Peak> = peaks()) = Page(Level(0, Free.NAME, all, sky, seed * 31 + stage, ledges.toList(), peaks, legs.toList(), day, null, haul), red.toList(), emptyList(), emptyList(), emptyList(), zips.toSet(), palms.toSet(), pays = pays.toList())
    private var ideas = emptySet<Idea>()

    fun make(): Page? {
        val ideas = ideas(); this.ideas = ideas.toSet(); val order = order(ideas)
        // Never the first leg, for the camp stands far to one side; nor the last: the story's picture is for the top.
        if (forks) forkAt = (1 until order.size - 1).filter { order[it] == null }.randomOrNull(r) ?: return null
        ledges += spec("camp", P3(-side * pick(.22f..0.30f), pick(.09f..0.12f), pick(.14f..0.18f)))
        if (!legs(order, 0)) return null
        val all = ideas.toSet()
        fun page() = page(all, sky, day())
        // The rock is dear to ask: only for a mountain that stands without it, and once more if its decoys are in the way.
        val check = Check(tu, b); if (check.first(page()) != null) return null
        val bare = ledges.size
        repeat(s.decoys) { n -> for (t in 0 until DECOY_TRIES) { ledges += decoy("decoy${n + 1}") ?: continue; if (check.first(page()) == null) break; ledges.removeAt(ledges.size - 1) } }
        if (!clear(page())) { if (ledges.size == bare) return null; while (ledges.size > bare) ledges.removeAt(ledges.size - 1); if (!clear(page())) return null }
        return page()
    }

    /** Leg [i], just made, passes; where somebody led astray would lack rope for the way on, its coil grows a little. */
    private fun stands(i: Int): Boolean {
        for (k in 0..MORE) {
            val f = part.first(page(ideas, Sky.Noon, 0f, emptyList())) ?: return true
            val l = legs[i]; if (k == MORE || l.coil <= STUB || !f.stray) return false
            legs[i] = Leg(l.goal, cm(l.coil * GROW), l.way, l.flag, l.basket, l.sky, l.fork)
        }
        return false
    }
    private var steps = 0
    private val eyes = b.eyes
    /** The ropes so far, as the player sees them from each of [Bounds.eyes] in turn. */
    private val drawn = ArrayList<Seen>()
    /** Pictures of ropes thrown away, to be used again. */
    private val spare = ArrayList<Seen>(); private val curve = Curve(tu)
    /** Hangs a rope from the last ledge to [l] in the picture; false, and nothing hung, when it would cross another there, run behind a ledge, or [l] would hide one. */
    private fun draw(l: LedgeSpec, rope: Boolean, a: LedgeSpec = ledges.last()): Boolean {
        val from = drawn.size
        ledges += l // [hop] adds it for good when all is well.
        val ok = hangs(a, l, rope); ledges.removeAt(ledges.size - 1)
        if (!ok) while (drawn.size > from) spare += drawn.removeAt(drawn.size - 1)
        return ok
    }
    private fun hangs(a: LedgeSpec, l: LedgeSpec, rope: Boolean): Boolean {
        if (rope) curve.set(a.at, l.at, rim(a.at, a.out, a === ledges[0], l.at, tu), rim(l.at, l.out, false, a.at, tu))
        val name = a.key to l.key; val old = drawn.size
        for ((n, e) in eyes.withIndex()) {
            if (rope) {
                val s = if (spare.isEmpty()) Seen() else spare.removeAt(spare.size - 1); s.set(name, curve, e); drawn += s
                for (i in n until old step eyes.size) if (s.crosses(drawn[i])) return false
                if (s.gone { x, y, z -> ledges.over(name, x, y, z, e, tu) } > DIPPED) return false
            }
            for (i in n until old step eyes.size) { val d = drawn[i]; if (d.gone { x, y, z -> ledges.over(d.rope, x, y, z, e, tu, ledges.size - 1) } > DIPPED) return false }
        }
        return true
    }
    /** The legs from [i] on. One that finds no room is thrown again; if that does not help, the one before it is. */
    private fun legs(order: List<Idea?>, i: Int): Boolean {
        if (i == order.size) return true
        val n = ledges.size; val was = side; val redWas = red.size; val zipWas = zips.toSet(); val palmWas = palms.toSet(); val haulWas = haul; val paysWas = pays.size
        repeat(LEG_TRIES) {
            if (++steps > STEPS) return false
            cap = TOP - (i + 1 until order.size).sumOf { (if (it == forkAt) STONE else rise(order[it])).toDouble() }.toFloat()
            if (leg(i, order[i], i == order.size - 1) && stands(i) && legs(order, i + 1)) return true
            while (ledges.size > n) ledges.removeAt(ledges.size - 1); while (drawn.isNotEmpty() && ledges.none { it.key == drawn.last().rope.second }) spare += drawn.removeAt(drawn.size - 1); while (legs.size > i) legs.removeAt(legs.size - 1); while (red.size > redWas) red.removeAt(red.size - 1); while (pays.size > paysWas) pays.removeAt(pays.size - 1)
            zips.clear(); zips += zipWas; palms.clear(); palms += palmWas; haul = haulWas; side = was
        }
        return false
    }

    /** Every rope of the way hangs clear of the rock and in sight, and whoever stands on a ledge of the way is seen. One that is too steep may meet it: it springs back, which says the same. */
    private fun clear(p: Page): Boolean {
        val s = Shape(p.level) // Dear to make: one for all four questions.
        return dips(p, tu, p.ropes - p.red.toSet(), s).values.all { it < SPARE } && buried(p, tu, b, s, FACETS).isEmpty() && hidden(p, b.eye, s = s, near = FACETS).isEmpty() && hidden(p, b.fitted(p.level), listOf(p.level.summit.key), s, FACETS).isEmpty()
    }

    private fun ideas(): List<Idea> {
        val out = ArrayList<Idea>()
        // Night is climbed by lantern, and by day nobody lights one.
        if (sky == Sky.Night) out += Idea.Night
        for (i in Idea.entries.shuffled(mix)) if (i != Idea.Night && !(forks && (i == Idea.Palm || i == Idea.Ice)) && out.size < max(1, min(s.ideas - less, if (!forks) 9 else if (less > 1) 1 else QUIET))) {
            val clash = stage < NIGHT_ICE && i == Idea.Ice && Idea.Night in out
            if (!clash) out += i
        }
        return out
    }

    /** Which idea each leg teaches: the haul at the camp, the ride down before the last climb, which ends on top. */
    private fun order(ideas: List<Idea>): List<Idea?> {
        val mid = ArrayList<Idea?>(ideas.filter { it != Idea.Haul && it != Idea.Zip }); val ends = ideas.count { it == Idea.Haul || it == Idea.Zip }
        while (mid.size + ends < s.flags - max(0, less - 1)) mid += null
        mid.shuffle(r); if (Idea.Zip in ideas) mid.add(r.nextInt(mid.size), Idea.Zip)
        return (if (Idea.Haul in ideas) listOf(Idea.Haul) else emptyList()) + mid
    }

    private fun spec(key: String, at: P3, ground: Ground = Ground.Rock) = LedgeSpec(key, at, P3(at.x, 0f, at.z + 0.45f).unit(), ground)

    private fun leg(i: Int, idea: Idea?, last: Boolean): Boolean {
        if (i == forkAt) return fork(i)
        top = if (last) goal(i) else null
        val start = ledges.last(); val goal = goal(i); val room = cap - start.at.y; val from = ledges.size
        val ok = when (idea) {
            Idea.Palm -> if (room > .33f) hop(goal, LIFT) else hop(goal, RIDE)
            Idea.Wind -> hop(goal, BRIDGE)
            Idea.Ice -> stair(i, goal, if (r.nextInt(3) == 0) 3 else 2)
            Idea.Night -> stone(i, goal, DARK)
            Idea.Zip -> (start.at.y > .30f || stone(i, "launch", HOP)) && hop(goal, ZIP)
            else -> if (cap - start.at.y < STONE || !last && r.nextInt(4) == 0) hop(goal, HOP) else stone(i, goal, HOP)
        }
        if (!ok) return false
        val way = ledges.drop(from).map { it.key }; val hops = (listOf(start) + ledges.drop(from)).zipWithNext()
        if (idea == Idea.Zip) hops.last().let { zips += it.first.key to it.second.key }
        if (idea == Idea.Palm) { palms += start.key to goal; if (idea == Idea.Palm && room > .33f) red += start.key to goal }
        val ropes = hops.map { Hang.length(it.first.at, it.second.at, tu) }; val sum = ropes.sum()
        val coil = when (idea) { Idea.Palm -> STUB; Idea.Ice -> max(ropes.max() * b.iceSlack, min(sum * ICE_SHARE, sum - .02f)); else -> sum * slack }
        if (idea == Idea.Haul) haul = Haul(goal, start.key)
        legs += Leg(goal, kotlin.math.ceil(coil * 100 - .01f) / 100f, way, basket = idea == Idea.Haul); return true
    }

    /** What a leg climbs at least, metres. */
    private fun rise(idea: Idea?) = when (idea) { null -> .08f; Idea.Haul, Idea.Night -> .17f; Idea.Ice -> .10f; Idea.Wind -> .02f; else -> 0f }
    private fun goal(i: Int) = "flag${i + 1}"
    /** Two hops, the second turning back, with the direct rope too steep. */
    private fun stone(i: Int, goal: String, first: Piece): Boolean {
        val a = ledges.last(); if (!hop("step${i + 1}", first)) return false
        side = -side
        return hop(goal, HOP) { steep(a.at, it) >= tu.climbLimit * b.steepBy }.also { if (it) red += a.key to goal }
    }
    /** A ledge to each side and the goal over the middle: two ropes either way, as long and as steep as each other. */
    private fun fork(i: Int): Boolean {
        val s0 = ledges.last(); val a = s0.at; val most = tu.climbLimit * b.climbShare; val n = ledges.size; val goal = goal(i); top = null
        fun edge(z: Float, of: Float) = tan(Math.toRadians(of.toDouble())).toFloat() * (b.eye.z - z)
        for (t in 0 until FORK_TRIES) {
            val dx = pick(.12f, .26f); val y = cm(a.y + pick(HOP.rise0, HOP.rise1)); val z = pick(.02f, .23f)
            val p = P3(cm(a.x + side * dx), y, z); val q = P3(cm(a.x - side * (dx + pick(-.03f, .03f))), cm(y + pick(-.02f, .02f)), cm(z + pick(-.03f, .03f)))
            val g = P3(cm(a.x + pick(-.05f, .05f)), cm(y + pick(HOP.rise0, HOP.rise1)), pick(.02f, .23f))
            if (abs(p.x) > edge(p.z, b.wide) || abs(q.x) > edge(q.z, b.wide) || abs(g.x) > edge(g.z, b.aside) || g.y > cap || steep(a, g) < tu.climbLimit * b.steepBy) continue
            val steeps = floatArrayOf(max(steep(a, p), steep(p, g)), max(steep(a, q), steep(q, g))); if (steeps.max() > most || steeps.max() > steeps.min() * (1f + b.even)) continue
            val long = floatArrayOf(Hang.length(a, p, tu) + Hang.length(p, g, tu), Hang.length(a, q, tu) + Hang.length(q, g, tu)); if (long.max() > long.min() * (1f + b.even)) continue
            val kp = "step${i + 1}"; val kq = "fork${i + 1}"; val lp = spec(kp, p); val lq = spec(kq, q); val lg = spec(goal, g)
            val hung = drawn.size
            if (fits(p, true, kp) && draw(lp, true)) {
                ledges += lp
                if (fits(q, true, kq) && draw(lq, true, s0)) {
                    ledges += lq
                    if (fits(g, true, goal) && draw(lg, true, lp) && draw(lg, true, lq)) {
                        ledges += lg; red += s0.key to goal; pays += Other(i, listOf(kq, goal))
                        legs += Leg(goal, kotlin.math.ceil(long.max() * slack * 100 - .01f) / 100f, listOf(kp, goal), fork = kq); return true
                    }
                }
            }
            while (ledges.size > n) ledges.removeAt(ledges.size - 1); while (drawn.size > hung) spare += drawn.removeAt(drawn.size - 1)
        }
        return false
    }
    private fun stair(i: Int, goal: String, hops: Int): Boolean {
        for (h in 1 until hops) if (!hop("ice${i + 1}$h", STAIR, Ground.Ice)) return false
        return hop(goal, STAIR)
    }
    private fun steep(p: P3, q: P3) = Hang.steepest(p, q, tu)

    /** Puts the next ledge where [p] allows and nothing is in the way; turns round at the mountain's edge. */
    private fun hop(key: String, p: Piece, ground: Ground = Ground.Rock, and: (P3) -> Boolean = { true }): Boolean {
        val a = ledges.last().at
        for (t in 0 until HOP_TRIES) {
            val run = pick(p.run0, p.run1); val z = pick(p.z0, p.z1); val dz = z - a.z; if (run * run <= dz * dz) continue
            val dx = sqrt(run * run - dz * dz); val edge = tan(Math.toRadians((if (key.startsWith("flag")) b.aside else b.wide).toDouble())).toFloat() * (b.eye.z - z)
            var x = cm(a.x + side * dx); if (abs(x) > edge) { x = cm(a.x - side * dx); if (abs(x) > edge) continue }
            val y = cm(a.y + pick(p.rise0, p.rise1)); if (y < LOW || y > cap || key == top && y < ledges.maxOf { it.at.y } + b.over) continue
            val at = P3(x, y, z); if (!fits(at, true, key) || !and(at)) continue
            if (p !== ZIP && p !== LIFT && p !== RIDE && steep(a, at) > tu.climbLimit * b.climbShare) continue
            if (!draw(spec(key, at, ground), p !== LIFT && p !== RIDE)) continue
            side = if (x > a.x) 1 else -1; if (x * side > edge * TURN) side = -side
            ledges += spec(key, at, ground); return true
        }
        return false
    }
    private fun fits(at: P3, needed: Boolean, key: String = ""): Boolean {
        if (needed && (b.eye.to(at) > b.reach || b.away(at) > (if (key.startsWith("flag")) b.aside else b.wide) || b.under(at) > b.low || b.hides(spec("", at), false, tu) > b.lip)) return false
        val look = (at - b.eye).unit(); return ledges.all { it.at.to(at) >= b.apart && angle(b.eye, look, it.at) >= b.look }
    }

    /** Snow where a step would be welcome, or a high ledge that no rope leaves for the last flag. */
    private fun decoy(key: String): LedgeSpec? {
        val goal = ledges.first { it.key == legs.last().goal }; val most = goal.at.y - LESS; if (most <= .25f) return null
        val at = P3(pick(-EDGE..EDGE), pick(.25f..most), pick(.05f..0.22f)); if (!fits(at, false)) return null
        return if (r.nextBoolean()) spec(key, at, Ground.Snow) else if (steep(at, goal.at) > tu.climbLimit * b.steepBy) spec(key, at) else null
    }

    /** Two or three, close behind the highest ledges of the left, the middle and the right. */
    private fun peaks(): List<Peak> {
        val out = ArrayList<Peak>()
        for (side in listOf(-EDGE..-.14f, -.14f..0.14f, .14f..EDGE)) {
            val l = ledges.filter { it.at.x in side }.maxByOrNull { it.at.y } ?: continue
            val x = cm(l.at.x * .9f); val z = cm((l.at.z - BEHIND).coerceIn(-.10f, 0f)); out += Peak(P3(x, l.at.y + Free.PEAK, z), x, -.08f, .22f)
        }
        return out
    }

    /** Daylight: what stringing and climbing take at a steady pace, times the stage's share. */
    private fun day(): Float {
        var t = 20f; var at = ledges[0].at
        for (l in legs) { for (k in l.way) { val q = ledges.first { it.key == k }.at; t += STRING + Hang.length(at, q, tu) / WALK; at = q }; t += PARTY; if (l.basket) t += HAUL }
        return Math.round(t * s.day).toFloat()
    }

    private companion object {
        /** Ideas beside a story at most, and its least [slack]. */ const val QUIET = 2; const val KIND = 1.18f
        /** The stage from which night and ice meet. */
        const val NIGHT_ICE = 8
        const val EDGE = 0.36f; /** From this share of the way to the edge of the view it turns back. */ const val TURN = 0.7f; const val LOW = 0.05f; const val TOP = 0.62f
        /** How far a rope may dip into the rock's shape: Tuning.rockDip less what the facets may add. */
        const val SPARE = 0.004f
        /** How far from the shape a look must pass to be free: the finished facets stand out as much, metres. */
        const val FACETS = 0.006f
        /** How far behind the middle of a ledge its peak stands. */
        const val BEHIND = 0.14f
        /** A decoy stays this far under the last flag: a ledge as high as the end and without a flag reads as "why do they stop here?". */
        const val LESS = 0.10f
        /** Two hops, the direct rope too steep, climb this much. */
        const val STONE = 0.20f
        /** A coil grows so many times at most, by this much. */
        const val MORE = 4; const val GROW = 1.1f
        const val HOP_TRIES = 60; const val FORK_TRIES = 400; const val LEG_TRIES = 4; const val STEPS = 120; const val DECOY_TRIES = 12
        /** A palm's leg: rope for nothing, not even a peg. An ice stair: rope for part of the way. */
        const val STUB = 0.05f; const val ICE_SHARE = 0.68f
        val HOP = Piece(.20f..0.32f, .07f..0.14f); val DARK = Piece(.22f..0.34f, .08f..0.16f, .01f..0.06f); val BRIDGE = Piece(.46f..0.55f, 0f..0.10f, .10f..0.23f)
        val STAIR = Piece(.24f..0.36f, .04f..0.13f, .08f..0.23f); val ZIP = Piece(.30f..0.70f, -.25f..-.12f, .10f..0.23f)
        val LIFT = Piece(.10f..0.25f, .33f..0.42f, .10f..0.23f); val RIDE = Piece(.40f..0.55f, 0f..0.08f, .12f..0.23f)
        /** Seconds: stringing a rope, the file behind the first, the basket; and walking, metres a second. */
        const val STRING = 6f; const val PARTY = 8f; const val HAUL = 15f; const val WALK = 0.06f
    }
}
