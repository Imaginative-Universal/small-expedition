package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The guided scan and the rope across the room: [Roomside]. */
class RoomsideTest {
    private class Said(val snd: Sound, val rate: Float, val at: Float)
    private class Way : Wayfare { override var lines = 0f; override var linesAt: P3? = null; override var places = 0; override var placeAt: P3? = null; override var looked = false
        override var ropeAt: P3? = null; override var ropeLong = 0f; override var tight = 0f; override var tied = false; override var beckons = 0; override var beckonAt: P3? = P3.ZERO; override var prints = 0; override var printAt: P3? = P3.ZERO; val on = arrayOfNulls<P3>(7); override fun slides(who: Int) = on[who] }
    private val said = ArrayList<Said>(); private val loops = HashMap<Snd, Pair<Float, Float>>(); private var clock = 0f; private val way = Way()
    private val side = Roomside({ s, _, rate, _ -> said += Said(s, rate, clock) }) { s, k, _, rate, _ -> loops[s] = k to rate }
    private fun step(seconds: Float) = repeat((seconds * 60).toInt()) { clock += DT; side.step(DT, way) }
    private fun heard(s: Sound) = said.filter { it.snd === s }

    @Test fun every_flag_is_a_step_higher() {
        way.lines = 0.6f; way.linesAt = P3.ZERO; step(1f); assertTrue(loops[Snd.CONTOUR]!!.first > 0.3f); assertTrue(said.isEmpty())
        way.placeAt = P3(1f, 0f, -1f); way.places = 1; step(2f); way.places = 3; step(2f) // two in one frame
        val notes = heard(Snd.BUD); assertEquals(3, notes.size); assertTrue(notes.zipWithNext().all { (a, b) -> b.rate > a.rate && b.at - a.at > 0.4f }); assertEquals(3, heard(Snd.FLUTTER).size)
        assertEquals("two voices each", 6, said.count { s -> (0..5).any { Word.JOY.by(it) === s.snd } })
        way.looked = true; way.lines = 0f; step(2f); assertEquals("the row once more", 6, heard(Snd.BUD).size); step(2f); assertEquals(6, heard(Snd.BUD).size); assertEquals(0f, loops[Snd.CONTOUR]!!.first, 0f)
    }

    @Test fun each_call_is_another_voice_and_every_other_print_a_step() {
        repeat(3) { way.beckons++; step(1f) }; assertEquals("three voices", 3, (0..5).count { w -> said.any { it.snd === Word.HELLO.by(w) } }); assertEquals(3, said.size)
        repeat(10) { way.prints++; step(.1f) }; assertEquals(5, heard(Snd.STEP).size); step(3f); assertEquals(8, said.size)
    }

    @Test fun the_rope_hums_as_it_draws_tight() {
        way.ropeAt = P3.ZERO; step(0.1f); assertEquals(1, heard(Snd.GRAB).size)
        repeat(60) { way.ropeLong += 1f / 60; step(1.01f / 60) }; assertTrue("it pays out", loops[Snd.PAYOUT]!!.first > 0.5f); assertEquals(0f, loops[Snd.HUM]!!.first, 0f)
        var last = 0f to 0f; for (k in 1..10) { way.tight = k / 10f; step(0.1f); val now = loops[Snd.HUM]!!; assertTrue(now.first > last.first && now.second > last.second); last = now }; assertEquals(1f, last.second, 0.001f)
        way.placeAt = P3(2f, 0f, 0f); way.tied = true; way.ropeAt = null; step(1f); assertEquals(1, heard(Snd.TWANG).size); assertEquals(0f, loops[Snd.HUM]!!.first, 0f); assertEquals(0, heard(Snd.RECOIL).size)
    }

    @Test fun a_crossing_does_not_sound_the_flags_that_stand() {
        way.places = 3; way.placeAt = P3.ZERO; way.looked = true; side.reset(way); step(3f); assertTrue(said.isEmpty())
    }

    @Test fun let_go_over_nothing_it_springs_back() { way.ropeAt = P3.ZERO; step(0.5f); way.ropeAt = null; step(0.5f); assertEquals(1, heard(Snd.RECOIL).size); assertEquals(0, heard(Snd.TWANG).size) }

    @Test fun six_go_over_each_a_note_higher() {
        way.tied = true; way.placeAt = P3.ZERO; step(1f); said.clear()
        for (i in 0..5) { for (k in 0 until 40) { way.on[i] = P3(k * 0.03f, 0f, 0f); step(1.01f / 60) }; way.on[i] = null; step(0.2f) }
        val notes = heard(Snd.BUD); assertEquals(6, notes.size); assertTrue(notes.zipWithNext().all { (a, b) -> b.rate > a.rate }); assertEquals(6, heard(Snd.SNAP).size); assertEquals(6, heard(Snd.PUFF).size)
        step(0.5f); assertEquals("nobody is on it", 0f, loops[Snd.ZIPLINE]!!.first, 0f)
        way.tied = false; side.reset(way); way.places = 1; said.clear(); step(1f); assertEquals("from the first note again", 1f, heard(Snd.BUD).first().rate, 0f)
    }

    private companion object { const val DT = 1f / 60 }
}
