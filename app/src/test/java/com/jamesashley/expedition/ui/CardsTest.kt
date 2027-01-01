package com.jamesashley.expedition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The button places fit their cards, and the words say what happened without dashes. */
class CardsTest {
    private fun fits(cw: Int, ch: Int, vararg places: Place) {
        for (p in places) {
            assertTrue("${p.name} leaves the frame", abs(p.dx) + p.w / 2f <= cw / 2f - 12 && abs(p.up) + p.h / 2f <= ch / 2f - 12)
            assertTrue("${p.name} is too low", p.h >= 72)
        }
        for (i in places.indices) for (j in i + 1 until places.size) {
            val a = places[i]; val b = places[j]
            assertTrue("${a.name} covers ${b.name}", abs(a.dx - b.dx) >= (a.w + b.w) / 2f || abs(a.up - b.up) >= (a.h + b.h) / 2f)
        }
    }

    @Test fun titleButtons_fit() {
        fits(PanelSize.TITLE_W, PanelSize.TITLE_H, Places.begin)
        fits(PanelSize.TITLE_W, PanelSize.TITLE_H, Places.beginBesideJournal, Places.journal)
        fits(PanelSize.SAY_W, PanelSize.SAY_START_H, Places.start)
    }

    @Test fun journalButtons_fit() =
        fits(PanelSize.JOURNAL_W, PanelSize.JOURNAL_H, *(Places.stamps + Places.free + Places.close + Places.climbAgain + Places.climbers + Places.retell).toTypedArray())

    @Test fun resultButtons_fit() {
        fits(PanelSize.RESULT_W, PanelSize.RESULT_H, Places.restart, Places.next, Places.diary)
        fits(PanelSize.RESULT_W, PanelSize.RESULT_H, Places.tryAgain, Places.diary)
        assertTrue("beside the photograph", PanelSize.RESULT_W / 2 + Places.diary.dx + Places.diary.w / 2 <= Face.PHOTO_X - 8)
        fits(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H, Places.moveMountain, Places.doneBesideMove)
        fits(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H, Places.moveBesideLook, Places.lookBesideMove, Places.doneCorner)
        fits(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H, Places.lookAlone, Places.doneCorner)
        // Where they are touched: the two targets of a card, 8 cm apart at the size it stands.
        assertTrue((Places.next.dx - Places.restart.dx) * 0.0008f * PanelSize.RESULT_SCALE >= 0.08f)
    }

    @Test fun settingsButtons_fit() = fits(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H,
        *(Places.sound + Places.music + Places.handLeft + Places.handRight + Places.done).toTypedArray())

    private fun card(level: Int, there: Int, of: Int = 6, lost: Lost? = null) =
        ResultCard(level, List(of) { it < there }, 0.16f, 114f, "A line.", lost, line = "You caught Dot at dawn.")

    @Test fun journal_pointsAtTheFirstNotClimbed() {
        fun entries(vararg done: Boolean) = done.mapIndexed { i, d -> JournalEntry(i + 1, "x", d) }
        assertEquals(1, nextToClimb(entries(false, false)))
        assertEquals(2, nextToClimb(entries(true, false, true)))
        assertEquals(null, nextToClimb(entries(true, true)))
    }

    @Test fun words_followTheEnding() {
        assertEquals("ALL SIX ARE UP", cardWords(card(1, 6)).heading)
        assertEquals("FOUR ARE UP", cardWords(card(2, 4)).heading)
        assertEquals("SEVEN COME HOME", cardWords(card(8, 7, 7)).heading)
        assertEquals("Try again", cardWords(card(3, 2, lost = Lost.Dusk)).main)
        assertEquals("Next expedition", cardWords(card(3, 6)).main)
        assertEquals("You caught Dot at dawn.", cardWords(card(3, 6)).figures)
    }

    @Test fun freeClimb_saysItsNumberHeightAndRecord() {
        val c = card(0, 6).copy(free = FreeClimb(3, metres(0.614f), 58, 2))
        assertEquals("FREE CLIMB: MOUNTAIN 3", cardWords(c).heading)
        assertEquals(FREE_LINES[2], cardWords(c).story)
        assertEquals("61 meters up. Your highest yet.", heightLine(c.free!!))
        assertEquals("47 meters up. Your highest is 68.", heightLine(FreeClimb(1, 47, 68, 0)))
        assertEquals("47 meters up. Your first.", heightLine(FreeClimb(1, 47, 0, 0)))
    }

