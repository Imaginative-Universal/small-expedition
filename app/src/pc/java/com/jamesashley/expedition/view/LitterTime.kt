@file:JvmName("LitterTimeKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.*
import com.jamesashley.expedition.view.*
/** Own time of what lies on the table, on the PC: an outline of 40 corners, a full blow and broken ice. */
fun main() {
    val rim = FloatArray(80) { val a = 6.2832f * (it / 2) / 40; val r = .7f + .03f * (it / 2 % 2); if (it % 2 == 0) kotlin.math.cos(a) * r else kotlin.math.sin(a) * r * .7f }; val l = Litter(Stand(FOOT, 0f, Base.Top), Tabletop(rim, -.7f), FloatArray(72) { .3f }, .03f); var q = 0; val pen = Pen { _, _ -> q++ }; val tone = FloatArray(9) { 1f }
    for (round in 0..3) { q = 0; val t = System.nanoTime(); for (n in 0 until 6000) { if (n % 200 == 0) l.smash(0f, 1.4f, -.7f); l.wind(1f, true, 1 / 72f); l.draw(pen, tone, 1 / 72f, 1f) }; println("litter: %.3f ms a frame, %d quads, %d wisps".format((System.nanoTime() - t) / 6000 / 1e6, q / 6000, l.wisps)) }
    val m = Massif(com.jamesashley.expedition.levels.Pages.all[0].level).mesh; val t = System.nanoTime(); val u = Umbra(m, Sky.Dawn, .03f); u.fit(FloatArray(72) { .3f }, Tabletop(rim)); println("long shadow reckoned in %.0f ms, away from the main thread".format((System.nanoTime() - t) / 1e6))
}
