package com.jamesashley.expedition.film

import com.jamesashley.expedition.sim.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** The eight most telling moments of one climb, 1600 wide and without a word on them, for somebody who has not seen the game. */
internal object Strip {
    private class Moment(val what: String, val shot: Shot, val eye: Eye, val hands: Boolean)

    /** What the rules do not do yet, with made-up values: the ice cracking and fallen, the basket on its rope, both hands, the lantern's light. To check the drawing only. */
    fun props() {
        fun stage(id: Int) = Stage(com.jamesashley.expedition.levels.Pages.all.first { it.level.id == id }, com.jamesashley.expedition.terrain.Massif(com.jamesashley.expedition.levels.Pages.all.first { it.level.id == id }.level))
        val cells = ArrayList<Pair<Scene, Moment>>()
        for (id in listOf(6, 8)) {
            val st = stage(id); var s: Shot? = null; var e: Eye? = null; st.play(false, Skill.careful, 1, 6f) { b -> st.live(b); if (s == null && st.run.time > 5.5f) { s = st.shot(b); e = st.scene.chair(b.eye, 796f / 448) } }
            val shot = s!!; val ice = st.level.ledges.filter { it.ground == Ground.Ice }; val l = (ice + st.level.ledges.drop(1)).first(); val night = st.level.legs.indices.firstOrNull { st.scene.sky(it) == Sky.Night } ?: 0
            fun near(p: P3, far: Float = .30f) = Eye(p + P3(.05f, far * .45f, far), p, 44f)
            for (k in listOf(.5f, 1f)) cells += st.scene to Moment("level $id: ice at ${l.key} with crack $k", shot.copy(shelves = shot.shelves.map { if (it.key == l.key) Shelf(it.at, k, it.key) else it }), near(l.at), false)
            val c = st.level.camp.at + P3(.10f, 0f, .06f); val b = Basket(up = .5f, at = c + P3(0f, .10f, 0f), pulley = c + P3(0f, .34f, 0f), handle = c + P3(.010f, .14f, .02f), notch = 0f, held = false); cells += st.scene to Moment("level $id: basket", shot.copy(basket = b), near(b.at + P3(0f, .06f, 0f), .40f), false)
            cells += st.scene to Moment("level $id: lantern on ${l.key}, chair", shot.copy(leg = night, pool = l.at), e!!, false)
        }
        draw(cells, "props")
    }

    private fun draw(pick: List<Pair<Scene, Moment>>, name: String): File {
        val w = 796; val h = 448; val im = BufferedImage(1600, (pick.size + 1) / 2 * (h + 8) - 8, BufferedImage.TYPE_INT_RGB); val g = im.createGraphics(); g.color = java.awt.Color(240, 226, 191); g.fillRect(0, 0, im.width, im.height); g.dispose()
        val r = Raster(w, h); for ((i, p) in pick.withIndex()) { p.first.draw(r, p.second.eye, p.second.shot, p.second.hands); r.into(im, (i % 2) * (w + 8), i / 2 * (h + 8)) }
        val dir = File("shots/film/judge"); dir.mkdirs(); return File(dir, "$name.png").also { ImageIO.write(im, "png", it); println("strip: ${it.path.replace('\\', '/')}") }
    }