    @Test fun aStoryIsAdasLine_withItsStampAndWhoseWayItWas() {
        val whose = mapOf(0 to listOf("Ada", "Fitz"), 1 to listOf("Bram", "Dot"), 2 to listOf("Cora", "Evan"), 3 to listOf("Dot", "Evan"), 4 to listOf("Evan", "Ada")); val stamps = HashSet<Int>()
        for ((id, names) in whose) for (way in 1..2) {
            val c = card(0, 6).copy(free = FreeClimb(2, 47, 41, 1), story = storyLine(id, way), stamp = storyStamp(id, way), took = storyWay(id, way))
            assertEquals(storyLine(id, way), cardWords(c).story)
            assertEquals("You took ${names[way - 1]}'s way.", cardWords(c).figures); assertTrue(storyLine(id, way).startsWith(names[way - 1]) || id != 1)
            assertTrue("a stamp of its own", c.stamp > 8 && stamps.add(c.stamp) && FindArt.picture(c.stamp).isNotEmpty())
        }
        assertEquals("no story, no stamp", 0, storyStamp(6, 1))
        assertEquals(0, storyStamp(2, 0))
    }

    @Test fun freeLines_doNotComeBackWithinTenMountains() {
        assertTrue(FREE_LINES.size >= 24)
        assertEquals(FREE_LINES.size, FREE_LINES.toSet().size)
        for (line in FREE_LINES) assertFalse(line, line.any { it in "-–—" })
    }

    @Test fun below_namesTheFewer_andIsSilentWhenAllAreUp() {
        fun there(vararg up: Int, of: Int = 6) = List(of) { it in up }
        assertEquals(null, below(there(0, 1, 2, 3, 4, 5)))
        assertEquals("Still below: Evan and Fitz.", below(there(0, 1, 2, 3)))
        assertEquals("At the top: Ada and Bram.", below(there(0, 1)))
        assertEquals("Still below: Dot, Evan and Fitz.", below(there(0, 1, 2)))
        assertEquals("Nobody reached the top.", below(there(of = 7)))
    }

    @Test fun resultCard_nothingCoversTheButtons() {
        val buttons = (PanelSize.RESULT_H / 2 - Places.next.up - Places.next.h / 2).toInt()
        // Words need air: 8 dp to the buttons and to the picture at the least.
        assertTrue(Face.ALONE_Y + Face.ALONE_H <= buttons - 8)
        assertTrue(Face.BELOW_Y + Face.BELOW_H <= buttons - 8 && Face.LOST_BELOW_Y + Face.BELOW_H <= buttons - 8)
        assertTrue(Face.WORDS_Y - Face.PHOTO_Y - Face.PHOTO_H >= 8 && Face.LOST_Y + Face.WORDS_H <= Face.LOST_BELOW_Y)
        assertTrue(Face.PHOTO_Y + Face.PHOTO_H <= Face.WORDS_Y && Face.STAMP_Y + Face.STAMP_H / 2 + 6 <= Face.WORDS_Y)
        assertTrue(Face.WORDS_Y + Face.WORDS_H <= Face.FIGURES_Y && Face.SIGN_Y + Face.SIGN_H <= Face.FIGURES_Y)
        assertTrue(Face.WORDS_H >= 2 * Type.DIARY_LINE && Face.SIGN_H >= Type.line(Type.SIGN))
        assertTrue(Face.FIGURES_H >= Type.line(Type.FIGURES))
        assertTrue(Face.BELOW_H >= Type.line(Type.BELOW))
    }

    @Test fun noWordOnACard_hasADash() {
        val cards = listOf(card(1, 6), card(8, 7, 7), card(0, 1), card(1, 0, lost = Lost.Dusk), card(8, 0, 7, Lost.Storm))
        for (w in cards.map(::cardWords)) for (t in listOf(w.heading, w.figures, w.main, w.story))
            assertFalse(t, t.any { it in "-–—" })
    }
}
