package com.jamesashley.expedition.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

/** The recordings in the band's place (design/sound-sheet.md, "Recordings"). */
class RecordTest {
    /** A low hum instead of a recording: smooth, so that any click is the turntable's. [late]: blocks until it is ready. */
    private class Hum(val r: Record, var late: Int = 0, override var broken: Boolean = false, val flat: Boolean = false) : Groove {
        var at = 0; var closed = false
        override fun read(to: FloatArray, frames: Int): Int {
            if (late > 0) { late--; return 0 }
            for (i in 0 until frames) { val y = if (flat) 0.2f else 0.2f * sin((at + i) * 0.02f); to[i * 2] = y; to[i * 2 + 1] = y }; at += frames; return frames
        }
        override fun close() { closed = true }
    }
    private class Rack(val late: Int = 0, val broken: Boolean = false, val none: Boolean = false, val flat: Boolean = false) : Shelf {
        val taken = ArrayList<Hum>(); override fun open(r: Record): Groove? = if (none) null else Hum(r, late, broken, flat).also { taken += it }
        val open get() = taken.filter { !it.closed }
    }
    private val all = FloatArray(Part.values().size) { 1f }
    private fun Band.play(seconds: Float, each: () -> Unit = {}): FloatArray {
        val n = (seconds * RATE / BLOCK).toInt(); val out = FloatArray(n * BLOCK * 2); val b = FloatArray(BLOCK * 2)
        for (i in 0 until n) { render(b, BLOCK); b.copyInto(out, i * BLOCK * 2); each() }
        return out
    }
    private fun peak(x: FloatArray, from: Int = 0) = (from until x.size).maxOf { abs(x[it]) }
    private fun corner(x: FloatArray): Float { var most = 0f; for (k in 2 until x.size / 2) most = maxOf(most, abs(x[k * 2] - 2 * x[k * 2 - 2] + x[k * 2 - 4])); return most }

    @Test fun a_recording_plays_instead_of_the_parts() {
        val rack = Rack(); val b = Band(rack).apply { tune(); want(all); record(Record.Day, 1f) }; b.play(8f)
        assertEquals("notes still sounding", 0, b.busy); assertEquals(listOf(Record.Day), rack.taken.map { it.r })
        assertEquals(0.2f * Record.Day.gain, peak(b.play(1f)), 0.01f)
    }

    @Test fun it_comes_in_and_goes_without_a_click() {
        val b = Band(Rack(late = 5)).apply { tune(); want(FloatArray(all.size)); record(Record.Day, 1f) }
        var n = 0; val x = b.play(12f) { if (++n % 120 == 0) b.record(if (n / 120 % 2 == 0) Record.Day else Record.Night, 1f) }
        val steady = 0.2f * Record.Day.gain * 0.02f * 0.02f
        assertTrue("sharpest corner ${corner(x)}, in steady playing $steady", corner(x) < steady * 4f)
    }

    @Test fun one_comes_in_while_the_other_goes() {
        val rack = Rack(late = 9); val b = Band(rack).apply { tune(); record(Record.Day, 1f) }; b.play(5f); b.record(Record.Storm, 1f)
        b.play(Turntable.CROSS * 0.6f); assertEquals(listOf(Record.Day, Record.Storm), rack.open.map { it.r })
        b.play(Turntable.CROSS); assertEquals(listOf(Record.Storm), rack.open.map { it.r })
    }

    @Test fun nothing_is_missing_between_two() {
        // Both steady: a hum could cancel the other one's.
        val b = Band(Rack(late = 20, flat = true)).apply { tune(); record(Record.Day, 1f) }; b.play(4f); b.record(Record.Alps, 1f); var least = 1f
        repeat(60) { least = minOf(least, peak(b.play(0.06f))) }
        assertTrue("$least", least > 0.2f * Record.Day.gain * 0.9f)
    }

    @Test fun a_climb_begins_with_a_new_one_over_the_last() {
        val rack = Rack(); val b = Band(rack).apply { tune(); record(Record.Day, 1f) }; b.play(5f); b.cue(2.6f, 0.4f, Handover.Over); b.play(1f)
        assertEquals("both", 2, rack.open.size); b.play(3f); assertEquals(rack.taken[1], rack.open.single()); assertTrue(rack.taken[1].at < 5 * RATE)
    }

