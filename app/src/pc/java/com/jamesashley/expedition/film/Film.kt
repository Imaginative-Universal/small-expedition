package com.jamesashley.expedition.film

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.math.ceil
import kotlin.math.max

private const val W = 1280; private const val H = 720; private const val CW = 400; private const val CH = 300; private const val FPS = 15; private const val CELL = 3 * FPS

internal class Said(val t: Float, val s: String)

/** One level put up on the table, and a bot that plays it. */
internal class Stage(val page: Page, private val massif: Massif, private val on: Base = Base.Top) {
    val level = page.level.placed(FOOT, 0f); private val tu = Tuning()
    val run = Trek(level, massif.placed(Stand(FOOT, 0f, on), NoSurfaces), FOOT + P3(0f, .45f, .75f), tu, 0, Stand(FOOT, 0f, on))
    val judge = Judge(massif); val scene by lazy { Scene(massif, level, tu, on) }
    lateinit var bot: Bot; private set
    /** [Bot.strayLeg]. */
    var stray = -1
    fun play(gaze: Boolean, skill: Skill, seed: Int, most: Float = 300f, each: (Bot) -> Unit) { bot = Bot(run, run, run::step, FOOT, gaze, skill, seed, page, each); bot.strayLeg = stray; bot.play(most); if (run.result != null) aloft = judge.aloft(run) }
    /** Somebody who has never seen the game plays; [knows] is what they have understood so far. */
    fun meet(knows: Learnt, gaze: Boolean, seed: Int, most: Float = 420f, each: (Bot) -> Unit) { bot = Newcomer(run, run, run::step, FOOT, gaze, seed, page, each, knows) { judge.sees(it, bot.eye) }; bot.play(most) }
    /** Who has no ledge under the boots when a finished climb is over. */
    var aloft: List<String> = emptyList(); private set

    // ---- the pictures ----

    private val cast by lazy { Cast(Models.rigs) }
    private var near = FOOT + P3(0f, .4f, .4f); private var at = level.camp.at; private var pool: P3? = null
    /** The figures move at every step; the close camera follows whoever is in front. */
    fun live(b: Bot) {
        cast.step(run, b.dt, b.eye.x, b.eye.y, b.eye.z)
        val f = run.climbers.firstOrNull { it.front && it.state != ClimberState.Tent } ?: run.climbers.firstOrNull { it.state != ClimberState.Tent }
        val want = (f?.at ?: level.camp.at) + P3(0f, .017f, 0f); at += (want - at) * .045f; near += (at + (b.eye - at).unit() * .17f + P3(0f, .02f, 0f) - near) * .045f
        if (scene.sky(run.leg) == Sky.Night) { val e = run.lantern?.eye ?: b.eye; val l = run.lantern?.look ?: b.look; massif.along(e - FOOT, l, 2f)?.let { pool = it.at + FOOT } } else pool = null
    }
    private fun cord(l: Line, held: Boolean, wasted: Float, zip: Boolean): Cord { val n = max(6, (l.length / .006f).toInt()).coerceAtMost(220); return Cord(List(n + 1) { l.at(it / n.toFloat()) }, FloatArray(n + 1) { l.slope(it / n.toFloat()) }, held, wasted, zip) }
    fun shot(b: Bot): Shot {
        val c = run.cue; val find = level.find?.let { f -> run.anchors.firstOrNull { it.key == f.ledge && it.planted } }
        return Shot(run.time, scene.chair(b.eye, W.toFloat() / H, b.mark), Eye(near, at, 42f), b.mark, b.at.toList(), b.closed.toList(), b.palm.map { it != null }, scene.flesh(cast, scene.sky(run.leg), pool),
            run.ropes.map { cord(it, it.held, it.wasted, it.zip) }, run.pull?.let { cord(it, false, 0f, it.zip) }, run.pull?.tie, run.pull?.target?.at, run.anchors.filter { it.flag > 0 }.map { Mast(it.at, level.ledges.firstOrNull { l -> l.key == it.key }?.out ?: it.normal, it.planted) },
            run.anchors.filter { it.kind == AnchorKind.Peg }.map { it.at }, run.anchors.mapNotNull { a -> level.ledges.firstOrNull { it.key == a.key }?.takeIf { it.ground != Ground.Snow }?.let { Shelf(a.at, a.crack, a.key) } }, run.coilOn, run.meter, run.coil, run.leg, run.gust.stage, run.gust.side,
            // A hand that shows where to pull moves between its two places.
            c?.let { q -> q.to?.let { q.at + (it - q.at) * ((run.time * .5f) % 1f) } ?: q.at }, run.palm, run.basket, pool, find?.at)
    }
}

