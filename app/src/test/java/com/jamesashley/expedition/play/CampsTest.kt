package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Tuning
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Where a mountain finds a place (Camps on Ground), in rooms made by hand: seated (eye 1.06 m, as the owner sat) and standing. */
class CampsTest {
    private val seated = P3(0f, 1.06f, 0f)
    private val standing = P3(0f, 1.65f, 0f)

    /** An empty room 8 x 8 m, so that no wall is in reach, with what [more] puts in it. */
    private fun room(half: Float = 4f, more: Soup.() -> Unit = {}): FloatArray {
        val s = Soup(); fun p(x: Float, y: Float, z: Float) = Vector3(x, y, z)
        s.quad(p(-half, 0f, -half), p(half, 0f, -half), p(half, 0f, half), p(-half, 0f, half))
        for ((x, z) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
            val a = p(x * half - z * half, 0f, z * half + x * half); val b = p(x * half + z * half, 0f, z * half - x * half)
            s.quad(a, b, p(b.x, 2.6f, b.z), p(a.x, 2.6f, a.z))
        }
        s.more(); return s.result()
    }
    private fun ground(eye: P3, tris: FloatArray) = Ground(tris, eye.x, eye.y, eye.z)
    /** A wall [w] wide whose middle is [away] ahead of the origin, turned [a] radians. */
    private fun Soup.wall(away: Float, a: Float = 0f, w: Float = 2.4f) {
        val nx = sin(a); val nz = cos(a); fun p(u: Float, y: Float) = Vector3(-nx * away + nz * u, y, -nz * away - nx * u)
        quad(p(-w / 2, 0f), p(w / 2, 0f), p(w / 2, 2.4f), p(-w / 2, 2.4f))
    }

    private fun check(what: String, eye: P3, s: Stand) {
        val d = hypot(s.foot.x - eye.x, s.foot.z - eye.z); val below = eye.y - s.foot.y
        assertTrue("$what: ${CampPlacer.say(s)}, $d m away", d in 0.55f..1.15f)
        assertTrue("$what: $below under the eye", below in 0.24f..0.96f)
        // The mountain's front looks at the player, give or take a wall's slant.
        val fx = sin(s.yaw); val fz = cos(s.yaw); val face = ((eye.x - s.foot.x) * fx + (eye.z - s.foot.z) * fz) / d
        assertTrue("$what: turned away, cosine $face", face > 0.74f)
    }

    @Test fun test_suggest_seated_at_a_table_stands_on_it() {
        val g = ground(seated, room { box(0f, 0f, -0.75f, 0.6f, 0.72f, 0.35f) })
        val s = Camps.suggest(g, seated, 0f).stand
        assertEquals(Base.Top, s.on); assertEquals(0.72f, s.foot.y, 0.01f); check("table", seated, s)
    }

    @Test fun test_suggest_a_table_at_the_side_is_found() {
        val g = ground(seated, room { box(-0.75f, 0f, -0.35f, 0.3f, 0.72f, 0.4f) })
        val s = Camps.suggest(g, seated, 0f).stand
        assertEquals(Base.Top, s.on); assertTrue(s.foot.x < -0.4f); check("side table", seated, s)
    }

    @Test fun test_suggest_a_small_top_is_enough_and_a_smaller_is_not() {
        fun on(half: Float) = Camps.suggest(ground(seated, room { box(0f, 0f, -0.75f, half, 0.65f, half) }), seated, 0f).stand
        assertEquals("a 28 cm stool", Base.Top, on(0.14f).on)
        assertEquals("a 14 cm post", Base.Cloud, on(0.07f).on)
    }

    @Test fun test_suggest_a_bed_only_while_seated() {
        val r = room { box(0f, 0f, -1.2f, 0.8f, 0.5f, 0.8f) }
        val sit = Camps.suggest(ground(seated, r), seated, 0f).stand
        assertEquals(Base.Top, sit.on); assertEquals(0.5f, sit.foot.y, 0.01f); check("bed", seated, sit)
        assertEquals("over a metre under a standing eye", Base.Cloud, Camps.suggest(ground(standing, r), standing, 0f).stand.on)
    }

