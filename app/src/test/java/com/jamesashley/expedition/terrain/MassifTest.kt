package com.jamesashley.expedition.terrain

import com.jamesashley.expedition.levels.Levels

/** The quick version: only expedition 3, which has the most to mend. Its rock is made once for all checks. */
class MassifTest : MassifChecks(one) {
    private companion object { val one: List<Massif> by lazy { listOf(Massif(Levels.of(3))) } }
}
