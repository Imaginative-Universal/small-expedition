package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tones
import kotlin.math.abs
import kotlin.math.max

/**
 * Near and far, as a print tells them: the far third of the rock keeps to the paler of the same four tones, so that it
 * steps back without one colour more, and under a warm sky its warmest faces go one cooler. The ledges nearest to the
 * player get a dark line under their snow. Only bands change; every sky has its own.
 */
internal object Depth {
    private const val STONE = 0.33f
    /** Expedition 7 is one sheer wall, nearly all of it far: there the light has to draw it, so it keeps three of its tones. */
    private const val WALL = 7
    /** The gully of expedition 2 lies in the far third and is what its climb turns on: it stays dark. */
    private const val GULLY = 2
    private fun sheer(b: Int) = if (b == Tones.DEEP) Tones.SHADE else b
    /** How far under a ledge's top its dark line reaches, and which ledges are near, metres. */
    private const val LINE = 0.016f; private const val NEAR = 0.13f

    /** [band], the bands of [m] under [sky], with depth in them; [band] itself stays. */
    fun bands(m: RockMesh, band: ByteArray, sky: Sky, pieces: List<Piece>, level: Level, far: Float = far(m)): ByteArray {
        val to = band.copyOf(); val warm = sky == Sky.Dawn || sky == Sky.Dusk; val wall = level.id == WALL
        for (p in pieces) when (p.part) {
            Part.Left, Part.Right, Part.Main -> for (f in p.facets) if (m.paint[f].toInt() == Paint.STONE.ordinal && z(m, f) < far) to[f] = (if (wall) sheer(band[f].toInt()) else back(band[f].toInt(), warm, level.id)).toByte()
            Part.Ledge -> {
                val at = level.ledge(p.key).at
                if (at.z >= NEAR) { for (f in p.facets) if (m.paint[f].toInt() == Paint.STONE.ordinal && at.y - top(m, f) in Cutter.RIM..LINE) to[f] = Tones.DEEP.toByte() }
                else if (at.z < far + 0.04f) for (f in p.facets) if (m.paint[f].toInt() == Paint.STONE.ordinal) to[f] = back(band[f].toInt(), warm, level.id).toByte()
                // Its bare rim is light, as the bare tops below; no shadow under the snow.
                for (f in p.facets) if (m.paint[f].toInt() == Paint.STONE.ordinal && abs(m.normal[f * 3 + 1]) > 0.7f && band[f].toInt() != Tones.DEEP && at.y - top(m, f) in -0.002f..Cutter.RIM) to[f] = Tones.LIGHT.toByte()
            }
            else -> {}
        }
        // Bare flat tops lie under a ledge's snow; while the mountain rises they are seen, and dark they looked like holes.
        for (p in pieces) if (p.part <= Part.Main) for (f in p.facets) if (abs(m.normal[f * 3 + 1]) > 0.7f && m.paint[f].toInt() == Paint.STONE.ordinal) {
            val x = (m.pos[f * 9] + m.pos[f * 9 + 3] + m.pos[f * 9 + 6]) / 3
            for (l in level.ledges) if (l.at.y - top(m, f) in -0.002f..0.035f && abs(l.at.x - x) < 0.085f && abs(l.at.z - z(m, f)) < 0.085f) { to[f] = Tones.LIGHT.toByte(); break }
        }
        if (sky == Sky.Noon) sun(m, to, pieces, level.id)
        return to
    }

    /**
     * Expeditions 2 and 4 are one broad front in the light, more than half of it in one tone: a rock with dots on it. There the sun has come only so far down: over a slanting line
     * the rock takes the light tone, under it one tone less, the snow of the steps too. Ledge tops stay light, wherever they are; shade and deep stay, for they draw the form.
     */
    private fun sun(m: RockMesh, to: ByteArray, pieces: List<Piece>, id: Int) {
        val at = when (id) { 2 -> LINE2; 4 -> LINE4; else -> return }
        for (p in pieces) if (p.part <= Part.Main || p.part == Part.Ledge) for (f in p.facets) { val o = f * 9; val x = (m.pos[o] + m.pos[o + 3] + m.pos[o + 6]) / 3; val y = (m.pos[o + 1] + m.pos[o + 4] + m.pos[o + 7]) / 3; val b = to[f].toInt()
            val over = y > at[0] + at[1] * x; val stone = m.paint[f].toInt() == Paint.STONE.ordinal
            if (stone) to[f] = (if (over) (if (b == Tones.MID) Tones.LIGHT else b) else if (b == Tones.LIGHT) Tones.MID else if (b == Tones.MID) Tones.SHADE else b).toByte()
            else if (!over && p.part != Part.Ledge && m.paint[f].toInt() == Paint.SNOW.ordinal && b == Tones.LIGHT && y > 0.02f) to[f] = Tones.MID.toByte() }
    }
    /** How high the line is in the middle, metres, and how it climbs to the right. The sun stands on the right. */
    private val LINE2 = floatArrayOf(0.30f, -0.45f); private val LINE4 = floatArrayOf(0.32f, -0.55f)

    /** Warm: the light tone is the warm one, so nothing far keeps it. Cool: only the two lighter tones are left. */
    private fun back(b: Int, warm: Boolean, id: Int) = if (b == Tones.DEEP && id == GULLY) b else if (warm) (if (b == Tones.DEEP) Tones.SHADE else Tones.MID) else if (b == Tones.DEEP || b == Tones.SHADE) Tones.MID else Tones.LIGHT

    private fun z(m: RockMesh, f: Int) = (m.pos[f * 9 + 2] + m.pos[f * 9 + 5] + m.pos[f * 9 + 8]) / 3
    private fun top(m: RockMesh, f: Int) = max(m.pos[f * 9 + 1], max(m.pos[f * 9 + 4], m.pos[f * 9 + 7]))
    /** Behind this lies a third of the rock that a player in the chair sees, metres. */
    fun far(m: RockMesh): Float {
        val all = ArrayList<FloatArray>()
        for (f in 0 until m.count) {
            if (m.paint[f].toInt() != Paint.STONE.ordinal || m.normal[f * 3 + 2] < 0.05f) continue
            val o = f * 9; all += floatArrayOf(z(m, f), abs((m.pos[o + 3] - m.pos[o]) * (m.pos[o + 7] - m.pos[o + 1]) - (m.pos[o + 4] - m.pos[o + 1]) * (m.pos[o + 6] - m.pos[o])))
        }
        all.sortBy { it[0] }; var left = all.sumOf { it[1].toDouble() } * STONE
        for (a in all) { left -= a[1]; if (left <= 0) return a[0] }
        return -1f
    }
}
