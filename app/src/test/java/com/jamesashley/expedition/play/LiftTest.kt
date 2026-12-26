package com.jamesashley.expedition.play

import com.jamesashley.expedition.kit.platform.Soup
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Spot
import com.jamesashley.expedition.sim.Surfaces
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Plinth
import com.jamesashley.expedition.terrain.Tabletop
import com.pico.spatial.core.math.Vector3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** A mountain lifted over furniture that is too low: the rock under it, and its height for the eye of whoever comes. */
class LiftTest {
    private val standing = P3(0f, 1.60f, 0f); private val level = Levels.of(2); private val asks = Camps.Asks(level)
    private fun room(more: Soup.() -> Unit): FloatArray { val s = Soup(); fun p(x: Float, z: Float): Vector3 { return Vector3(x, 0f, z) }; s.quad(p(-3f, -3f), p(3f, -3f), p(3f, 3f), p(-3f, 3f)); s.more(); return s.result() }
    /** A cabinet 1.2 by 0.8 m, [high]; the player walks over to it. */
    private fun cabinet(high: Float = 0.52f, half: Float = 0.6f, more: Soup.() -> Unit = {}) = Furniture(room { box(0f, 0f, -2f, half, high, 0.4f); more() }, emptyList(), standing)

    @Test fun fit_topTooLow_standsOnRockDownToTheRealTop() {
        val f = cabinet(); val p = f.pieces.single(); val s = f.fit(p, P3(0f, 1.6f, -1.25f), asks)!!.stand; println(p.said(standing))
        assertEquals(Base.Rock, s.on); assertEquals("the height the hands want", 1.6f - Camps.under(level), s.foot.y, 0.01f); assertEquals("down to the cabinet", 0.52f, s.ground.y, 0.02f); assertEquals(s.foot.y - s.ground.y, s.drop, 1e-4f); assertNotNull(s.rim)
    }
    @Test fun fit_topAtHandHeight_needsNone() { val f = cabinet(0.8f); val s = f.fit(f.pieces.single(), P3(0f, 1.6f, -1.25f), asks)!!.stand; assertEquals(Base.Top, s.on); assertEquals(0f, s.drop, 0f); assertEquals(s.foot, s.ground) }
    @Test fun under_nothingOfItStandsOutOverTheEdge() {
        for (n in listOf(1, 2, 5, 8)) { val f = cabinet(); val s = f.fit(f.pieces.single(), P3(0f, 1.6f, -1.25f), Camps.Asks(Levels.of(n)))!!.stand; val m = Plinth.under(Massif(Levels.of(n)), s.drop, Tabletop(s.rim!!)); assertNotNull("expedition $n", m); val pos = m!!.pos; val c = cos(s.yaw); val w = sin(s.yaw); var low = 0
            for (i in 0 until pos.size / 3) { if (pos[i * 3 + 1] > -s.drop * 0.8f) continue; low++; val x = s.foot.x + c * pos[i * 3] + w * pos[i * 3 + 2]; val z = s.foot.z - w * pos[i * 3] + c * pos[i * 3 + 2]; assertTrue("$n: $x $z", abs(x) <= 0.6f && z in -2.4f..-1.6f) }
            assertTrue(low > 50); assertEquals("it stands on the cabinet", s.ground.y, s.foot.y + pos.filterIndexed { i, _ -> i % 3 == 1 }.min(), 0.005f) }
    }
    /** No triangle of the rock is in a card or before it, for the result, the menu and the hint, on every expedition. */
    @Test fun cards_standClearOfTheRock() {
        val mm = 0.0008f; var cards = 0
        for (id in 1..8) { val v = Levels.of(id); val rock = Massif(v); val under = Camps.under(v); val goal = v.ledge(v.legs.last().goal).at
            for (drop in listOf(0.15f, 0.45f, 0.70f)) { val base = Plinth.under(rock, drop, Plinth.top(1.2f, 0.8f))!!.pos; val all = rock.mesh(Base.Rock).pos + base
                for (turned in listOf(-20, 0, 20)) for (d in listOf(0.68f, 0.90f)) for (side in listOf(1f, -1f)) { val eye = P3(0f, under, d); val yaw = Math.toRadians(turned.toDouble()).toFloat(); val c = cos(yaw); val n = sin(yaw); fun put(p: P3): P3 { return P3(c * p.x + n * p.z, p.y, -n * p.x + c * p.z) }
                    val sight = Sight(all, P3.ZERO, yaw, eye, v.ledges.map { put(it.at) }); val top = put(goal); val by = put(CardSpot.beside(v, goal, P3(c * eye.x - n * eye.z, eye.y, n * eye.x + c * eye.z))); val s = Boards.resultSize(mm); val way = Boards.way(v).map { CardSpot.Ball(put(it.at), it.r) }
                    val spots = listOf(Triple(CardSpot.card(sight, s.first, s.second, by, Boards.guard(listOf(top), top), side, 0f), s.first, s.second), Triple(CardSpot.find(sight, Boards.MENU_W, Boards.MENU_H, P3(0f, under - 0.2f, 0f), emptyList(), side), Boards.MENU_W, Boards.MENU_H), Triple(CardSpot.find(sight, 0.16f * Boards.HINT, 0.12f * Boards.HINT, P3(0f, under - 0.2f, 0f), way, -side), 0.16f * Boards.HINT, 0.12f * Boards.HINT))
                    for ((spot, w, h) in spots) { val at = spot!!.at; val a = kotlin.math.atan2(eye.x - at.x, eye.z - at.z); cards++
                        for (j in -4..4) for (i in -4..4) { val u = w * i / 8; val to = P3(at.x + cos(a) * u, at.y + h * j / 8, at.z - sin(a) * u); val t = ray(base, eye, to - eye, ::put); assertTrue("expedition $id, %.2f m of rock, turned $turned: rock at %.2f of the way to a card".format(drop, t), t > 1.01f) } } } } }
        println("cards: $cards beside a mountain on its rock, none in it or behind it")
    }
    /** Whoever falls beside the foot comes to lie on the rock under the mountain or past it, never inside it where nobody sees them; from round every ledge, on a wide top and a small one. */
    @Test fun falls_nobodyLiesInsideTheRock() {
        var falls = 0; var onIt = 0; val foot = P3(0.3f, 1f, -0.2f); val yaw = 0.4f; val c = cos(yaw); val n = sin(yaw); fun put(p: P3): P3 { return P3(c * p.x + n * p.z, p.y, -n * p.x + c * p.z) + foot }
        for ((wide, deep) in listOf(1.2f to 0.8f, 0.5f to 0.44f)) for (id in 1..8) for (drop in listOf(0.15f, 0.45f, 0.70f)) { val v = Levels.of(id); val rock = Massif(v); val base = Plinth.under(rock, drop, Plinth.top(wide, deep))?.pos ?: continue; val s = Stand(foot, yaw, Base.Rock, drop)
            fun home(p: P3): P3 { val x = p.x - foot.x; val z = p.z - foot.z; return P3(c * x - n * z, p.y - foot.y, n * x + c * z) }
            val room = object : Surfaces { override val source = "test"; override fun near(p: P3, r: Float): Spot? = null
                override fun along(eye: P3, look: P3, max: Float): Spot? { val h = home(eye); val y = if (abs(h.x) < wide / 2 && abs(h.z) < deep / 2 && h.y > -drop - 0.001f) 1f - drop else 0f; return Spot(P3(eye.x, y, eye.z), P3.UP, true).takeIf { eye.y - y <= max } } }
            val run = Trek(v.placed(foot, yaw), OnBase(rock.placed(s, room), base, s), P3(0.3f, 1.6f, 0.6f), stand = s)
            for (l in v.ledges) for (k in 0 until 12) for (r in listOf(0.06f, 0.14f)) { val q = P3(l.at.x + cos(k * 0.5236f) * r, l.at.y - 0.03f, l.at.z + sin(k * 0.5236f) * r); if (rock.depth(q) < 0.01f || q.y < 0.02f) continue
                val e = run.below.land(put(q)); val h = home(e); falls++; var over = 0; var on = false
                for (i in base.indices step 9) { val ax = base[i] - h.x; val az = base[i + 2] - h.z; val bx = base[i + 3] - h.x; val bz = base[i + 5] - h.z; val ex = base[i + 6] - h.x; val ez = base[i + 8] - h.z; val u = bx * ez - bz * ex; val w = ex * az - ez * ax; val t = ax * bz - az * bx
                    if (!(u >= 0f && w >= 0f && t >= 0f || u <= 0f && w <= 0f && t <= 0f) || abs(u + w + t) < 1e-10f) continue; val y = (u * base[i + 1] + w * base[i + 4] + t * base[i + 7]) / (u + w + t); if (y > h.y + 0.003f) over++ else if (y > h.y - 0.003f) on = true }
                if (on) onIt++; assertTrue("expedition $id, %.2f m of rock on %.1f x %.1f: from $q they lie inside it at $h".format(drop, wide, deep), over % 2 == 0) } }
        assertTrue(onIt > 100); println("falls: $falls, of them $onIt onto the rock under the mountain, none into it")
    }
    /** How far along [d] from [e] the first of the triangles is, 1 at its end. */
    private fun ray(pos: FloatArray, e: P3, d: P3, put: (P3) -> P3): Float { var first = 9f
        for (k in pos.indices step 9) { val a = put(P3(pos[k], pos[k + 1], pos[k + 2])); val u = put(P3(pos[k + 3], pos[k + 4], pos[k + 5])) - a; val v = put(P3(pos[k + 6], pos[k + 7], pos[k + 8])) - a; val h = d.cross(v); val q = u dot h; if (abs(q) < 1e-9f) continue
            val s = e - a; val b = (s dot h) / q; if (b < 0f || b > 1f) continue; val g = s.cross(u); val m = (d dot g) / q; if (m < 0f || b + m > 1f) continue; val t = (v dot g) / q; if (t > 0.02f && t < first) first = t }
        return first }
    @Test fun raised_topTooSmallForRock_keepsTheCloud() { val f = Furniture(room { box(0f, 0f, -2f, 0.08f, 0.5f, 0.3f) }, emptyList(), standing); val s = f.raised(Stand(P3(0f, 1.15f, -2f), 0f, Base.Cloud), 1.15f, 0.5f); assertEquals(Base.Cloud, s.on); assertEquals(0f, s.drop, 0f) }
    /** A television on the cabinet: rock would run through it. */
    @Test fun raised_somethingStandsOnTheTop_keepsTheCloud() { val f = cabinet { box(0f, 0.52f, -2f, 0.16f, 0.35f, 0.12f) }; assertEquals(Base.Cloud, f.raised(Stand(P3(0f, 1.15f, -2f), 0f, Base.Cloud), 1.15f, 0.52f).on); assertEquals(Base.Rock, cabinet().raised(Stand(P3(0f, 1.15f, -2f), 0f, Base.Cloud), 1.15f, 0.52f).on) }

