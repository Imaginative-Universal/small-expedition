package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/** Writes a level the way its page does: whole centimetres, one line per row of a table. See [Pages]. */
internal class Draw(private val id: Int, private val name: String, private val sky: Sky, private vararg val ideas: Idea) {
    private val ledges = ArrayList<LedgeSpec>(); private val peaks = ArrayList<Peak>(); private val legs = ArrayList<Leg>()
    private val red = ArrayList<Pair<String, String>>(); private val zips = HashSet<Pair<String, String>>(); private val palms = HashSet<Pair<String, String>>()
    private val wrong = ArrayList<Pair<String, String>>(); private val shut = ArrayList<Pair<String, String>>()
    private val windy = ArrayList<Pair<String, String>>()
    private val pays = ArrayList<Other>(); private val dear = ArrayList<Other>()
    var find: Find? = null; var haul: Haul? = null; var diary = ""
    /** Which of its rocks: the shape around the same ledges. The tool Seeds.kt finds one that leaves every rope room. */
    var seed = id * 101

    fun ledge(key: String, x: Int, y: Int, z: Int, ground: Ground = Ground.Rock) {
        // Every ledge looks away from a point behind the massif, so they fan out toward the player.
        val out = P3(x / 100f, 0f, z / 100f + BACK).unit(); ledges += LedgeSpec(key, P3(x / 100f, y / 100f, z / 100f), out, ground)
    }
    fun ice(key: String, x: Int, y: Int, z: Int) = ledge(key, x, y, z, Ground.Ice)
    fun snow(key: String, x: Int, y: Int, z: Int) = ledge(key, x, y, z, Ground.Snow)
    fun peak(x: Int, y: Int, z: Int, footX: Int, footZ: Int, radius: Int) { peaks += Peak(P3(x / 100f, y / 100f, z / 100f), footX / 100f, footZ / 100f, radius / 100f) }
    /** A stretch by [way], "stone goal", with [coil] metres. */
    fun leg(coil: Float, way: String, flag: Boolean = true, basket: Boolean = false, sky: Sky? = null) { val w = way.split(' '); legs += Leg(w.last(), coil, w, flag, basket, sky) }
    /** Ropes that must be too steep, "a-b c-d". */
    fun red(s: String) { red += pairs(s) }
    /** Other ropes of a wrong way. */
    fun wrong(s: String) { wrong += pairs(s) }
    /** Ropes nobody can walk, or there would be a way round. */
    fun shut(s: String) { shut += pairs(s) }
    /** Ropes the wind must take. */
    fun windy(s: String) { windy += pairs(s) }
    fun zip(s: String) { zips += pairs(s) }
    fun palm(s: String) { palms += pairs(s) }
    /** Another way in leg [leg] (from 1) that works; [dear]: one the coil does not pay for. */
    fun pays(leg: Int, way: String) { pays += Other(leg - 1, way.split(' ')) }
    fun dear(leg: Int, way: String) { dear += Other(leg - 1, way.split(' ')) }
    private fun pairs(s: String) = s.split(' ').map { it.substringBefore('-') to it.substringAfter('-') }

    fun page() = Page(Level(id, name, ideas.toSet(), sky, seed, ledges, peaks, legs, 0f, find, haul, diary), red, wrong, shut, windy, zips, palms, emptySet(), pays, dear)
    private companion object { const val BACK = 0.45f }
}

internal fun draw(id: Int, name: String, sky: Sky, vararg ideas: Idea, f: Draw.() -> Unit): Page = Draw(id, name, sky, *ideas).apply(f).page()
