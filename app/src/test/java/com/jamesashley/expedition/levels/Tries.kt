package com.jamesashley.expedition.levels

/** A tool, not a test: what a mountain of Free Climb costs, by stage: tries, stand-ins, milliseconds. Run it like Nudge.kt. */
fun main() {
    repeat(2) { for (st in 1..10) {
        var ms = 0.0; var worst = 0.0; var stood = 0; val n = 40; var tries = 0
        for (s in 0 until n) { val t0 = System.nanoTime(); var k = 0; while (k < Free.TRIES && Free.attempt(s, st, k) == null) k++; val t = (System.nanoTime() - t0) / 1e6; ms += t; worst = maxOf(worst, t); tries += k + 1; if (k == Free.TRIES) stood++ }
        if (it == 1) println("stage $st: tries ${tries / n.toFloat()}, stand-ins $stood, mean ${"%.1f".format(ms / n)} ms, longest ${"%.1f".format(worst)}")
    } }
}