    @Test fun test_suggest_the_floor_only_for_one_who_sits_on_it() {
        val low = P3(0f, 0.75f, 0f)
        assertEquals(Base.Top, Camps.suggest(ground(low, room()), low, 0f).stand.on)
        assertEquals(Base.Cloud, Camps.suggest(ground(seated, room()), seated, 0f).stand.on)
    }

    @Test fun test_suggest_a_wall_ahead_carries_it_at_a_good_height() {
        for (eye in listOf(seated, standing)) for (deg in listOf(0, 25, -35)) {
            val a = deg * PI.toFloat() / 180f
            val s = Camps.suggest(ground(eye, room { wall(1.05f, a) }), eye, 0f).stand
            assertEquals("wall turned $deg", Base.Wall, s.on); check("wall $deg", eye, s)
            assertEquals("faces off the wall", a, s.yaw, 0.03f)
            assertEquals("its back is at the wall", 1.05f - Camps.BACK, -(s.foot.x * sin(a) + s.foot.z * cos(a)), 0.03f)
            assertEquals(Camps.IDEAL, eye.y - s.foot.y, 0.05f)
        }
    }

    @Test fun test_suggest_a_table_beats_the_wall_behind_it() {
        val s = Camps.suggest(ground(seated, room { wall(1.1f); box(0f, 0f, -0.8f, 0.6f, 0.72f, 0.3f) }), seated, 0f).stand
        assertEquals(Base.Top, s.on)
    }

    @Test fun test_suggest_keeps_clear_of_a_monitor() {
        val g = ground(seated, room { box(0f, 0f, -0.85f, 0.9f, 0.72f, 0.45f); box(0.15f, 0.72f, -0.85f, 0.3f, 0.45f, 0.1f) })
        val p = Camps.suggest(g, seated, 0f); check("desk", seated, p.stand)
        val s = p.stand
        assertEquals(Base.Top, s.on)
        assertTrue("the front half, where the hands go, is free: $p", g.filled(s.foot.x, s.foot.y, s.foot.z, s.yaw, -0.36f, 0.36f, 0.09f, 0.54f, 0.04f, 0.32f) < 0.02f)
    }

    @Test fun test_suggest_without_a_room_is_a_cloud_ahead() {
        for (yaw in listOf(0f, 1f, -2.5f)) {
            val s = Camps.suggest(null, seated, yaw).stand
            assertEquals(Base.Cloud, s.on); check("cloud", seated, s)
            assertEquals("ahead", 0f, hypot(s.foot.x + sin(yaw) * Camps.WELL, s.foot.z + cos(yaw) * Camps.WELL), 0.001f)
        }
    }

    @Test fun test_suggest_the_cloud_keeps_out_of_the_furniture() {
        // A cupboard ahead, taller than the player's reach: no top, no room, and too narrow a front for a wall.
        val g = ground(seated, room { box(0f, 0f, -0.8f, 0.22f, 2f, 0.2f) })
        val s = Camps.suggest(g, seated, 0f).stand
        assertTrue("${CampPlacer.say(s)}", g.filled(s.foot.x, s.foot.y, s.foot.z, s.yaw, -0.36f, 0.36f, 0f, 0.5f, -0.2f, 0.25f) < 0.08f)
    }

    /** A real scan is lumpy: triangles 6 cm wide, a centimetre up and down, with bits missing. */
    @Test fun test_suggest_on_a_lumpy_scan() {
        val rnd = Random(3); val n = 20; val y = Array(n + 1) { FloatArray(n + 1) { 0.72f + rnd.nextFloat() * 0.02f - 0.01f } }
        val g = ground(seated, room {
            for (i in 0 until n) for (j in 0 until n / 2) {
                if (rnd.nextFloat() < 0.04f) continue
                fun p(a: Int, b: Int) = Vector3(-0.6f + a * 0.06f, y[a][b], -0.45f - b * 0.06f)
                quad(p(i, j), p(i + 1, j), p(i + 1, j + 1), p(i, j + 1))
            }
        })
        val s = Camps.suggest(g, seated, 0f).stand
        assertEquals(Base.Top, s.on); assertEquals(0.72f, s.foot.y, 0.01f)
    }

    @Test fun test_near_the_tent_over_a_table_goes_down_on_it() {
        val g = ground(seated, room { box(0f, 0f, -0.85f, 0.7f, 0.72f, 0.4f) })
        val s = Camps.near(g, seated, P3(0.3f, 0.85f, -0.75f), true).stand
        assertEquals(Base.Top, s.on); assertEquals(0.72f, s.foot.y, 0.01f); assertEquals(0.3f, s.foot.x, 0.06f); assertEquals(-0.75f, s.foot.z, 0.06f)
    }

