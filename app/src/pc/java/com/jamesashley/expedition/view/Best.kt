package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File

/**
 * Frames for store pictures. "all": three candidates of each expedition, small. "best": the chosen ones, 1600 x 1200 each in
 * shots/view/best/, and the contact sheet. Rendered twice as large and made smaller, on plain paper: the room is not in them.
 */
private val CHOSEN = intArrayOf(0, 1, 0, 1, 0, 1, 1, 1)

fun main(a: Array<String>) {
    val best = a[1] == "best"; val w = if (best) 1600 else 640; val h = w * 3 / 4; val r = Raster(w * 2, h * 2); val got = Array(8) { arrayOfNulls<BufferedImage>(3) }
    fun grab(root: com.pico.spatial.core.ecs.Entity, e: Eye): BufferedImage {
        r.start(e, 0xEADFC8); paintAll(root, r); val big = BufferedImage(w * 2, h * 2, 1); r.into(big, 0, 0); val im = BufferedImage(w, h, 1); val g = im.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.drawImage(big, 0, 0, w, h, null); return im
    }
    for (id in 1..8) { var n = 0; var next = 0f; var dawn = -1f; val seat = FOOT + P3(0f, .45f, .75f)
        playThrough(id, 2.5f) { st, b, root, _, over ->
            if (n >= 3 || st.run.time < next) return@playThrough
            val run = st.run; val ppl = run.climbers.filter { it.state != ClimberState.Tent }; fun mid(l: List<Climber>) = l.fold(P3.ZERO) { s, c -> s + c.at } * (1f / l.size)
            /** From beside the seat, [far] metres off, [side] to the right and [up] over the line from the seat. */
            fun near(p: P3, far: Float, side: Float, up: Float, fov: Float = 48f): Eye { val d = (seat - p).unit(); val x = P3(d.z, 0f, -d.x).unit(); return Eye(p + (d + x * side + P3(0f, up, 0f)).unit() * far, p, fov) }
            val on = ppl.filter { it.rope >= 0 && it.state == ClimberState.Walk }; val zip = ppl.filter { it.state == ClimberState.Zip }
            if (id == 8 && run.leg == 3) dawn = if (dawn < 0) 0f else dawn + b.dt
            val e: Eye? = when (id) {
                1 -> if (over > .3f) near(mid(ppl) + P3(0f, .03f, 0f), .42f, -.25f, -.05f) else null
                2 -> if (zip.size >= 2 && zip.all { it.ropeT in .1f..(.9f) }) near(mid(zip) + P3(0f, .0f, 0f), .48f, .2f, -.05f) else null
                3 -> if (over > .3f) near(mid(ppl) + P3(.17f, .0f, 0f), .72f, .12f, -.02f, 50f) else null
                4 -> if (run.gust.stage == GustStage.Blow && on.size >= 3) near(mid(on) + P3(0f, .01f, 0f), .36f, .3f, -.2f) else null
                5 -> if (over > .3f) near(mid(ppl) + P3(-.17f, -.02f, 0f), .66f, .1f, -.1f, 52f) else null
                6 -> run.anchors.firstOrNull { it.crack in .3f..(.97f) && ppl.count { c -> c.at.to(it.at) < .08f } >= 2 }?.let { near(it.at + P3(.02f, .03f, 0f), .36f, -.25f, .1f) }
                7 -> if (n < 2) run.basket?.let { k -> if (k.up in .45f..(.9f)) near(FOOT + P3(-.06f, .34f, 0f), .80f, -.15f, -.05f, 46f) else null } else if (over > .3f) near(mid(ppl) + P3(.02f, -.02f, 0f), .60f, .12f, -.08f, 50f) else null
                else -> if (dawn > 2.0f) near(FOOT + P3(.02f, .40f, 0f), 1.0f, -.1f, -.1f, 50f) else null
            }
            if (e != null) { got[id - 1][n++] = if (!best || n - 1 == CHOSEN[id - 1]) grab(root, e) else null; next = run.time + if (id == 7) 1.75f else if (id == 6 || id == 4) 1.2f else .6f }
        }
        println("$id: $n candidates")
    }
    if (best) {
        val dir = File("shots/view/best").apply { mkdirs() }; val sheet = BufferedImage(4 * 820, 2 * 620, 1); val g = sheet.createGraphics(); g.color = java.awt.Color(0xF8FAFB); g.fillRect(0, 0, sheet.width, sheet.height); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        for (i in 0..7) { val im = got[i][CHOSEN[i]] ?: continue; javax.imageio.ImageIO.write(im, "png", File(dir, "${i + 1}.png")); g.drawImage(im, i % 4 * 820 + 10, i / 4 * 620 + 10, 800, 600, null) }
        javax.imageio.ImageIO.write(sheet, "png", File(a[0])); return
    }
    val sheet = BufferedImage(w * 6, h * 4, 1); val g = sheet.createGraphics(); for (i in 0..7) for (k in 0..2) got[i][k]?.let { g.drawImage(it, (i % 2 * 3 + k) * w, i / 2 * h, null) }
    javax.imageio.ImageIO.write(sheet, "png", File(a[0]))
}
