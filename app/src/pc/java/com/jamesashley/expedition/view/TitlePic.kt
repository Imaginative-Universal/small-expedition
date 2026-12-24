package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.view.TitleView
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.math.*
import java.awt.image.BufferedImage
import kotlinx.coroutines.*
fun main(a: Array<String>) = runBlocking<Unit> {
    val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.scope = this; ctx.eye = Vector3(0f, 1.6f, 0f); val v = TitleView(ctx, root); v.build(); val r = Raster(1100, 640)
    val im = BufferedImage(1100, 640 * 4, 1); val g = im.createGraphics(); var n = 0; val eye = P3(0f, 1.6f, 0f)
    fun shot(e: Eye, bg: Int) { r.start(e, bg); paintAll(root, r); r.into(im, 0, 640 * n++) }
    val look = P3(0f, 1.6f - .36f, -.64f)
    v.draw(1 / 60f, 1f); repeat(40) { v.draw(1 / 60f, 1f) }; shot(Eye(eye, look, 44f), 0xB8B0A6)
    delay(1500); repeat(110) { v.draw(1 / 60f, 1f) }; repeat(40) { v.draw(1 / 60f, 1f) }; shot(Eye(eye, look, 44f), 0xB8B0A6)
    shot(Eye(eye, P3(-.03f, 1.6f - .37f, -.64f), 22f), 0x4A4038)
    ctx.eye = Vector3(.35f, 1.35f, -.1f); repeat(60) { v.draw(1 / 60f, 1f) }; shot(Eye(P3(.35f, 1.35f, -.1f), look, 44f), 0xB8B0A6)
    javax.imageio.ImageIO.write(im, "png", java.io.File(a[0])); v.dispose()
}
