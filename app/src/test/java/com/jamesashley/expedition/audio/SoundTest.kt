package com.jamesashley.expedition.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.CRC32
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

    /** The app keeps the sounds in its cache under this number: with the old one, players would go on hearing the old sounds. */
    @Test fun the_recipe_has_the_number_of_its_sounds() {
        val sum = CRC32(); for (s in SOUNDS) { sum.update(s.label.toByteArray()); sum.update(Store.wav(made.getValue(s))) }
        assertEquals("a sound has changed: RECIPE in Store.kt must be 0x%08x.toInt()".format(sum.value.toInt()), sum.value.toInt(), RECIPE)
    }

    @Test fun every_sound_is_made_once_and_the_first_minutes_come_first() {
        assertEquals(SOUNDS.toSet(), ORDER.toSet()); assertEquals(SOUNDS.size, ORDER.size)
        val first = ORDER.take(FIRST)
        for (s in listOf(Snd.GRAB, Snd.CLINK, Snd.RECOIL, Snd.STEP, Snd.FLUTTER) + (0..5).flatMap { listOf(Word.HELLO.by(it), Word.JOY.by(it)) }) assertTrue(s.label, s in first)
    }

    @Test fun what_was_made_once_is_there_the_next_time() {
        val cache = File.createTempFile("sounds", "").apply { delete(); mkdirs() }
        try {
            val old = File(cache, "expedition_grab.wav").apply { writeText("x") }; val other = File(cache, "panel.wav").apply { writeText("x") }
            val before = Store(cache, 1).make(Snd.DRY); val store = Store(cache, 2)
            assertNull("another recipe's", store.find(Snd.DRY))
            val f = store.make(Snd.DRY); assertEquals(f, Store(cache, 2).find(Snd.DRY))
            assertEquals(44L + 2 * made.getValue(Snd.DRY).size, f.length())
            store.tidy(); assertFalse(before.exists()); assertFalse(old.exists()); assertTrue("not ours", other.exists()); assertTrue(f.exists())
            f.writeBytes(f.readBytes().copyOf(1000)); assertNull("cut off", store.find(Snd.DRY))
            f.writeBytes(ByteArray(0)); assertNull("empty", store.find(Snd.DRY))
            store.make(Snd.DRY); assertEquals("made again over a broken one", f, store.find(Snd.DRY))
        } finally { cache.deleteRecursively() }
    }

    @Test fun all_of_it_stays_small() = assertTrue(SOUNDS.sumOf { it.seconds.toDouble() } < 110.0)

    /** It groans; cracks; is gone: how many knocks in the first 0.6 s, how bright, how long, each unlike the others. */
    @Test fun the_three_steps_of_the_ice_are_told_apart() {
        class Heard(val knocks: Int, val bright: Float, val long: Float)
        val all = listOf(Snd.ICE_GROAN, Snd.ICE_CRACK, Snd.ICE_FALL).map { s ->
            val x = s.render(); val n = RATE / 100; val e = FloatArray(x.size / n) { i -> var m = 0f; for (k in 0 until n) m = maxOf(m, kotlin.math.abs(x[i * n + k])); m }; val top = e.max()
            var knocks = 0; var last = -9; for (i in e.indices) if (i < 60 && e[i] > 0.5f * top && (i < 2 || e[i] > 1.8f * e[i - 2]) && i - last > 8) { knocks++; last = i }
            var cross = 0; for (i in 1 until RATE / 2) if (x[i] > 0f && x[i - 1] <= 0f) cross++
            Heard(knocks, cross * 2f, e.indexOfLast { it > 0.1f * top } / 100f)
        }
        val (one, two, gone) = all; val said = all.joinToString { "%d knocks, %.0f Hz, %.2f s".format(it.knocks, it.bright, it.long) }
        assertEquals(said, 1, two.knocks); assertTrue(said, one.knocks != 1); assertTrue(said, two.bright > one.bright * 1.3f); assertTrue(said, one.long > two.long * 1.8f); assertTrue(said, gone.long > two.long * 1.8f)
    }
}
