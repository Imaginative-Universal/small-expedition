@file:JvmName("SignsPicKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.scene.Pen
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File

/** From the chair, close by: the eye that asks for light on 5; the rope the ice let go on 6, 0.15, 0.5 and 0.85 s after; the basket's handle within reach on 7; the tent's banner on 8 at the start and on the way home. */
fun main(a: Array<String>) {
    val w = 640; val h = 560; val im = BufferedImage(w * 4, h * 2, 1); val r = Raster(w, h); val seat = FOOT + P3(0f, .45f, .75f); var n = 0
    fun shot(root: com.pico.spatial.core.ecs.Entity, at: P3, wide: Float, more: ((Pen) -> Unit)? = null) { r.start(Eye(seat, at, wide), 0xA7A096); paintAll(root, r)
        more?.invoke(Pen { p, c -> val k = Ink.pack(c[0], c[1], c[2]); r.tri(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], k, true); r.tri(p[0], p[1], p[2], p[6], p[7], p[8], p[9], p[10], p[11], k, true) }); r.into(im, n % 4 * w, n / 4 * h); n++ }
    var done = false; val eye = Vector3(seat.x, seat.y, seat.z)
    if (a.size > 1 && a[1] == "find") { finds(w, h, r, im, seat); javax.imageio.ImageIO.write(im, "png", File(a[0])); return }
    if (a.size > 1) { points(w, h, r, im, seat); javax.imageio.ImageIO.write(im, "png", File(a[0])); return }
    playThrough(5, 0f) { st, _, root, _, _ -> if (!done && st.run.leg == 1) { done = true; val c = st.run.climbers[0].at; val s = Signs(); shot(root, FOOT + P3(0f, .28f, 0f), 60f) { p -> s.cue(p, eye, Cue(CueKind.Look, c), .5f, 1f) }; val s2 = Signs(); shot(root, c, 16f) { p -> s2.cue(p, eye, Cue(CueKind.Look, c), .5f, 1f) } } }
    // The bot takes its ropes back before the ice goes, so the fall is told to the drawing: one end reported as gone, then the rope is.
    done = false
    playThrough(6, 0f) { st, _, root, _, _ -> val run = st.run; val rope = run.ropes.firstOrNull { it.a.at.to(run.coilOn.at) > .1f && it.b.at.to(run.coilOn.at) > .1f }
        if (!done && rope != null) { done = true; val end = object : Anchor by rope.b { override val crack get() = 1f }; val broken = object : Rope by rope { override val b get() = end }
            val cords = Cords(400); cords.begin(0f, 1f); cords.watch(object : Run by run { override val ropes get() = listOf<Rope>(broken) }, 1 / 60f); val after = object : Run by run { override val ropes get() = emptyList<Rope>(); override val pull get() = null }
            println("6: ${rope.a.key}-${rope.b.key} falls, the coil stands on ${run.coilOn.key}"); cords.watch(after, 1 / 60f); var t = 0f
            for (at in listOf(.15f, .5f, .85f)) { while (t < at) { t += 1 / 60f; cords.begin(t, 1f); cords.draw(Pen { _, _ -> }, after, 1 / 60f) }; shot(root, FOOT + P3(0f, .36f, 0f), 72f) { p -> cords.draw(p, after, 0f) } } } }
    n = 5; done = false
    playThrough(7, 0f) { st, _, root, _, _ -> val o = st.run.hover; if (!done && o != null && o.target == com.jamesashley.expedition.sim.Target.Basket) { done = true; shot(root, o.at, 26f) } }
    println("7: handle within reach seen: $done"); n = 6; done = false; var home = 0f
    playThrough(8, 0f) { st, b, root, _, _ -> if (!done && st.run.time > 1f) { done = true; shot(root, FOOT + P3(0f, .28f, 0f), 60f) }; if (st.run.home != null) { home += b.dt; if (home > 1f && n == 7) shot(root, FOOT + P3(0f, .28f, 0f), 60f) } }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}

