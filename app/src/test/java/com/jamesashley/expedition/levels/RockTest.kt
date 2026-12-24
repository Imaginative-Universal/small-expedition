package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import org.junit.Assert.*
import org.junit.Test

/** A page's mountain in its real rock. */
internal class Rock(private val p: Page, private val tu: Tuning = Tuning()) {
    private val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Cloud), NoSurfaces); private val known = HashMap<Pair<String, String>, Float>()
    /** Metres left of the dip the rules allow; below 0 the rope recoils. */
    fun left(a: String, b: String) = known.getOrPut(if (a <= b) a to b else b to a) { tu.rockDip - deepest(rock, p.level.rope(a, b, tu), tu) }
    /** Whoever stands on the ledge is in sight of the seated eye. */
    fun seen(k: String): Boolean { val eye = Bounds().eye; return p.level.seen(k) { h -> rock.along(eye, (h - eye).unit(), eye.to(h) - 0.002f) == null } }
    /** What hides [h] of the rope [r] from [e]: the ledge nearest to where the look meets rock. */
    fun veil(r: Pair<String, String>, h: P3, e: P3): Veil {
        val s = rock.along(e, (h - e).unit(), e.to(h) - 0.006f) ?: return Veil.None; val k = p.level.ledges.minByOrNull { it.at.to(s.at) }!!.key
        return if (k == r.first || k == r.second) Veil.Rim else Veil.Other
    }
    private val hid by lazy { Bounds().eyes.map { e -> covered(p, tu) { r, h -> veil(r, h, e) } } }
    /** The rope is in sight from the chair and standing up, but for a little behind the rim it is tied to. */
    fun shown(a: String, b: String) = hid.all { it.getValue(a to b) <= DIPPED }
    fun faults() = Check(clear = { a, b -> left(a, b) >= 0f }, seen = ::seen, shown = ::shown).faults(p)
}

/**
 * The last step of the proof for the eight: the same judgement with the real rock in the way, every rope a page speaks of can
 * be tied, and nobody on a way is hidden from the seated eye. Free Climb's rock: FreeLong in app/src/pc.
 */
class RockTest {
    /** What a rope must keep in hand of [Tuning.rockDip], metres. */
    private val spare = 0.008f

    @Test fun everyExpedition_standsInItsRock_andEveryRopeOfItsPageCanBeTied() {
        val bad = Pages.all.parallelStream().map { p ->
            val r = Rock(p); val left = p.ropes.map { (a, b) -> "$a-$b" to r.left(a, b) }.sortedBy { it.second }
            println("rock ${p.level.id}: least room %.1f mm (%s); of 15".format(left[0].second * 1000, left[0].first))
            (r.faults().map { it.text } + left.filter { it.second < spare }.map { "${it.first} has %.1f mm".format(it.second * 1000) }).map { "${p.level.id}: $it" }
        }.toList().flatten()
        assertEquals("[]", bad.toString())
    }
}
