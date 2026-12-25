package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * People at their first crossing: how long from Next until the rope is tied, and how many let it go at a wrong place first. The rules are [Crossing] as it ships, in
 * made-up rooms, and the dots of [Trail] as they ship. `ALSO=app/src/pc/java/com/jamesashley/expedition/play/CrossFirst.kt bash tools/studio/across.sh CrossFirst`, about a minute.
 * SIGNS="trail point call": only these signs from the first second; SIGNS=none: none. Unset: none and all three, one after the other. ROOMS=200.
 *
 * What the people are like is assumed, not measured; only the headset can prove it:
 *  - they think 1.5 to 3.5 s before each try, and know that a rope is pinched at its end and pulled;
 *  - half of them see by themselves that it goes to the flag, once the flag is within 45 degrees of their look. Nobody looks round for it unasked;
 *  - who does not know pulls 15 to 35 cm to where they look, and lets go: a wrong place;
 *  - the hand of light is noticed after 1 to 2 s, followed with the eyes to the flag, and copied; one copy in five is let go half way;
 *  - the trail: 7 of 10 notice it, 0.4 to 1.4 s after a dot is within 25 degrees of their look; they look from dot to dot, never at one more than 35 degrees on; one in
 *    seven gives up when it leads behind them; 9 of 10 of those who reach the flag know what is wanted;
 *  - the six who point: 5 of 10 notice, after 1 to 2.5 s, and turn there give or take 20 degrees; 6 of 10 then know;
 *  - the flag that calls: 6 of 10 hear from where, 0.3 to 1.3 s after its first call; from behind 3 of 10 of these turn the wrong way first, 2 s; 6 of 10 then know.
 */
class CrossFirst {
    private class Told(val room: Int, val t: Float, val by: Crossing.By, val hint: Float, val tries: Int, val wrong: Boolean, val hidden: Boolean, val length: Float)
    private class Place(val way: Way, val eye: P3, val room: Int)

