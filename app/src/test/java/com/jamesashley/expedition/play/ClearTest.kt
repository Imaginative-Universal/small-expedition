package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.ui.PanelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cards that stand while the player moves ([Clear]): on every expedition, from a seat and standing, the head goes up to 45 cm to a side, up, and toward the mountain after a card has
 * come up. Wherever rock is then before the card there is another place, and that one is clear.
 */
class ClearTest {
    private val mm = 0.0008f
    private class Count { var cards = 0; var hidden = 0; var lost = 0; override fun toString() = "$cards looked at, $hidden hidden after the move, $lost of them without a clear place" }

    /** What a story says stands off the scene it is about: from every eye it covers nobody at the ledge and is itself seen whole. */
    @Test fun test_a_story_line_does_not_stand_before_its_scene() {
        var all = 0; var none = 0; val w = PanelSize.SAY_W * mm * 0.5f; val h = PanelSize.SAY_H * mm * 0.5f
        for (row in com.jamesashley.expedition.levels.Free.STORY) { val v = com.jamesashley.expedition.levels.Free.think(row, 1, 1, fork = true) { true }.page.level
            val pos = Massif(v).mesh(Base.Top).pos; val i = v.legs.indexOfFirst { it.fork != null }; val from = if (i <= 0) v.camp.at else v.ledge(v.legs[i - 1].goal).at
            for (turned in intArrayOf(-25, 0, 25)) for (below in floatArrayOf(0.45f, 0.75f)) for (d in floatArrayOf(0.63f, 0.80f, 1.10f)) {
                val yaw = Math.toRadians(turned.toDouble()).toFloat(); fun room(p: P3) = P3(cos(yaw) * p.x + sin(yaw) * p.z, p.y, -sin(yaw) * p.x + cos(yaw) * p.z)
                val s = Sight(pos, P3.ZERO, yaw, P3(0f, below, d), v.ledges.map { room(it.at) }); val rings = v.ledges.map { room(it.at) }
                for (at in listOf(v.camp.at, from)) { all++; val c = CardSpot.apart(s, room(at), w, h, rings); if (c == null) none++ else assertTrue(CardSpot.clear(s, c, w, h)) }
            } }
        println("CAPTION: $all looked at, $none without a place that covers nobody"); assertTrue("$none of $all", none * 20 <= all)
    }

    @Test fun test_a_card_that_gets_behind_the_mountain_finds_a_clear_place() {
        val result = Count(); val hint = Count(); val line = Count(); val ahead = Count(); var old = 0; var was = 0
        for (v in Levels.all) {
            val pos = Massif(v).mesh(Base.Top).pos; val goal = v.ledge(v.legs.last().goal).at; val first = v.ledge(v.legs.first().goal).at
            for (turned in intArrayOf(-25, 0, 25)) for (below in floatArrayOf(0.45f, 0.75f)) for (d in floatArrayOf(0.63f, 0.80f, 1.10f)) {
                val eye = P3(0f, below, d); val yaw = Math.toRadians(turned.toDouble()).toFloat()
                fun room(p: P3) = P3(cos(yaw) * p.x + sin(yaw) * p.z, p.y, -sin(yaw) * p.x + cos(yaw) * p.z)
                val posts = v.ledges.map { room(it.at) }; fun sight(e: P3) = Sight(pos, P3.ZERO, yaw, e, posts)
                val top = room(goal); val low = room(first); val size = Boards.resultSize(mm); val w = PanelSize.HINT_W * mm * Boards.HINT; val h = PanelSize.HINT_H * mm * Boards.HINT
                val lw = PanelSize.SAY_W * mm * 0.5f; val lh = PanelSize.SAY_H * mm * 0.5f; val aw = PanelSize.SAY_W * mm * 1.2f; val ah = PanelSize.SAY_START_H * mm * 1.2f
                val way = Boards.way(v).map { CardSpot.Ball(room(it.at), it.r) }; val guard = CardSpot.guard(listOf(top), top)
                fun card(s: Sight) = CardSpot.card(s, size.first, size.second, top, guard, 1f, 0f)?.at
                fun note(s: Sight) = CardSpot.find(s, w, h, P3(0f, s.eye.y - 0.2f, 0f), way, -1f)?.at
                val here = sight(eye); val c0 = card(here)!!; val n0 = note(here)!!; val l0 = CardSpot.line(here, low, lw, lh); val out = P3(-eye.x, 0f, -eye.z).unit(); val a0 = P3(eye.x + out.x * 1.5f, eye.y - 0.36f, eye.z + out.z * 1.5f)
                // What a place just found is worth: it stays where it is while nobody moves.
                assertTrue("result ${v.id}", CardSpot.clear(here, c0, size.first, size.second)); assertTrue("hint ${v.id}", CardSpot.clear(here, n0, w, h)); l0?.let { assertTrue("line ${v.id}", CardSpot.clear(here, it, lw, lh)) }
                // Where the hint card used to stand (until build 27).
                val a = atan2(eye.x, eye.z) - 0.72f; was++; if (!CardSpot.clear(here, P3(eye.x - sin(a) * 0.72f, 0.42f, eye.z - cos(a) * 0.72f), w, h)) old++
                for (m in listOf(P3(0.25f, 0f, 0f), P3(-0.25f, 0f, 0f), P3(0.45f, 0f, 0f), P3(-0.45f, 0f, 0f), P3(0f, 0.25f, 0f), P3(0f, 0.05f, -0.12f), P3(0f, 0f, 0.2f))) {
                    val s = sight(eye + m)
                    fun look(n: Count, at: P3?, pw: Float, ph: Float, k: (P3) -> Float = { 1f }, anew: () -> P3?) { if (at == null) return; n.cards++; if (CardSpot.clear(s, at, pw, ph)) return; n.hidden++; val p = anew(); if (p == null || !CardSpot.clear(s, p, pw * k(p), ph * k(p))) n.lost++ }
                    look(result, c0, size.first, size.second) { card(s) }; look(hint, n0, w, h) { note(s) }; look(line, l0, lw, lh) { CardSpot.line(s, low, lw, lh) }; look(ahead, a0, aw, ah, { CardSpot.shrink(s.eye, it) }) { CardSpot.nearer(s, a0, aw, ah) }
                }
            }
        }
        println("CLEAR result: $result"); println("CLEAR hint: $hint; at its old place $old of $was were hidden from the start"); println("CLEAR line at a thing: $line"); println("CLEAR line ahead: $ahead")
        assertEquals("result cards without a clear place", 0, result.lost); assertEquals("hint cards", 0, hint.lost); assertEquals("lines at a thing", 0, line.lost); assertEquals("lines ahead", 0, ahead.lost)
    }
}