/**
 * What the rules tell since 2026-12-25: the ring on the marked ledge and the flag dimmed while no rope gets there; the same flag once one does; the ring closer; the star that answers the first look on 5
 * at 0.2, 0.5 and 0.9 s; and the hand that takes a rope back on 6, before and while it pulls.
 */
private fun points(w: Int, h: Int, r: Raster, im: BufferedImage, seat: P3) {
    PeakLive.atOnce = true
    fun put(n: Int, root: com.pico.spatial.core.ecs.Entity, at: P3, wide: Float) { r.start(Eye(seat, at, wide), 0xA7A096); paintAll(root, r); r.into(im, n % 4 * w, n / 4 * h) }
    // The bot never needs to be told, so the mark is set here: the ledge next to the coil that is not the flag's.
    var far = 0f; var near = 0f
    for (id in listOf(2, 3, 4)) { if (near > 0.6f && far > 0.6f) break; far = 0f; near = 0f
        playThrough(id, 0f) { st, b, root, view, _ -> val run = st.run; val f = run.anchors.firstOrNull { it.flag > 0 && !it.planted }
            if (f != null && f.distant && run.pull == null) { val was = far; far += b.dt; if (was <= .6f && far > .6f) { val to = run.anchors.filter { it.id != run.coilOn.id && it.id != f.id }.minByOrNull { it.at.to(run.coilOn.at) }!!
                val told = object : Run by run { override val mark: Anchor? get() = to; override val cue: Cue? get() = null; override val hover: Hover? get() = null }; repeat(30) { Hold.reset(); view.draw(told, emptyList(), 1 / 60f, 1f) }
                println("$id: flag on ${f.key} dimmed, ring on ${to.key}"); put(0, root, FOOT + P3(0f, .28f, 0f), 62f); put(2, root, to.at, 18f) } }
            else if (f != null && !f.distant && far > .6f) { val was = near; near += b.dt; if (was <= .6f && near > .6f) { println("$id: flag on ${f.key} bright"); put(1, root, FOOT + P3(0f, .28f, 0f), 62f) } } } }
    var seen = 0; playThrough(5, 0f) { st, _, root, _, _ -> val l = st.run.lantern; val p = l?.answer; if (p != null && seen < 3 && l.since >= listOf(.2f, .5f, .9f)[seen]) { put(3 + seen, root, p, 26f); seen++ } }; println("5: the star seen $seen times")
    var done = false; playThrough(6, 0f) { st, _, root, view, _ -> val run = st.run; val rope = run.ropes.firstOrNull(); if (done || rope == null || run.time < 6f || run.pull != null) return@playThrough
        done = true; val at = rope.at(.5f); val to = at + (run.coilOn.at + P3(0f, .06f, 0f) - at).unit() * .09f + (seat - at).unit() * .03f
        val told = object : Run by run { override val cue = Cue(CueKind.Rope, at, to); override val mark: Anchor? get() = null; override val pull: Pull? get() = null }
        var t = 0f; for ((k, stop) in listOf(1.0f, 1.9f).withIndex()) { while (t < stop) { t += 1 / 60f; Hold.reset(); view.draw(told, emptyList(), 1 / 60f, 1f) }; put(6 + k, root, at, 30f) } }; println("6: a rope to take back: $done")
}
/** The moment in which the light is on the find, on every expedition: nothing red and no sun behind it. */
private fun finds(w: Int, h: Int, r: Raster, im: BufferedImage, seat: P3) {
    val live = PeakView::class.java.getDeclaredField("live").apply { isAccessible = true }
    for (id in 1..8) { var full = 0f; playThrough(id, 8f) { st, b, root, view, _ -> if ((live.get(view) as PeakLive).praise > .98f) { val was = full; full += b.dt; if (was < .5f && full >= .5f) { val g = st.run.climbers.filter { it.state != ClimberState.Tent }.map { it.at }; var m = P3.ZERO; for (p in g) m += p * (1f / g.size)
        r.start(Eye(seat, m + P3(0f, .05f, 0f), 20f), 0xA7A096); paintAll(root, r); r.into(im, (id - 1) % 4 * w, (id - 1) / 4 * h) } } }; println("$id: %.1f s of light".format(full)) }
}
