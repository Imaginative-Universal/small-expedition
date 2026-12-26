package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.film.Models
import com.jamesashley.expedition.film.Eye
import com.jamesashley.expedition.film.Raster
import com.jamesashley.expedition.film.Scene
import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.film.Stage
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.ui.PanelSize
import org.junit.Assert.assertEquals
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlin.math.*

/**
 * The result card against all that is drawn (CardSpot.card): the eight expeditions and Free Climb's mountains (FREE of them, 200),
 * each climbed to its end by the careful bot, then seen from a table, a wall and a cloud, near and far, seated and standing, for
 * both hands. The ropes and the rest are judged point by point, not by the picture CardSpot decides by. `test_sheet` draws the nine
 * cards as the player sees them, before (from the ledges alone) and after, into shots/cards/placed.png. Not in Gradle: compile it as
 * tools/studio/simtest.sh does sim, levels, terrain, figure, film and bots, with play/CardSpot.kt and ui/Places.kt added.
 */
class CardRopesTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    private val w = PanelSize.RESULT_W * 0.0008f * PanelSize.RESULT_SCALE; private val h = PanelSize.RESULT_H * 0.0008f * PanelSize.RESULT_SCALE

    /** A climb's end: the mountain, the run and what the card must keep clear of. */
    private class End(val page: Page, val rock: Massif, val stage: Stage, val done: Boolean) {
        val run get() = stage.run; val level get() = stage.level
        val top = level.ledges.first { it.key == level.legs.last().goal }.at
        val party = run.climbers.map { it.at }
    }
    private fun end(page: Page): End {
        val rock = Massif(page.level); val stage = Stage(page, rock); stage.play(false, Skill.careful, page.level.seed) {}
        return End(page, rock, stage, stage.run.result.let { it != null && !it.dusk })
    }

    private fun sight(e: End, pos: FloatArray, eye: P3, all: Boolean) =
        Sight(pos, FOOT, 0f, eye, e.level.ledges.map { it.at }, if (all) CardSpot.strung(e.run, eye) else emptyList())
    private fun underFoot(c: P3) = c.y - h / 2 < FOOT.y - 0.001f
    private fun after(e: End, pos: FloatArray, eye: P3, side: Float) = CardSpot.card(sight(e, pos, eye, true), w, h, CardSpot.beside(e.level, e.top, eye), CardSpot.guard(e.party, e.top), side, FOOT.y)

    /** Whether [p], a thing [r] round, is between the eye and the card at [c]. */
    private fun before(eye: P3, c: P3, p: P3, r: Float): Boolean {
        val a = atan2(eye.x - c.x, eye.z - c.z); val nx = sin(a); val nz = cos(a); val rx = cos(a); val rz = -sin(a)
        val toward = (p.x - eye.x) * nx + (p.z - eye.z) * nz; if (toward > -0.02f) return false
        val t = ((c.x - eye.x) * nx + (c.z - eye.z) * nz) / toward; if (t <= 1f) return false
        val u = (eye.x + (p.x - eye.x) * t - c.x) * rx + (eye.z + (p.z - eye.z) * t - c.z) * rz; val v = eye.y + (p.y - eye.y) * t - c.y
        return abs(u) < w / 2 + r * t && abs(v) < h / 2 + r * t
    }
    private fun ropes(e: End, eye: P3, c: P3) = e.run.ropes.count { rope -> val n = (rope.length / 0.002f).toInt() + 1; (0..n).any { before(eye, c, rope.at(it / n.toFloat()), 0.002f) } }
    /** Climbers, pegs, the haul and the flags' cloth: how many of them are before the card. */
    private fun others(e: End, eye: P3, c: P3): Int {
        var n = 0
        for (k in e.run.climbers) if (floatArrayOf(0.004f, 0.02f, 0.036f).any { before(eye, c, k.at + P3(0f, it, 0f), 0.01f) }) n++
        for (a in e.run.anchors) if (a.kind == AnchorKind.Peg && before(eye, c, a.at, 0.03f)) n++
        e.run.basket?.let { b -> for (p in listOf(b.at, b.pulley, b.handle)) if (before(eye, c, p, 0.012f)) n++ }
        for (leg in e.level.legs) {
            val a = e.level.ledges.first { it.key == leg.goal }; val goal = leg === e.level.legs.lastOrNull { it.flag }
            if (!leg.flag && leg !== e.level.legs.last()) continue
            val pole = a.at + a.out * -0.026f; val x = eye.x - pole.x; val z = eye.z - pole.z; val l = hypot(x, z); val right = P3(z / l, 0f, -x / l)
            // The cloth, planted: its top and its reach to either side, view/PeakLive.
            val high = if (goal) 0.135f else 0.070f; val half = if (goal) 0.11f else 0.055f
            var hit = false
            for (i in -10..10) for (j in 0..6) if (before(eye, c, pole + right * (half * i / 10f) + P3(0f, high * (0.65f + 0.35f * j / 6f), 0f), 0.004f)) hit = true
            for (j in 0..10) if (before(eye, c, pole + P3(0f, high * j / 10f, 0f), 0.003f)) hit = true
            if (hit) n++
        }
        return n
    }
    private fun rock(pos: FloatArray, eye: P3, c: P3): Boolean {
        val e = eye - FOOT; val a = atan2(eye.x - c.x, eye.z - c.z)
        for (j in 0..6) for (i in 0..6) {
            val u = w * (i / 6f - 0.5f); val v = h * (j / 6f - 0.5f); val dx = c.x + cos(a) * u - eye.x; val dy = c.y + v - eye.y; val dz = c.z - sin(a) * u - eye.z
            var k = 0
            while (k + 8 < pos.size) { val t = hit(pos, k, e, dx, dy, dz); if (t in 0.02f..1.01f) return true; k += 9 }
        }
        return false
    }
    private fun hit(p: FloatArray, k: Int, e: P3, dx: Float, dy: Float, dz: Float): Float {
        val ax = p[k]; val ay = p[k + 1]; val az = p[k + 2]; val ux = p[k + 3] - ax; val uy = p[k + 4] - ay; val uz = p[k + 5] - az; val vx = p[k + 6] - ax; val vy = p[k + 7] - ay; val vz = p[k + 8] - az
        val hx = dy * vz - dz * vy; val hy = dz * vx - dx * vz; val hz = dx * vy - dy * vx; val q = ux * hx + uy * hy + uz * hz; if (abs(q) < 1e-9f) return -1f
        val sx = e.x - ax; val sy = e.y - ay; val sz = e.z - az; val b = (sx * hx + sy * hy + sz * hz) / q; if (b < 0f || b > 1f) return -1f
        val gx = sy * uz - sz * uy; val gy = sz * ux - sx * uz; val gz = sx * uy - sy * ux; val g = (dx * gx + dy * gy + dz * gz) / q; if (g < 0f || b + g > 1f) return -1f
        return (vx * gx + vy * gy + vz * gz) / q
    }

    private class Tally {
        val n = AtomicInteger(); val roped = AtomicInteger(); val ropes = AtomicInteger(); val other = AtomicInteger(); val rocky = AtomicInteger(); val none = AtomicInteger(); val covers = AtomicInteger()
        val turns = ConcurrentLinkedQueue<Float>(); val far = ConcurrentHashMap<String, AtomicInteger>(); val beside = AtomicInteger(); val high = AtomicInteger(); val out = AtomicInteger(); val wide = AtomicInteger(); val near = AtomicInteger()
        fun line(name: String): String {
            val t = turns.map { Math.toDegrees(it.toDouble()) }.sorted(); fun at(k: Float) = t[((t.size - 1) * k).toInt()].toInt()
            return "$name: ${n.get()} cards, ${roped.get()} with a rope in front (${ropes.get()} ropes), ${other.get()} with a flag, climber, peg or basket in front, ${rocky.get()} with rock in front or through the table, ${covers.get()} over the party, ${none.get()} with no place; " +
                "far corner from the summit: half ${at(.5f)}, 99 of 100 ${at(.99f)}, worst ${at(1f)} degrees; ${beside.get()} beside the mountain, ${high.get()} above the summit, ${wide.get()} over 40 degrees, ${out.get()} not wholly in view; distance ${far.toSortedMap().entries.joinToString { "${it.key} m ${it.value.get()}" }}"
        }
    }

    /**
     * Turned up to 35 degrees either way from the player, from 0.63 m (the nearest a camp chosen by the hand can be) and 0.90 m.
     * A mountain turned one way is the same as an unturned one with the eye gone round its foot the other way, so the eye moves here.
     */
    @Test fun test_nothing_is_before_the_result_card() {
        if (System.getenv("SHEET_ONLY") != null) return
        val free = System.getenv("FREE")?.toInt() ?: 200; val turns = intArrayOf(-35, -20, 0, 20, 35)
        val all = Tally(); val each = turns.associateWith { Tally() }; val near = Tally(); val stuck = ConcurrentLinkedQueue<String>(); val bad = ConcurrentLinkedQueue<String>()
        val pool = Executors.newFixedThreadPool(3); val broken = ConcurrentLinkedQueue<Throwable>()
        val jobs = Pages.all.map { p -> { p } } + (0 until free).map { i -> { Free.page(i, 1 + i % 10) } }
        val done = AtomicInteger()
        for (job in jobs) pool.execute { try {
            val e = end(job()); if (!e.done) stuck += "${e.level.id}/${e.level.seed}"
            val goals = e.level.legs.mapTo(HashSet()) { it.goal }; val under = (e.page.level.ledges.filter { it.key in goals }.maxOf { it.at.y } + 0.03f).coerceIn(0.45f, 0.72f)
            for (on in Base.entries) {
                val pos = e.rock.mesh(on).pos.let { if (on == Base.Rock) it + com.jamesashley.expedition.terrain.Plinth.under(e.rock, 0.45f, com.jamesashley.expedition.terrain.Plinth.top(1.2f, 0.8f))!!.pos else it }
                for (turned in turns) for (below in if (on == Base.Top) floatArrayOf(0.30f, 0.45f, 0.65f, 0.88f) else floatArrayOf(under)) for (d in floatArrayOf(0.63f, 0.90f)) for (aside in floatArrayOf(-0.15f, 0f, 0.15f)) for (side in floatArrayOf(1f, -1f)) {
                    val z = if (d < 0.65f) sqrt(d * d - aside * aside) else d
                    val yaw = atan2(aside, z) + Math.toRadians(turned.toDouble()).toFloat()
                    val eye = FOOT + P3(cos(yaw) * aside - sin(yaw) * z, below, sin(yaw) * aside + cos(yaw) * z)
                    val s = after(e, pos, eye, side); val name = "${e.level.id}/${e.level.seed} $on below $below d $d aside $aside turned $turned side $side"
                    look(all, e, pos, eye, s, bad, name); look(each.getValue(turned), e, pos, eye, s, null, name); if (d < 0.65f) look(near, e, pos, eye, s, null, name)
                }
            }
            done.incrementAndGet()
        } catch (t: Throwable) { broken += t } }
        pool.shutdown(); pool.awaitTermination(1, TimeUnit.HOURS); broken.firstOrNull()?.let { throw it }
        println("${done.get()} mountains climbed, ${stuck.size} not finished by the bot ${stuck.take(5)}")
        for (t in turns) println(each.getValue(t).line("turned $t")); println(near.line("from 0.63 m")); println(all.line("all")); bad.take(8).forEach { println("   $it") }
        assertEquals("rope/other/rock/party/none", listOf(0, 0, 0, 0, 0), listOf(all.roped.get(), all.other.get(), all.rocky.get(), all.covers.get(), all.none.get()))
    }
    private fun look(t: Tally, e: End, pos: FloatArray, eye: P3, s: CardSpot.Spot?, bad: ConcurrentLinkedQueue<String>?, name: String) {
        t.n.incrementAndGet(); if (s == null) { t.none.incrementAndGet(); bad?.add("$name: no place"); return }
        val r = ropes(e, eye, s.at); val o = others(e, eye, s.at); val k = rock(pos, eye, s.at) || underFoot(s.at)
        if (r > 0) { t.roped.incrementAndGet(); t.ropes.addAndGet(r) }; if (o > 0) t.other.incrementAndGet(); if (k) t.rocky.incrementAndGet(); if (s.covers > 0) t.covers.incrementAndGet()
        if (bad != null && (r > 0 || o > 0 || k)) bad.add("$name: $r ropes, $o others, rock $k")
        if (!inside(eye, s.at, e.top)) t.out.incrementAndGet(); if (s.turn > 0.699f) t.wide.incrementAndGet()
        t.turns.add(s.turn); val round = atan2(-(s.at.x - eye.x), -(s.at.z - eye.z)) - atan2(-(e.top.x - eye.x), -(e.top.z - eye.z))
        if (s.over <= 0.2f && abs(round) >= 0.349f) t.beside.incrementAndGet()
        if (s.at.y - eye.y > (e.top.y - eye.y) / hypot(e.top.x - eye.x, e.top.z - eye.z) * hypot(s.at.x - eye.x, s.at.z - eye.z) + 0.001f) t.high.incrementAndGet()
        t.far.computeIfAbsent("%.2f".format(hypot(s.at.x - eye.x, s.at.z - eye.z))) { AtomicInteger() }.incrementAndGet()
    }

    /**
     * The nine cards from a chair, the eye 0.45 m over the foot and 0.75 m before it, looking at the party: a frame is the view
     * assumed here, [ACROSS] degrees each side and [DOWN] up and down. Into shots/cards/placed[-SHEET].png.
     */
    @Test fun test_sheet() {
        val cw = 620; val ch = 520; val sheet = BufferedImage(cw * 3 + 20, (ch + 24) * 3, BufferedImage.TYPE_INT_RGB)
        val g = sheet.createGraphics(); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.color = Color(0x222222); g.fillRect(0, 0, sheet.width, sheet.height)
        val pages = Pages.all + Free.page(1, 3)
        for ((k, page) in pages.withIndex()) {
            val e = end(page); val eye = FOOT + P3(0f, 0.45f, 0.75f); val pos = e.rock.mesh(Base.Top).pos
            val card = ImageIO.read(File(root, "shots/cards/card-result-${if (k < 8) "${k + 1}" else "free"}.png"))
            val cast = Cast(Models.rigs); repeat(90) { cast.step(e.run, 1f / 60, eye.x, eye.y, eye.z) }
            val scene = Scene(e.rock, e.level, Tuning(), Base.Top); e.stage.live(e.stage.bot)
            val shot = e.stage.shot(e.stage.bot).copy(flesh = scene.flesh(cast, scene.sky(e.run.leg), null), cue = null, hands = emptyList(), closed = emptyList(), open = emptyList())
            val s = after(e, pos, eye, 1f)
            val name = if (k < 8) "Expedition ${k + 1}" else "Free Climb"
            if (s != null) println("$name: far corner ${side(eye, s.at)} degrees to the side of the mountain's middle, ${Math.toDegrees(s.turn.toDouble()).toInt()} from the summit, middle %.2f under the eye; before it none of the six, flags: ${others(e, eye, s.at)}; hides: ${hidden(e, eye, s.at)}".format(eye.y - s.at.y))
            if (s != null) {
                val round = atan2(-(s.at.x - eye.x), -(s.at.z - eye.z)) - atan2(-(e.top.x - eye.x), -(e.top.z - eye.z))
                val height = s.at.y - eye.y - (e.top.y - eye.y) / hypot(e.top.x - eye.x, e.top.z - eye.z) * hypot(s.at.x - eye.x, s.at.z - eye.z)
                println("$name: its middle ${Math.toDegrees(abs(atan2(sin(round), cos(round))).toDouble()).roundToInt()} degrees round from the summit, %.2f m over its height".format(height))
            }
            val r = Raster(cw, ch); scene.draw(r, Eye(eye, e.top, 2f * ACROSS), shot, false)
            val im = BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB); r.into(im, 0, 0)
            if (s != null) {
                val a = atan2(eye.x - s.at.x, eye.z - s.at.z); val n = 700; val m = 534
                for (y in 0 until m) for (x in 0 until n) {
                    val u = w * ((x + 0.5f) / n - 0.5f); val v = h * (0.5f - (y + 0.5f) / m); val p = s.at + P3(cos(a) * u, v, -sin(a) * u)
                    val q = r.spot(p) ?: continue; val px = q[0].toInt(); val py = q[1].toInt(); if (px !in 0 until cw || py !in 0 until ch) continue
                    if (r.open(p, 0f)) im.setRGB(px, py, card.getRGB(x * card.width / n, y * card.height / m)) else im.setRGB(px, py, 0xFF00FF)
                }
            }
            val x = k % 3 * (cw + 10); val y = k / 3 * (ch + 24)
            g.drawImage(im, x, y + 24, null); g.color = Color.WHITE; g.font = Font("Arial", Font.BOLD, 16)
            g.drawString("${if (k < 8) "Expedition ${k + 1}" else "Free Climb"}${if (s == null) ": no place" else ": %.2f m, %.0f degrees, %s".format(hypot(s.at.x - eye.x, s.at.z - eye.z), Math.toDegrees(s.turn.toDouble()), if (inside(eye, s.at, e.top)) "inside the view" else "NOT inside the view")}", x + 8, y + 17)
        }
        g.dispose(); ImageIO.write(sheet, "png", File(root, "shots/cards/placed${System.getenv("SHEET")?.let { "-$it" } ?: ""}.png"))
    }

    /** How far round from the line between the eye and the mountain's middle the furthest corner of the card is, degrees, level. */
    private fun side(eye: P3, c: P3): Int {
        val a = atan2(eye.x - c.x, eye.z - c.z); val mid = atan2(FOOT.x - eye.x, FOOT.z - eye.z)
        return (0..1).maxOf { k -> val p = c + P3(cos(a), 0f, -sin(a)) * (if (k == 0) -w / 2 else w / 2); val d = atan2(p.x - eye.x, p.z - eye.z) - mid
            Math.toDegrees(abs(atan2(sin(d), cos(d))).toDouble()).roundToInt() }
    }
    /** What stands behind the card as this eye sees it: what the player loses sight of while it is up. */
    private fun hidden(e: End, eye: P3, c: P3): String {
        fun behind(p: P3): Boolean {
            val a = atan2(eye.x - c.x, eye.z - c.z); val nx = sin(a); val nz = cos(a)
            val toward = (p.x - eye.x) * nx + (p.z - eye.z) * nz; if (toward > -0.02f) return false
            val t = ((c.x - eye.x) * nx + (c.z - eye.z) * nz) / toward; if (t <= 0f || t >= 1f) return false
            val u = (eye.x + (p.x - eye.x) * t - c.x) * cos(a) - (eye.z + (p.z - eye.z) * t - c.z) * sin(a); val v = eye.y + (p.y - eye.y) * t - c.y
            return abs(u) < w / 2 && abs(v) < h / 2
        }
        val out = ArrayList<String>()
        val party = e.run.climbers.count { behind(it.at + P3(0f, 0.02f, 0f)) }; if (party > 0) out += "$party of the party"
        val ledges = e.level.ledges.filter { behind(it.at) }.map { it.key }; if (ledges.isNotEmpty()) out += "ledges ${ledges.joinToString()}"
        val ropes = e.run.ropes.count { r -> (0..40).any { behind(r.at(it / 40f)) } }; if (ropes > 0) out += "$ropes of ${e.run.ropes.size} ropes, in part"
        if (behind(e.level.camp.at + P3(0f, 0.035f, 0f))) out += "the tent"
        // The pole, and the cloth to either side of it as this eye sees it (view/PeakLive: 0.11 to a side, up to 0.135).
        val x = eye.x - e.top.x; val z = eye.z - e.top.z; val l = hypot(x, z); val right = P3(z / l, 0f, -x / l)
        if (listOf(-0.09f, 0f, 0.09f).any { behind(e.top + right * it + P3(0f, 0.11f, 0f)) }) out += "THE LAST FLAG"
        return if (out.isEmpty()) "rock or nothing" else out.joinToString("; ")
    }

    /** Whether all four corners of the card at [c] are in view while the player looks at [look]. */
    private fun inside(eye: P3, c: P3, look: P3): Boolean {
        val f = (look - eye).unit(); val r = f.cross(P3.UP).unit(); val up = r.cross(f); val a = atan2(eye.x - c.x, eye.z - c.z)
        return (0..3).all { k -> val p = c + P3(cos(a), 0f, -sin(a)) * (if (k < 2) -w / 2 else w / 2) + P3(0f, if (k % 2 == 0) -h / 2 else h / 2, 0f) - eye
            val z = p dot f; z > 0f && abs(p dot r) <= z * tan(Math.toRadians(ACROSS.toDouble())).toFloat() && abs(p dot up) <= z * tan(Math.toRadians(DOWN.toDouble())).toFloat() }
    }
    private companion object { const val ACROSS = 45f; const val DOWN = 40f }
}
