package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Plinth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The cards beside a mountain, judged by the triangles that are drawn and not by the picture CardSpot decides by: every expedition, and
 * Free Climb's mountains (FREE of them, 24 here, 200 by hand), on a table, a wall and a cloud, near and far (from 0.63 m), seated and
 * standing, turned up to 35 degrees either way from the player, for both hands. The mountains are shared out over four classes
 * ([CardSpotTest], [CardSpotSecondTest], [CardSpotThirdTest], [CardSpotFourthTest]), so that no one of them holds up a build for long.
 */
abstract class CardSpotCases(private val part: Int) {
    private class Tally { val worst = Collections.synchronizedList(ArrayList<Float>()); val over = Collections.synchronizedList(ArrayList<Float>()); val faults = Collections.synchronizedList(ArrayList<String>()); val ms = Collections.synchronizedList(ArrayList<Float>()); val low = AtomicInteger(); val sides = AtomicInteger() }

    @Test fun test_cards_are_clear_of_rock_party_and_the_rim_of_the_view() {
        val n = System.getenv("FREE")?.toInt() ?: 24; val result = Tally(); val menu = Tally(); val hint = Tally(); val diary = Tally()
        val pool = Executors.newFixedThreadPool(4); val broken = Collections.synchronizedList(ArrayList<Throwable>())
        val jobs = (Levels.all.map { { it } } + (0 until n).map { i -> { Levels.free(i, 1 + i % 10) } }).filterIndexed { i, _ -> i % PARTS == part }
        for (job in jobs) pool.execute { try { val v = job(); all(v, result, menu, hint, diary) } catch (t: Throwable) { broken += t } }
        pool.shutdown(); assertTrue(pool.awaitTermination(30, TimeUnit.MINUTES)); broken.firstOrNull()?.let { throw it }
        for ((name, t) in listOf("result" to result, "menu" to menu, "hint" to hint, "diary" to diary)) {
            t.worst.sort(); t.ms.sort(); fun at(k: Float) = Math.toDegrees(t.worst[((t.worst.size - 1) * k).toInt()].toDouble()).toInt()
            println("$name: ${t.worst.size} places, ${t.faults.size} with a fault; far corner from what is looked at: half ${at(.5f)}, nine of ten ${at(.9f)}, 99 of 100 ${at(.99f)}, worst ${at(1f)} degrees; rock behind %.0f%% of the card in the mean; below ${t.low.get()}, on the hand's side ${t.sides.get()}; %.1f ms, worst %.1f".format(t.over.average() * 100, t.ms.average(), t.ms.last()))
            t.faults.groupingBy { f -> f.substringAfter(" on ").substringBefore(" m away").replace(" under the eye", "") + ": " + f.substringAfterLast(": ").replace(Regex("[0-9.-]+"), "#") }.eachCount().toSortedMap().forEach { (k, c) -> println("   $k: $c") }
            t.faults.shuffled(java.util.Random(1)).take(4).forEach { println("   $it") }
        }
        // Seven ways of standing (four tables, a wall, a cloud, lifted on rock), five turns, five distances, three steps aside, both hands.
        val cases = result.ms.size + menu.ms.size + hint.ms.size + diary.ms.size
        println("CardSpot part $part: ${jobs.size} mountains, $cases cards judged")
        assertEquals("cards judged", jobs.size * 7 * 5 * 5 * 3 * 2 * 4, cases)
        assertEquals("[]", (result.faults + menu.faults + hint.faults + diary.faults).take(5).toString())
    }