internal object Film {
    @JvmStatic fun main(args: Array<String>) {
        when (args.firstOrNull()) { "ways" -> { ways(); return }; "trial" -> { trial(args.drop(1).mapNotNull { it.toIntOrNull() }.ifEmpty { Pages.all.map { it.level.id } }, Skill.values().filter { it.name in args }.ifEmpty { Skill.values().toList() }); return }; "night" -> { Table.write(); return }; "first" -> { FirstTimer.main(args.drop(1)); return }; "props" -> { Strip.props(); return } }
        val words = args.toList(); val numbers = words.mapNotNull { it.toIntOrNull() }; val id = numbers.getOrNull(0) ?: 1; val seed = numbers.getOrNull(1) ?: 1; val gaze = "gaze" in words; val skill = Skill.values().firstOrNull { it.name in words } ?: Skill.careful
        val stray = words.firstOrNull { it.matches(Regex("stray\\d")) }?.last()?.digitToInt()?.minus(1) ?: -1
        val page = Pages.all.firstOrNull { it.level.id == id } ?: error("no level $id"); val on = if ("cloud" in words) Base.Cloud else Base.Top
        val name = "$id" + (if (gaze) "-gaze" else "") + (if (skill != Skill.careful) "-$skill" else "") + (if (on == Base.Cloud) "-cloud" else "") + (if (seed != 1) "-s$seed" else "") + if (stray >= 0) "-stray${stray + 1}" else ""
        if ("clip" in words) { Clip.make(page, on, gaze, skill, seed, name); return }
        if ("judge" in words) {
            // On both of the places it will stand on, unless one is named.
            val rock = Massif(page.level); val plain = name.replace("-cloud", "")
            for (b in if ("cloud" in words) listOf(Base.Cloud) else if ("table" in words) listOf(Base.Top) else listOf(Base.Top, Base.Cloud)) Strip.make(Stage(page, rock, b), gaze, skill, seed, plain + if (b == Base.Cloud) "-cloud" else "")
        } else film(Stage(page, Massif(page.level), on).also { it.stray = stray }, gaze, skill, seed, name, "dry" in words)
    }

