package com.jamesashley.expedition.figure

import org.junit.Test

/** What each figure costs, printed. Not a check. */
class Counts {
    @Test fun print() { for ((i, n) in Rig.NAMES.withIndex()) { val m = Kit.model(n); val t = System.nanoTime(); val r = Rig(i, m, Kit.paints)
        println("$n: ${r.flesh.sumOf { it.faces }} faces, far ${r.far.sumOf { it.faces }}, corners ${r.flesh.sumOf { it.pts.size / 3 }}; made in ${(System.nanoTime() - t) / 1_000_000} ms here") } }
}