    private class Person(val c: Crossing, var eye: P3, val sits: Boolean, val hands: Boolean, val rnd: Random, val signs: Set<String>) {
        private var look = (P3(c.ex, c.ey, c.ez) - eye).unit(); private var hand = eye + P3(.15f, -.4f, -.25f); private val d = Doing(); private var shut = false; private var help = 0f; private val trail = Trail().also { it.begin() }
        var hint = -1f; var tries = 0; var wrong = false; var hidden = false
        private val end get() = P3(c.ex, c.ey, c.ez); private val goal get() = c.way.end; private val over get() = c.phase >= Crossing.Phase.Flies
        private fun chance(p: Float) = rnd.nextFloat() < p
        private fun between(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()

        private fun frame() {
            d.seen[1] = hands; d.x[1] = hand.x; d.y[1] = hand.y; d.z[1] = hand.z; d.closed[1] = hands && shut; d.closed[2] = !hands && shut; c.step(DT, eye, look, d)
            if ("trail" in signs) trail.step(DT, eye, look, end, P3(c.way.land.x, (c.way.land.y + goal.y) / 2, c.way.land.z), !over)
            if (c.help) { help += DT; if (hint < 0f) hint = c.time } else help = 0f
        }
        private fun turn(to: P3) { look = (look + ((to - eye).unit() - look) * (DT / .15f)).unit() }
        private fun wait(s: Float, stop: () -> Boolean = { false }) { var t = 0f; while (t < s && !over && !stop()) { frame(); t += DT } }
        private fun gaze(to: () -> P3, s: Float) { var t = 0f; while (t < s && !over) { turn(to()); frame(); t += DT } }
        /** The hand goes to [to], and they after it on foot when it is out of reach; from the chair, or under a rope that hangs too high, it points there. */
        private fun reach(to: () -> P3, most: Float, near: Float) { var t = 0f
            while (t < most && !over) { val q = to(); turn(q); val sh = eye + P3(0f, -.2f, 0f); val v = q - sh; val far = v.len() > .65f; val under = hypot(v.x, v.z) < .25f; val want = if (far) sh + v.unit() * .6f else q
                if (far && !sits && !under) { val s = P3(v.x, 0f, v.z).unit() * (.9f * DT); eye = eye + s; hand = hand + s }
                val m = want - hand; hand = if (m.len() < 1.2f * DT) want else hand + m.unit() * (1.2f * DT); frame(); t += DT
                if (Tour.angle(eye, look, q) < 5f && (hand.to(q) < near || (sits || under) && far && m.len() < .02f)) return } }
        /** Degrees, level, from the look to the flag. */
        private fun aside() = Tour.angle(P3.ZERO, P3(look.x, 0f, look.z), P3(goal.x - eye.x, 0f, goal.z - eye.z))
        private fun sees() = aside() < VIEW

        /** One try; [share]: how much of the way to the flag they carry it, or, not knowing, metres. */
        private fun attempt(knows: Boolean, share: Float) { tries++
            if (hands) { reach({ end }, 6f, .05f); wait(.15f); shut = true; wait(.2f) } else { gaze({ end }, .5f); shut = true; wait(.2f) }
            if (c.phase != Crossing.Phase.Held) { shut = false; wait(.4f); return }
            val a = end; val stop = a + (if (knows) goal - a else P3(look.x, .1f, look.z).unit()) * share
            if (hands) { reach({ stop }, 8f, if (knows && share == 1f) .2f else .05f); wait(.3f) } else gaze({ stop }, if (share == 1f) 1.1f else .6f)
            shut = false; wait(.6f); if (!over && !knows && tries == 1) wrong = true
        }
        /** The dot farthest along the trail that they can see from where they look, or null. */
        private fun dot(within: Float): P3? { for (i in trail.n - 1 downTo 0) { val q = P3(trail.at[i * 3], trail.at[i * 3 + 1], trail.at[i * 3 + 2]); if (trail.size[i] > 0f && Tour.angle(eye, look, q) <= within) return q }; return null }
        /** From dot to dot until the flag is in view; false: they have lost it. */
        private fun follow(): Boolean { var t = 0f; var none = 0f; val behind = aside() > 100f; val patient = !behind || !chance(1 / 7f)
            while (!over && t < 6f) { if (aside() < 20f) return true; if (!patient && t > .8f) return false; val q = dot(35f); if (q == null) { none += DT; if (none > 1.5f) return false } else { none = 0f; look = (look + ((q - eye).unit() - look) * (DT / .35f)).unit() }; frame(); t += DT }; return false }
        /** The signs they notice, the first one first, until the flag is in view and they know. The time they think runs on meanwhile. True: they know. */
        private fun notice(): Boolean {
            val seen = ArrayList<Pair<Float, String>>()
            if ("trail" in signs && chance(.7f)) { var t = 0f; while (dot(25f) == null && t < 3f) { frame(); t += DT }; seen += c.time + between(.4f, 1.4f) to "trail" }; if ("point" in signs && chance(.5f)) seen += between(1f, 2.5f) to "point"; if ("call" in signs && chance(.6f)) seen += FIRST_CALL + between(.3f, 1.3f) to "call"
            seen.sortBy { it.first }
            for ((at, what) in seen) { wait(at - c.time); if (over) return false
                val behind = aside() > 100f; if (what == "trail") { if (follow() && chance(.9f)) return true; continue }
                // Somebody who has turned the wrong way looks there, finds nothing and turns back.
                if (what == "call" && behind && chance(.3f)) { val w = eye * 2f - goal; gaze({ P3(w.x, goal.y, w.z) }, 2f) }
                if (!sees()) { val off = if (what == "point") between(-20f, 20f) * RAD else 0f; val v = goal - eye; val to = eye + P3(v.x * kotlin.math.cos(off) - v.z * kotlin.math.sin(off), v.y, v.x * kotlin.math.sin(off) + v.z * kotlin.math.cos(off)); gaze({ to }, .3f + aside() / 90f) }
                if (sees() && chance(.6f)) return true }
            return false
        }
        fun play() {
            hidden = !sees(); val think = between(1.5f, 3.5f); val smart = chance(.5f); val told = notice(); wait(think - c.time); var knows = told
            while (!over) {
                if (c.help) { val until = between(1f, 2f); wait(until - help) { !c.help }; if (over) break; if (!c.help) continue
                    gaze({ end }, .4f); gaze({ goal }, .8f); knows = true; attempt(true, if (chance(.2f)) .5f else 1f) }
                else { val k = knows || smart && sees(); attempt(k, if (k) 1f else between(.15f, .35f)) }
                if (!over) wait(if (c.help) .3f else between(1.5f, 3.5f)) { c.help }
            }
        }
    }

