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
    playThrough(5, 0f) { st, _, root, _, _ -> if (!done && st.run.leg == 1) { done = true; val c = st.run.climbers[0].at; val s = Signs(Cords(200)); shot(root, FOOT + P3(0f, .28f, 0f), 60f) { p -> s.cue(p, eye, Cue(CueKind.Look, c), .5f, 1f) }; val s2 = Signs(Cords(200)); shot(root, c, 16f) { p -> s2.cue(p, eye, Cue(CueKind.Look, c), .5f, 1f) } } }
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