    @Test fun test_near_the_edge_slides_onto_the_table() {
        val g = ground(seated, room { box(0f, 0f, -0.95f, 0.5f, 0.72f, 0.3f) })
        val s = Camps.near(g, seated, P3(0f, 0.80f, -0.58f), true).stand
        assertEquals(Base.Top, s.on); assertTrue("${CampPlacer.say(s)}", s.foot.z < -0.68f)
    }

    @Test fun test_near_in_the_air_is_a_cloud_right_there_at_a_good_height() {
        val g = ground(seated, room())
        val s = Camps.near(g, seated, P3(-0.4f, 0.8f, -0.6f), true).stand
        assertEquals(Base.Cloud, s.on); assertEquals(-0.4f, s.foot.x, 0.02f); assertEquals("the height is not the hand's to choose", seated.y - Camps.IDEAL, s.foot.y, 0.001f); check("air", seated, s)
        check("held low", seated, Camps.near(g, seated, P3(0f, 0.2f, -0.3f), true).stand)
    }

    @Test fun test_near_a_wall_backs_onto_it() {
        val g = ground(seated, room { wall(1.1f) })
        val s = Camps.near(g, seated, P3(0.2f, 0.7f, -0.9f), true).stand
        assertEquals(Base.Wall, s.on); assertEquals(-1.1f + Camps.BACK, s.foot.z, 0.03f); assertEquals(0.2f, s.foot.x, 0.03f)
    }

    @Test fun test_near_a_table_by_a_standing_player_needs_the_hand() {
        val r = room { box(0f, 0f, -0.75f, 0.6f, 0.75f, 0.35f) }; val g = ground(standing, r); val t = P3(0f, 0.85f, -0.7f)
        assertEquals("the hand has come down to it", Base.Top, Camps.near(g, standing, t, true).stand.on)
        assertEquals("only looked at: its ledges would be out of reach", Base.Cloud, Camps.near(g, standing, t, false).stand.on)
    }

    @Test fun test_near_an_arm_held_out_means_the_table_beyond_it() {
        // Its edge is 0.95 m away, further than an arm and a tent's look aside; the emulator's shelf was such a one.
        val g = ground(seated, room { box(0f, 0f, -1.2f, 0.5f, 0.72f, 0.25f) })
        val out = Camps.near(g, seated, P3(0f, 0.85f, -0.6f), true).stand
        assertEquals("${CampPlacer.say(out)}", Base.Top, out.on); check("beyond the hand", seated, out)
        assertEquals("the arm drawn in: right there", Base.Cloud, Camps.near(g, seated, P3(0f, 0.85f, -0.4f), true).stand.on)
        assertEquals("aside of it", Base.Cloud, Camps.near(g, seated, P3(-0.6f, 0.85f, 0f), true).stand.on)
    }

    @Test fun test_a_cloud_and_a_wall_put_every_summit_just_under_the_eye() {
        for (level in Levels.all) {
            val goals = level.legs.map { it.goal }; val top = level.ledges.filter { it.key in goals }.maxOf { it.at.y }; val under = Camps.under(level)
            for (eye in listOf(seated, standing)) for (s in listOf(
                Camps.suggest(null, eye, 0f, under).stand, Camps.near(null, eye, P3(0f, eye.y - 0.2f, -0.6f), true, null, under).stand,
                Camps.suggest(ground(eye, room { wall(1.05f) }), eye, 0f, under).stand, Camps.near(ground(eye, room { wall(1.1f) }), eye, P3(0.2f, eye.y - 0.2f, -0.9f), true, null, under).stand)) {
                val seen = eye.y - (s.foot.y + top); check("expedition ${level.id}", eye, s)
                assertTrue("expedition ${level.id} on ${s.on}: summit $seen under the eye", if (top + Camps.SEEN < Camps.IDEAL) seen >= Camps.SEEN else abs(seen - Camps.SEEN) < 0.001f)
            }
            println("expedition ${level.id}: highest goal %.2f, foot %.2f under the eye".format(top, under))
        }
    }

