package com.jamesashley.expedition.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Every sound of design/sound-sheet.md: made, the right length, never clipping, clean at its ends or its seam. */
class SoundTest {
    private val made by lazy { SOUNDS.associateWith { it.render() } }

    @Test fun every_sound_has_its_own_slot_and_name() {
        assertEquals(SOUNDS.indices.toList(), SOUNDS.map { it.slot })
        assertEquals(SOUNDS.size, SOUNDS.map { it.label }.toSet().size)
    }

    @Test fun every_sound_is_as_long_as_it_says_and_peaks_where_it_should() {
        for ((s, x) in made) {
            assertTrue("${s.label}: ${x.size} samples", abs(x.size - s.seconds * RATE) < 4)
            assertEquals(s.label, s.peak, x.maxOf { abs(it) }, 0.01f)
        }
    }

    @Test fun a_loop_joins_and_a_single_sound_ends_in_silence() {
        for ((s, x) in made) if (s.seam > 0f) {
            val most = (1 until x.size).maxOf { abs(x[it] - x[it - 1]) }
            assertTrue("${s.label} jumps at its seam", abs(x[0] - x[x.size - 1]) <= most)
        } else assertTrue("${s.label} is cut off", abs(x[x.size - 1]) < 0.01f)
    }

    @Test fun seven_climbers_say_five_things_each_in_their_own_way() {
        assertEquals(7, FOLK.size)
        for (p in FOLK) assertEquals(p.name, Word.values().size, p.says.size)
        for (w in Word.values()) assertEquals(7, (0..6).map { made.getValue(w.by(it)).size to w.by(it).label }.toSet().size)
        assertTrue("Hob is the lowest", FOLK.minByOrNull { it.hz }!!.name == "hob")
        for (id in intArrayOf(-1, 7)) assertNotNull(Word.HELLO.by(id)) // an id out of the party is nobody's crash
    }

    @Test fun a_sound_is_the_same_every_time_it_is_made() {
        val s = Word.WHOOP.by(3)
        assertTrue(s.render().contentEquals(made.getValue(s)))
    }

    @Test fun all_of_it_stays_small() = assertTrue(SOUNDS.sumOf { it.seconds.toDouble() } < 70.0)
}
