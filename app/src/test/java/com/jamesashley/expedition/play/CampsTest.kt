package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Ground
import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Bounds
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.levels.summit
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
import kotlin.math.max
import kotlin.math.min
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

    /** Where the tent stands for what is offered at [p]; the mark of a mountain nobody has named unless [a] says. */
    private fun camp(p: Camps.Pick?, a: Camps.Asks = Camps.Asks()) = Camps.mark(a, p!!.stand)
    /** How far the camp at [m] is from the hand at [p], but for what it may slide straight away from the player, who is at the origin (test_the_camp_slides...). */
    private fun aside(m: P3, p: P3): Float { val d = hypot(p.x, p.z).coerceAtLeast(0.05f); val out = ((m.x - p.x) * p.x + (m.z - p.z) * p.z) / d; val side = ((m.x - p.x) * p.z - (m.z - p.z) * p.x) / d
        return hypot(side, if (out < 0f) out else max(0f, out - Camps.SLIDES)) }

    /** No camp at the lowest edge of the view (review c3): 40 degrees under the eye, or as near to it as an arm allows, and out of the hand by 15 cm at most. */
    @Test fun test_the_camp_slides_out_from_under_the_chin() {
        val bed = P3(0f, 1.45f, 0f); fun steep(eye: P3, m: P3) = Math.toDegrees(kotlin.math.atan2(eye.y - m.y, hypot(m.x, m.z)).toDouble())
        val g = ground(bed, room { box(0f, 0f, -1.3f, 0.9f, 0.86f, 1.0f) }); val a = Camps.Asks(Levels.of(1))
        for (x in floatArrayOf(-0.16f, -0.05f, 0.05f)) for (d in floatArrayOf(0.42f, 0.48f, 0.54f, 0.60f)) {
            val hand = P3(x, 0.95f, -d); val p = Camps.near(g, bed, hand, true, null, a)!!; val m = camp(p, a); val was = steep(bed, P3(hand.x, m.y, hand.z)); val now = steep(bed, m); val out = hypot(m.x, m.z) - hypot(hand.x, hand.z)
            println("bed, hand $x $d: %.0f degrees where the hand is, %.0f now, %.2f m out".format(was, now, out))
            assertEquals(Base.Top, p.stand.on); assertTrue("$p: $now degrees", now < 48.0 && now < was + 0.5); assertTrue("$p: $out m out", out in -0.05f..0.17f)
        }
        // A hand that is far enough out already chooses the very place.
        val hand = P3(-0.1f, 0.62f, -0.62f); val m = camp(Camps.near(ground(seated, room()), seated, hand, true)!!); assertEquals(0f, hypot(m.x - hand.x, m.z - hand.z), 0.031f)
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

    @Test fun test_near_the_tent_over_a_table_goes_down_right_there() {
        val g = ground(seated, room { box(0f, 0f, -0.85f, 0.7f, 0.72f, 0.4f) })
        for (x in floatArrayOf(-0.2f, 0f, 0.2f)) for (z in floatArrayOf(-0.5f, -0.6f, -0.7f)) {
            val p = Camps.near(g, seated, P3(x, 0.85f, z), true)!!; check("$x $z", seated, p.stand)
            assertEquals(Base.Top, p.stand.on); assertEquals(0.72f, p.stand.foot.y, 0.01f); assertTrue("$x $z: $p", aside(camp(p), P3(x, 0f, z)) < 0.05f)
        }
    }

    @Test fun test_near_rather_turned_than_over_the_edge() {
        // The table ends 12 cm to the right of the hand; not turned, half the mountain would be off it to the right. Two tables wide enough only one way.
        val g = ground(seated, room { box(-0.35f, 0f, -0.75f, 0.55f, 0.72f, 0.4f) }); val hand = P3(0.02f, 0.82f, -0.52f)
        val p = Camps.near(g, seated, hand, true)!!; val s = p.stand; check("$p", seated, s); assertEquals(Base.Top, s.on)
        val on = g.cover(s.foot.x, s.foot.z, s.foot.y, s.yaw, 0.84f, 0.44f); assertTrue("$p: hop ${aside(camp(p), hand)}", aside(camp(p), hand) <= Camps.HOP + 0.001f)
        val far = Camps.near(ground(seated, room { box(0f, 0f, -0.75f, 1.2f, 0.72f, 0.4f) }), seated, hand, true)!!
        println("by the edge: $p, ${(on * 100).toInt()} in 100 on it, hop ${aside(camp(p), hand)}; on a wide one: $far, hop ${aside(camp(far), hand)}")
        assertTrue("it is not over to where the table is: $p, $far", s.foot.x < far.stand.foot.x - 0.10f && abs(facingOff(seated, s) - facingOff(seated, far.stand)) > 0.1f)
    }
    /** How far the front is turned from the player, radians, positive to their left. */
    private fun facingOff(eye: P3, s: Stand): Float { val w = kotlin.math.atan2(eye.x - s.foot.x, eye.z - s.foot.z); return kotlin.math.atan2(sin(s.yaw - w), cos(s.yaw - w)) }

    @Test fun test_near_in_the_air_the_camp_is_right_there_on_a_cloud() {
        val g = ground(seated, room())
        for (y in floatArrayOf(0.8f, 0.62f, 0.56f)) { val hand = P3(-0.3f, y, -0.5f); val p = Camps.near(g, seated, hand, true)!!; check("air", seated, p.stand)
            assertEquals(Base.Cloud, p.stand.on); assertTrue("$p", aside(camp(p), hand) < 0.03f)
            assertTrue("it comes down to the hand by ${Camps.LOWER} at most: $p", seated.y - p.stand.foot.y in Camps.IDEAL - 0.001f..Camps.IDEAL + Camps.LOWER + 0.001f) }
    }

    @Test fun test_near_nothing_is_offered_where_no_hop_leads_to_a_place() {
        val g = ground(seated, room())
        assertEquals("in the lap", null, Camps.near(g, seated, P3(0f, 0.5f, -0.18f), true)); assertEquals("as far as nobody reaches", null, Camps.near(g, seated, P3(0f, 0.7f, -1.4f), true, null, Camps.Asks(Levels.of(1))))
        assertTrue("only looked at, there is always one", Camps.near(g, seated, P3(0f, 0.5f, -0.18f), false) != null && Camps.near(g, seated, P3(0f, 0.7f, -1.6f), false) != null)
    }

    /** The film o17: the six lifted up to the face over a bed whose top is 0.86 m high. The offer went from the bed to a cloud 10 cm under its surface, and back. */
    @Test fun test_near_over_a_bed_it_stays_the_bed_however_high_the_hand() {
        val eye = P3(0f, 1.45f, 0f); val g = ground(eye, room { box(0f, 0f, -1.3f, 0.9f, 0.86f, 1.0f) }); val a = Camps.Asks(Levels.of(1)); var was: Stand? = null
        val way = listOf(P3(0f, 1.25f, -0.46f), P3(0.10f, 1.06f, -0.39f), P3(0f, 1.20f, -0.46f), P3(-0.01f, 1.26f, -0.37f), P3(-0.02f, 1.27f, -0.36f), P3(-0.03f, 1.31f, -0.30f), P3(-0.03f, 1.40f, -0.28f), P3(-0.05f, 1.29f, -0.32f), P3(-0.19f, 1.07f, -0.45f), P3(-0.16f, 0.96f, -0.42f))
        for (reached in listOf(false, true)) for (i in 0 until way.size - 1) for (k in 0..10) { val hand = way[i] + (way[i + 1] - way[i]) * (k / 10f)
            for (w in listOf(was, null)) { val p = Camps.near(g, eye, hand, reached, w, a); assertTrue("hand $hand, held $reached: $p", p != null && p.stand.on == Base.Top && abs(p.stand.foot.y - 0.86f) < 0.01f); if (w != null || was == null) was = p!!.stand } }
    }

    /** No cloud in, under or less than 15 cm over anything real, by the hand, looked at or suggested. */
    @Test fun test_a_cloud_stands_clear_of_every_surface() {
        var clouds = 0; val bad = ArrayList<String>(); var none = 0
        for (seed in 0 until 200) { val rnd = Random(seed); fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
            val tris = room(r(1f, 3f)) { repeat(6) { box(r(-1.8f, 1.8f), 0f, r(-1.8f, 1.8f).let { z -> if (abs(z) < 0.5f) z + 1f else z }, r(0.1f, 0.6f), r(0.3f, 1.4f), r(0.1f, 0.5f)) } }
            for (eye in listOf(seated, P3(0f, 1.45f, 0f), standing)) { val g = ground(eye, tris); val asks = Camps.Asks(Levels.all[seed % 8])
                fun look(s: Stand, what: String) { if (s.on != Base.Cloud) return; clouds++; var n = 0; var worst = 0f
                    for (i in -8..8) for (j in -4..4) { val u = i * 0.05f; val v = j * 0.05f; var hit = false
                        g.eachLevel(s.foot.x + cos(s.yaw) * u + sin(s.yaw) * v, s.foot.z - sin(s.yaw) * u + cos(s.yaw) * v) { y -> if (y > s.foot.y - 0.145f && y < s.foot.y + 0.54f) { hit = true; worst = max(worst, y - s.foot.y) } }; if (hit) n++ }
                    if (n > 8) bad += "room $seed, eye ${eye.y}, $what: ${CampPlacer.say(s)}, $n of 153 samples, up to $worst over the foot" }
                look(Camps.suggest(g, eye, r(-3f, 3f), asks).stand, "suggested")
                repeat(20) { val a = r(-3f, 3f); val d = r(0.25f, 0.65f); val hand = P3(eye.x - sin(a) * d, eye.y - r(0.05f, 0.7f), eye.z - cos(a) * d); val p = Camps.near(g, eye, hand, it % 2 == 0, null, asks); if (p == null) none++ else look(p.stand, "$hand, held ${it % 2 == 0}") } } }
        println("clouds clear of things: ${bad.size} of $clouds not; nothing offered to $none of 6000 hands"); assertTrue("${bad.size} of $clouds: ${bad.take(5)}", bad.isEmpty())
    }

    @Test fun test_near_a_wall_backs_onto_it() {
        val g = ground(seated, room { wall(1.1f) }); val hand = P3(-0.1f, 0.62f, -0.70f); val p = Camps.near(g, seated, hand, true)!!; val s = p.stand
        assertEquals("$p", Base.Wall, s.on); assertEquals(-1.1f + Camps.BACK, s.foot.z, 0.03f); assertTrue("$p", aside(camp(p), hand) < 0.05f)
    }

    @Test fun test_near_a_table_by_a_standing_player_needs_the_hand() {
        val r = room { box(0f, 0f, -0.75f, 0.6f, 0.75f, 0.35f) }; val g = ground(standing, r); val t = P3(-0.1f, 0.85f, -0.6f)
        assertEquals("the hand has come down to it", Base.Top, Camps.near(g, standing, t, true)!!.stand.on)
        assertEquals("only looked at: its ledges would be out of reach", Base.Cloud, Camps.near(g, standing, t, false)!!.stand.on)
    }

    /** The promise: all eight, two eyes, wherever an arm gets to, on tables, at walls and in the air: the camp is at the hand, or a hop away, on a table 30 cm ahead at most, or nothing is offered. */
    @Test fun test_the_camp_of_all_eight_is_where_the_hand_is() {
        val over = ArrayList<Float>(); val hops = List(Base.entries.size) { ArrayList<Float>() }; var none = 0; var asked = 0; val reach = IntArray(Base.entries.size); val shoulder = 0.25f
        for (level in Levels.all) { val a = Camps.Asks(level); var some = 0
            for (seed in 0 until 60) { val rnd = Random(seed); fun f(x: Float, y: Float) = x + rnd.nextFloat() * (y - x)
                val eye = if (seed % 2 == 0) seated else standing; val high = eye.y - f(0.45f, 0.70f); val kind = seed % 3
                val g = ground(eye, room { if (kind == 0) box(f(-0.3f, 0.3f), 0f, -f(0.65f, 0.95f), f(0.35f, 0.8f), high, f(0.25f, 0.4f)) else if (kind == 1) wall(f(0.95f, 1.2f)) })
                repeat(20) {
                    val side = f(-0.5f, 0.5f); val d = f(0.42f, 0.70f); val hand = P3(-sin(side) * d, (if (kind == 0) high else eye.y - f(0.5f, 0.68f)) + f(0.02f, 0.10f), -cos(side) * d); asked++
                    val p = Camps.near(g, eye, hand, true, null, a)
                    if (p == null) none++ else { check("expedition ${level.id}, $hand", eye, p.stand); val h = aside(camp(p, a), hand); hops[p.stand.on.ordinal] += h; some++; if (kind == 0 && !g.level(hand.x, hand.z, high, 0.03f).isNaN()) over += if (p.stand.on == Base.Top) h else 1f
                        assertTrue("expedition ${level.id}: $p is $h m from the hand", h <= (if (p.stand.on == Base.Top) 0.301f else Camps.HOP + 0.001f))
                        // Further than a hop only to a table ahead: no cloud beside one.
                        val q = level.placed(p.stand.foot, p.stand.yaw); val w = kotlin.math.atan2(eye.x - p.stand.foot.x, eye.z - p.stand.foot.z)
                        if (level.legs.flatMap { it.way + it.goal }.distinct().all { k -> listOf(0.18f, -0.18f).minOf { q.ledge(k).at.to(P3(eye.x + cos(w) * it, eye.y - shoulder, eye.z - sin(w) * it)) } <= 0.80f }) reach[p.stand.on.ordinal]++ }
                }
            }
            assertTrue("expedition ${level.id}: $some of 1200", some > 1100)
        }
        println("$asked hands, $none of them offered nothing; ${over.size} of them over a table: %.1f%% go down on it within 5 cm, %.1f%% within 15".format(over.count { it <= 0.05f } * 100f / over.size, over.count { it < 0.2f } * 100f / over.size))
        for (on in Base.entries) { val h = hops[on.ordinal].sorted(); if (h.isNotEmpty()) println("$on, ${h.size} hands: hop half %.3f, 90 of 100 %.3f, 95 of 100 %.3f, within 5 cm %.1f%%; every ledge of the ways within 0.80 m of a shoulder: %.1f%%".format(h[h.size / 2], h[h.size * 9 / 10], h[h.size * 95 / 100], h.count { it <= 0.05f } * 100f / h.size, reach[on.ordinal] * 100f / h.size)) }
    }

    /** The eight and forty of Free Climb, seated and standing, on a cloud and on a wall: the last flag 15 cm under the eye (22 when the hand is low), no goal over it, the camp in reach. */
    @Test fun test_a_cloud_and_a_wall_put_every_last_flag_well_under_the_eye() {
        val b = Bounds(); assertTrue(Camps.SEEN in b.below)
        val arm = 0.60f; val zone = Tuning().handZone; var ways = 0; var high = 0; var farCamp = 0f; var farAll = 0f; var most = 9f; var least = 0f; var hand = 9f
        val levels = Levels.all.map { "expedition ${it.id}" to it } + (0 until 40).map { "Free Climb $it" to Levels.free(it, 1 + it % 10) }
        for ((name, level) in levels) {
            val asks = Camps.Asks(level); val under = asks.under; val last = level.summit.at.y
            for (eye in listOf(seated, standing)) for (s in listOf(
                Camps.suggest(null, eye, 0f, asks).stand, Camps.near(null, eye, P3(0f, eye.y - 0.2f, -0.6f), true, null, asks)!!.stand,
                Camps.suggest(ground(eye, room { wall(1.05f) }), eye, 0f, asks).stand, Camps.near(ground(eye, room { wall(1.1f) }), eye, P3(-0.1f, eye.y - 0.2f, -0.7f), true, null, asks)!!.stand)) {
                val what = "$name on ${s.on}, eye ${eye.y}"; check(what, eye, s); assertTrue("$what: no cloud and no wall", s.on != Base.Top)
                val seen = eye.y - (s.foot.y + last); assertTrue("$what: the last flag $seen under the eye", seen >= min(Camps.SEEN, Camps.DEEPEST - last) - 0.001f && seen <= max(Camps.SEEN, Camps.IDEAL - last) + Camps.LOWER + 0.001f)
                val p = level.placed(s.foot, s.yaw)
                for (k in level.legs.map { it.goal }) assertTrue("$what: goal $k is over the eye", p.ledge(k).at.y < eye.y)
                // From the nearer shoulder, 25 cm under the eye and 18 cm to the side; only where the mountain stands ahead at the distance it is meant to.
                val shoulders = listOf(0.18f, -0.18f).map { P3(eye.x + it * cos(s.yaw), eye.y - 0.25f, eye.z - it * sin(s.yaw)) }
                if (kotlin.math.hypot(s.foot.x - eye.x, s.foot.z - eye.z) <= Camps.WELL + 0.02f) {
                    val camp = shoulders.minOf { it.to(p.camp.at) }; farCamp = maxOf(farCamp, camp); assertTrue("$what: the camp is $camp m from the shoulder", camp <= arm + zone)
                    for (k in p.legs.flatMap { it.way + it.goal }.distinct()) { val at = p.ledge(k).at; farAll = maxOf(farAll, shoulders.minOf { it.to(at) }); ways++; if (at.y > eye.y - 0.25f) high++; hand = minOf(hand, eye.y - at.y) }
                }
                most = minOf(most, seen); least = maxOf(least, seen)
            }
            if (name.startsWith("exp")) println("$name: last flag %.2f over the foot, foot %.2f under the eye; over the shoulder: ${level.legs.flatMap { it.way + it.goal }.distinct().filter { under - level.ledge(it).at.y < 0.25f }}".format(last, under))
        }
        println("${levels.size} mountains: the last flag %.3f to %.3f under the eye; camp at most %.2f m from the shoulder, any ledge of a way %.2f; %.0f%% of the ledges of the ways are over the shoulder, the highest %.2f under the eye".format(most, least, farCamp, farAll, high * 100f / ways, hand))
    }

    @Test fun test_a_real_top_keeps_its_height_whatever_the_level() {
        val g = ground(seated, room { box(0f, 0f, -0.75f, 0.6f, 0.72f, 0.35f) })
        val s = Camps.suggest(g, seated, 0f, Camps.Asks(Levels.of(1))).stand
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
            val s = Camps.near(g, seated, P3(0.1f + rnd.nextFloat() * 0.006f, 0.8f + rnd.nextFloat() * 0.006f, -0.6f + rnd.nextFloat() * 0.006f), true, was)!!.stand
            if (was != null && s !== was) hops++; was = s
        }
        assertTrue("$hops hops in 200 trembles of 6 mm", hops <= 2)
    }

    /** Two hundred furnished rooms, each asked from both heights, ahead and by the hand: always an answer, always in reach. */
    @Test fun test_any_room_gives_a_place_in_reach() {
        val n = IntArray(Base.entries.size); var made = 0L; var asked = 0L; var offers = 0L; var worst = 0L; var none = 0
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
                    val t3 = System.nanoTime(); val o = Camps.near(g, eye, t, it % 2 == 0, was); val t4 = System.nanoTime() - t3
                    offers += t4; if (seed > 50) worst = maxOf(worst, t4); if (o == null) none++ else check("room $seed, tent $t: $o", eye, o.stand); if (it % 2 == 1) assertTrue("room $seed, looked at $t: nothing", o != null); was = o?.stand
                }
                made += t1 - t0; asked += t2 - t1
            }
        }
        println("400 rooms: ${n[0]} tops, ${n[1]} walls, ${n[2]} clouds; map %.1f ms, suggest %.2f ms, offer %.3f ms, worst %.2f; nothing offered to $none of 4000 hands anywhere".format(made / 4e8, asked / 4e8, offers / 8e9, worst / 1e6))
    }

    @Test fun test_tent_waits_in_the_middle_of_the_first_view() {
        for (eyeHeight in floatArrayOf(1.10f, 1.25f, 1.60f, 1.80f)) for (turn in -180..180 step 30) for (tilt in -45..30 step 5) {
            val yaw = Math.toRadians(turn.toDouble()).toFloat(); val pitch = Math.toRadians(tilt.toDouble()).toFloat(); val eye = P3(0.1f, eyeHeight, -0.2f)
            val p = Camps.waiting(null, eye, yaw, pitch) - eye; val l = p.len()
            val off = Math.toDegrees(kotlin.math.acos((p.x * -kotlin.math.sin(yaw) * kotlin.math.cos(pitch) + p.y * kotlin.math.sin(pitch) + p.z * -kotlin.math.cos(yaw) * kotlin.math.cos(pitch)) / l).toDouble())
            assertTrue("eye $eyeHeight, head turned $turn, tilted $tilt: tent $off degrees from the middle", off < 25.5)
            assertTrue("$l m away", l in 0.45f..0.55f); assertTrue("${p.y} over the eye", p.y in -0.30f..0.05f)
        }
    }

    // ---- the outline of the surface it stands on

    /** Half a table's sides as the camp sees them: how far the edge is to the right, the left, the front and the back. */
    private fun edges(t: com.jamesashley.expedition.terrain.Tabletop): List<Float> { fun out(dx: Float, dz: Float): Float { var d = 0f; while (d < 2f && t.beyond(dx * d, dz * d) < 0f) d += 0.005f; return d }; return listOf(out(1f, 0f), out(-1f, 0f), out(0f, 1f), out(0f, -1f)) }

    @Test fun test_tabletop_is_traced_on_the_scan_and_knows_the_floor() {
        // A table 1.2 x 0.6 m, 0.65 high, its middle 0.75 m ahead.
        val g = ground(seated, room { box(0f, 0f, -0.75f, 0.6f, 0.65f, 0.3f) }); val s = Stand(P3(0.1f, 0.65f, -0.75f), 0f, Base.Top)
        val t = Camps.tabletop(g, s)!!; val e = edges(t); for ((is_, want) in e.zip(listOf(0.5f, 0.7f, 0.3f, 0.3f))) assertTrue("$e", abs(is_ - want) < 0.04f)
        assertEquals(-0.65f, t.below!!, 0.03f)
    }

    @Test fun test_tabletop_takes_the_planes_own_outline_and_turns_with_the_camp() {
        val g = ground(seated, room { box(0f, 0f, -0.75f, 0.6f, 0.65f, 0.3f) })
        // The plane is told a little smaller than the scan and in the headset's order, here from the right hand corner.
        g.tops = listOf(com.jamesashley.expedition.kit.platform.Top(0.66f, floatArrayOf(0.55f, -1.0f, 0.55f, -0.5f, -0.55f, -0.5f, -0.55f, -1.0f)), com.jamesashley.expedition.kit.platform.Top(0f, floatArrayOf(-2f, -2f, 2f, -2f, 2f, 2f, -2f, 2f)))
        val e = edges(Camps.tabletop(g, Stand(P3(0f, 0.65f, -0.75f), (PI / 2).toFloat(), Base.Top))!!)
        for ((is_, want) in e.zip(listOf(0.25f, 0.25f, 0.55f, 0.55f))) assertTrue("$e", abs(is_ - want) < 0.012f)
    }

    @Test fun test_tabletop_a_chair_under_the_edge_is_what_lies_below() {
        val g = ground(seated, room { box(0f, 0f, -0.85f, 0.6f, 0.70f, 0.3f); box(0f, 0f, -0.42f, 0.2f, 0.45f, 0.12f) })
        assertEquals(-0.25f, Camps.tabletop(g, Stand(P3(0f, 0.70f, -0.85f), 0f, Base.Top))!!.below!!, 0.03f)
    }

    @Test fun test_tabletop_none_on_a_wall_a_cloud_or_in_the_unknown() {
        val g = ground(seated, room { box(0f, 0f, -0.75f, 0.6f, 0.65f, 0.3f) })
        assertEquals(null, Camps.tabletop(g, Stand(P3(0f, 0.65f, -0.75f), 0f, Base.Wall))); assertEquals(null, Camps.tabletop(g, Stand(P3(0f, 0.65f, -0.75f), 0f, Base.Cloud)))
        assertEquals(null, Camps.tabletop(null, Stand(P3(0f, 0.65f, -0.75f), 0f, Base.Top))); assertEquals(null, Camps.tabletop(g, Stand(P3(0f, 1.2f, 0.2f), 0f, Base.Top)))
    }

    @Test fun test_outline_of_a_plane_with_mixed_up_corners_is_its_hull() {
        fun p(vararg v: Float) = FloatArray(v.size / 2 * 3) { if (it % 3 == 1) 0.7f else v[it / 3 * 2 + (if (it % 3 == 2) 1 else 0)] }
        val o = com.jamesashley.expedition.kit.platform.Walls.outline(p(0f, 0f, 1f, 1f, 1f, 0f, 0f, 1f))!!
        assertEquals(8, o.size); val t = com.jamesashley.expedition.terrain.Tabletop(o); assertTrue(t.beyond(0.5f, 0.5f) < -0.45f && t.beyond(1.1f, 0.5f) > 0.09f)
        val l = com.jamesashley.expedition.kit.platform.Walls.outline(p(0f, 0f, 1f, 0f, 1f, 0.4f, 0.4f, 0.4f, 0.4f, 1f, 0f, 1f))!!
        assertTrue("an L keeps its corner", com.jamesashley.expedition.terrain.Tabletop(l).beyond(0.8f, 0.8f) > 0.3f)
    }

    @Test fun test_a_wall_camp_keeps_its_hanging_rock_out_of_a_sideboard() {
        val eye = P3(0f, 1.60f, 0f); val foot = 1.60f - Camps.IDEAL
        fun on(high: Float) = Camps.near(ground(eye, room { wall(1.0f); if (high > 0f) box(0f, 0f, -0.82f, 1.2f, high, 0.18f) }), eye, P3(-0.25f, 1.1f, -0.6f), true)!!.stand
        assertEquals(Base.Wall, on(0f).on); assertEquals("well under it", Base.Wall, on(foot - 0.45f).on)
        val s = on(foot - 0.08f); assertTrue("${s.on}: 8 cm under its foot", s.on != Base.Wall)
    }

    @Test fun test_near_costs_little_enough_for_a_frame() {
        val all = ArrayList<Float>()
        for (pass in 0..2) for (seed in 0 until 60) {
            val rnd = Random(seed); fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
            // A full room: twenty boxes, most of them at table height and near.
            val g = ground(seated, room(2f) { repeat(20) { box(r(-1.3f, 1.3f), 0f, r(-1.5f, -0.4f), r(0.1f, 0.4f), r(0.4f, 0.8f), r(0.1f, 0.3f)) } })
            repeat(25) { val t = P3(r(-0.6f, 0.6f), r(0.5f, 1.0f), r(-0.9f, -0.3f)); val a = Camps.Asks(Levels.all[seed % 8]); val t0 = System.nanoTime(); Camps.near(g, seated, t, true, null, a); if (pass == 2) all += (System.nanoTime() - t0) / 1e6f }
        }
        all.sort(); println("near, a full room: mean %.2f ms, 99 of 100 %.2f, worst %.2f".format(all.average(), all[all.size * 99 / 100], all.last()))
    }
}
