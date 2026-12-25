@file:JvmName("ReviewKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.play.*
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.ui.*
import com.jamesashley.expedition.ui.Cards
import com.jamesashley.expedition.view.*
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.math.Vector3
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/*
 * Sheets for reviewers who have never seen the game: twelve moments in order from the player's eye, in the made-up living room, with the game's own cards where the
 * game puts them. Only a number and the seconds stand over a picture. Drawn on the PC, no footage.
 *   ReviewKt log <levels> <seed>                       what a simulated new player does, with the seconds of the sheets
 *   ReviewKt <to> exp <n> <seed> <s,s,...> [careful]   an expedition (9: Free Climb): <to>.png, and each picture alone as <to>-01.jpg and so on
 *   ReviewKt <to> scout <n> <seed> <every> [careful]   many small ones, to choose from
 *   ReviewKt <to> cross <s,s,...>|every<n>             from the first mountain to the next, by hand; seconds since the card was pressed
 *   ReviewKt <to> opening <s,s,...>|every<n>           title, look round, open hand, rise
 * CARDDIR: a folder for the drawn cards.
 */
private val E0 = FOOT + P3(0f, .45f, .75f); private fun v(p: P3) = Vector3(p.x, p.y, p.z); private fun p(q: Vector3) = P3(q.x, q.y, q.z)
private const val DP = 0.0008f; private const val DT = 1 / 60f
/** A card in the room: turned to the eye about the upright only, as Host.facing does. */
private class Board(val im: BufferedImage, val at: P3, val scale: Float) { val w get() = im.width / 2 * DP * scale; val h get() = im.height / 2 * DP * scale }
private fun Raster.board(b: Board, eye: P3, corner: Float = 26f) {
    val a = atan2(eye.x - b.at.x, eye.z - b.at.z); val r = P3(cos(a), 0f, -sin(a)); val W = b.im.width; val H = b.im.height; val c = corner * 2
    fun q(x: Int, y: Int) = b.at + r * ((x / W.toFloat() - .5f) * b.w) + P3(0f, (.5f - y / H.toFloat()) * b.h, 0f)
    for (y in 0 until H) for (x in 0 until W) { val ox = maxOf(c - x, x - (W - 1 - c), 0f); val oy = maxOf(c - y, y - (H - 1 - c), 0f); if (ox * ox + oy * oy > c * c) continue; quad(q(x, y + 1), q(x + 1, y + 1), q(x + 1, y), q(x, y), b.im.getRGB(x, y) and 0xFFFFFF, true) }
}
private class Shots(val small: Boolean) { val r = if (small) Raster(480, 360) else Raster(1600, 1200); val room = LivingRoom(false); val got = ArrayList<Pair<Float, BufferedImage>>()
    fun take(t: Float, e: Eye, roots: List<Entity>, boards: List<Board>) { room.paint(r, e); for (q in roots) paintAll(q, r); for (b in boards) r.board(b, e.at, if (b.im.width == PanelSize.HINT_W * 2) 12f else 26f); val im = BufferedImage(r.w, r.h, 1); r.into(im, 0, 0); got += t to im }
    fun write(to: String, name: String) { val cols = if (small) 6 else 4; val w = if (small) 480 else 960; val h = w * 3 / 4; val bar = 34; val head = if (small) 0 else 52; val im = BufferedImage(w * cols, head + (got.size + cols - 1) / cols * (h + bar), 1); val g = im.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        if (!small) { g.font = java.awt.Font("Arial", 1, 30); g.drawString("$name   drawn on the PC, no footage", 12, 37) }; g.font = java.awt.Font("Arial", 1, 24)
        for ((i, q) in got.withIndex()) { val x = i % cols * w; val y = head + i / cols * (h + bar); g.drawImage(q.second, x, y + bar, w, h, null); g.drawString("${i + 1}     %.1f s".format(q.first), x + 12, y + 26)
            if (!small) { val one = BufferedImage(q.second.width, q.second.height + 44, 1); val o = one.createGraphics(); o.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON); o.drawImage(q.second, 0, 44, null); o.font = java.awt.Font("Arial", 1, 26); o.drawString("$name   ${i + 1}     %.1f s     drawn on the PC, no footage".format(q.first), 12, 32)
                val iw = javax.imageio.ImageIO.getImageWritersByFormatName("jpg").next(); val ip = iw.defaultWriteParam; ip.compressionMode = javax.imageio.ImageWriteParam.MODE_EXPLICIT; ip.compressionQuality = .9f; javax.imageio.ImageIO.createImageOutputStream(File("$to-%02d.jpg".format(i + 1)).also { it.delete() }).use { iw.output = it; iw.write(null, javax.imageio.IIOImage(one, null, null), ip) } } }
        javax.imageio.ImageIO.write(im, "png", File("$to.png")) }
}
private class Paws(root: Entity) { val m = com.jamesashley.expedition.kit.scene.Solids(1800, Vector3(0f, 1f, 0f), Vector3(3f, 3f, 3f), "glove").also { root.addChild(ModelEntity(it.mesh, com.jamesashley.expedition.kit.scene.flat())) }
    /** Whatever a hand does is drawn; a hand at rest is in the lap and not in the picture. */
    fun of(ctx: SceneContext, b: Bot?, still: Array<P3>) { for (p in ctx.poses) { p.tracked = false; p.indexTip = null }; m.begin(); m.pen.eye(ctx.eye); if (b != null) for (k in 0..1) { val q = b.palm[k]; val yaw = if (k == 1) -.35f else .35f
        // The view knows of the hand what it would know of a real one.
        val seen = q ?: if (b.closed[k] || b.at[k].to(still[k]) > .06f) b.at[k] else null; ctx.poses[k].tracked = seen != null; ctx.poses[k].indexTip = seen?.let { Vector3(it.x, it.y, it.z) }
        if (q != null) joints(ctx.jointPos, k, q, yaw, true) else if (b.closed[k]) joints(ctx.jointPos, k, b.at[k], yaw, false, .9f, b.at[k]) else if (b.at[k].to(still[k]) > .06f) joints(ctx.jointPos, k, b.at[k], yaw, false, .6f, b.at[k]) else continue; Mitts.hand(m.pen, ctx.jointPos, k) }; m.pen.reset(); m.send() }
    fun hand(ctx: SceneContext, q: P3?, shut: Boolean) { ctx.poses[1].tracked = q != null; ctx.poses[1].indexTip = q?.let { Vector3(it.x, it.y, it.z) }; m.begin(); m.pen.eye(ctx.eye); if (q != null) { joints(ctx.jointPos, 1, q, -.35f, false, if (shut) .9f else .6f, q); Mitts.hand(m.pen, ctx.jointPos, 1) }; m.pen.reset(); m.send() }
    fun palm(ctx: SceneContext, q: P3?) { m.begin(); m.pen.eye(ctx.eye); if (q != null) { joints(ctx.jointPos, 1, q, -.35f, true); Mitts.hand(m.pen, ctx.jointPos, 1) }; m.pen.reset(); m.send() }
}
private fun page(n: Int): Page = if (n < 9) Pages.all.first { it.level.id == n } else Free.page(7, 4)
/** What the player has learnt in the expeditions before [n]. */
private fun before(n: Int, seed: Int) = Learnt().also { k -> for (q in 1 until minOf(n, 9)) Stage(page(q), Massif(page(q).level)).meet(k, false, seed) {} }
private fun Stage.go(careful: Boolean, k: Learnt, seed: Int, each: (Bot) -> Unit) = if (careful) play(false, Skill.careful, seed, 300f, each) else meet(k, false, seed, 420f, each)

