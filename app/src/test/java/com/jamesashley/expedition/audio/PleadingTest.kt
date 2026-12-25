package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** They ask for the open hand ([Pleading]); Dot's shadow animals ([Tale.Puppet]). */
class PleadingTest {
    private class Said(val word: Word, val who: Int, val at: Float)
    private val said = ArrayList<Said>(); private var clock = 0f
    private val side = Pleading { word, who, wait, _ -> said += Said(word, who, clock + wait) }
    private fun step(seconds: Float, asks: Boolean = true, strength: Float = 0f, near: Boolean = false, busy: Boolean = false) = repeat((seconds * 60).toInt()) { clock += DT; side.step(DT, asks, strength, near, busy) }

    @Test fun the_longer_it_takes_the_more_of_them_ask() {
        step(1f, strength = 0.1f); assertEquals(1, said.size); step(5f, strength = 0.1f); assertEquals("not with every lift", 1, said.size); said.clear()
        step(6f, strength = 1f); val many = said.size; assertTrue("$many", many >= 4); assertEquals("never the same voice twice in a call", 4, said.take(4).map { it.who }.distinct().size)
        val apart = said.map { it.at }.sorted().zipWithNext { a, b -> b - a }; assertTrue("one after another", apart.all { it > 0.1f })
    }

    @Test fun they_do_not_nag() { step(60f, strength = 1f); val first = said.count { it.at < 20f }; val last = said.count { it.at > 40f }; assertTrue("$first, then $last", last < first) }

    @Test fun a_hand_that_comes_is_cheered_once() {
        step(2f, strength = 0.5f); said.clear(); repeat(4) { step(0.5f, near = true); step(0.3f, asks = true) }
        assertEquals("a hand that comes and goes", 3, said.count { it.word == Word.JOY }); assertTrue(said.none { it.word == Word.ASK })
    }

    @Test fun nobody_asks_while_somebody_hangs() { step(8f, strength = 1f, busy = true); assertTrue(said.isEmpty()); step(1f, strength = 1f); assertTrue(said.isNotEmpty()) }

    @Test fun dot_speaks_for_the_animals_and_evan_believes_the_wolf() {
        var t = 0f; val heard = ArrayList<Pair<Sound, Float>>(); val tales = Taleside({ _, _ -> }) { s, _, _, _ -> heard += s to t }
        val show = object : Show { override val scene = 0; override val sceneT = 0f; override fun idle(who: Int): Idle? = null; override fun idleT(who: Int) = 0f
            override fun tale(who: Int) = when { who == 3 -> if (t < 3.6f) Tale.Puppet else Tale.Laugh; who == 4 && t > 2.18f -> if (t < 2.88f) Tale.Alarm else Tale.Eek; who < 3 -> if (t < 1.9f || t > 3.1f) Tale.Laugh else Tale.Gape; else -> null }
            override fun taleT(who: Int) = when { who == 3 -> if (t < 3.6f) t else t - 3.6f; who == 4 -> if (t < 2.88f) t - 2.18f else t - 2.88f; else -> if (t < 1.9f) t else if (t > 3.1f) t - 3.1f else t - 1.9f } }
        while (t < 4.8f) { t += DT; tales.step(DT, show, false) }
        fun at(s: Snd) = heard.filter { it.first === s }.map { it.second }
        assertEquals(2, at(Snd.HARE).size); assertEquals(1, at(Snd.WOLF).size); assertEquals(2, at(Snd.SNAP_AT).size); assertEquals(1, at(Snd.SQUEAK).size)
        assertTrue("he squeaks after the wolf has come", at(Snd.SQUEAK)[0] > at(Snd.WOLF)[0]); assertTrue("she laughs last: ${at(Snd.GIGGLE)}", at(Snd.GIGGLE).size == 1 && at(Snd.GIGGLE)[0] > 3.6f)
    }

    private companion object { const val DT = 1f / 60 }
}
