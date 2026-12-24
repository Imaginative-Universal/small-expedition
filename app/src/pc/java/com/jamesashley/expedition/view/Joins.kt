@file:JvmName("JoinsKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlin.math.sqrt

/** <picture> [2,8,1]: the foot on a dark cloth from the chair, a row a level: without the shadow at the foot and with it. */
fun main(a: Array<String>) {
    val ids = a.getOrElse(1) { "2,8,1" }.split(',').map { it.toInt() }; val w = 800; val h = 480; val im = BufferedImage(w * 2, h * ids.size, 1); val cloth = a.getOrElse(2) { "34453E" }.toInt(16); val r = Raster(w * 2, h * 2)
    for ((row, id) in ids.withIndex()) { val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val root = Entity(); val ctx = SceneContext(android.content.Context(), root); val e = FOOT + P3(-.05f, .45f, .75f); ctx.eye = Vector3(e.x, e.y, e.z)
        val view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(200) { view.draw(st.run, emptyList(), 1 / 60f, 1f) }
        val eye = Eye(e, FOOT + P3(-.05f, .03f, .12f), 46f)
        for (k in 0..1) { sheets = k == 1; r.start(eye, cloth); paintAll(root, r); val big = BufferedImage(w * 2, h * 2, 1); r.into(big, 0, 0); im.createGraphics().apply { setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR); drawImage(big, k * w, row * h, w, h, null) } }
    }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
