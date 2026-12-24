package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import kotlin.math.cos
import kotlin.math.sin

/** The top of the flag at the last goal over its ledge, metres (view/PeakLive.kt: the pole times GOAL). */
private const val POLE = 0.11f

/**
 * A tool, not a test: how far the rock stands over the last goal's flag in the picture, degrees, from the seat at a table and
 * from the eye a cloud is fitted to, and which place of the rock it is. Arguments: levels.
 */
fun main(a: Array<String>) {
    for (k in a.toList().ifEmpty { (1..8).map { "$it" } }) {
        val p = Pages.all[k.toInt() - 1]; val rock = Massif(p.level).placed(Stand(P3.ZERO, 0f, Base.Top), NoSurfaces); val s = p.level.summit
        for ((n, e) in listOf("table" to Bounds().eye, "cloud" to Bounds().fitted(p.level))) {
            fun up(q: P3) = Math.toDegrees(kotlin.math.atan2((q.y - e.y).toDouble(), kotlin.math.hypot(q.x - e.x, q.z - e.z).toDouble()))
            val flag = up(s.at + P3(0f, POLE, 0f)); val over = ArrayList<Pair<Double, P3>>()
            for (side in -34..34) { var x: P3? = null; var g = 45.0
                while (g > flag - 3) { val r = Math.toRadians(g).toFloat(); val t = Math.toRadians(side.toDouble()).toFloat(); x = rock.along(e, P3(sin(t) * cos(r), sin(r), -cos(t) * cos(r)), 2f)?.at; if (x != null) break; g -= 0.25 }
                x?.let { over += (g - flag) to it } }
            val top = over.sortedByDescending { it.first }; val tips = ArrayList<Pair<Double, P3>>(); for (o in top) if (tips.none { it.second.to(o.second) < 0.12f }) tips += o
            println("$k $n: goal ${s.key}, flag at %.1f degrees; rock over it: ".format(flag) + tips.take(4).joinToString { (d, q) -> "%+.1f at (%.0f %.0f %.0f)".format(d, q.x * 100, q.y * 100, q.z * 100) }.ifEmpty { "none within 3 degrees" })
        }
    }
}
