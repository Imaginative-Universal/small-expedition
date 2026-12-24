package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: for every rope of the pages, how deep the rock is along it, in millimetres, every few centimetres from the start. */
fun main(args: Array<String>) {
    val tu = Tuning()
    for (p in Pages.all) if (args.isEmpty() || p.level.id.toString() in args) {
        val v = p.level; val m = Massif(v); val seen = HashSet<Pair<String, String>>()
        val all = v.legs.indices.flatMap { (listOf(v.start(it)) + v.legs[it].way).zipWithNext() } + p.pays.flatMap { (listOf(v.start(it.leg)) + it.way).zipWithNext() }
        for (h in all) if (h !in p.palms && seen.add(h)) {
            val a = v.ledge(h.first).at; val b = v.ledge(h.second).at; val c = Curve(tu); c.set(a, b)
            val n = (c.length / .03f).toInt(); val s = (1 until n).joinToString(" ") { i -> val q = c.at(i / n.toFloat()); val d = -m.depth(q) * 1000; val end = q.to(a) < tu.rockEnds || q.to(b) < tu.rockEnds; (if (end) "." else "") + if (d > -5) "%.0f".format(d) else "-" }
            println("${v.id} ${h.first}-${h.second}: $s")
        }
    }
}
