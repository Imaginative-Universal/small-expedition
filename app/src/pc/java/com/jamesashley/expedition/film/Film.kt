package com.jamesashley.expedition.film

import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Tones
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val W = 1280; private const val H = 720; private const val CW = 400; private const val CH = 300; private const val FPS = 15
private val FOOT = P3(0f, 1.05f, -0.75f)

internal class Cord(val p: List<P3>, val slope: FloatArray, val held: Boolean, val wasted: Float, val loose: Boolean, val zip: Boolean)
internal class Mast(val at: P3, val out: P3, val planted: Boolean)
internal class Said(val t: Float, val s: String)
/** Everything one picture needs. */
internal class Shot(val n: Int, val t: Float, val eye: Eye, val close: Eye, val mark: P3, val hands: List<P3>, val closed: List<Boolean>, val poses: List<Pose>, val ropes: List<Cord>, val pull: Cord?, val tie: Tie?, val target: P3?, val masts: List<Mast>,
                    val pegs: List<P3>, val coilOn: P3, val meter: Float, val coil: Float, val leg: Int, val gust: GustStage, val side: Int, val cueAt: P3?, val said: Int, val quiet: Float, val walking: Boolean)

/** What the machine can judge by itself; the rest is for eyes. */
internal class Judge(private val m: Massif) {
    val found = LinkedHashMap<String, Pair<Float, Float>>()
    private val since = HashMap<String, Float>()
    /** Keeps the worst of each kind with the time it was worst. Bigger is worse. */
    fun say(what: String, t: Float, bad: Float) { val was = found[what]; if (was == null || bad > was.second) found[what] = t to bad }
    fun depth(p: P3) = m.depth(p - FOOT)
    private fun lasting(key: String, t: Float, now: Boolean): Boolean { if (!now) { since.remove(key); return false }; return t - since.getOrPut(key) { t } > 0.4f }

    fun look(run: Run, t: Float) {
        for (r in run.ropes) {
            val n = 40; var bad = 0f; for (i in 1 until n) { val p = r.at(i / n.toFloat()); if (p.to(r.a.at) < 0.05f || p.to(r.b.at) < 0.05f) continue; bad = max(bad, -depth(p)) }
            if (bad > 0.002f) say("rope ${name(r.a)}-${name(r.b)} runs through rock, mm deep", t, bad * 1000)
        }
        val still = run.climbers.filter { it.rope < 0 && it.state == ClimberState.Wait }
        for (c in still) { val pin = run.anchors.firstOrNull { it.kind == AnchorKind.Peg && it.at.to(c.at) < 0.13f && it.at.to(c.at) < run.anchors.filter { o -> o.kind != AnchorKind.Peg }.minOf { o -> o.at.to(c.at) } }
            if (pin != null) { val x = c.at - pin.at; val beside = max(abs(x.x) - 0.035f, abs(x.z) - 0.025f); if (lasting("p${c.id}", t, beside > 0.004f)) say("climbers stand beside a peg's 7 x 5 cm ledge, mm out", t, beside * 1000); continue }
            val d = depth(c.at); val who = WHO[c.id]
            if (lasting("up${c.id}", t, d > 0.006f)) say("$who stands in the air, mm", t, d * 1000); if (lasting("in${c.id}", t, d < -0.006f)) say("$who stands in the rock, mm deep", t, -d * 1000) }
        for (i in still.indices) for (j in i + 1 until still.size) { val d = still[i].at.to(still[j].at); val k = "${WHO[still[i].id]} and ${WHO[still[j].id]}"; if (lasting(k, t, d < 0.011f)) say("$k stand in each other, mm of 14 missing", t, (0.014f - d) * 1000) }
        for (c in run.climbers) if (c.rope >= 0 && c.state == ClimberState.Walk) { val d = depth(c.at + P3(0f, 0.016f, 0f)); if (lasting("w${c.id}", t, d < 0f)) say("climbers walk through rock, mm deep at the belly", t, -d * 1000) }
    }
    /** Ledges the player cannot see from the eye, at the start of a leg. */
    fun hidden(level: Level, leg: Int, eye: P3): List<String> = (level.legs[leg].way).filter { k ->
        val l = level.ledge(k); (-1..1).all { s -> val p = l.at + P3(0.035f * s, 0.012f, 0f); val d = p - eye; val hit = m.along(eye - FOOT, d.unit(), d.len()); hit != null && hit.at.to(eye - FOOT) < d.len() - 0.025f }
    }
    companion object { val WHO = arrayOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob"); fun name(a: Anchor) = a.key.ifEmpty { a.kind.name.lowercase() } }
}

internal class Scene(private val m: Massif, private val level: Level, private val tu: Tuning) {
    private val skies = level.legs.runningFold(level.sky) { s, l -> l.sky ?: s }.drop(1)
    private val rock: Map<Sky, IntArray> = (skies + level.sky).distinct().associateWith { sky ->
        IntArray(m.mesh.count) { f -> val q = m.mesh.paint[f].toInt(); val b = m.mesh.band[f].toInt(); val o = (m.mesh.shade[f * 3] + m.mesh.shade[f * 3 + 1] + m.mesh.shade[f * 3 + 2]) / 3; val k = 0.65f + 0.35f * o
            Ink.pack(Ink.of(q, 0) * Tones.of(sky, q, b, 0) * k, Ink.of(q, 1) * Tones.of(sky, q, b, 1) * k, Ink.of(q, 2) * Tones.of(sky, q, b, 2) * k) }
    }
    private val white = floatArrayOf(1f, 1f, 1f)
    private val wall = Ink.pack(0.40f, 0.375f, 0.33f)

