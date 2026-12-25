package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.play.Camps
import com.jamesashley.expedition.sim.P3
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * How high the top of each summit's flag stands for a seated eye, by the numbers of play/Camps and of the flag itself (view/PeakLive: cloth top 82 mm, 1.9 times as
 * large on the summit). No camera in it. The foot lies as far under the eye as the level asks, or as a table gives; the eye is 0.68, 0.72 or 0.80 m before the foot's middle.
 */
fun main() {
    fun up(x: Float, y: Float, z: Float) = Math.toDegrees(atan2(y, hypot(x, z)).toDouble())
    for ((i, p) in Pages.all.withIndex()) { val l = p.level; val top = l.ledge(l.legs.last { it.flag }.goal).at; val y = top.y + 0.082f * 1.9f; val camp = l.camp.at; val u = Camps.under(l)
        println("${i + 1}: summit ${"%.2f".format(top.y)} m, flag to ${"%.2f".format(y)} m, foot asked ${"%.2f".format(u)} m under the eye;  flag top, degrees over the level of the eye:")
        for (below in listOf(0.35f, 0.45f, 0.55f, u, 0.80f)) println("     foot %.2f under: ".format(below) + listOf(0.68f, 0.72f, 0.80f).joinToString { d -> "%.2f m %+.0f (ledge %+.0f, tent %+.0f)".format(d, up(top.x, y - below, d - top.z), up(top.x, top.y - below, d - top.z), up(camp.x, camp.y - below, d - camp.z)) }) }
}