    fun make(st: Stage, gaze: Boolean, skill: Skill, seed: Int, name: String) {
        val run = st.run; val level = st.level; val best = LinkedHashMap<String, Pair<Float, Moment>>(); var planted = -9f; var hung: P3? = null; val goal = level.ledge(level.legs.last().goal).at
        st.play(gaze, skill, seed) { b ->
            st.live(b); for (e in b.fresh) if (e is Event.FlagPlanted) { planted = run.time; hung = e.at }
            // From the chair with the field of a headset's middle, or close to what goes on.
            fun chair(also: P3? = null) = st.scene.chair(b.eye, 796f / 448, null, also)
            fun close(p: P3, far: Float = .24f, wide: Float = 44f): Eye { val c = p + P3(0f, .016f, 0f); return Eye(c + ((b.eye - c).unit() + P3(0f, -.10f, 0f)).unit() * far, c, wide) }
            fun offer(what: String, good: Float, hands: Boolean = false, eye: () -> Eye) { if (good > (best[what]?.first ?: 0f)) best[what] = good to Moment(what, st.shot(b).copy(cue = null), eye(), hands) }
            val out = run.climbers.filter { it.state != ClimberState.Tent }; val walkers = out.filter { it.rope >= 0 && it.state == ClimberState.Walk }; fun mid(l: List<Climber>) = l.fold(P3.ZERO) { s, c -> s + c.at } * (1f / l.size)
            if (run.phase == Phase.Camp || run.time < 4.5f) { offer("the mountain and its camp", if (run.time > 3.4f) run.time else 0f) { chair() }; offer("the party at the camp", if (run.time > 3.9f) 1f else 0f) { close(level.camp.at, .26f) } }
            run.pull?.let { p -> val d = p.end.to(p.from.at) / (p.target?.let { it.at.to(p.from.at) } ?: 1f); offer("a rope in the hand", if (p.target != null) d - run.leg * .3f else 0f, true) { chair() } }
            if (walkers.size >= 2) offer("on the rope", walkers.size - kotlin.math.abs(walkers.map { it.ropeT }.average().toFloat() - .5f)) { close(mid(walkers), .24f) }
            val palm = run.palm; val fly = out.firstOrNull { it.state == ClimberState.Fly }; val hang = out.firstOrNull { it.rope >= 0 && (it.state == ClimberState.Dangle || it.state == ClimberState.Held) }; val caught = out.firstOrNull { it.rope < 0 && it.state == ClimberState.Held }; val zips = out.filter { it.state == ClimberState.Zip }; val froze = out.filter { it.state == ClimberState.Freeze }; val ice = run.anchors.filter { it.crack > .1f && it.crack < 1f }.maxByOrNull { it.crack }; val basket = run.basket
            fun idea(what: String, good: Float, p: P3) { offer(what, good, true) { chair(p) }; val flat = run.palm?.let { !it.wooden } == true; offer("$what, close", good, flat) { if (flat) Eye(p + P3(if (p.x < FOOT.x - .12f) .20f else -.20f, .13f, .17f), p + P3(0f, .008f, 0f), 44f) else close(p, .30f) } }
            if (palm != null && palm.aboard > 0) idea("on the palm", palm.aboard + run.anchors.minOf { it.at.to(palm.at) } * 5, palm.at); if (fly != null) idea("the last one flies", fly.clock.coerceAtMost(1.6f), fly.at); if (caught != null) idea("the last one, caught in the air", 1f, caught.at); if (hang != null) idea("one hangs", 1f + hang.clock.coerceAtMost(1f), hang.at)
            if (zips.isNotEmpty()) idea("down the zip line", zips.size.toFloat() + if (zips.any { it.ropeT in .3f..(.7f) }) .5f else 0f, mid(zips)); if (ice != null) idea("the ice cracks", ice.crack, ice.at); if (basket != null && basket.up > .02f && basket.up < .98f) idea("the basket goes up", 1f - kotlin.math.abs(basket.up - .55f), basket.at)
            if (froze.isNotEmpty()) idea("they stop in the dark", froze.size.toFloat(), mid(froze)); if (st.scene.sky(run.leg) == Sky.Night && walkers.isNotEmpty()) idea("by lantern light", walkers.size.toFloat(), mid(walkers)); if (run.gust.stage == GustStage.Blow && walkers.isNotEmpty()) idea("the wind blows", walkers.size.toFloat(), mid(walkers))
            if (run.time - planted in .5f..(.9f) && run.result == null) offer("a flag goes up", run.time - planted) { close(hung!!, .28f) }
            offer("the widest moment", if (run.phase == Phase.Climb) run.ropes.size + walkers.size * .5f else 0f) { chair() }
            if (run.result != null) { val since = run.time - run.result!!.seconds; if (since < 2f) offer("the top", 1f + since) { close(goal, .30f) }; offer("the end, from the chair", 1f + since) { chair() } }
        }
        // The level's own ideas first, then what every climb has.
        val always = listOf("the mountain and its camp", "a rope in the hand", "on the rope", "a flag goes up", "the widest moment", "the top"); val more = listOf("the party at the camp", "the end, from the chair")
        val key = listOf("on the palm", "the ice cracks", "the basket goes up", "by lantern light", "they stop in the dark", "one hangs", "the wind blows", "the last one, caught in the air", "the last one flies", "down the zip line"); val main = mapOf(Idea.Palm to key[0], Idea.Ice to key[1], Idea.Haul to key[2], Idea.Night to key[3], Idea.Wind to key[5], Idea.Zip to key.last()); val first = level.ideas.firstOrNull()?.let { main[it] }
        val ideas = (listOfNotNull(first) + key).distinct().filter { it in best }.let { l -> if (l.isEmpty()) emptyList() else if (l.size == 1) listOf(l[0], "${l[0]}, close") else listOf(l[0], "${l[1]}, close") }
        val pick = (always + ideas + more + listOf(first?.let { "$it, close" } ?: "")).filter { it in best }.distinct().take(8).map { best.getValue(it).second }.sortedBy { it.shot.t }
        val dir = draw(pick.map { st.scene to it }, name).parentFile
        val text = (listOf("Level ${level.id} ${level.name}: " + (st.bot.stopped?.let { "STOPPED: $it" } ?: "done in %.0f s".format(run.result!!.seconds)) + ". From left to right, row by row:") + pick.map { "%5.1f s  ${it.what}".format(it.shot.t) }).joinToString("\n"); File(dir, "$name.txt").writeText(text + "\n"); println(text)
    }
}