    private fun film(st: Stage, gaze: Boolean, skill: Skill, seed: Int, name: String, dry: Boolean) {
        val born = System.nanoTime(); val run = st.run; val level = st.level; val dir = File("shots/film/$name"); val frames = File(dir, "frames")
        if (!dry) { frames.mkdirs(); frames.listFiles()!!.filter { it.name.matches(Regex("\\d{5}\\.jpg")) }.forEach { it.delete() } }
        // Pictures are drawn while the climb goes on, on all but a few processors; a few wait at most.
        val crew = 2; val pool = Executors.newFixedThreadPool(crew); val room = Semaphore(crew * 3); val big = ThreadLocal.withInitial { Raster(W, H) }; val small = ThreadLocal.withInitial { Raster(CW, CH) }
        val cells = ConcurrentHashMap<Int, Cell>(); var broke: Throwable? = null; var n = 0; var clock = 0; var leg = -1; val veiled = ArrayList<String>(); val walk = ArrayList<Pair<Float, Boolean>>()
        st.play(gaze, skill, seed) { b ->
            if (!dry) st.live(b)
            if (clock++ % (60 / FPS) == 0) {
                if (run.leg != leg && run.phase == Phase.Climb) { leg = run.leg; for (k in st.judge.hidden(level, leg, b.eye)) veiled += "leg ${leg + 1}: the player cannot see ledge $k from the chair" }
                st.judge.look(run); walk += run.time to run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent }
                if (!dry) {
                    broke?.let { throw it }; val s = st.shot(b); val i = n++; val said = b.said.size; val quiet = run.time - (b.said.lastOrNull { !it.second.endsWith(" waves") }?.first ?: 0f); val last = b.said.takeLast(4); room.acquire()
                    pool.execute { try { val im = picture(st.scene, s, big.get(), small.get(), last); ImageIO.write(im, "jpg", File(frames, "%05d.jpg".format(i))); if (i % CELL == 0) cells[i / CELL] = Cell(small(im, 480, 270), s.t, s.meter, s.coil, said, quiet) } catch (e: Throwable) { broke = e } finally { room.release() } }
                }
            }
        }
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.MINUTES); broke?.let { throw it }
        val notes = st.bot.said.map { Said(it.first, it.second) }; val end = run.result?.seconds ?: run.time
        val dull = (listOf(0f) + notes.filter { !it.s.endsWith(" waves") && it.t < end }.map { it.t } + end).zipWithNext().filter { it.second - it.first > 10f }
        val report = ArrayList<String>()
        report += "Level ${level.id} ${level.name}, ${if (gaze) "look and pinch" else "by hand"}, $skill player, seed $seed: " + (st.bot.stopped?.let { "STOPPED: $it" } ?: run.result!!.let { "done in %.0f s, flag ${it.flag}, ${it.count} there".format(it.seconds) })
        for ((a, b) in dull) { val w = walk.filter { it.first in a..b }; report += "DEAD TIME: no event from %.0f to %.0f s (%.0f s); somebody walked or worked in %d%% of it".format(a, b, b - a, w.count { it.second } * 100 / w.size.coerceAtLeast(1)) }
        if (st.bot.idle > 8f) report += "IDLE HANDS: nothing to do from %.0f s on for %.0f s".format(st.bot.idleAt, st.bot.idle)
        report += st.bot.greedy.map { "HINT: ${it.key} needs %.2f m, %.2f m left".format(it.value.first, it.value.second) }
        report += st.aloft.map { "NOT ON A LEDGE: 4 s after the end $it" }
        report += veiled.map { "HIDDEN: $it" }; for ((k, v) in st.bot.refused) report += "REFUSED: $k, $v times"; for ((w, v) in st.judge.found) report += "LOOK: $w: %.0f, at %.0f s".format(v.second, v.first)
        if (st.judge.found.isEmpty()) report += "Ropes clear of rock; climbers on their ledges and apart."
        report.forEach(::println); if (dry) { notes.filter { !it.s.endsWith(" waves") }.forEach { println("%6.1f  ".format(it.t) + it.s) }; return }
        sheet(File(dir, "sheet.png"), notes, cells, report); File(dir, "notes.txt").writeText(report.joinToString("\n") + "\n\n" + notes.joinToString("\n") { "%6.1f  ".format(it.t) + it.s } + "\n")
        println("FILM ${dir.path.replace('\\', '/')}: $n pictures, played and drawn in %.1f s with $crew threads".format((System.nanoTime() - born) / 1e9))
    }

    private class Cell(val im: BufferedImage, val t: Float, val meter: Float, val coil: Float, val said: Int, val quiet: Float)
    private fun small(im: BufferedImage, w: Int, h: Int): BufferedImage { val c = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); val d = c.createGraphics(); d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC); d.drawImage(im, 0, 0, w, h, null); d.dispose(); return c }
    private val ink = Color(21, 47, 74)

    private fun picture(scene: Scene, s: Shot, r: Raster, q: Raster, last: List<Pair<Float, String>>): BufferedImage {
        val im = BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); scene.draw(r, s.eye, s, true); r.into(im, 0, 0); val eye = r.spot(s.mark); scene.draw(q, s.close, s, false); q.into(im, W - CW - 12, 12)
        val g = im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.color = ink; g.drawRect(W - CW - 13, 11, CW + 1, CH + 1)
        if (eye != null) { g.color = Color(255, 255, 255, 150); g.drawOval(eye[0].toInt() - 7, eye[1].toInt() - 7, 14, 14) }
        g.font = Font("Arial", Font.BOLD, 17); g.color = ink; g.drawString("%.1f s   leg ${s.leg + 1}   rope %.2f of %.2f m".format(s.t, s.meter, s.coil), 14, 26); g.font = Font("Arial", Font.PLAIN, 16)
        for ((i, n) in last.withIndex()) if (s.t - n.first < 9f) g.drawString("%.0f  ${n.second}".format(n.first), 14, 50 + 20 * i)
        g.dispose(); return im
    }

    private fun wrap(g: Graphics2D, s: String, wide: Int): List<String> { val out = ArrayList<String>(); var l = ""; for (w in s.split(" ")) { if (l.isNotEmpty() && g.fontMetrics.stringWidth("$l $w") > wide) { out += l; l = w } else l = if (l.isEmpty()) w else "$l $w" }; out += l; return out }
    private fun sheet(to: File, notes: List<Said>, cells: Map<Int, Cell>, report: List<String>) {
        val cols = 4; val n = cells.size; val ch = 270 + 104; val top = 34 + 21 * report.size; val rows = (n + cols - 1) / cols
        val im = BufferedImage(cols * 488 + 8, top + rows * ch, BufferedImage.TYPE_INT_RGB); val g = im.createGraphics(); g.color = Color(240, 226, 191); g.fillRect(0, 0, im.width, im.height); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        val red = Color(200, 30, 20)
        for ((i, r) in report.withIndex()) { g.font = Font("Arial", if (i == 0) Font.BOLD else Font.PLAIN, 17); g.color = if (r.substringBefore(':').let { it == it.uppercase() }) red else ink; g.drawString(r, 10, 24 + 21 * i) }
        for (c in 0 until n) {
            val s = cells.getValue(c); val x = 8 + (c % cols) * 488; val y = top + (c / cols) * ch; g.drawImage(s.im, x, y, null); g.color = ink; g.font = Font("Arial", Font.BOLD, 15); g.drawString("%.0f s".format(s.t), x, y + 287)
            g.fillRect(x + 60, y + 277, 160, 10); g.color = Color(255, 122, 0); g.fillRect(x + 61, y + 278, (158 * (s.meter / s.coil.coerceAtLeast(.01f)).coerceIn(0f, 1f)).toInt(), 8); g.color = ink; g.font = Font("Arial", Font.PLAIN, 14); g.drawString("%.2f of %.2f m".format(s.meter, s.coil), x + 228, y + 287)
            val before = if (c == 0) 0 else cells.getValue(c - 1).said; val lines = notes.subList(before, s.said).flatMap { wrap(g, "%.0f  ${it.s}".format(it.t), 470) }
            for ((i, l) in lines.take(4).withIndex()) g.drawString(if (i == 3 && lines.size > 4) "... and ${lines.size - 3} more lines" else l, x, y + 305 + 17 * i)
            if (s.quiet > 10f) { g.color = red; g.font = Font("Arial", Font.BOLD, 14); g.drawString("nothing for %.0f s".format(s.quiet), x + 345, y + 287) }
        }
        g.dispose(); ImageIO.write(im, "png", to)
    }

    // ---- without pictures ----

    /** Every kind of player on the levels [ids]: who gets to the end, how fast, and what went wrong on the way. */
    private fun trial(ids: List<Int>, who: List<Skill>) {
        for (c in Table.climbs(ids, who)) println("${c.level} %-5s %-8s ${c.seed}  %-62s back %d, wrong %d, steep %d, idle hands %.0f s, rope in rock %.0f mm, at a ledge %.0f mm%s".format(if (c.gaze) "gaze" else "hands", c.skill, c.stopped?.let { "STOPPED: $it" } ?: "done in %.0f s, flag ${c.flag}, ${c.there} there".format(c.seconds), c.back, c.wrong, c.steep, c.idle, c.open, c.atLedge, if (c.refused.isEmpty()) "" else ", refused ${c.refused}"))
    }

    /** Every hop of every page against the rock as it is now: does the game let a rope hang there, and can it be walked. */
    private fun ways() {
        val tu = Tuning(); val pool = Executors.newFixedThreadPool(2)
        val texts = Pages.all.map { page -> pool.submit(Callable {
            val v = page.level; val m = Massif(v); val room = m.placed(Stand(P3.ZERO, 0f, Base.Top), NoSurfaces); val out = StringBuilder("${v.id} ${v.name}\n"); var from = v.camp.key
            for ((i, leg) in v.legs.withIndex()) { var a = from; var sum = 0f
                for (b in leg.way) { val p = v.ledge(a); val q = v.ledge(b); val deep = deepest(room, p.at, q.at, tu); val len = Hang.length(p.at, q.at, tu); val palm = (a to b) in page.palms || (b to a) in page.palms; val zip = (a to b) in page.zips
                    val snow = p.ground == Ground.Snow || q.ground == Ground.Snow; if (!palm && !snow) sum = if (Idea.Ice in v.ideas) max(sum, len) else sum + len
                    val no = !palm && !snow && deep > tu.rockDip; val steep = !palm && !zip && !snow && !Hang.climbable(p.at, q.at, tu)
                    out.append("   leg ${i + 1} %-18s %.2f m, %3.0f mm in rock%s\n".format("$a-$b", len, deep * 1000, (if (palm) ", by palm" else "") + (if (zip) ", zip" else "") + (if (snow) ", snow" else "") + (if (no) "   BLOCKED: no rope is possible" else "") + (if (steep) "   TOO STEEP" else ""))); a = b }
                out.append("   leg ${i + 1} needs %.2f of %.2f m%s\n".format(sum, leg.coil, if (sum > leg.coil) "   TOO SHORT" else "")); from = leg.goal }
            out.toString() }) }
        for (t in texts) print(t.get()); pool.shutdown()
    }
}