    @Test fun the_band_plays_on_under_the_next_recording() {
        val rack = Rack(late = 3); val b = Band(rack).apply { tune(); want(all) }; val before = loud(b.play(8f)); b.cue(2.6f, over = Handover.Over); b.record(Record.Day, 0f) // its own loudness is not in it
        val half = loud(b.play(Turntable.CROSS / 2)); assertTrue("$half of $before", half > before * 0.6f); assertEquals(1, rack.open.size)
        b.play(4f); assertEquals(0, b.busy)
    }

    @Test fun from_a_summit_to_the_next_climb_there_is_music() {
        val b = Band(Rack(late = 3, flat = true)).apply { tune(); want(all) }; val before = loud(b.play(8f)); b.cue(1e6f, over = Handover.Fade); b.play(0.5f)
        b.cue(2.6f, over = Handover.Over); b.record(Record.Day, 1f); var least = 1f; repeat(12) { least = minOf(least, loud(b.play(0.2f))) }
        assertTrue("$least of $before", least > before * 0.35f)
    }

    /** The middle loudness of it. */
    private fun loud(x: FloatArray): Float { var s = 0.0; for (v in x) s += v * v; return Math.sqrt(s / x.size).toFloat() }

    @Test fun one_that_waits_begins_with_the_first_bar() {
        val rack = Rack(); val b = Band(rack).apply { tune(); record(Record.Day, 1f) }; b.play(5f); b.cue(4f); b.play(1f)
        assertEquals("it goes softly", 1, rack.open.size); b.play(2.5f); assertTrue(rack.open.isEmpty()); b.play(1f); assertEquals(2, rack.taken.size)
    }

    @Test fun a_cut_is_silent_at_once() {
        val rack = Rack(); val b = Band(rack).apply { tune(); record(Record.Day, 1f) }; b.play(5f); b.cue(1e6f, 0.12f, Handover.Cut); b.play(0.8f)
        assertTrue(rack.open.isEmpty()); assertEquals(0f, peak(b.play(1f)), 1e-3f)
    }

    @Test fun without_one_the_band_plays_on() {
        for (rack in listOf(Rack(broken = true), Rack(none = true))) {
            val b = Band(rack).apply { tune(); want(all); record(Record.Day, 1f) }; b.play(4f)
            assertTrue(b.busy > 0); assertTrue(peak(b.play(4f)) > 0.02f); assertTrue("asked again", rack.taken.size <= 1); assertTrue(rack.open.isEmpty())
        }
    }

    @Test fun each_place_has_its_recording() {
        val m = Mood(); fun of(s: Scene, hob: Boolean = false, free: Boolean = false, passes: Int = 0): Record { m.show(s, 6, passes, hob, free); return m.record }
        assertEquals(Record.Day, of(Scene.Camp)); assertEquals(Record.Day, of(Scene.Climb)); assertEquals(Record.Night, of(Scene.Night)); assertEquals(Record.Storm, of(Scene.Storm))
        assertEquals(Record.Home, of(Scene.Home)); assertEquals(Record.Home, of(Scene.Climb, hob = true))
        assertEquals("after the summit's bars", Record.Home, of(Scene.Summit)); m.title(); assertEquals(Record.Home, m.record)
        // The band's own: no cheer over his rope and his ski, the song of the seven, the dusk, Hob in the storm.
        for (s in listOf(Scene.Hushed, Scene.Seven, Scene.Dusk)) assertEquals(s.name, Record.None, of(s))
        assertEquals(Record.None, of(Scene.Storm, hob = true)); assertEquals(0f, m.recordGain, 0f); assertEquals(Record.Home, of(Scene.Seven, passes = 1))
    }

    @Test fun free_climb_takes_the_day_recordings_in_turn() {
        val m = Mood(); val heard = List(4) { m.mountain(it); m.mountain(it); m.show(Scene.Climb, 3, free = true); val r = m.record; m.show(Scene.Camp, 0, free = true); assertEquals("camp and climb are one, and so is a second try", r, m.record); r }
        assertEquals(listOf(Record.Alps, Record.Himalaya, Record.Day, Record.Alps), heard)
    }

    @Test fun every_recording_has_something_to_go_back_to() {
        for (r in Record.values()) if (r != Record.None) { assertTrue(r.name, r.back in Record.EXTRA until r.frames); assertTrue("${r.name} goes round in under 45 s", r.frames - r.back > 45 * RATE); assertFalse(r.file.isEmpty()) }
    }

    private companion object { const val BLOCK = 512 }
}
