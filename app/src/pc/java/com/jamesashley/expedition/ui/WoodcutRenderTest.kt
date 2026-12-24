package com.jamesashley.expedition.ui

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Draws the cards' pictures, from the same shapes as the Compose Woodcut, to shots/cards so that they can be looked at.
 * Its own little rasteriser and PNG writer: java.awt is not on an Android unit test's class path.
 */
class WoodcutRenderTest {
    private val scale = 6f

    private class Picture(val w: Int, val h: Int, fill: Int) {
        val rgb = IntArray(w * h) { fill }

        fun draw(from: Picture, x0: Int, y0: Int) {
            for (y in 0 until from.h) from.rgb.copyInto(rgb, (y0 + y) * w + x0, y * from.w, (y + 1) * from.w)
        }

        /** Covers the union of [shapes] (each x, y, x, y in pixels) with [argb], smoothed by 4 rows a pixel. */
        fun fill(shapes: List<FloatArray>, argb: Int) {
            val low = FloatArray(shapes.size) { i -> shapes[i].filterIndexed { k, _ -> k % 2 == 1 }.min() }
            val high = FloatArray(shapes.size) { i -> shapes[i].filterIndexed { k, _ -> k % 2 == 1 }.max() }
            if (shapes.isEmpty()) return
            val cover = FloatArray(w)
            for (y in maxOf(0, floor(low.min()).toInt()) until minOf(h, ceil(high.max()).toInt())) {
                cover.fill(0f)
                for (sub in 0 until 4) {
                    val sy = y + (sub + 0.5f) / 4f
                    val spans = ArrayList<Pair<Float, Float>>()
                    shapes.forEachIndexed { at, p ->
                        if (sy < low[at] || sy > high[at]) return@forEachIndexed
                        val xs = ArrayList<Float>()
                        val n = p.size / 2
                        for (i in 0 until n) {
                            val ax = p[i * 2]; val ay = p[i * 2 + 1]
                            val bx = p[(i + 1) % n * 2]; val by = p[(i + 1) % n * 2 + 1]
                            if (ay <= sy != by <= sy) xs += ax + (sy - ay) / (by - ay) * (bx - ax)
                        }
                        xs.sort()
                        for (i in 0 until xs.size - 1 step 2) spans += xs[i] to xs[i + 1]
                    }
                    spans.sortBy { it.first }
                    var done = 0f
                    for ((a, b) in spans) {
                        val from = maxOf(a, done, 0f); val to = minOf(b, w.toFloat())
                        if (to <= from) continue
                        for (x in floor(from).toInt() until ceil(to).toInt()) cover[x] += (minOf(to, x + 1f) - maxOf(from, x.toFloat())) / 4f
                        done = to
                    }
                }
                for (x in 0 until w) {
                    val k = cover[x].coerceAtMost(1f)
                    if (k <= 0f) continue
                    val under = rgb[y * w + x]
                    fun c(shift: Int) = ((under shr shift and 255) * (1f - k) + (argb shr shift and 255) * k + 0.5f).toInt()
                    rgb[y * w + x] = (c(16) shl 16) or (c(8) shl 8) or c(0)
                }
            }
        }

        fun png(file: File) {
            val raw = ByteArrayOutputStream()
            DeflaterOutputStream(raw).use { z ->
                for (y in 0 until h) {
                    z.write(0)
                    for (x in 0 until w) { val c = rgb[y * w + x]; z.write(c shr 16 and 255); z.write(c shr 8 and 255); z.write(c and 255) }
                }
            }
            DataOutputStream(file.outputStream()).use { out ->
                fun chunk(type: String, data: ByteArray) {
                    val body = type.toByteArray() + data
                    out.writeInt(data.size); out.write(body)
                    out.writeInt(CRC32().also { it.update(body) }.value.toInt())
                }
                out.write(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
                val head = ByteArrayOutputStream()
                DataOutputStream(head).apply { writeInt(w); writeInt(h); write(byteArrayOf(8, 2, 0, 0, 0)) }
                chunk("IHDR", head.toByteArray())
                chunk("IDAT", raw.toByteArray())
                chunk("IEND", ByteArray(0))
            }
        }
    }