    private fun all(v: Level, result: Tally, menu: Tally, hint: Tally, diary: Tally) {
        val rock = Massif(v); val local = v.ledge(v.legs.last().goal).at
        for (on in Base.entries) {
            val pos = rock.mesh(on).pos.let { if (on == Base.Rock) it + Plinth.under(rock, 0.45f, Plinth.top(1.2f, 0.8f))!!.pos else it }; val under = Camps.under(v)
            for (turned in intArrayOf(-35, -20, 0, 20, 35)) for (below in if (on == Base.Top) floatArrayOf(0.30f, 0.45f, 0.65f, 0.88f) else floatArrayOf(under)) for (d in floatArrayOf(0.63f, 0.68f, 0.72f, 0.90f, 1.10f)) for (aside in floatArrayOf(-0.15f, 0f, 0.15f)) {
                // The mountain's foot at 0, the eye before it, a step aside; the mountain turned [turned] degrees from facing that eye.
                // At 0.63 that is the whole level distance, step and all: the nearest a camp chosen by the hand can be.
                val eye = P3(aside, below, if (d < 0.65f) sqrt(d * d - aside * aside) else d)
                val yaw = atan2(eye.x, eye.z) + Math.toRadians(turned.toDouble()).toFloat()
                fun room(p: P3) = P3(cos(yaw) * p.x + sin(yaw) * p.z, p.y, -sin(yaw) * p.x + cos(yaw) * p.z)
                val there = pos.copyOf(); for (k in there.indices step 3) { val q = room(P3(pos[k], pos[k + 1], pos[k + 2])); there[k] = q.x; there[k + 2] = q.z }
                val top = room(local); val by = room(CardSpot.beside(v, local, P3(cos(yaw) * eye.x - sin(yaw) * eye.z, eye.y, sin(yaw) * eye.x + cos(yaw) * eye.z))); val way = Boards.way(v).map { CardSpot.Ball(room(it.at), it.r) }
                val t0 = System.nanoTime(); val sight = Sight(pos, P3.ZERO, yaw, eye, v.ledges.map { room(it.at) }); val made = (System.nanoTime() - t0) / 1e6f
                for (side in floatArrayOf(1f, -1f)) {
                    val name = "expedition ${v.id}/${v.seed} on $on, $below under the eye, $d m away, $aside aside, turned $turned, side $side"
                    val s = Boards.resultSize(MM)
                    // The result card, clear of the rock here; of ropes and all else in play/CardRopesTest (app/src/pc).
                    look(result, name, there, eye, sight, s.first, s.second, by, Boards.guard(listOf(top), top), side, made, if (below < 0.4f) 66f else 48f) { CardSpot.card(sight, s.first, s.second, by, Boards.guard(listOf(top), top), side, 0f) }
                    look(menu, name, there, eye, sight, Boards.MENU_W, Boards.MENU_H, P3(0f, below - 0.2f, 0f), emptyList(), side, made, 80f) // the climb is held behind it: clear of the rock counts, the turn is only watched
                    look(hint, name, there, eye, sight, 0.16f * Boards.HINT, 0.12f * Boards.HINT, P3(0f, below - 0.2f, 0f), way, -side, made, 56f)
                    val b = Boards.diarySize(MM); look(diary, name, there, eye, sight, b.first, b.second, P3(0f, below - 0.2f, 0f), emptyList(), side, made, 100f) { Boards.diaryIn(sight, b.first, b.second, P3.ZERO, by, side) } // read alone: clear of the rock counts
                }
            }
        }
    }
    private fun look(t: Tally, name: String, pos: FloatArray, eye: P3, sight: Sight, w: Float, h: Float, look: P3, keep: List<CardSpot.Ball>, side: Float, made: Float, /** Degrees to the far corner. */ most: Float, find: () -> CardSpot.Spot? = { CardSpot.find(sight, w, h, look, keep, side) }) {
        val t0 = System.nanoTime(); val s = find(); t.ms += made + (System.nanoTime() - t0) / 1e6f
        if (s == null) { t.faults += "$name: no place"; return }
        t.worst += s.turn; t.over += s.over; if (eye.y - s.at.y > 0.24f) t.low.incrementAndGet()
        val a = atan2(-(s.at.x - eye.x), -(s.at.z - eye.z)) - atan2(-(look.x - eye.x), -(look.z - eye.z)); if (a * side > 0f) t.sides.incrementAndGet()
        if (s.covers > 0) t.faults += "$name: covers ${s.covers}"
        if (Math.toDegrees(s.turn.toDouble()) > most) t.faults += "$name: ${Math.toDegrees(s.turn.toDouble()).toInt()} degrees to the far corner"
        first(pos, eye, s.at, w, h)?.let { t.faults += "$name: $it" }
    }
    /** Whether a triangle lies before the card or in it: rays from the eye to a net of points on it. */
    private fun first(pos: FloatArray, e: P3, c: P3, w: Float, h: Float): String? {
        val a = atan2(e.x - c.x, e.z - c.z); val n = 8
        val near = between(pos, e, c, w, h)
        for (j in 0..n) for (i in 0..n) {
            val u = w * (i.toFloat() / n - 0.5f); val v = h * (j.toFloat() / n - 0.5f); val dx = c.x + cos(a) * u - e.x; val dy = c.y + v - e.y; val dz = c.z - sin(a) * u - e.z
            for (k in near) { val t = hit(pos, k, e, dx, dy, dz); if (t in 0.02f..1.01f) return "rock at %.2f of the way to %.2f, %.2f on the card".format(t, u, v) }
        }
        return null
    }
    /**
     * Where in [pos] the triangles start that a ray from the eye to the card can meet at all: those not wholly outside one side of
     * the pyramid from the eye through the card's edges, nor wholly beyond the card. The rest of a mountain need not be tried ray by ray.
     */
    private fun between(pos: FloatArray, e: P3, c: P3, w: Float, h: Float): IntArray {
        val a = atan2(e.x - c.x, e.z - c.z); val right = P3(cos(a), 0f, -sin(a)); val mid = c - e
        val corner = arrayOf(mid + right * (-w / 2) + P3(0f, -h / 2, 0f), mid + right * (w / 2) + P3(0f, -h / 2, 0f), mid + right * (w / 2) + P3(0f, h / 2, 0f), mid + right * (-w / 2) + P3(0f, h / 2, 0f))
        // Each side's normal, turned inwards.
        val side = Array(4) { val n = corner[it].cross(corner[(it + 1) % 4]); if (n dot mid < 0f) n * -1f else n }
        val on = P3(-sin(a), 0f, -cos(a)); val far = (mid dot on) * 1.01f + 1e-5f
        val out = IntArray(pos.size / 9); var count = 0; var k = 0
        while (k + 8 < pos.size) {
            var miss = false
            for (n in side) if ((0..2).all { v -> (pos[k + 3 * v] - e.x) * n.x + (pos[k + 3 * v + 1] - e.y) * n.y + (pos[k + 3 * v + 2] - e.z) * n.z < -1e-6f }) { miss = true; break }
            if (!miss && !(0..2).all { v -> (pos[k + 3 * v] - e.x) * on.x + (pos[k + 3 * v + 2] - e.z) * on.z > far }) out[count++] = k
            k += 9
        }
        return out.copyOf(count)
    }
    private fun hit(p: FloatArray, k: Int, e: P3, dx: Float, dy: Float, dz: Float): Float {
        val ax = p[k]; val ay = p[k + 1]; val az = p[k + 2]; val ux = p[k + 3] - ax; val uy = p[k + 4] - ay; val uz = p[k + 5] - az; val vx = p[k + 6] - ax; val vy = p[k + 7] - ay; val vz = p[k + 8] - az
        val hx = dy * vz - dz * vy; val hy = dz * vx - dx * vz; val hz = dx * vy - dy * vx; val q = ux * hx + uy * hy + uz * hz; if (abs(q) < 1e-9f) return -1f
        val sx = e.x - ax; val sy = e.y - ay; val sz = e.z - az; val b = (sx * hx + sy * hy + sz * hz) / q; if (b < 0f || b > 1f) return -1f
        val gx = sy * uz - sz * uy; val gy = sz * ux - sx * uz; val gz = sx * uy - sy * ux; val g = (dx * gx + dy * gy + dz * gz) / q; if (g < 0f || b + g > 1f) return -1f
        return (vx * gx + vy * gy + vz * gz) / q
    }
    private companion object { const val MM = 0.0008f; const val PARTS = 4 }
}

class CardSpotTest : CardSpotCases(0)
class CardSpotSecondTest : CardSpotCases(1)
class CardSpotThirdTest : CardSpotCases(2)
class CardSpotFourthTest : CardSpotCases(3)
