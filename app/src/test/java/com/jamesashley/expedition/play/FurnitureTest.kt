package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Rooms
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** Which furniture carries a mountain: in rooms made by hand, and how many places the made-up rooms have. */
class FurnitureTest {
    private val seated = P3(0f, 1.15f, 0f); private val standing = P3(0f, 1.65f, 0f)

    private fun room(half: Float = 3f, more: Soup.() -> Unit = {}): FloatArray {
        val s = Soup(); fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
        s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) { val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half); s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z)) }
        s.more(); return s.result()
    }
    private fun rect(x: Float, z: Float, hx: Float, hz: Float) = floatArrayOf(x - hx, z - hz, x + hx, z - hz, x + hx, z + hz, x - hx, z + hz)

    @Test fun test_a_desk_and_a_sofa_are_two_places_with_their_names() {
        val t = room { box(0f, 0f, -1f, 0.7f, 0.74f, 0.35f); box(2.2f, 0f, 0.5f, 0.4f, 0.45f, 0.9f) }
        val f = Furniture(t, listOf(Sheet(0.75f, rect(0f, -1f, 0.7f, 0.35f), Label.Table), Sheet(0.44f, rect(2.2f, 0.5f, 0.4f, 0.9f), Label.Sofa), Sheet(0f, rect(0f, 0f, 3f, 3f), Label.Floor)), seated)
        f.pieces.forEach { println(it.said(seated)) }
        assertEquals(0f, f.floor, 0.02f); assertEquals(setOf(Label.Table, Label.Sofa), f.pieces.map { it.label }.toSet()); assertTrue(f.sits)
        val desk = f.pieces.first { it.label == Label.Table }; assertTrue("the desk is in reach of the chair", desk.here); assertEquals(0.74f, desk.over, 0.03f); assertEquals(1.4f, desk.wide, 0.11f); assertEquals(0.7f, desk.deep, 0.11f)
        assertEquals(Base.Top, desk.stand.on); assertTrue("nobody climbs the sofa from the desk", !f.pieces.first { it.label == Label.Sofa }.here)
    }

    @Test fun test_what_is_too_small_too_high_or_the_floor_is_no_place() {
        val f = Furniture(room { box(0f, 0f, -1f, 0.12f, 0.7f, 0.12f); box(1.5f, 0f, -1f, 0.4f, 1.6f, 0.4f); box(-1.5f, 0f, -1f, 0.5f, 0.08f, 0.5f) }, emptyList(), standing)
        assertEquals(emptyList<String>(), f.pieces.map { it.said(standing) })
    }

    /** A shelf's boards one over the other have no room between them; a table in the next room is behind a wall. */
    @Test fun test_no_place_between_boards_or_behind_a_wall() {
        fun Soup.board(y: Float) = box(1.5f, y, 0f, 0.2f, 0.02f, 0.45f)
        val f = Furniture(room(1.8f) { board(0.4f); board(0.7f); board(1.0f); box(0f, 0f, -2.7f, 0.5f, 0.72f, 0.4f) }, emptyList(), standing)
        f.pieces.forEach { println(it.said(standing)) }
        assertTrue(f.pieces.none { it.z < -1.8f }); assertTrue(f.pieces.all { it.over > 0.9f })
    }

    /** A scan is never flat: a table and a sofa with bumps of 1.5 cm, in triangles of 6 cm. */
    @Test fun test_a_bumpy_scan_keeps_its_tops_whole() {
        val rnd = Random(4); val s = Soup(); fun top(x0: Float, z0: Float, w: Int, d: Int, y: Float) { val h = Array(w + 1) { FloatArray(d + 1) { y + (rnd.nextFloat() - 0.5f) * 0.03f } }
            for (i in 0 until w) for (j in 0 until d) { fun p(a: Int, b: Int) = Vector3(x0 + a * 0.06f, h[a][b], z0 + b * 0.06f)
                s.quad(p(i, j), p(i + 1, j), p(i + 1, j + 1), p(i, j + 1)) } }
        top(-3f, -3f, 100, 100, 0f); top(-0.6f, -1.4f, 20, 11, 0.74f); top(1.4f, -0.5f, 14, 28, 0.44f)
        val f = Furniture(s.result(), emptyList(), seated); f.pieces.forEach { println("bumpy: " + it.said(seated)) }
        assertEquals(2, f.pieces.size); assertTrue(f.pieces.all { it.area > 0.6f })
    }

    /** The room of CampsTest and Outcrop: four walls and six boxes. */
    private fun furnished(seed: Int): FloatArray { val rnd = Random(seed); fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
        return room(r(1f, 3f)) { repeat(6) { box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) } } }
    /** What bots/Rooms.kt answers, as surfaces: nothing, a wall, one top of 1.6 m with small things on it, loose spots. Only the third has anything level. */
    private fun bots(seed: Int): FloatArray { val s = Soup(); val rnd = Random(seed); fun f(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
        val y = 1.05f; val z = -0.75f
        fun flat(p: P3, h: Float) = s.quad(Vector3(p.x - h, p.y, p.z - h), Vector3(p.x + h, p.y, p.z - h), Vector3(p.x + h, p.y, p.z + h), Vector3(p.x - h, p.y, p.z + h))
        when (seed % 4) { 1 -> { val w = z - f(.12f, .60f); s.quad(Vector3(-3f, 0f, w), Vector3(3f, 0f, w), Vector3(3f, 2.6f, w), Vector3(-3f, 2.6f, w)) }
            2 -> { flat(P3(0f, y, z), 0.8f); repeat(1 + rnd.nextInt(6)) { flat(P3(f(-.7f, .7f), y + f(.02f, .5f), z + f(-.4f, .4f)), f(.03f, .12f)) } } }
        return s.result() }

    private fun count(name: String, n: Int, eye: P3, tris: (Int) -> FloatArray) {
        val all = IntArray(4); val here = IntArray(4); val bare = IntArray(4); var ms = 0L; var worst = 0L; var top = 0; var above = 0; var refused = 0
        for (i in 0 until n) { val t = tris(i); val t0 = System.nanoTime(); val f = Furniture(t, emptyList(), eye); val d = System.nanoTime() - t0; ms += d; if (i > 10 || n < 10) worst = maxOf(worst, d)
            all[minOf(3, f.pieces.size)]++; here[minOf(3, f.pieces.count { it.here })]++; bare[minOf(3, f.offers.count { it.here })]++; top += f.pieces.count { !it.above }; above += f.pieces.count { it.above }; refused += f.refused
            for (a in f.pieces) { assertTrue("$name $i: ${a.said(eye)}", a.over in Across.FLOOR - 0.05f..Across.HIGHEST + 0.05f && a.wide >= 0.25f)
                val d1 = hypot(a.stand.foot.x - a.from.x, a.stand.foot.z - a.from.z); assertTrue("$name $i: $d1 m from its climber", d1 in 0.55f..1.15f)
                for (b in f.pieces) if (a !== b) assertTrue(hypot(a.stand.foot.x - b.stand.foot.x, a.stand.foot.z - b.stand.foot.z) >= Across.APART) } }
        println("$name, $n: with 0, 1, 2, 3+ places ${all.toList()}; by turning alone ${here.toList()}, with bare floor ${bare.toList()}; $top on the top itself, $above on a cloud over it, $refused tops refused; %.0f ms each, worst %.0f".format(ms / 1e6 / n, worst / 1e6))
    }
    @Test fun test_count_places_in_the_made_up_rooms() {
        for ((who, eye) in listOf("seated" to seated, "standing" to standing)) { count("furnished rooms, $who", 200, eye, ::furnished); count("the kit's made-up room, $who", 1, eye) { Rooms.virtual() } }
        count("BotsTest's rooms", 200, P3(0f, 1.5f, 0f), ::bots)
        val f = Furniture(Rooms.virtual(), emptyList(), standing); f.pieces.forEach { println("  made-up room: " + it.said(standing)) }
    }
}