private fun expedition(n: Int, seed: Int, at: List<Float>, careful: Boolean, s: Shots) {
    val pg = page(n); val rock = Massif(pg.level); val st = Stage(pg, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eyeHeight = E0.y; ctx.eye = v(E0); val cards = Cards()
    val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; val glove = Paws(root)
    val top = st.level.ledges.first { it.key == st.level.legs.last().goal }.at; val crest = st.level.legs.lastOrNull { it.flag }?.let { l -> st.level.ledges.first { it.key == l.goal }.at } ?: top; val left = at.sorted().toMutableList(); var t = 0f; var mark: P3? = null; var bot: Bot? = null
    // The rules of play/Climb.kt and TheGame.kt for what stands beside the mountain.
    var quiet = 0f; var hint: Hint? = null; var hintAt = 0f; var hinted = false; var windTold = false; var windy = 0f; val late = LateLine(); var words: Board? = null; var card: Board? = null; var since = -1f; val tally = Tally()
    fun show(h: Hint) { hint = h; hintAt = t }
    fun rules(events: List<Event>) { for (e in events) tally.saw(e)
        val busy = events.any { it is Event.Tied || it is Event.TakenBack || it is Event.SteppedOnPalm } || run.result != null; val going = run.climbers.any { it.state != ClimberState.Wait && it.state != ClimberState.Tent }
        if (!windTold && n == 4 && run.gust.stage == GustStage.Warn) { windTold = true; windy = 7f; hinted = true; show(Hint.Gust) }
        if (windy > 0f) { windy -= DT; if (windy <= 0f || run.result != null) { windy = 0f; hinted = false; hint = null } } else {
            quiet = if (busy || going) 0f else quiet + DT; val i = st.level.ideas
            if (!hinted && quiet > 9f) { hinted = true; show(when { Idea.Night in i && run.level!!.sky == Sky.Night -> Hint.Lantern; Idea.Palm in i && n == 3 -> Hint.Palm; Idea.Wind in i && n == 4 -> Hint.Gust; Idea.Haul in i && n == 7 -> Hint.Haul; Idea.Ice in i && n == 6 -> Hint.Ice; Idea.Zip in i && n == 2 -> Hint.Zip; else -> Hint.Droop }) } else if (hinted && (busy || going)) { hinted = false; hint = null } }
        val cue = run.cue; val say = late.step(DT, n == 3 && run.result == null && cue != null && cue.flat && (run.palm?.aboard ?: 0) == 0, cue?.to)
        if (!say) words = null else if (words == null) { val q = cue!!.at; val back = P3(ctx.eye.x - q.x, 0f, ctx.eye.z - q.z).unit() * .06f; cards.titleAndSettings_fit(); words = Board(javax.imageio.ImageIO.read(File(cards.dir, "card-say-palm.png")), q + back + P3(0f, -.07f, 0f), .5f) }
        val res = run.result ?: return; since = if (since < 0f) 0f else since + DT
        if (since >= 5.6f && card == null) { val lv = run.level!!; val id = if (n == 9) 0 else n; val find = lv.find?.takeIf { f -> run.anchors.firstOrNull { it.key == f.ledge }?.let { it.planted || it.flag == 0 } == true }?.let { PeakView.FINDS[it.what] }
            val px = Darkroom.develop(Models.rigs, res.there.copyOf(), lv.sky, Models.of("pennant"), find?.let { com.jamesashley.expedition.figure.sdk.Models.read(ctx.context.assets, it) }, Looks.key(lv)); val ph = BufferedImage(Darkroom.W, Darkroom.H, 1); ph.setRGB(0, 0, Darkroom.W, Darkroom.H, px, 0, Darkroom.W); javax.imageio.ImageIO.write(ph, "png", File(cards.dir, "photo-$id.png"))
            val lost = if (!res.dusk) null else if (lv.sky == Sky.Storm) Lost.Storm else Lost.Dusk; val free = if (n == 9) FreeClimb(4, metres(top.y - FOOT.y), 41, 3) else null
            val rc = ResultCard(id, res.there.toList(), res.ropeLeft, res.seconds, lv.diary, lost, free).let { it.copy(line = tally.line(it)) }; cards.result("review-$n", rc)
            val w = PanelSize.RESULT_W * DP * PanelSize.RESULT_SCALE; val h = PanelSize.RESULT_H * DP * PanelSize.RESULT_SCALE; val e = p(ctx.eye)
            val spot = CardSpot.card(Sight(rock.mesh(Base.Top).pos, FOOT, 0f, e, lv.ledges.map { it.at }, CardSpot.strung(run, e)), w, h, CardSpot.beside(lv, top, e), CardSpot.guard(run.climbers.map { it.at }, top), 1f, FOOT.y)
            println("card at ${spot?.at}, \"${rc.line}\""); card = Board(javax.imageio.ImageIO.read(File(cards.dir, "card-review-$n.png")), spot?.at ?: P3(-.35f, ctx.eyeHeight - .15f, -.5f), PanelSize.RESULT_SCALE) } }
    fun look() { while (left.isNotEmpty() && t >= left[0]) { left.removeAt(0); val e = p(ctx.eye); val b = ArrayList<Board>(); hint?.let { h -> val f = ((t - hintAt) % 2.7f).let { if (it < .7f) 0 else if (it < 1.4f) 1 else 2 }; cards.hint(h, f); val a = atan2(-(FOOT.x - e.x), -(FOOT.z - e.z)) - .72f; b += Board(javax.imageio.ImageIO.read(File(cards.dir, "card-hint-$h-$f.png")), P3(e.x - sin(a) * .72f, FOOT.y + .42f, e.z - cos(a) * .72f), 1.25f) }
        words?.let { b += it }; card?.let { b += it }
        // The head turns a little toward what the player looks at, and halfway to the card.
        val base = st.scene.chair(e, 4 / 3f, mark, crest + P3(0f, .10f, 0f)); val c = card?.at; val eye = if (c == null && b.isNotEmpty() && hint != null) Eye(e, e + (base.z + (b[0].at - e).unit() * .35f).unit(), base.wide) else if (c == null) base else Eye(e, e + (((c - e).unit() + (top - e).unit()).unit() + base.z * (if (crest === top) 1f else .25f)).unit(), base.wide); println("%.1f s: %.0f degrees wide, leg ${run.leg + 1}, cue ${run.cue?.kind}, hint $hint, ropes ${run.ropes.size}, ${run.climbers.joinToString(" ") { "${it.state}" }}".format(t, eye.wide)); s.take(t, eye, listOf(root), b) } }
    while (!view.risen) { t += DT; Hold.reset(); view.draw(run, emptyList(), DT, 1f); look() }; println("risen at %.2f s".format(t))
    var still: Array<P3>? = null
    st.go(careful, before(n, seed), seed) { b -> bot = b; if (still == null) still = arrayOf(b.at[0], b.at[1]); t += b.dt; Hold.reset(); ctx.eye = v(b.eye); ctx.look = v(b.look); mark = b.mark; view.draw(run, b.fresh, b.dt, 1f); glove.of(ctx, b, still!!); rules(b.fresh); look() }
    println("ended at %.1f s, ${run.result?.count} there, stopped ${bot?.stopped}".format(t)); glove.of(ctx, null, still!!); mark = null; val rest = ArrayList<Event>(); val end = t
    while (left.isNotEmpty() && t < end + 12f) { t += DT; run.step(DT); rest.clear(); run.drain(rest); Hold.reset(); view.draw(run, rest, DT, 1f); rules(rest); look() }; view.dispose()
}

private fun opening(at: List<Float>, s: Shots) = runBlocking<Unit> {
    val left = at.sorted().toMutableList(); var t = 0f; val roots = ArrayList<Entity>(); val boards = ArrayList<Board>(); val cards = Cards(); cards.titleAndSettings_fit(); fun card(n: String) = javax.imageio.ImageIO.read(File(cards.dir, "card-$n.png"))
    val here = this
    fun ctxOf() = SceneContext(android.content.Context(), Entity()).also { it.eye = v(E0); it.eyeHeight = E0.y; it.scope = here }
    var look = P3(0f, -.30f, -1f).unit(); var aim = look; fun look() { while (left.isNotEmpty() && t >= left[0]) { left.removeAt(0); s.take(t, Eye(E0, E0 + look, 90f), roots, boards) } }
    fun turn() { look = (look + (aim - look) * .06f).unit() }
    // The title, until the button is pressed.
    val c0 = ctxOf(); roots += c0.root; val title = TitleView(c0, c0.root); title.build(); delay(1500); boards += Board(card("title"), P3(0f, E0.y - .12f, -.75f), 1f)
    while (t < 5f) { t += DT; Hold.reset(); turn(); title.draw(DT, (t / .45f).coerceAtMost(1f)); look() }; title.dispose(); roots.clear(); boards.clear()
    // The look round: play/Tour, Furniture and Flags as they are; how the head turns is made up.
    val f = Furniture(s.room.scan, emptyList(), E0); val flags = Flags(); flags.take(f); println("opening: ${flags.all.size} flags: ${flags.all.joinToString { it.piece.said(E0) }}"); val tour = Tour(); val l1 = Pages.all[0]; val c1 = ctxOf(); roots += c1.root; val lines = TourView(c1, c1.root); lines.build(); lines.show(Contours(s.room.scan, f.floor, E0)); val campRoot = Entity(); c1.root.addChild(campRoot); val camp = CampView(ctxOf().also { roots += it.root }, campRoot); camp.build(l1.level.sky, l1.level)
    val t1 = t; var said = -1
    while (!tour.done) { t += DT; Hold.reset(); val q = t - t1; val yaw = when { q < 2.2f -> 0f; q < 4.8f -> -.95f; q < 8.2f -> .95f; else -> 0f }; aim = P3(sin(yaw), -.34f, -cos(yaw)).unit(); turn(); tour.step(DT, E0, look, flags, false); tour.risen?.let { println("%.1f s: flag ${tour.found}, ${it.piece.said(E0)}".format(t)) }
        if (tour.found != said) { said = tour.found; boards.clear(); if (said < 2) boards += Board(card(if (said == 0) "say-look" else "say-one"), P3(0f, E0.y - .36f, -1.5f), 1.2f) else { cards.Sheet("say-now", PanelSize.SAY_W, PanelSize.SAY_START_H).run { text(Say.places(said), 16, 16, w - 32, 56, Type.SAY); button(Places.start, Say.START, main = true); save() }; boards += Board(card("say-now"), P3(0f, E0.y - .36f, -1.5f), 1.2f) } }
        if (said == 0 || said == 1) { cards.Sheet("say-now", PanelSize.SAY_W, PanelSize.SAY_START_H).run { text(if (said == 0) Say.LOOK else Say.places(1), 16, 16, w - 32, 56, Type.SAY); button(Places.start, Say.START, main = true); save() }; boards.clear(); boards += Board(card("say-now"), P3(0f, E0.y - .36f, -1.5f), 1.2f) }
        for ((i, g) in flags.all.withIndex()) lines.flag(i, g.at.x, g.at.y, g.at.z, if (g.up) g.age else -1f, .3f); lines.draw(DT, look, true, true); camp.scout(DT, look, tour.risen?.at, false, 1f); look() }
    println("%.1f s: over, ${tour.end}".format(t)); boards.clear(); aim = P3(0f, -.42f, -1f).unit()
    fun after() { Hold.reset(); turn(); for ((i, g) in flags.all.withIndex()) { g.up = true; g.age += DT; lines.flag(i, g.at.x, g.at.y, g.at.z, g.age, .3f) }; lines.draw(DT, look, false, true) }
    val t2 = t; while (t < t2 + Across.TOUR_CHEER) { t += DT; after(); camp.scout(DT, look, null, true, 1f); look() }
    // The tent waits over the guide hand; then a hand is held out, carries them and keeps still over the table. The hand's way is made up, play/CampPlacer is not in this.
    val wait = camp.raftAt!!; val t3 = t; println("%.1f s: the tent waits at $wait".format(t)); while (t < t3 + 4f) { t += DT; after(); aim = (wait - E0).unit(); camp.draw(wait, false, false, null, DT, 1f, showPalm = wait - P3(0f, .055f, 0f)); look() }
    val glove = Paws(c1.root); val rest = E0 + P3(.20f, -.45f, -.20f); val s0 = Stand(FOOT, 0f, Base.Top); val put = FOOT + l1.level.camp.at + P3(0f, .07f, 0f); val hand = wait - P3(0f, .03f, 0f); fun ease(k: Float) = k.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    var q = 0f; while (q < 1f) { t += DT; q += DT / .8f; after(); val h = rest + (hand - rest) * ease(q); glove.palm(c1, h); camp.draw(wait, false, false, null, DT, 1f, showPalm = if (q < .3f) wait - P3(0f, .055f, 0f) else null, near = h); look() }; println("%.1f s: on the hand".format(t))
    q = 0f; while (q < 2.6f) { t += DT; q += DT; after(); val at = wait + (put - wait) * ease((q - .5f) / 1.3f); aim = ((at - E0).unit() + (FOOT + P3(0f, .16f, 0f) - E0).unit()).unit(); val h = at - P3(0f, .03f, 0f); glove.palm(c1, h); camp.draw(at, true, false, if (q > .9f) s0 else null, DT, 1f, camp = l1.level.camp, palm = h, settling = ((q - 1.8f) / .8f).coerceIn(0f, 1f), ahead = P3(-.34f, 0f, -.94f), mark = FOOT + l1.level.camp.at); look() }
    println("%.1f s: put down".format(t)); val t4 = t; while (t < t4 + .9f) { t += DT; after(); val b = (t - t4) / .8f; glove.palm(c1, if (b < 1f) put - P3(0f, .03f, 0f) + (rest - put) * ease(b) else null); camp.draw(put, false, false, s0, DT, 1f, placed = s0, camp = l1.level.camp); look() }
    glove.palm(c1, null); val rock = Massif(l1.level); val st = Stage(l1, rock, Base.Top); val c2 = ctxOf(); roots += c2.root; val view = PeakView(c2, c2.root); view.build(st.run, rock, s0); view.finish(); roots.clear(); roots += c2.root; println("%.1f s: the mountain".format(t)); aim = (FOOT + P3(0f, .22f, 0f) - E0).unit()
    val ev = ArrayList<Event>(); while (left.isNotEmpty() && t < 60f) { t += DT; Hold.reset(); turn(); ev.clear(); if (view.risen) { st.run.step(DT); st.run.drain(ev) }; view.draw(st.run, ev, DT, 1f); look() }
}

/** The rules of play/Passage.kt, with its own [Ways], [Crossing], [Trail] and [PassageView]; when the player looks and reaches is made up. */
private fun cross(at: List<Float>, s: Shots) { var done = false
    try { playThrough(1, 7.4f) { stage, _, top, old, over -> if (over > 7f && !done) { done = true; val left = at.sorted().toMutableList(); val cards = Cards(); cards.titleAndSettings_fit(); val say = javax.imageio.ImageIO.read(File(cards.dir, "card-say-carry.png"))
        val ctx = SceneContext(android.content.Context(), top); ctx.eye = v(E0); ctx.eyeHeight = E0.y; PeakView::class.java.getDeclaredField("ctx").let { f -> f.isAccessible = true; (f.get(old) as SceneContext).eye = ctx.eye }
        val f = Furniture(s.room.scan, emptyList(), E0); val flags = Flags(); flags.take(f); val l2 = Pages.all[1]; val from = stage.run.anchors.filter { it.flag > 0 }.maxBy { it.at.y }.at + P3(0f, .12f, 0f); var look = (from - E0).unit(); var aim = look
        val way = Ways.pick(f, flags.all, from, FOOT, null, E0, P3(0f, -.3f, -1f), true, Camps.Asks(l2.level))!!; println("cross: ${way.flag.piece.said(E0)}; rope %.2f m; stands on ${way.stand.on}".format(way.length))
        val c = Crossing(way); val pv = PassageView(ctx, { old.cast.figures }, { old.crossed = true }); check(runBlocking { pv.build() }); pv.begin(l2.level); pv.leave(); val trail = Trail(); trail.begin(); val glove = Paws(top); val d = Doing(); d.head = true
        var t = 0f; var words: Board? = null; var sunk = false; var ups = -1f; var fade = 1f; var next: PeakView? = null; var run: Trek? = null; val roots = arrayListOf(top); val rest = E0 + P3(.20f, -.45f, -.20f); var hand = rest; var phase = c.phase; val ev = ArrayList<Event>(); var out = 0f; var gone = false
        val land = P3(way.land.x, (way.land.y + way.end.y) / 2, way.land.z); val end0 = P3(c.ex, c.ey, c.ez); val far = E0 + (land - E0).unit() * .55f; fun ease(k: Float) = k.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        // The next one is out of reach from the chair: the line of play/Climb.kt stands on its side until the player has come. When they get up and how they go is made up.
        var me = E0; var went = 0f; var stoodAt = -1f; var ask: Board? = null; var nextCtx: SceneContext? = null; val s1 = way.stand; val goal = P3(s1.foot.x + sin(s1.yaw) * .75f, f.floor + 1.6f, s1.foot.z + cos(s1.yaw) * .75f); val by = P3(maxOf(E0.x, goal.x) + .35f, goal.y, (E0.z + goal.z) / 2)
        println("cross: ${if (Ways.reaches(s1, E0)) "in reach" else "to walk over to"}, the eye goes to $goal")
        while (left.isNotEmpty() && t < 45f) { t += DT; Hold.reset()
            if (ups >= 0f && next!!.risen && !Ways.reaches(s1, me)) { if (stoodAt < 0f) { stoodAt = t; println("%.1f s: walk over".format(t)); cards.Sheet("say-walk", PanelSize.SAY_W, PanelSize.SAY_START_H).run { text(Say.WALK, 16, 16, w - 32, 56, Type.SAY); button(Places.start, Say.BRING, main = true); save() }
                val d = P3(s1.foot.x - E0.x, 0f, s1.foot.z - E0.z).unit(); ask = Board(javax.imageio.ImageIO.read(File(cards.dir, "card-say-walk.png")), P3(E0.x + d.x * 1.5f, E0.y - .36f, E0.z + d.z * 1.5f), 1.2f) } } else if (ask != null) { ask = null; println("%.1f s: there".format(t)) }
            if (stoodAt > 0f && t > stoodAt + 3f && went < 1f) { went = (went + DT / 3f).coerceAtMost(1f); val k = ease(went); val h = E0.y + (goal.y - E0.y) * ease(went * 3f); val a = E0 * ((1 - k) * (1 - k)) + by * (2 * k * (1 - k)) + goal * (k * k); me = P3(a.x, h, a.z); ctx.eye = v(me); nextCtx!!.eye = v(me) }
            aim = when { t < 1.6f -> end0; t < 4.2f -> land; t < 9.6f -> end0; c.phase <= Crossing.Phase.Back -> land; ups < 0f -> P3(land.x * .75f + end0.x * .25f, land.y * .6f + end0.y * .4f, land.z); went > .5f -> way.stand.foot + P3(0f, .20f, 0f); else -> way.land + P3(0f, .22f, 0f) }.let { (it - me).unit() }; look = (look + (aim - look) * .06f).unit(); ctx.look = v(look)
            // The hand comes for the rope when the words and the hand of light have been there for a second and a half, closes on its end, carries it toward the flag and opens.
            val shut = t > 9.6f && t < 11.6f; hand = when { t < 8.6f -> rest; t < 9.6f -> rest + (end0 - rest) * ease((t - 8.6f) / .9f); t < 11.6f -> end0 + (far - end0) * ease((t - 9.7f) / 1.2f); else -> far + (rest - far) * ease((t - 11.7f) / .9f) }
            d.seen[1] = true; d.closed[1] = shut; d.x[1] = hand.x; d.y[1] = hand.y; d.z[1] = hand.z; c.step(DT, E0, look, d); if (c.tied) println("%.1f s: tied by ${c.by}".format(t)); if (c.phase != phase) { phase = c.phase; println("%.1f s: $phase, hot ${c.hot}".format(t)) }
            if (c.across && !sunk) { sunk = true; println("%.1f s: all across".format(t)) }; if (c.done && ups < 0f) { val rock = Massif(l2.level); val st = way.stand; val nr = Entity(); roots += nr; run = Trek(l2.level.placed(st.foot, st.yaw), rock.placed(st, NoSurfaces), E0, Tuning(), 0); next = PeakView(SceneContext(android.content.Context(), nr).also { it.eye = ctx.eye; nextCtx = it }, nr); runBlocking { next!!.build(run!!, rock, st); next!!.finish() }; ups = 0f; println("%.1f s: the next one rises".format(t)) }
            if (sunk) { out += DT; fade = maxOf(0f, 1f - out / .45f) }; if (fade > 0f || out < .6f) old.draw(stage.run, ev, DT, fade); if (ups >= 0f) { ups += DT; ev.clear(); if (next!!.risen) { if (ask != null) run!!.pause(); run!!.step(DT); run!!.drain(ev) }; next!!.draw(run!!, ev, DT, 1f); ev.clear() }
            trail.step(DT, E0, look, P3(c.ex, c.ey, c.ez), land, c.phase < Crossing.Phase.Flies); pv.lead(trail); if (!gone) { pv.draw(DT, c, sunk, ups); if (ups > 1.2f) { gone = true; pv.hide() } }
            if (!c.help) words = null else if (words == null) { val q = P3(c.ex, c.ey, c.ez); words = Board(say, q + P3(E0.x - q.x, 0f, E0.z - q.z).unit() * .06f + P3(0f, -.07f, 0f), .5f) }
            glove.hand(ctx, if (hand.to(rest) > .06f) hand else null, shut)
            while (left.isNotEmpty() && t >= left[0]) { left.removeAt(0); s.take(t, Eye(me, me + look, 90f), roots, listOfNotNull(words, ask)) } }
        throw IllegalStateException("done") } } } catch (x: IllegalStateException) { if (x.message != "done") throw x }
}

fun main(a: Array<String>) {
    PeakLive.atOnce = true
    if (a[0] == "log") { val ids = a[1].split(',').map { it.toInt() }; for (seed in a[2].split(',').map { it.toInt() }) { for (id in ids) { val st = Stage(page(id), Massif(page(id).level)); st.go("careful" in a, before(id, seed), seed) {}; println("== $id, player $seed: ${st.run.result?.let { "%.0f s, ${it.count} there".format(it.seconds) } ?: "not done"}"); for ((t, l) in st.bot.said) if (!l.endsWith(" waves")) println("%6.1f  $l".format(t + Rise.LONG)) } }; return }
    val small = a[1] == "scout" || a.any { it.startsWith("every") }; val s = Shots(small); val careful = "careful" in a
    fun times() = if (a[2].startsWith("every")) a[2].drop(5).toFloat().let { d -> List((36 / d).toInt()) { it * d + .1f } } else a[2].split(',').map { it.toFloat() }
    if (a[1] == "opening") { opening(times(), s); s.write(a[0], "Opening") } else if (a[1] == "cross") { cross(times(), s); s.write(a[0], "Crossing") }
    else { val n = a[2].toInt(); expedition(n, a[3].toInt(), if (small) a[4].toFloat().let { d -> List(200) { it * d + .5f } } else a[4].split(',').map { it.toFloat() }, careful, s); s.write(a[0], if (n < 9) "$n" else "Free Climb") }
}
