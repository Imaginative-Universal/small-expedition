package com.jamesashley.expedition.ui

import com.jamesashley.expedition.play.Deal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The diary's words about the seven, and their portraits. */
class PeopleTest {
    private val all = ADA_SAYS + Deal.entries.flatMap { d -> (0..3).map { dealLine(d, 0, it) } }

    @Test fun noLineIsTwice_norLongerThanTwelveWords() {
        assertEquals(7, ADA_SAYS.size)
        assertEquals("a line is there twice", all.size, all.toSet().size)
        for (l in all) assertTrue(l, l.split(' ').size <= 12)
    }

    @Test fun theNextTimeReadsDifferently_forEveryClimberAndDeal() {
        for (d in Deal.entries) for (id in 0..6) {
            assertTrue((0..11).map { dealLine(d, id, it) }.toSet().size >= 3)
            for (t in 0..11) assertNotEquals(dealLine(d, id, t), dealLine(d, id, t + 1))
            dealLine(d, id, Int.MAX_VALUE)
        }
    }

    @Test fun sevenOutlinesThatDiffer_andTheMarksShow() {
        assertEquals(7, (0..6).map { id -> Portraits.of(id).joinToString { it.pts.contentToString() } }.toSet().size)
        for (id in 0..6) {
            val bare = Portraits.of(id).size
            assertTrue(Portraits.of(id, belt = true).size > bare)
            assertTrue(Portraits.of(id, patches = 2).size > Portraits.of(id, patches = 1).size)
            // Unmet: ink for the edge and paper for the rest, so no colour gives anybody away.
            assertEquals(2, Portraits.unmet(id).map { it.argb }.toSet().size)
        }
    }

    @Test fun thePeopleAreButtonsNoSmallerThanTheSmallestToday_andDoNotOverlap() {
        val buttons = Places.people + Places.climbers + Places.climbersAlone + Places.retell + Places.mountains
        for (b in buttons) assertTrue(b.name, b.w >= Places.doneCorner.w && b.h >= Places.doneCorner.h)
        val spread = Places.people + Places.mountains + Places.close + Places.climbers + Places.retell
        for (a in spread) for (b in spread) if (a !== b) assertTrue("${a.name} on ${b.name}",
            kotlin.math.abs(a.dx - b.dx) * 2 >= a.w + b.w || kotlin.math.abs(a.up - b.up) * 2 >= a.h + b.h)
    }
}
