package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels
import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** The quick version: only expedition 3, which has the most to mend. Its rock is made once for all checks. */
class MassifTest : MassifChecks(one) {
    @Test fun test_same_seed_same_mesh() { val a = one[0].mesh; val b = Massif(one[0].level).mesh; assertArrayEquals(a.pos, b.pos, 0f); assertArrayEquals(a.paint, b.paint); assertArrayEquals(a.band, b.band) }

    private companion object { val one: List<Massif> by lazy { listOf(Massif(Levels.of(3))) } }
}
