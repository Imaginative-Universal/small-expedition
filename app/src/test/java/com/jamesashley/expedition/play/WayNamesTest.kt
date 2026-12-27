package com.jamesashley.expedition.play

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.ui.PanelSize
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/** The names over the two ledges of a choice: from a seat and standing, on mountains of Free Climb that have one, each is whole and near its own ledge, and on nobody's ring. */
class WayNamesTest {
    @Test fun bothNames_areWhole_andNearTheirOwnLedge() {
        val mm = 0.0008f; val w = PanelSize.WAY_W * mm * PanelSize.TAG_SCALE; val h = PanelSize.TAG_H * mm * PanelSize.TAG_SCALE
        val some = (1..40).asSequence().flatMap { row -> (1..2).asSequence().map { Levels.free(row, it, true) } }.filter { l -> l.legs.any { it.fork != null } }.take(8).toList(); assertEquals(8, some.size)
        var n = 0; var nowhere = 0; var other = 0; var together = 0; val far = ArrayList<Float>()
        for (v in some) {
            val pos = Massif(v).mesh(Base.Top).pos; val leg = v.legs.first { it.fork != null }; val two = listOf(leg.way[0], leg.fork!!)
            for (turned in intArrayOf(-20, 0, 20)) for (below in floatArrayOf(0.30f, 0.45f, 0.75f)) for (d in floatArrayOf(0.63f, 0.80f, 1.10f)) {
                val yaw = Math.toRadians(turned.toDouble()).toFloat(); fun room(p: P3) = P3(cos(yaw) * p.x + sin(yaw) * p.z, p.y, -sin(yaw) * p.x + cos(yaw) * p.z)
                val e = P3(0f, below, d); val rings = v.ledges.map { room(it.at) }; val s = Sight(pos, P3.ZERO, yaw, e, rings); val at = two.map { room(v.ledge(it).at) }
                val c = at.map { CardSpot.name(s, it, w, h, rings) }; n += 2
                fun angle(a: P3, b: P3): Float { val x = (a - e).unit(); val y = (b - e).unit(); return Math.toDegrees(acos((x.x * y.x + x.y * y.y + x.z * y.z).coerceIn(-1f, 1f)).toDouble()).toFloat() }
                for (k in 0..1) { val p = c[k]; if (p == null) { nowhere++; continue }; assertTrue(CardSpot.clear(s, p, w, h)); far += angle(p, at[k]); if (angle(p, at[k]) > angle(p, at[1 - k])) other++ }
                val a = c[0]; val b = c[1]; if (a != null && b != null && angle(a, b) < Math.toDegrees((w / d).toDouble()) && abs(a.y - b.y) < h) together++
            }
        }
        far.sort(); println("ways: $n names, $nowhere without a place, $other nearer to the other ledge, $together over each other; degrees from the ledge: half ${far[far.size / 2]}, worst ${far.last()}")
        assertEquals("nearer to the other ledge", 0, other); assertEquals("over each other", 0, together); assertTrue("$nowhere of $n", nowhere <= n / 50); assertTrue("${far.last()}", far.last() < 12f)
    }
}