    @Test fun test_a_real_top_keeps_its_height_whatever_the_level() {
        val g = ground(seated, room { box(0f, 0f, -0.75f, 0.6f, 0.72f, 0.35f) })
        val s = Camps.suggest(g, seated, 0f, 0.65f).stand
        assertEquals(0.72f, s.foot.y, 0.01f); assertEquals(s, Camps.fit(s, seated, Levels.all.last()))
        val c = Camps.fit(Stand(P3(0f, 0.9f, -0.7f), 0f, Base.Cloud), seated, Levels.all.last()); assertEquals(seated.y - Camps.under(Levels.all.last()), c.foot.y, 0.001f)
    }

    /** Seated, nobody has to lean: an arm of 0.60 m and the zone round a pinch reach every ledge a way needs (at 0.76 m three were beyond). */
    @Test fun test_every_ledge_of_every_way_is_in_the_hands_reach() {
        val arm = 0.60f; val zone = Tuning().handZone; val eye = P3(0f, 1.06f, 0f)
        for (d in listOf(Camps.NEAR, Camps.WELL)) {
            var all = 0; var bare = 0
            for (l in Levels.all) {
                val p = l.placed(P3(0f, eye.y - Camps.under(l), -d), 0f)
                for (key in p.legs.flatMap { it.way + it.goal }.distinct()) {
                    val at = p.ledge(key).at; val r = listOf(0.18f, -0.18f).minOf { at.to(P3(it, eye.y - 0.25f, 0f)) }
                    all++; if (r <= arm) bare++
                    assertTrue("expedition ${l.id} at $d m: $key is $r m from the shoulder", r <= arm + zone)
                }
            }
            println("at $d m: $bare of $all ledges within the arm itself")
        }
    }

    @Test fun test_near_does_not_shiver() {
        val g = ground(seated, room { box(0f, 0f, -0.85f, 0.7f, 0.72f, 0.4f) }); val rnd = Random(5)
        var was: Stand? = null; var hops = 0
        for (i in 0 until 200) {
            val s = Camps.near(g, seated, P3(0.1f + rnd.nextFloat() * 0.006f, 0.8f + rnd.nextFloat() * 0.006f, -0.75f + rnd.nextFloat() * 0.006f), true, was).stand
            if (was != null && s !== was) hops++; was = s
        }
        assertTrue("$hops hops in 200 trembles of 6 mm", hops <= 2)
    }

    /** Two hundred furnished rooms, each asked from both heights, ahead and by the hand: always an answer, always in reach. */
    @Test fun test_any_room_gives_a_place_in_reach() {
        val n = IntArray(3); var made = 0L; var asked = 0L; var offers = 0L; var worst = 0L
        for (seed in 0 until 200) {
            val rnd = Random(seed); fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
            val tris = room(r(1f, 3f)) { repeat(6) { box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) } }
            for (eye in listOf(seated, standing)) {
                val t0 = System.nanoTime(); val g = ground(eye, tris); val t1 = System.nanoTime()
                val yaw = r(-3f, 3f); val p = Camps.suggest(g, eye, yaw); val t2 = System.nanoTime()
                check("room $seed: $p", eye, p.stand); n[p.stand.on.ordinal]++
                if (p.stand.on == Base.Top) assertTrue("room $seed: nothing under $p", g.cover(p.stand.foot.x, p.stand.foot.z, p.stand.foot.y, p.stand.yaw, 0.25f, 0.2f) > 0.45f)
                var was: Stand? = null
                repeat(20) {
                    val a = yaw + r(-1f, 1f); val d = r(0.2f, 1.5f); val t = P3(eye.x - sin(a) * d, eye.y - r(0.1f, 0.9f), eye.z - cos(a) * d)
                    val t3 = System.nanoTime(); val o = Camps.near(g, eye, t, true, was); val t4 = System.nanoTime() - t3
                    offers += t4; if (seed > 50) worst = maxOf(worst, t4); was = o.stand; check("room $seed, tent $t: $o", eye, o.stand)
                }
                made += t1 - t0; asked += t2 - t1
            }
        }
        println("400 rooms: ${n[0]} tops, ${n[1]} walls, ${n[2]} clouds; map %.1f ms, suggest %.2f ms, offer %.3f ms, worst %.2f".format(made / 4e8, asked / 4e8, offers / 8e9, worst / 1e6))
    }
}
