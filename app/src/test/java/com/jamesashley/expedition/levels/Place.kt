package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/**
 * A tool, not a test: where a last ledge [key] fits, a short walk from a level's last goal, so that there is a rope to string
 * while the others still come. Arguments: level, key. Prints the places [Check] and the rock's shape allow, the roomiest first.
 */
fun main(a: Array<String>) {
    val p = Pages.all[a[0].toInt() - 1]; val v = p.level; val tu = Tuning(); val from = v.ledge(v.legs.last().goal); val was = Check().faults(p).size; val all = ArrayList<Triple<Float, Page, P3>>(); val why = HashMap<String, Int>()
    for (x in -42..42 step 2) for (y in 10..58 step 2) for (z in 2..26 step 3) {
        val at = P3(x / 100f, y / 100f, z / 100f); if (at.to(from.at) > .34f || v.ledges.any { it.at.to(at) < .20f } || Hang.steepest(from.at, at, tu) > 1f) continue
        val rope = Hang.length(from.at, at, tu); val q = p.with(v.ledges + LedgeSpec(a[1], at, P3(at.x, 0f, at.z + .45f).unit()), v.legs + Leg(a[1], Math.round(rope * 122) / 100f, listOf(a[1])))
        val f = Check().faults(q); if (f.size > was) { for (e in f) why.merge(e.text.replace(Regex("[0-9.]+"), "#"), 1, Int::plus); continue }
        all += Triple(v.ledges.minOf { it.at.to(at) }, q, at)
    }
    println("${all.size} places by geometry"); if (all.isEmpty()) why.entries.sortedByDescending { it.value }.take(12).forEach { println("  ${it.value}x ${it.key}") }
    for ((room, q, at) in all.sortedByDescending { it.first }.take(40)) { val d = dips(q).values.max(); if (d < .012f) println("  ${Math.round(at.x * 100)}, ${Math.round(at.y * 100)}, ${Math.round(at.z * 100)}  coil ${q.level.legs.last().coil}  %.2f from the next ledge, ropes dip %.0f mm, slope %.2f, hidden ${hidden(q)}".format(room, d * 1000, Hang.steepest(from.at, at, tu))) }
}
