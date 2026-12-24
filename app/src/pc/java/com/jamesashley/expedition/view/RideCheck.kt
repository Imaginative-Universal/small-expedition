package com.jamesashley.expedition.view
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
fun main() { for (p in Pages.all) { val l = p.level; val m = Massif(l); val eye = P3(0f, .45f, .75f)
    for (leg in l.legs) for ((a, b) in leg.way.zipWithNext() + (if (l.id == 8) listOf(l.legs.last().goal to l.camp.key, l.ledges.maxByOrNull { it.at.y }!!.key to l.camp.key) else emptyList())) { if (a == b) continue; val r = l.rope(a, b); val v = FloatArray(3); var inside = 0; var hid = 0; var deep = 0f
        for (i in 4..96) { r.point(i / 100f, v, 0); val q = P3(v[0], v[1], v[2]); val d = m.depth(q); if (d < 0f) inside++; deep = minOf(deep, d); val w = q - eye; val s = m.along(eye, w.unit(), w.len()); if (s != null && s.at.to(eye) < w.len() - .006f) hid++ }
        if (inside > 3 || hid > 25) println("${l.id} $a-$b: in the rock $inside of 93 points (${"%.0f".format(deep * 1000)} mm), hidden from the chair $hid of 93") } } }
