package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.P3

/** The way's ledges in order, the camp first. */
internal fun way(p: Page) = listOf(p.level.camp.at) + p.level.legs.flatMap { it.way }.map { p.level.ledge(it).at }
/** How far the ledges of two mountains are from each other on average, the one mirrored or not, metres; ways of different length are 1 apart. */
internal fun apart(a: List<P3>, b: List<P3>): Float { if (a.size != b.size) return 1f; return listOf(1f, -1f).minOf { m -> a.indices.map { a[it].to(P3(b[it].x * m, b[it].y, b[it].z)) }.average().toFloat() } }

/** A tool, not a test: the pairs of a row of ten most alike, in rows 0 to [the argument]. */
fun main(a: Array<String>) {
    val all = (0 until a[0].toInt()).flatMap { row -> val w = (1..10).map { way(Free.page(row, it)) }; w.indices.flatMap { i -> (0 until i).map { j -> Triple(apart(w[i], w[j]), "f$row-${i + 1}", "f$row-${j + 1}") } } }
    all.sortedBy { it.first }.take(6).forEach { println("%.0f mm ${it.second} ${it.third} ".format(it.first * 1000) + listOf(it.second, it.third).map { k -> k.drop(1).split('-').let { q -> Free.page(q[0].toInt(), q[1].toInt()).level.ideas } }) }
}