    private fun Raster.slab(a: P3, b: P3, rgb: IntArray) {
        fun p(x: Int, y: Int, z: Int) = P3(if (x == 0) a.x else b.x, if (y == 0) a.y else b.y, if (z == 0) a.z else b.z)
        quad(p(0, 1, 0), p(0, 1, 1), p(1, 1, 1), p(1, 1, 0), rgb[0], true); quad(p(0, 0, 1), p(1, 0, 1), p(1, 1, 1), p(0, 1, 1), rgb[1], true); quad(p(0, 0, 0), p(0, 0, 1), p(0, 1, 1), p(0, 1, 0), rgb[2], true); quad(p(1, 0, 0), p(1, 0, 1), p(1, 1, 1), p(1, 1, 0), rgb[2], true)
    }
    private fun Raster.room() {
        val floor = Ink.pack(0.20f, 0.165f, 0.125f); val y = FOOT.y - 0.74f
        for (i in -6..5) for (j in 0..5) quad(P3(i * .5f, y, -3f + j * .5f), P3(i * .5f, y, -2.5f + j * .5f), P3(i * .5f + .5f, y, -2.5f + j * .5f), P3(i * .5f + .5f, y, -3f + j * .5f), floor, true)
        quad(P3(-3f, y, -3f), P3(3f, y, -3f), P3(3f, y + .1f, -3f), P3(-3f, y + .1f, -3f), Ink.pack(.5f, .48f, .44f), true)
        slab(FOOT + P3(-.75f, -.04f, -.42f), FOOT + P3(.75f, 0f, .42f), intArrayOf(Ink.pack(.30f, .215f, .145f), Ink.pack(.20f, .14f, .09f), Ink.pack(.15f, .10f, .07f)))
        for (x in intArrayOf(-1, 1)) slab(FOOT + P3(x * .68f - .03f, -.74f, .30f), FOOT + P3(x * .68f + .03f, -.04f, .36f), IntArray(3) { Ink.pack(.14f, .10f, .07f) })
    }
    private fun Raster.tube(a: P3, b: P3, r: Float, rgb: Int) {
        val d = (b - a).unit(); if (d.len() < .5f) return; val u = d.cross(if (abs(d.y) < .9f) P3.UP else P3(1f, 0f, 0f)).unit() * r; val v = d.cross(u); val o = arrayOf(u, v, u * -1f, v * -1f)
        for (i in 0..3) { val p = o[i]; val q = o[(i + 1) % 4]; val l = 0.82f + 0.18f * ((p + q).unit().y); quad(a + p, a + q, b + q, b + p, dim(rgb, l), true) }
    }
    private fun dim(c: Int, k: Float) = ((c shr 16 and 255) * k).toInt() shl 16 or (((c shr 8 and 255) * k).toInt() shl 8) or ((c and 255) * k).toInt()
    private fun Raster.ball(p: P3, r: Float, rgb: Int) { for (i in 0 until 8) for (j in 0 until 4) { fun q(i: Int, j: Int): P3 { val a = 2 * PI.toFloat() * i / 8; val b = PI.toFloat() * j / 4; return p + P3(cos(a) * sin(b), cos(b), sin(a) * sin(b)) * r }; quad(q(i, j), q(i + 1, j), q(i + 1, j + 1), q(i, j + 1), dim(rgb, 0.72f + 0.28f * cos(PI.toFloat() * (j + .5f) / 4)), true) } }
    private fun Raster.ring(p: P3, r: Float, wide: Float, rgb: Int) { val x = P3(1f, 0f, 0f); val y = P3(0f, 0.55f, -0.83f); for (i in 0 until 24) { fun q(i: Int, r: Float): P3 { val a = 2 * PI.toFloat() * i / 24; return p + x * (cos(a) * r) + y * (sin(a) * r) }; quad(q(i, r), q(i + 1, r), q(i + 1, r + wide), q(i, r + wide), rgb, true) } }
    private val strand = Ink.pack(Ink.ROPE); private val dark = Ink.pack(Ink.ROPE, .35f); private val red = Ink.pack(Ink.RED); private val snow = Ink.pack(Ink.SNOW); private val yellow = Ink.pack(Ink.YELLOW)
    private fun Raster.cord(c: Cord, t: Float) {
        val r = .002f * (if (c.held) 1.5f else 1f) * (1f + if (c.wasted > 0f) .6f * abs(sin(t * 4.7f)) else 0f)
        for (i in 1 until c.p.size) { val steep = abs(c.slope[i]) > tu.climbLimit && !c.zip; tube(c.p[i - 1], c.p[i], r, if (steep) (if (i / 2 % 2 == 0) red else snow) else if (i % 2 == 0) strand else dark) }
        for (e in listOf(c.p.first(), c.p.last())) ball(e, .004f, if (c.wasted > 0f) yellow else strand)
    }

