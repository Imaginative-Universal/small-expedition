package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * One climb as a clip of 20 to 30 seconds, 1920 x 1080, 30 pictures a second, real time, no text. Four takes from a
 * camera that never stands still: the first rope from afar, the party on a rope, the level's own idea, the top.
 * The climb is played twice, the same both times: once to find the takes, once to draw them.
 */
internal object Clip {
    private const val W = 1920; private const val H = 1080; private const val FPS = 30
    /** [swing]: where the camera goes from and to, degrees round what it looks at; 0 is the player's side. */
    private class Take(val what: String, val from: Float, val to: Float, val far: Float, val wide: Float, val swing: Pair<Float, Float>, val high: Float, val chair: Boolean = false)

    private fun takes(page: Page, rock: Massif, base: Base, gaze: Boolean, skill: Skill, seed: Int): List<Take> {
        val st = Stage(page, rock, base); val run = st.run; var tied = 0f; var walk = -1f; var idea = -1f; var what = ""; var best = 0f; var most = 0
        st.play(gaze, skill, seed) { b ->
            val t = run.time; if (tied == 0f && b.fresh.any { it is Event.Tied || it is Event.SteppedOnPalm }) tied = t
            if (run.result == null) {
                val on = run.climbers.count { it.rope >= 0 && it.state == ClimberState.Walk }; if (on > most && t > tied + 5f) { most = on; walk = t }
                fun offer(s: String, good: Float) { if (good > best && t > tied + 6f) { best = good; idea = t; what = s } }
                run.palm?.let { if (it.aboard > 0) offer("on the palm", 10f + it.aboard) }; run.basket?.let { if (it.up in .3f..(.7f)) offer("the basket", 9f) }; run.anchors.maxOf { it.crack }.let { if (it > .1f && it < 1f) offer("the ice cracks", 12f + it) }
                if (run.climbers.any { it.state == ClimberState.Freeze }) offer("they stop in the dark", 8f); run.climbers.count { it.state == ClimberState.Zip }.let { if (it > 0) offer("down the zip line", 5f + it) }; if (run.gust.stage == GustStage.Blow && on > 0) offer("the wind blows", 6f + on)
            }
        }
        val end = run.result?.seconds ?: run.time; if (tied == 0f) tied = 7f; if (walk < 0f) walk = min(tied + 9f, end)
        val list = ArrayList<Take>(); list += Take("the mountain and the first rope", max(2.5f, tied - 4.5f), tied + 2.5f, .95f, 64f, -14f to 10f, .30f, true); list += Take("on the rope", walk - 3f, walk + 3.5f, .34f, 46f, 26f to -10f, .22f)
        if (idea >= 0f) list += Take(what, idea - 3f, idea + 4f, .46f, 50f, -30f to 8f, .30f); list += Take("the top", end - 3f, end + 3.8f, .42f, 48f, -32f to 14f, .24f)
        // In the order of the climb; where two overlap the later one begins when the first is over.
        val out = ArrayList<Take>(); for (k in list.sortedBy { it.from }) { val p = out.lastOrNull(); if (p == null || k.from >= p.to) out += k else if (k.to > p.to + 1.5f) out += Take(k.what, p.to, k.to, k.far, k.wide, k.swing, k.high, k.chair) }
        return out
    }

    fun make(page: Page, base: Base, gaze: Boolean, skill: Skill, seed: Int, name: String) {
        val born = System.nanoTime(); val rock = Massif(page.level); val takes = takes(page, rock, base, gaze, skill, seed); val st = Stage(page, rock, base); val run = st.run; val level = st.level
        val dir = File("shots/film/clip/$name"); dir.mkdirs(); dir.listFiles()!!.filter { it.name.matches(Regex("\\d{5}\\.jpg")) }.forEach { it.delete() }
        val crew = Runtime.getRuntime().availableProcessors().minus(10).coerceIn(2, 6); val pool = Executors.newFixedThreadPool(crew); val room = Semaphore(crew * 2); val big = ThreadLocal.withInitial { Raster(W, H) }; var broke: Throwable? = null
        var n = 0; var clock = 0; var take = -1; var at = P3.ZERO; val goal = level.ledge(level.legs.last().goal).at; val said = ArrayList<String>()
        fun film(b: Bot) {
            st.live(b); val i = takes.indexOfFirst { run.time >= it.from && run.time < it.to }; if (i < 0) return; val k = takes[i]
            // What it looks at: the whole mountain, the summit, or the middle of those who move.
            val out = run.climbers.filter { it.state != ClimberState.Tent }; val busy = out.filter { it.state == ClimberState.Ride || it.rope >= 0 }.ifEmpty { out }
            val want = if (k.chair) FOOT + P3(0f, .27f, 0f) else if (k.what == "the top") goal + P3(0f, .015f, 0f) else busy.fold(P3.ZERO) { s, c -> s + c.at } * (1f / max(1, busy.size)) + P3(0f, .015f, 0f)
            if (i != take) { take = i; at = want; said += "%5.1f s  ${k.what} (climb %.1f to %.1f s)".format(n / FPS.toFloat(), k.from, k.to) } else at += (want - at) * .03f
            if (clock++ % (60 / FPS) != 0) return; broke?.let { throw it }
            val u = (run.time - k.from) / (k.to - k.from); val a = Math.toRadians((k.swing.first + (k.swing.second - k.swing.first) * u).toDouble()).toFloat(); val far = k.far * (1.06f - .12f * u)
            val eye = Eye(at + P3(sin(a) * cos(k.high), sin(k.high), cos(a) * cos(k.high)) * far, at, k.wide); val s = st.shot(b).copy(cue = null); val f = n++; room.acquire()
            pool.execute { try { val r = big.get(); val im = BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); st.scene.draw(r, eye, s, true); r.into(im, 0, 0); write(im, File(dir, "%05d.jpg".format(f))) } catch (e: Throwable) { broke = e } finally { room.release() } }
        }
        st.play(gaze, skill, seed) { film(it) }
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.MINUTES); broke?.let { throw it }
        println("Level ${level.id} ${level.name}: " + (st.bot.stopped?.let { "STOPPED: $it" } ?: "done in %.0f s".format(run.result!!.seconds))); said.forEach(::println); println("CLIP ${dir.path.replace('\\', '/')}: $n pictures, %.1f s of film, drawn in %.0f s".format(n / FPS.toFloat(), (System.nanoTime() - born) / 1e9))
    }
    private fun write(im: BufferedImage, to: File) { val w = ImageIO.getImageWritersByFormatName("jpg").next(); val p = w.defaultWriteParam; p.compressionMode = ImageWriteParam.MODE_EXPLICIT; p.compressionQuality = .93f; ImageIO.createImageOutputStream(to).use { w.output = it; w.write(null, IIOImage(im, null, null), p) }; w.dispose() }
}
