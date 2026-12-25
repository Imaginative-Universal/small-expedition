@file:JvmName("FreePicKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking

/** <picture> [seed]: the first twelve mountains of a Free Climb from the chair, as they stand when they have risen. */
fun main(a: Array<String>) {
    val w = 560; val h = 520; val r = Raster(w, h); val im = BufferedImage(w * 4, h * 3, 1); val seed = a.getOrElse(1) { "7" }.toInt(); val e = FOOT + P3(0f, .45f, .75f)
    for (n in 0 until 12) { val page = Free.page(seed, n + 1); val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(e.x, e.y, e.z)
        val view = PeakView(ctx, root); runBlocking { view.build(st.run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(220) { view.draw(st.run, emptyList(), 1 / 60f, 1f) }
        r.start(Eye(e, FOOT + P3(0f, .33f, 0f), 74f), 0xB5ADA2); paintAll(root, r); val p = BufferedImage(w, h, 1); r.into(p, 0, 0); p.createGraphics().apply { color = java.awt.Color.BLACK; font = java.awt.Font("Arial", 1, 18); drawString("${n + 1} ${page.level.sky}", 8, 22) }; im.createGraphics().drawImage(p, n % 4 * w, n / 4 * h, null); println("free ${n + 1}: seed ${page.level.seed}, ${page.level.sky}"); view.dispose() }
    javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