    fun draw(r: Raster, eye: Eye, s: Shot, hands: Boolean) {
        val sky = skies.getOrElse(s.leg) { level.sky }; val light = tint(sky); r.start(eye, wall); r.room()
        val q = m.mesh.pos; val c = rock.getValue(sky)
        for (f in c.indices) { val o = f * 9; r.tri(q[o] + FOOT.x, q[o + 1] + FOOT.y, q[o + 2] + FOOT.z, q[o + 3] + FOOT.x, q[o + 4] + FOOT.y, q[o + 5] + FOOT.z, q[o + 6] + FOOT.x, q[o + 7] + FOOT.y, q[o + 8] + FOOT.z, c[f]) }
        r.model(Model.of("tent_open"), Mat.at(level.camp.at + P3(-.02f, 0f, -.045f), .5f), light)
        for (l in level.ledges) if (l.ground != Ground.Snow) r.model(Model.of("tie_ring"), Mat.at(l.at), white)
        for (p in s.pegs) { r.slab(p + P3(-.035f, -.006f, -.025f), p + P3(.035f, 0f, .025f), intArrayOf(Ink.pack(Ink.SNOW, .95f), Ink.pack(Ink.SNOW, .7f), Ink.pack(Ink.SNOW, .55f))); r.model(Model.of("peg"), Mat.at(p), white) }
        for (f in s.masts) { val at = Mat.at(f.at + P3(.034f, 0f, -.018f)); val flag = Model.of("pennant")
            r.model(flag, at, white) { it == "pole" }; if (f.planted) r.model(flag, at, white) { it != "pole" } else r.model(flag, at * Mat.at(P3(0f, -.034f, 0f)) * Mat.about(P3(0.001f, .0765f, 0f), Mat.turn(0f, 0f, -1.35f)), white) { it != "pole" } }
        val loops = ceil(6 * s.meter / s.coil.coerceAtLeast(.01f)).toInt(); r.model(Model.of("rope_coil"), Mat.at(s.coilOn + P3(-.046f, 0f, .012f), .8f), white) { it.startsWith("loop") && it.drop(4).toInt() <= loops || it == "tag" && loops <= 2 }
        for (k in s.ropes) r.cord(k, s.t); s.pull?.let { r.cord(it, s.t); r.ball(it.p.last(), .006f, if (s.tie == Tie.Recoil) snow else yellow) }
        s.target?.let { r.ring(it + P3(0f, .004f, 0f), .038f, .006f, yellow); r.ring(it + P3(0f, .003f, 0f), .044f, .003f, Ink.pack(Ink.INK)) }
        s.cueAt?.let { r.ring(it + P3(0f, .012f, .01f), .018f + .006f * sin(s.t * 6), .003f, snow) }
        for (p in s.poses) if (p.state != ClimberState.Tent) Puppets.draw(r, p, s.t, light)
        if (s.gust != GustStage.None) for (i in 0 until 26) { val k = (s.t * (if (s.gust == GustStage.Blow) 1.6f else .5f) + i * .37f) % 1.4f - .7f; val p = FOOT + P3(k * -s.side, .08f + (i * .618f % 1f) * .62f, .22f + .1f * (i % 3)); r.tube(p, p + P3(if (s.gust == GustStage.Blow) .06f else .02f, 0f, 0f), .0012f, snow) }
        if (hands) for (h in 0..1) mitt(r, s.hands[h], s.closed[h], h == 1, eye.at)
    }
    /** A plain hand: thumb and forefinger meet at the point that pinches, the rest lies behind it, toward the player. */
    private fun mitt(r: Raster, p: P3, shut: Boolean, right: Boolean, eye: P3) {
        val skin = Ink.pack(.62f, .40f, .29f); val s = if (right) 1f else -1f; val open = if (shut) 0f else .022f
        val palm = p + P3(s * .035f, -.045f, .085f); val wrist = palm + P3(s * .03f, -.045f, .06f); val elbow = wrist + P3(s * .06f, -.12f, .12f)
        r.tube(p + P3(0f, open, 0f), p + P3(s * .012f, .012f + open, .032f), .007f, skin); r.tube(p + P3(s * .012f, .012f + open, .032f), palm + P3(-s * .01f, .03f, -.03f), .008f, skin)
        r.tube(p + P3(-s * open * .4f, -open * .5f, .002f), palm + P3(-s * .025f, 0f, -.02f), .009f, skin); r.tube(palm, wrist, .026f, skin)
        for (i in 0..2) r.tube(palm + P3(s * (.005f + i * .014f), .022f - i * .008f, -.03f), palm + P3(s * (.0f + i * .013f), -.004f - i * .008f, -.055f), .008f, skin)
        r.ball(palm, .032f, skin); if (wrist.z < eye.z - .12f) r.tube(wrist, elbow, .028f, Ink.pack(.10f, .16f, .24f))
    }
}

internal object Film {
    private fun P3.f1() = "%.2f %.2f %.2f".format(x, y, z)

