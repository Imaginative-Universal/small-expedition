package com.jamesashley.expedition.view

import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.terrain.Massif
import kotlin.math.abs

/** How much of the rock that looks to the chair lies in each band, before and after [Depth], per cent of its area; the far part by itself. */
object Bands {
    fun of(level: Level, rock: Massif): String {
        val m = rock.mesh; val far = Depth.far(m); val sky = level.sky; val was = rock.bands(sky); val now = Depth.bands(m, was, sky, Cutter.cut(m, level, IntRange.EMPTY), level, far); val sum = Array(4) { DoubleArray(4) }
        for (f in 0 until m.count) { if (m.paint[f].toInt() != Paint.STONE.ordinal || m.normal[f * 3 + 2] < .05f) continue; val o = f * 9
            val area = abs((m.pos[o + 3] - m.pos[o]) * (m.pos[o + 7] - m.pos[o + 1]) - (m.pos[o + 4] - m.pos[o + 1]) * (m.pos[o + 6] - m.pos[o])).toDouble(); val z = (m.pos[o + 2] + m.pos[o + 5] + m.pos[o + 8]) / 3
            sum[0][was[f].toInt()] += area; sum[1][now[f].toInt()] += area; if (z < far) { sum[2][was[f].toInt()] += area; sum[3][now[f].toInt()] += area } }
        fun s(k: Int): String { val t = sum[k].sum().coerceAtLeast(1e-9); return sum[k].joinToString(" ") { "%.0f".format(it / t * 100) } }
        return "   bands light mid shade deep: terrain's ${s(0)}, drawn ${s(1)}; far part ${s(2)} -> ${s(3)}"
    }
}