    private fun furnished(seed: Int): FloatArray {
        val rnd = Random(seed); fun r(a: Float, b: Float): Float { return a + rnd.nextFloat() * (b - a) }
        val s = Soup(); fun p(x: Float, y: Float, z: Float): Vector3 { return Vector3(x, y, z) }
        val half = r(1f, 3f); s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
        repeat(6) { s.box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) }; return s.result()
    }
    /** Every room with a second place, as somebody of this height finds it. */
    private fun places(sits: Boolean): List<Place> = (0..ROOMS).mapNotNull { i ->
        val tris = if (i == ROOMS) Rooms.virtual() else furnished(i); val eye = P3(0f, if (sits) 1.15f else 1.65f, 0f); val room = Furniture(tris, emptyList(), eye); val flags = Flags().also { it.take(room) }.all; val e = 1 + i % 7
        val s = Camps.suggest(Ground(tris, eye.x, eye.y, eye.z), eye, 0f, Camps.Asks(Levels.of(e))).stand; val l = Levels.of(e).placed(s.foot, s.yaw); val from = l.ledge(l.legs.last().goal).at + P3(0f, .12f, 0f)
        Ways.pick(room, flags, from, s.foot, null, eye, (from - eye).unit(), sits, Camps.Asks(Levels.of(e + 1)))?.let { Place(it, eye, i) }
    }

    @Test fun firstCrossing() {
        val all = setOf("trail", "point", "call"); val asked = System.getenv("SIGNS")?.split(' ')?.filter { it in all }?.toSet()
        println("hint after ${Across.HELP} s, the six throw after ${Across.THROW} s, $ROOMS made-up rooms and the virtual one")
        println("| Signs | Who | Crossings | Tied, middle | 9 of 10 | Latest | Let go at a wrong place first | Flag out of view at first | Hint came to | The six threw |"); println("|---|---|---|---|---|---|---|---|---|---|")
        val ways = listOf(false, true).associateWith { places(it) }
        for (signs in asked?.let { listOf(it) } ?: listOf(emptySet(), all)) { val whole = ArrayList<Told>()
            for (sits in listOf(false, true)) for (hands in listOf(true, false)) {
                val told = ways.getValue(sits).map { p -> val c = Crossing(p.way); val who = Person(c, p.eye, sits, hands, Random(1000 + p.room), signs); who.play(); Told(p.room, c.time, c.by, who.hint, who.tries, who.wrong, who.hidden, p.way.length) }
                row(signs, "${if (sits) "chair" else "foot"}, ${if (hands) "hands" else "look"}", told); whole += told
            }
            row(signs, "all", whole); assertTrue("somebody never gets across", whole.all { it.t < 60f })
            for (z in whole.sortedByDescending { it.t }.take(3)) println("    room ${z.room}: %.1f s by ${z.by}, ${z.tries} tries, hint at %.1f, rope %.1f m".format(z.t, z.hint, z.length))
        }
    }
    private fun row(signs: Set<String>, who: String, a: List<Told>) { val t = a.map { it.t }.sorted(); fun q(p: Float) = t[((t.size - 1) * p).toInt()]
        println("| ${if (signs.isEmpty()) "none" else signs.joinToString(" ")} | $who | ${a.size} | %.1f s | %.1f s | %.1f s | ${a.count { it.wrong }} | ${a.count { it.hidden }} | ${a.count { it.hint >= 0f }} | ${a.count { it.by == Crossing.By.Six }} |".format(q(.5f), q(.9f), q(1f))) }

    private companion object { /** Seconds from the rope's appearing to the flag's first call (Passage.FIRST_CALL). */ const val FIRST_CALL = 0.3f; const val DT = 1 / 72f; const val VIEW = 45f; const val RAD = .0174533f; val ROOMS = (System.getenv("ROOMS") ?: "200").toInt() }
}