    @JvmStatic fun main(args: Array<String>) {
        if (args.firstOrNull() == "ways") { ways(); return }
        if (args.firstOrNull() == "trial") { trial(args.drop(1).mapNotNull { it.toIntOrNull() }.ifEmpty { Pages.all.map { it.level.id } }); return }
        val born = System.nanoTime(); val id = args.getOrNull(0)?.toIntOrNull() ?: 1; val gaze = "gaze" in args; val skill = Skill.values().firstOrNull { it.name in args } ?: Skill.careful; val seed = args.drop(1).firstNotNullOfOrNull { it.toIntOrNull() } ?: 1
        val page = Pages.all.firstOrNull { it.level.id == id } ?: error("no level $id"); val level = page.level.placed(FOOT, 0f); val tu = Tuning()
        val massif = Massif(page.level); val room = massif.placed(Stand(FOOT, 0f, Base.Top), NoSurfaces); val run = Trek(level, room, FOOT + P3(0f, .45f, .75f), tu, 0); val judge = Judge(massif); val scene = Scene(massif, level, tu)
        val name = "$id" + (if (gaze) "-gaze" else "") + (if (skill != Skill.careful) "-$skill" else "") + if (seed != 1) "-s$seed" else ""
        val dir = File("shots/film/$name"); val frames = File(dir, "frames"); if ("dry" !in args) frames.mkdirs(); if ("dry" !in args) frames.listFiles()!!.filter { it.name.matches(Regex("\\d{5}\\.jpg")) }.forEach { it.delete() }

        // Play and write down.
        val shots = ArrayList<Shot>(); val notes = ArrayList<Said>(); var clock = 0; var close = FOOT + P3(0f, .4f, .4f); var on = level.camp.at; var leg = -1; val veiled = ArrayList<String>()
        fun cord(l: Line, held: Boolean, wasted: Float, loose: Boolean, zip: Boolean): Cord { val n = max(6, (l.length / .006f).toInt()).coerceAtMost(220); return Cord(List(n + 1) { l.at(it / n.toFloat()) }, FloatArray(n + 1) { l.slope(it / n.toFloat()) }, held, wasted, loose, zip) }
        val bot = Bot(run, run, run::step, FOOT, gaze, skill, seed, page.red) { b ->
            if (clock++ % (60 / FPS) == 0) {
                if (run.leg != leg && run.phase == Phase.Climb) { leg = run.leg; for (k in judge.hidden(level, leg, b.eye)) veiled += "leg ${leg + 1}: the player cannot see ledge $k from the chair" }
                judge.look(run, run.time); val f = run.climbers.firstOrNull { it.front && it.state != ClimberState.Tent } ?: run.climbers.firstOrNull { it.state != ClimberState.Tent }
                val want = (f?.at ?: level.camp.at) + P3(0f, .017f, 0f); on += (want - on) * .16f; val from = on + (b.eye - on).unit() * .17f + P3(0f, .02f, 0f); close += (from - close) * .16f
                val head = FOOT + P3(0f, .29f, 0f); val face = head + (b.mark - head) * .3f
                shots += Shot(shots.size, run.time, Eye(b.eye, face, 90f), Eye(close, on, 42f), b.mark, b.at.toList(), b.closed.toList(),
                    run.climbers.map { Pose(it.id, it.state, it.clock, it.at, it.facing, it.slope, it.walked, it.rope >= 0, it.grip, it.cheer, it.wave, it.gazing, it.pointing, it.front) },
                    run.ropes.map { cord(it, it.held, it.wasted, it.loose, it.zip) }, run.pull?.let { cord(it, false, 0f, false, false) }, run.pull?.tie, run.pull?.target?.at, run.anchors.filter { it.flag > 0 }.map { Mast(it.at, it.normal, it.planted) }, run.anchors.filter { it.kind == AnchorKind.Peg }.map { it.at },
                    run.coilOn.at, run.meter, run.coil, run.leg, run.gust.stage, run.gust.side, run.cue?.at, b.said.size, run.time - (b.said.lastOrNull { !it.second.endsWith(" waves") }?.first ?: 0f), run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent })
            }
        }
        bot.play(170f); for ((t, s) in bot.said) notes += Said(t, s)
        val played = (System.nanoTime() - born) / 1e9; val stops = notes.lastOrNull { it.s.startsWith("STOPPED") }

