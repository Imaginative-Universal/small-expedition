package com.jamesashley.expedition.levels

import com.jamesashley.expedition.terrain.Draw
import com.jamesashley.expedition.terrain.Massif

/** A tool, not a test: draws mountains with all their ropes, from the chair, to shots/terrain/. Arguments: levels, or f<seed>-<stage>. */
fun main(a: Array<String>) {
    for (k in a) { val v = if (k[0] == 'f') k.drop(1).split('-').let { Levels.free(it[0].toInt(), it[1].toInt()) } else Levels.of(k.toInt()); Draw.front(Massif(v), "way-$k", ropes = true); println("$k ${v.ideas} ${v.legs.size} legs") }
}
