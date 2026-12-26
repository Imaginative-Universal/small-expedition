package com.jamesashley.expedition.view

import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Standing
import com.jamesashley.expedition.terrain.Tabletop
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** How far the sheet the rock comes up through runs past the foot and past the table, metres: by the rule until 2026-12-25 and by today's. */
object Overrun {
    private const val N = 72; private const val CZ = 0.03f
    /** Past the foot then and now, past the table then and now. */
    fun of(rock: Massif, o: Standing, top: Tabletop): FloatArray {
        val s = Layers.saw(o.mesh, rock.level, o.snow); val line = Hem.outline(s.mesh, s.pieces, N, CZ);
        fun c(i: Int) = cos(6.2831855f * i / N)
        fun n(i: Int) = sin(6.2831855f * i / N)
        val r = FloatArray(N) { i -> if (line[i] > 0f) line[i] else { var q = 0.75f; while (q > 0.05f && top.beyond(c(i) * q, CZ + n(i) * q) >= 0f) q -= 0.01f; q } }
        val was = FloatArray(N) { i -> var sum = 0f; for (d in -2..2) sum += r[(i + d + N) % N]; min(sum / 5, r[i] * 1.05f) }; val now = Hem.drift(s.mesh, s.pieces, line, CZ, top)
        // The foot as it is: snow on the table and over its edge, and the lowest rock.
        val all = Hem.reach(s.mesh, s.pieces); val foot = FloatArray(N) { i -> if (line[i] > 0f) line[i] else { var q = 0.75f; while (q > 0f && Hem.at(all, c(i) * q, CZ + n(i) * q) < 0.5f) q -= 0.004f; q } }
        fun past(d: FloatArray) = (0 until N).maxOf { d[it] - foot[it] }
        fun off(d: FloatArray) = (0 until N).maxOf { top.beyond(c(it) * d[it], CZ + n(it) * d[it]) }
        return floatArrayOf(max(0f, past(was)), max(0f, past(now)), max(0f, off(was)), max(0f, off(now)))
    }
}