        // The still stretches: nothing seen to happen, and nothing for the hands to do.
        fun gaps(at: List<Float>, end: Float) = (listOf(0f) + at + end).zipWithNext().filter { it.second - it.first > 10f }
        val end = run.result?.seconds ?: run.time; val dull = gaps(notes.filter { !it.s.endsWith(" waves") }.map { it.t }.filter { it < end }, end); val free = gaps(shots.filter { it.closed.any { c -> c } }.map { it.t }.filter { it < end }, end)
        val report = ArrayList<String>()
        report += "Level $id ${page.level.name}, ${if (gaze) "look and pinch" else "by hand"}, $skill player, seed $seed: " + (stops?.s ?: run.result?.let { "done in %.0f s, flag ${it.flag}, ${it.count} there".format(it.seconds) } ?: "not done")
        for ((a, b) in dull) { val w = shots.filter { it.t in a..b }; val k = w.count { it.walking } * 100 / w.size.coerceAtLeast(1); report += "DEAD TIME: no event from %.0f to %.0f s (%.0f s); somebody walked or worked in %d%% of it".format(a, b, b - a, k) }
        for ((a, b) in free) report += "IDLE HANDS: no pinch from %.0f to %.0f s (%.0f s)".format(a, b, b - a)
        report += veiled.map { "HIDDEN: $it" }; for ((w, v) in judge.found) report += "LOOK: $w: %.0f, at %.0f s".format(v.second, v.first)
        if (judge.found.isEmpty()) report += "Ropes clear of rock; climbers on their ledges and apart."

