package com.jamesashley.expedition.levels

/** A tool, not a test: the pairs of a row of ten most alike, in rows 0 to [the argument]. */
fun main(a: Array<String>) {
    val all = (0 until a[0].toInt()).flatMap { row -> val r = Free.row(row, 10); val w = r.map { way(it.page) }; w.indices.flatMap { i -> (0 until i).map { j -> Triple(apart(w[i], w[j]), "f$row-${i + 1}", "f$row-${j + 1}") } } }
    all.sortedBy { it.first }.take(6).forEach { println("%.0f mm ${it.second} ${it.third} ".format(it.first * 1000) + listOf(it.second, it.third).map { k -> k.drop(1).split('-').let { q -> Free.page(q[0].toInt(), q[1].toInt()).level.ideas } }) }
}
