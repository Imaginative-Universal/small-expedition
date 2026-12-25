package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import org.junit.Test

/** Not a check: draws the mountains to shots/terrain/. PIC="1 5" picks levels, VIEWS="front left side cloud" views. */
class LookAt {
    @Test fun pictures() {
        val ids = (System.getenv("PIC") ?: "1").split(" ").map { it.toInt() }; val views = (System.getenv("VIEWS") ?: "front left side").split(" ")
        for (v in Levels.all + (1..3).map { Levels.free(it * 7, it * 2) }) if (v.id in ids) {
            Massif(v); val t = System.nanoTime(); val m = Massif(v); println("${v.name}: ${(System.nanoTime() - t) / 1000000} ms, ${m.mesh.count} facets, mended ${m.mended}, dropped ${m.dropped}; ${m.log}")
            for (w in views) when (w) { "black" -> Draw.black(m, "${v.id}-black"); "front" -> Draw.front(m, "${v.id}-front"); "ropes" -> Draw.front(m, "${v.id}-ropes", ropes = true); "left" -> Draw.left(m, "${v.id}-left"); "side" -> Draw.side(m, "${v.id}-side"); "cloud" -> Draw.front(m, "${v.id}-cloud", cloud = true)
                "wall" -> Draw.view(m, "${v.id}-wall", com.jamesashley.expedition.sim.P3(-0.45f, 0.50f, 0.85f), com.jamesashley.expedition.sim.P3(0f, 0.18f, -0.05f), fov = 84f, wall = true)
                "wallside" -> Draw.view(m, "${v.id}-wallside", com.jamesashley.expedition.sim.P3(1.05f, 0.40f, 0.45f), com.jamesashley.expedition.sim.P3(0.05f, 0.18f, -0.08f), wall = true)
                "back" -> Draw.view(m, "${v.id}-back", com.jamesashley.expedition.sim.P3(-0.75f, 0.60f, -0.95f), com.jamesashley.expedition.sim.P3(0f, 0.28f, -0.05f))
                // As a cloud on the ceiling or in the room is hung: the eye 2.4 degrees under the flag's tip.
                "cloudeye" -> { val g = Shape.goal(v); val y = g.y + Shape.FLAG - (0.75f - g.z) * 0.0425f; Draw.view(m, "${v.id}-cloudeye", com.jamesashley.expedition.sim.P3(0f, y, 0.80f), com.jamesashley.expedition.sim.P3(0f, y - 0.24f, 0f), cloud = true, ropes = true, fov = 82f) }
                // One ledge as large as life, from the seat's own direction: NEAR="knee" or the second ledge of the page.
                "near" -> { val l = v.ledges.firstOrNull { it.key == System.getenv("NEAR") } ?: v.ledges[2]; val eye = com.jamesashley.expedition.sim.P3(0f, 0.45f, 0.75f); val d = (l.at - eye).unit(); Draw.view(m, "${v.id}-near", l.at - d * 0.42f + com.jamesashley.expedition.sim.P3(0f, 0.06f, 0f), l.at, ropes = true, fov = 34f) }
                "close" -> Draw.view(m, "${v.id}-close", com.jamesashley.expedition.sim.P3(0f, 0.45f, 0.62f), com.jamesashley.expedition.sim.P3(0f, 0.30f, 0f), fov = 44f) }
        }
    }

    /** FREE="a b": the random mountains a to b (seed 100 + i, day 1 + i / 2), one picture each, for a contact sheet. */
    @Test fun random() {
        val (a, b) = (System.getenv("FREE") ?: return).split(" ").map { it.toInt() }
        for (i in a..b) { val m = Massif(Levels.free(100 + i, 1 + i / 2)); Draw.front(m, "free-$i"); if (System.getenv("BACKS") != null) Draw.view(m, "free-$i-back", com.jamesashley.expedition.sim.P3(-0.75f, 0.60f, -0.95f), com.jamesashley.expedition.sim.P3(0f, 0.28f, -0.05f)); println("$i: ${m.mesh.count} facets, ${m.log}") }
    }

    /** ROW="seed stages": the mountains of one Free Climb as they come, in colour and black. */
    @Test fun row() {
        val (s, n) = (System.getenv("ROW") ?: return).split(" ").map { it.toInt() }
        for (i in 1..n) { val v = Levels.free(s, i); val m = Massif(v); println("row $s stage $i: ${m.guise}, ${m.mesh.count} facets, ${m.log}"); Draw.front(m, "row-$i"); Draw.black(m, "row-$i-black") }
    }

    /** SPILL="1 2 3": those levels on a table 1.2 x 0.6 m near its front edge and near a corner, and on a round one 0.8 m wide. */
    @Test fun tables() {
        for (id in (System.getenv("SPILL") ?: return).split(" ").map { it.toInt() }) { val m = Massif(Levels.of(id))
            for ((n, t) in MassifChecks.TABLES) { var ms = 999L; var q = m.standing(t); repeat(6) { val c = System.nanoTime(); q = m.standing(t); ms = minOf(ms, (System.nanoTime() - c) / 1000000) }; println("$id $n: $ms ms (${m.spilled}), ${m.mesh.count} facets, now ${q.mesh.count}")
                Draw.on(m, t, "$id-$n", com.jamesashley.expedition.sim.P3(if (n == "corner") 0.62f else -0.30f, 0.45f, 0.86f), com.jamesashley.expedition.sim.P3(0f, 0.16f, 0f), 80f)
                if (System.getenv("LOW") != null) Draw.on(m, t, "$id-$n-low", com.jamesashley.expedition.sim.P3(0.45f, -0.02f, 0.80f), com.jamesashley.expedition.sim.P3(0f, 0.03f, 0.1f), 62f) } }
    }
}
