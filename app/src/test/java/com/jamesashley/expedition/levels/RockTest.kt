package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.*
import org.junit.Test

/** The last step of the proof: the same judgement with the real rock in the way, and every rope a page speaks of can be tied. */
class RockTest {
    private val tu = Tuning()
    /** What a rope must keep in hand of [Tuning.rockDip], metres. */
    private val spare = 0.008f

    private class Rock(private val p: Page, private val tu: Tuning) {
        private val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); private val known = HashMap<Pair<String, String>, Float>()
        /** Metres left of the dip the rules allow; below 0 the rope recoils. */
        fun left(a: String, b: String) = known.getOrPut(if (a <= b) a to b else b to a) { tu.rockDip - deepest(rock, p.level.rope(a, b, tu), tu) }
        /** Whoever stands on the ledge is in sight of the seated eye. */
        fun seen(k: String): Boolean { val eye = Bounds().eye; return p.level.seen(k) { h -> rock.along(eye, (h - eye).unit(), eye.to(h) - 0.002f) == null } }
        fun faults(p: Page) = Check(clear = { a, b -> left(a, b) >= 0f }, seen = ::seen).faults(p)
    }

    @Test fun everyExpedition_standsInItsRock_andEveryRopeOfItsPageCanBeTied() {
        val bad = ArrayList<String>()
        for (p in Pages.all) {
            val v = p.level; val r = Rock(p, tu); val f = r.faults(p); f.forEach { println("rock ${v.id}: $it") }; f.forEach { bad += "${v.id}: $it" }
            val left = p.ropes.map { (a, b) -> "$a-$b" to r.left(a, b) }.sortedBy { it.second }
            println("rock ${v.id}: least room %.1f mm (%s); of 15".format(left[0].second * 1000, left[0].first))
            for ((n, m) in left) if (m < spare) { println("rock ${v.id}: $n has %.1f mm".format(m * 1000)); bad += "${v.id}: $n" }
        }
        assertEquals("[]", bad.toString())
    }

    @Test fun freeClimb_standsInItsRock() {
        val n = 40; var bad = 0; var unseen = 0
        for (i in 0 until n) { val p = Free.page(i, 1 + i % 10); val f = Rock(p, tu).faults(p); val rock = f.filter { "rock" in it.text && "hidden" !in it.text }; if (f.any { "hidden" in it.text }) unseen++
            // A ledge cut off by rock alone is no dead end in play: whoever is cut off comes back to the others (full-game-rules.md, "No dead ends", 6).
            if (rock.isNotEmpty()) { bad++; println("free $i stage ${1 + i % 10}: $rock") } else if (f.isNotEmpty()) println("free $i stage ${1 + i % 10}, no fault: $f") }
        println("free in rock: $bad of $n have faults, $unseen a ledge out of sight"); assertEquals(0, bad)
    }
}