    @Test fun to_neverUnderTheRealTop_andOnItWhenNoRockIsLeft() {
        val s = Stand(P3(1f, 1.15f, -2f), 0.3f, Base.Rock, 0.63f, FloatArray(8)); val up = Lift.to(s, 1.3f); assertEquals(Base.Rock, up.on); assertEquals(0.78f, up.drop, 1e-4f); assertEquals(0.52f, up.ground.y, 1e-4f)
        for (y in listOf(0.53f, 0.3f)) { val on = Lift.to(s, y); assertEquals(Base.Top, on.on); assertEquals(0.52f, on.foot.y, 1e-4f); assertEquals(0f, on.drop, 0f) }
    }
    /** The mountain was made for somebody who stands, 1.60 m; these come: on a chair with wheels, seated, small and tall. */
    @Test fun settled_everyEye_getsAMountainInReachOfTheHands() {
        val under = Camps.under(level)
        for (high in listOf(0.40f, 0.52f, 0.75f)) { val f = cabinet(high); val was = f.fit(f.pieces.single(), P3(0f, 1.6f, -1.25f), asks)!!.stand
            for (h in listOf(0.9f, 1.1f, 1.3f, 1.5f, 1.7f, 1.85f)) { val e = P3(0f, h, -1.25f); val to = Lift.settled(f, was, e, level); val s = to ?: was
                println("top %.2f, eye %.2f: %s %.2f under the eye, %.2f m of rock%s".format(high, h, s.on, h - s.foot.y, s.drop, if (to == null) ", stays" else ""))
                assertTrue("top $high, eye $h: ${h - s.foot.y} under it", h - s.foot.y in Camps.HIGH - 0.13f..Camps.LOW_HAND)
                if (s.on == Base.Rock) assertEquals("as high as this mountain wants", under, h - s.foot.y, Lift.GOOD + 0.001f); assertTrue("not under the furniture", s.foot.y >= was.ground.y - 1e-3f)
                assertEquals(was.foot.x, s.foot.x, 1e-4f); assertEquals(was.foot.z, s.foot.z, 1e-4f); assertEquals(was.yaw, s.yaw, 0f); assertNull("once is enough", Lift.settled(f, s, e, level)) } }
    }
    @Test fun settled_cloudOverTheFloor_followsTheEye_andAWallStays() {
        val c = Stand(P3(0f, 1.15f, -2f), 0f, Base.Cloud); val to = Lift.settled(null, c, P3(0f, 1.1f, -1.2f), level)!!; assertEquals(Base.Cloud, to.on); assertEquals(1.1f - Camps.under(level), to.foot.y, 1e-4f)
        assertNull(Lift.settled(null, Stand(c.foot, 0f, Base.Wall), P3(0f, 1.1f, -1.2f), level)); assertNull("a trifle", Lift.settled(null, c, P3(0f, 1.15f + Camps.under(level) + 0.1f, -1.2f), level))
    }
}