    /** A round-ended line as polygons: a quad for each piece and a disc on each point. */
    private fun stroke(p: FloatArray, width: Float): List<FloatArray> {
        val r = width / 2f
        val out = ArrayList<FloatArray>()
        for (i in 0 until p.size / 2) {
            val x = p[i * 2]; val y = p[i * 2 + 1]
            out += FloatArray(32) { k -> val a = (k / 2) * Math.PI.toFloat() / 8f; if (k % 2 == 0) x + r * cos(a) else y + r * sin(a) }
            if (i * 2 + 3 >= p.size) continue
            val bx = p[i * 2 + 2]; val by = p[i * 2 + 3]
            val len = hypot(bx - x, by - y)
            if (len < 1e-4f) continue
            val nx = -(by - y) / len * r; val ny = (bx - x) / len * r
            out += floatArrayOf(x + nx, y + ny, bx + nx, by + ny, bx - nx, by - ny, x - nx, y - ny)
        }
        return out
    }

    private fun render(cuts: List<Cut>, w: Float = Art.W, h: Float = Art.H, scale: Float = this.scale): Picture {
        val img = Picture((w * scale).toInt(), (h * scale).toInt(), 0)
        for (c in cuts) {
            val pts = FloatArray(c.pts.size) { c.pts[it] * scale }
            img.fill(if (c.line > 0f) stroke(pts, c.line * scale) else listOf(pts), c.argb)
        }
        return img
    }

    /** The repo's root: tests run in the app module's folder under Gradle. */
    private fun root() = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() || File(it, "settings.gradle").exists() }

    @Test fun pictures_drawToPng() {
        val dir = File(root(), "shots/cards").also { it.mkdirs() }
        for (plate in listOf(false, true)) {
            val sheet = Picture(600 * 3 + 40, 360 * 3 + 40, 0xF0E2BF)
            for (i in 0..8) {
                val id = (i + 1) % 9
                val img = render(if (plate) Art.unclimbed(id) else Art.picture(id))
                if (!plate) img.png(File(dir, "woodcut-$id.png"))
                sheet.draw(img, 10 + i % 3 * 610, 10 + i / 3 * 370)
            }
            sheet.png(File(dir, if (plate) "sheet-unclimbed.png" else "sheet.png"))
        }
    }

    @Test fun title_drawsToPng() {
        val dir = File(root(), "shots/cards").also { it.mkdirs() }
        render(Art.title(), Art.W, Art.TITLE_H, 10f).png(File(dir, "title.png"))
    }

    /** The hint cards, an idea a row, its frames left to right: by hands and by gaze. */
    @Test fun hints_drawToPng() {
        val dir = File(root(), "shots/cards").also { it.mkdirs() }
        for (gaze in listOf(false, true)) {
            val sheet = Picture(400 * 3 + 40, 300 * Hint.entries.size + 10 * (Hint.entries.size + 1), 0x808080)
            for (idea in Hint.entries) HintArt.frames(idea, gaze).forEachIndexed { f, cuts ->
                sheet.draw(render(cuts, HintArt.W, HintArt.H, 4f), 10 + f * 410, 10 + idea.ordinal * 310)
            }
            sheet.png(File(dir, if (gaze) "hints-gaze.png" else "hints.png"))
        }
    }

    @Test fun everyPicture_hasShapesInsideReason() {
        for (id in 0..8) for (c in Art.picture(id)) {
            assertTrue("picture $id: an empty shape", c.pts.size >= if (c.line > 0f) 4 else 6)
            assertTrue("picture $id: a shape far outside", c.pts.all { it.isFinite() && it in -20f..120f })
        }
    }
}