        if ("dry" in args) { report.forEach(::println); notes.filter { !it.s.endsWith(" waves") }.forEach { println("%6.1f  ${it.s}".format(it.t)) }; return }

        // Draw on all but a few processors.
        val crew = Runtime.getRuntime().availableProcessors().minus(10).coerceIn(2, 6); val pool = Executors.newFixedThreadPool(crew); val big = ThreadLocal.withInitial { Raster(W, H) }; val small = ThreadLocal.withInitial { Raster(CW, CH) }
        val cells = java.util.concurrent.ConcurrentHashMap<Int, BufferedImage>(); var broke: Throwable? = null
        for (s in shots) pool.execute {
            try {
                val im = BufferedImage(W, H, BufferedImage.TYPE_INT_RGB); val r = big.get(); scene.draw(r, s.eye, s, true); r.into(im, 0, 0); val eye = r.spot(s.mark)
                val q = small.get(); scene.draw(q, s.close, s, false); q.into(im, W - CW - 12, 12)
                val g = im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.color = Color(21, 47, 74); g.drawRect(W - CW - 13, 11, CW + 1, CH + 1)
                if (eye != null) { g.color = Color(255, 255, 255, 150); g.drawOval(eye[0].toInt() - 7, eye[1].toInt() - 7, 14, 14) }
                g.font = Font("Arial", Font.BOLD, 17); g.color = Color(21, 47, 74); g.drawString("%.1f s   leg ${s.leg + 1}   rope %.2f of %.2f m".format(s.t, s.meter, s.coil), 14, 26); g.font = Font("Arial", Font.PLAIN, 16)
                for ((i, n) in notes.take(s.said).takeLast(4).withIndex()) if (s.t - n.t < 9f) g.drawString("%.0f  ${n.s}".format(n.t), 14, 50 + 20 * i)
                g.dispose(); ImageIO.write(im, "jpg", File(frames, "%05d.jpg".format(s.n)))
                if (s.n % (3 * FPS) == 0) { val c = BufferedImage(480, 270, BufferedImage.TYPE_INT_RGB); val d = c.createGraphics(); d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC); d.drawImage(im, 0, 0, 480, 270, null); d.dispose(); cells[s.n / (3 * FPS)] = c }
            } catch (e: Throwable) { broke = e }
        }
        pool.shutdown(); pool.awaitTermination(20, TimeUnit.MINUTES); broke?.let { throw it }
        sheet(File(dir, "sheet.png"), shots, notes, cells, report); File(dir, "notes.txt").writeText(report.joinToString("\n") + "\n\n" + notes.joinToString("\n") { "%6.1f  ${it.s}".format(it.t) } + "\n")
        report.forEach(::println); println("FILM ${dir.path.replace('\\', '/')}: ${shots.size} pictures; mountain and play %.1f s, drawn after %.1f s with $crew threads".format(played, (System.nanoTime() - born) / 1e9))
    }

    /** Every kind of player on the levels [ids], without pictures: who gets to the end, how fast, and what went wrong on the way. */
    private fun trial(ids: List<Int>) {
        val pool = Executors.newFixedThreadPool(4)
        val all = ids.flatMap { id -> val page = Pages.all.first { it.level.id == id }; val m = pool.submit(java.util.concurrent.Callable { Massif(page.level) })
            listOf(false, true).flatMap { gaze -> Skill.values().flatMap { sk -> (if (sk == Skill.careful) 1..1 else 1..3).map { seed -> Triple(gaze, sk, seed) } } }.map { (gaze, sk, seed) -> pool.submit(java.util.concurrent.Callable {
                try {
                    val level = page.level.placed(FOOT, 0f); val run = Trek(level, m.get().placed(Stand(FOOT, 0f, Base.Top), NoSurfaces), FOOT + P3(0f, .45f, .75f), Tuning(), 0)
                    val b = Bot(run, run, run::step, FOOT, gaze, sk, seed, page.red) {}; b.play(170f); fun n(s: String) = b.said.count { s in it.second }
                    val at = b.said.filter { !it.second.endsWith(" waves") }.map { it.first }; val still = at.zipWithNext { x, y -> y - x }.maxOrNull() ?: 0f
                    "$id %-5s %-8s $seed  %-62s back %d, wrong %d, steep %d, longest without an event %.0f s".format(if (gaze) "gaze" else "hands", sk, b.stopped?.let { "STOPPED: $it" } ?: "done in %.0f s, flag ${run.result!!.flag}, ${run.result!!.count} there".format(run.result!!.seconds), n("sprang back"), n("wrong rope"), n("TOO STEEP"), still)
                } catch (e: Throwable) { "$id gaze $gaze $sk $seed BROKE: $e at ${e.stackTrace.firstOrNull()}" } }) } }
        for (t in all) println(t.get()); pool.shutdown()
    }

    /** Every hop of every page against the rock as it is now: does the game let a rope hang there, and can it be walked. */
    private fun ways() {
        val tu = Tuning(); val pool = Executors.newFixedThreadPool(4)
        val texts = Pages.all.map { page -> pool.submit(java.util.concurrent.Callable {
            val v = page.level; val m = Massif(v); val room = m.placed(Stand(P3.ZERO, 0f, Base.Top), NoSurfaces); val out = StringBuilder("${v.id} ${v.name}\n"); var from = v.camp.key
            for ((i, leg) in v.legs.withIndex()) { var a = from; var sum = 0f
                for (b in leg.way) { val p = v.ledge(a); val q = v.ledge(b); val deep = deepest(room, p.at, q.at, tu); val len = Hang.length(p.at, q.at, tu); val palm = (a to b) in page.palms || (b to a) in page.palms; val zip = (a to b) in page.zips
                    val snow = p.ground == Ground.Snow || q.ground == Ground.Snow; if (!palm && !snow) sum = if (Idea.Ice in v.ideas) max(sum, len) else sum + len
                    val c = Curve(tu); c.set(p.at, q.at); val low = (1 until 60).map { c.at(it / 60f) }.filter { it.to(p.at) >= tu.rockEnds && it.to(q.at) >= tu.rockEnds }.maxByOrNull { -room.depth(it) }
                    val where = low?.let { val x = it.to(p.at); val y = it.to(q.at); if (x < y) "%.0f cm from $a".format(x * 100) else "%.0f cm from $b".format(y * 100) } ?: ""
                    val no = !palm && !snow && deep > tu.rockDip; val steep = !palm && !zip && !snow && !Hang.climbable(p.at, q.at, tu)
                    out.append("   leg ${i + 1} %-18s %.2f m, %3.0f mm in rock, %-20s%s\n".format("$a-$b", len, deep * 1000, where, (if (palm) ", by palm" else "") + (if (zip) ", zip" else "") + (if (snow) ", snow" else "") + (if (no) "   BLOCKED: no rope is possible" else "") + (if (steep) "   TOO STEEP" else ""))); a = b }
                out.append("   leg ${i + 1} needs %.2f of %.2f m%s\n".format(sum, leg.coil, if (sum > leg.coil) "   TOO SHORT" else "")); from = leg.goal }
            out.toString() }) }
        for (t in texts) print(t.get()); pool.shutdown()
    }

    private fun wrap(g: Graphics2D, s: String, wide: Int): List<String> { val out = ArrayList<String>(); var l = ""; for (w in s.split(" ")) { if (l.isNotEmpty() && g.fontMetrics.stringWidth("$l $w") > wide) { out += l; l = w } else l = if (l.isEmpty()) w else "$l $w" }; out += l; return out }
    private fun sheet(to: File, shots: List<Shot>, notes: List<Said>, cells: Map<Int, BufferedImage>, report: List<String>) {
        val cols = 4; val n = cells.size; val ch = 270 + 104; val top = 34 + 21 * report.size; val rows = (n + cols - 1) / cols
        val im = BufferedImage(cols * 488 + 8, top + rows * ch, BufferedImage.TYPE_INT_RGB); val g = im.createGraphics(); g.color = Color(240, 226, 191); g.fillRect(0, 0, im.width, im.height); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        val ink = Color(21, 47, 74); val red = Color(200, 30, 20)
        for ((i, r) in report.withIndex()) { g.font = Font("Arial", if (i == 0) Font.BOLD else Font.PLAIN, 17); g.color = if (r.substringBefore(':').let { it == it.uppercase() }) red else ink; g.drawString(r, 10, 24 + 21 * i) }
        for (c in 0 until n) {
            val s = shots[c * 3 * FPS]; val x = 8 + (c % cols) * 488; val y = top + (c / cols) * ch; g.drawImage(cells[c], x, y, null); g.color = ink; g.font = Font("Arial", Font.BOLD, 15); g.drawString("%.0f s".format(s.t), x, y + 287)
            g.fillRect(x + 60, y + 277, 160, 10); g.color = Color(255, 122, 0); g.fillRect(x + 61, y + 278, (158 * (s.meter / s.coil.coerceAtLeast(.01f)).coerceIn(0f, 1f)).toInt(), 8); g.color = ink; g.font = Font("Arial", Font.PLAIN, 14); g.drawString("%.2f of %.2f m".format(s.meter, s.coil), x + 228, y + 287)
            val before = if (c == 0) 0 else shots[(c - 1) * 3 * FPS].said; val lines = notes.subList(before, s.said).flatMap { wrap(g, "%.0f  ${it.s}".format(it.t), 470) }
            for ((i, l) in lines.take(4).withIndex()) g.drawString(if (i == 3 && lines.size > 4) "... and ${lines.size - 3} more lines" else l, x, y + 305 + 17 * i)
            if (s.quiet > 10f) { g.color = red; g.font = Font("Arial", Font.BOLD, 14); g.drawString("nothing for %.0f s".format(s.quiet), x + 345, y + 287) }
        }
        g.dispose(); ImageIO.write(im, "png", to)
    }
}
