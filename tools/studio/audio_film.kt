package com.jamesashley.expedition.audio

import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.film.Models
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.Target
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The sound to a film of the emulator, which records none: made on the PC from the run's log with the app's own sounds, band and mix (tools/studio/soundtrack.sh).
 *   A build that writes `mix:` lines (audio/Wire.kt) told everything it played: the same is played again at the same moments.
 *   An older one told its events, the first time each sound was heard, and how often each was in a climb. Then the app's [Director] is given a run put together
 *   from that ([Ghost]). The events are at their own times; who walks where is a guess, and so are the steps and the creaks between the events. Nothing is heard
 *   before the log says it was heard first, nor more often than the log counted.
 */
private const val DT = 1f / 60
private const val FRAME = RATE / 60

private class Said(val t: Float, val s: String)

/** args: the game's log, seconds from its first line's clock to the film's first picture as "HH:MM:SS.mmm", the film's seconds, the wav to write. */
internal fun film(args: List<String>) {
    val (file, start, length, to) = args; val t0 = clock(start); val seconds = length.toFloat()
    val lines = File(file).readLines().mapNotNull { l -> val i = l.indexOf("SmallExpedition: "); if (i < 0 || l.length < 18) null else Said(clock(l.substring(6, 18)) - t0, l.substring(i + 17).trimEnd()) }
    val desk = Desk(); val deck = Deck(); val out = Strip(File(to))
    // The music and all else apart, for tools/studio/audio_ear.py.
    val own = if (System.getProperty("strips") == null) emptyList() else listOf("music", "sounds").map { Strip(File(to.removeSuffix(".wav") + "-$it.wav")) }
    val exact = lines.any { it.s.startsWith("mix: ") }
    val from = min(0f, lines.firstOrNull()?.t ?: 0f)
    val teller: (Float) -> Unit = if (exact) exact(lines, desk, deck) else Ghost(lines, desk, deck)::frame
    var music = false; var held = false; var i = 0; var t = from
    while (t < seconds) {
        while (i < lines.size && lines[i].t <= t) { when (lines[i].s) { "music: plays" -> music = true; "music: stands still" -> music = false; "sounds: stand still" -> { held = true; desk.hold() }; "sounds: go on" -> { held = false; desk.go() } }; i++ }
        teller(t)
        val f = FloatArray(FRAME * 2); deck.mix(f, music); if (t >= 0f) own.firstOrNull()?.add(f); val s = FloatArray(FRAME * 2); desk.mix(s, Array(3) { FloatArray(FRAME * 2) }); if (t >= 0f) own.getOrNull(1)?.add(s); for (k in f.indices) f[k] += s[k]; if (t >= 0f) out.add(f); t += DT
    }
    own.forEach { it.close() }; out.close(); println((if (exact) "exact: every sound at the moment, the place and the loudness the game gave it" else "put together from events, first hearings and counts") + "; %d sounds, at most ${desk.most} at once, peak %.1f dBFS, %.1f s".format(desk.plays.size, 20 * Math.log10(out.top.toDouble().coerceAtLeast(1e-6)), seconds))
}

private fun clock(s: String): Float { val p = s.split(':'); return ((p[0].toInt() * 3600 + p[1].toInt() * 60) + p[2].toDouble()).toFloat().let { it } }

/** Plays the `mix:` lines again. */
private fun exact(lines: List<Said>, desk: Desk, deck: Deck): (Float) -> Unit {
    val by = SOUNDS.associateBy { it.label } + (Taste.label to (Taste as Sound)); val ids = HashMap<String, Int>(); val mix = mended(lines); var i = 0; val lost = LinkedHashMap<String, Int>()
    return { t -> while (i < mix.size && mix[i].t <= t) { val w = mix[i++].s.split(' '); when (w[1]) {
        "+" -> { val s = by[w[3]]; if (s == null) { lost.merge(w[3], 1, Int::plus); println("no longer there: ${w[3]}") } else ids[w[2]] = desk.play(s, w[4].toFloat(), w[5].toFloat(), w[6].toFloat(), 0, w[7] == "1", w[8].toInt()) }
        "=" -> ids[w[2]]?.let { desk.volume(it, w[3].toFloat(), w[4].toFloat()); desk.rate(it, w[5].toFloat()) }
        "-" -> ids.remove(w[2])?.let { desk.stop(it) }
        "record" -> deck.record(Record.valueOf(w[2]), w[3].toFloat())
        "cue" -> deck.cue(w[2].toFloat(), w[3].toFloat(), w.getOrNull(4)?.let { Handover.valueOf(it) } ?: Handover.Wait)
        "strike" -> deck.strike(Piece.values().firstOrNull { it.name == w[2] }, w[3].toFloat())
        "feed" -> deck.feed(FloatArray(Part.values().size) { w.getOrNull(it + 3)?.toFloat() ?: 0f }, w[2].toFloat())
    } } }
}

/** The `mix:` lines. The first builds that wrote them (24 December 2026, before 19:15) forgot what goes round after 24 other sounds and never told its end: it ends where the same begins
 *  again, where the climb ends, and, but for the beds of air, a second after it was last told of. */
private fun mended(lines: List<Said>): List<Said> {
    val out = ArrayList<Said>(); val open = LinkedHashMap<String, Pair<String, Float>>(); val ends = lines.filter { it.s.startsWith("mix: - ") }.map { it.s.substring(7) }.toSet(); var n = 0
    fun end(id: String, t: Float) { open.remove(id); out += Said(t, "mix: - $id"); n++ }
    for (l in lines) {
        for ((id, o) in open.entries.map { it.key to it.value }) if (id !in ends && o.first != "bed" && o.first != "ridge" && l.t > o.second + 1f) end(id, l.t)
        if (l.s.startsWith("sound: heard in this climb")) for (id in open.keys.filter { it !in ends }) end(id, l.t)
        if (!l.s.startsWith("mix: ")) continue
        val w = l.s.split(' ')
        when (w[1]) { "+" -> if (w[7] == "1") { for (id in open.filter { it.value.first == w[3] && it.key !in ends }.keys.toList()) end(id, l.t); open[w[2]] = w[3] to l.t }; "=" -> open[w[2]]?.let { open[w[2]] = it.first to l.t }; "-" -> open.remove(w[2]) }
        out += l
    }
    if (n > 0) println("$n sounds that go round had no end in the log: ended by rule"); return out
}

/** A stereo wav written as it is made: ten minutes do not fit into memory well. */
private class Strip(private val file: File) {
    private val f = RandomAccessFile(file, "rw").also { it.setLength(0); it.write(ByteArray(44)) }; private var n = 0; var top = 0f; private val b = ByteBuffer.allocate(FRAME * 4).order(ByteOrder.LITTLE_ENDIAN); private val hold = java.io.ByteArrayOutputStream()
    fun add(x: FloatArray) { b.clear(); for (v in x) { top = max(top, abs(v)); b.putShort((v.coerceIn(-1f, 1f) * 32767f).toInt().toShort()) }; hold.write(b.array()); n += x.size * 2; if (hold.size() > 1 shl 20) { f.write(hold.toByteArray()); hold.reset() } }
    fun close() { f.write(hold.toByteArray()); f.seek(0); f.write(ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).put("RIFF".toByteArray()).putInt(36 + n).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(RATE).putInt(RATE * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(n).array()); f.close() }
}

private class Ledge(override val id: Int, override val at: P3, override val key: String) : Anchor { override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false; override var crack = 0f }
private class Cord(override val id: Int, override val a: Ledge, override val b: Ledge, val node: Int) : Rope {
    override var fixed = false; override var held = false; override val loose = false; override val exposure = 0.6f; override val sway = 0f; override val tug = 0f; override var wasted = 0f; override val length = a.at.to(b.at) * 1.08f; override val steepest = 0.5f; override val climbable = true
    override fun point(t: Float, out: FloatArray, o: Int) { val p = a.at + (b.at - a.at) * t; out[o] = p.x; out[o + 1] = p.y - 0.04f * 4f * t * (1f - t); out[o + 2] = p.z }
    override fun slope(t: Float) = 0f
}
private class Soul(override val id: Int, var home: P3) : Climber {
    override var at = home; override var state = ClimberState.Wait; override var clock = 0f; override val facing = P3(0f, 0f, 1f); override val slope = 0f; override var walked = 0f; override var rope = -1; override var ropeT = 0f; override val grip = 1f; override var left = 1f
    override val cheer = 0f; override val wave = 0f; override val pointing: P3? = null; override val gazing: P3? = null; override val front = false
    /** Which ledge of the way they are at, or came from; since when they wait there; how long the rope takes them. */
    var node = 0; var since = 0f; var takes = 1f
    fun become(s: ClimberState) { state = s; clock = 0f }
}
private class Drag(override val from: Anchor, private val goal: P3, private val begin: Float, private val ends: Float) : Pull {
    var k = 0f; override val hand = 1; override val far = false; override val end: P3 get() = from.at + (goal - from.at) * k; override val taut = false; override val tie = Tie.Anchor; override val target: Anchor? = null; override val ledge: Spot? = null; override val ghost: com.jamesashley.expedition.sim.Line? = null
    override val length: Float get() = from.at.to(end) * 1.08f; override val steepest = 0f; override val climbable = true
    override fun point(t: Float, out: FloatArray, o: Int) { val p = from.at + (end - from.at) * t; out[o] = p.x; out[o + 1] = p.y; out[o + 2] = p.z }
    override fun slope(t: Float) = 0f
    /** A hand does not start or stop at once. */
    fun pulled(t: Float) { val x = ((t - begin) / (ends - begin).coerceAtLeast(0.1f)).coerceIn(0f, 1f); k = x * x * (3f - 2f * x) }
}

/** A run as the log tells it. */
private class Told7(override val level: Level) : Run {
    val men = ArrayList<Soul>(); override val climbers: List<Climber> get() = men; val stones = ArrayList<Ledge>(); override val anchors: List<Anchor> get() = stones; override val coilOn: Anchor get() = stones[0]
    val cords = ArrayList<Cord>(); override val ropes: List<Rope> get() = cords
    override var leg = 0; override val phase = Phase.Climb; override var time = 0f; override val daylight = 1f; override val meter = 1f; override val coil = 1f; override var palm: Palm? = null; override var basket: Basket? = null
    override var gust = Gust(GustStage.None, 0f, 1, 0f); override var gustIn = 99f; override var gustSide = 0; override var still = 0f; override var result: Result? = null; override var pull: Pull? = null; override val hover: Hover? = null; override val cue: Cue? = null
    override fun way(flag: Int) = emptyList<Anchor>(); override fun drain(to: MutableList<Event>) {}
}

private class Ghost(private val lines: List<Said>, private val desk: Desk, private val deck: Deck) : Show {
    override var scene = 0; override var sceneT = 0f; override fun idle(who: Int): Idle? = null; override fun idleT(who: Int) = 0f
    class Ev(val t: Float, val at: Float, val kind: String, val w: List<String>)
    private val events = lines.mapNotNull { l -> Regex("""event ([\d.]+) (\w+)(.*)""").matchEntire(l.s)?.let { Ev(l.t, it.groupValues[1].toFloat(), it.groupValues[2], it.groupValues[3].trim().split(' ')) } }
    private val head = Head().apply { lines.firstNotNullOfOrNull { Regex("""eye (\S+) (\S+) (\S+), room""").find(it.s) }?.destructured?.let { (x, y, z) -> at = P3(x.toFloat(), y.toFloat(), z.toFloat()) } }

    /** When each was heard first; how often in each climb, by when that climb ended. */
    private val firsts = lines.filter { it.s.startsWith("sound: ") && ' ' !in it.s.substring(7) }.groupBy { it.s.substring(7) }.mapValues { it.value[0].t }
    private val tallies = lines.filter { it.s.startsWith("sound: heard in this climb: ") }.map { l -> l.t to l.s.substringAfter("climb: ").split(", ").associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ').toInt() } }
    private var tally = 0; private var sofar = HashMap<String, Int>(); private val owed = ArrayList(firsts.entries.sortedBy { it.value }.map { it.key }); private var now = 0f
    private val far = SOUNDS.associateBy { it.label }
    /** Lets through what the log knows of. The beds of air and what follows the hand go on unasked, once they were heard. */
    private val gate = object : Speaker by desk {
        override fun play(sound: Sound, volume: Float, pan: Float, rate: Float, gapMs: Long, loop: Boolean, priority: Int): Int {
            val name = sound.of.label; val first = firsts[name] ?: if (tally < tallies.size && name in tallies[tally].second) 0f else return 0; if (now < first - 0.15f) return 0
            val n = sofar[name] ?: 0; if (!loop && tally < tallies.size && n >= (tallies[tally].second[name] ?: 0)) return 0
            val id = desk.play(sound, volume, pan, rate, gapMs, loop, priority); if (id != 0) { sofar[name] = n + 1; owed.remove(name) }; return id
        }
    }
    private val director = Director(gate, head, deck) {}
    private var run: Told7? = null; private var phase = 0; private var i = 0; private var e = 0; private var paused = false; private var whirling = false; private var starts = 0f; private val fresh = ArrayList<Event>(); private val sway = P3(0f, 0f, 0f)
    private val side: List<Pair<Float, Int>> = lines.filter { it.s.startsWith("wind: rises from") }.map { it.t to (if ("left" in it.s) -1 else 1) }
    private var gustAt = 0f; private var gustsSide = 1; private var gustKind = GustStage.None; private var palmFrom = 0f; private var palmTo = 0f; private var palmNode = 0; private var iced = 0; private var hauled = 0; private var stood = false

    fun frame(t: Float) {
        now = t
        while (i < lines.size && lines[i].t <= t) line(lines[i++])
        // What was heard for the first time, and nothing here had it: a pastime, a story. From the middle of the mountain.
        while (owed.isNotEmpty() && firsts[owed[0]]!! <= t - 0.05f) { val n = owed[0]; val s = far[n]; if (s != null && s.seam == 0f && phase != 0) gate.play(s, s.level, 0f, 1f, 0, false, s.priority); owed.remove(n) }
        if (paused) return
        when (phase) { 1 -> director.title(DT); 2 -> { director.title(DT); six(t) }; 3 -> climb(t) }
        if (whirling && phase != 3) director.whirl(DT)
    }
    private fun report() { val was = tallies[tally].second; val less = was.mapNotNull { (k, n) -> val h = sofar[k] ?: 0; if (h != n) "$k $h of $n" else null }; println("climb ${tally + 1}: ${was.values.sum()} sounds counted by the game, ${sofar.filterKeys { it in was }.values.sum()} here; " + less.joinToString()) }

    private fun line(l: Said) { val s = l.s; when {
        s.startsWith("title: ready") -> { phase = 1; run = null }
        s.startsWith("place: the tent waits") -> { phase = 2; crew = Crew(Models.rigs); round.crew = crew; fresh6 = true; held = false; down = -1f }
        s.startsWith("camp: tent taken") -> held = true
        s.startsWith("camp: tent left waiting") || s.startsWith("camp: they float back") -> held = false
        s.startsWith("place: put down") -> { held = false; down = 0f; stand(s)?.let { spot = it.first } }
        s.startsWith("pose: tent ") -> { val w = s.split(' '); want = P3(w[2].toFloat(), w[3].toFloat(), w[4].toFloat()); if (tent == P3.ZERO) tent = want }
        s.startsWith("climb: expedition ") -> begin(l)
        s.startsWith("card: ") -> if (phase == 3) director.card()
        s.startsWith("sound: the mountain sinks") -> { director.sink(); whirling = true }
        s.startsWith("sound: heard in this climb") -> { director.quiet(); report(); tally++; sofar = HashMap(); phase = if (whirling) 4 else phase; run = null }
        s.startsWith("menu: open") -> paused = true
        s.startsWith("menu: closed") -> paused = false
        s.startsWith("wind: heard") -> run?.let { r -> r.gustIn = 1f; r.gustSide = side.firstOrNull { it.first >= l.t }?.second ?: 1 }
        s.startsWith("music: scene ") -> { scene = s.substringAfter("scene ").substringBefore(',').toInt(); sceneT = -(s.substringAfterLast(" in ").substringBefore(' ').toFloatOrNull() ?: 1.35f) }
        s.startsWith("music: Hob is found") -> Unit
    } }

    // ---- The six at the folded tent: the real ones, for the log says where the tent was.
    private var crew: Crew? = null; private val round = Round(); private var fresh6 = false; private var held = false; private var down = -1f; private var tent = P3.ZERO; private var want = P3.ZERO; private var spot = P3(0f, 0.85f, -0.69f)
    private fun six(t: Float) {
        val c = crew ?: return; tent = tent + (want - tent) * min(1f, DT / 0.3f); if (down >= 0f) down += DT
        val at = if (down >= 0f) tent + (spot - tent) * min(1f, down / 0.4f) else tent; round.held = held; round.down = down
        c.step(DT, at, held, false, spot, 0f, down, head.x, head.y, head.z, rising = Float.NaN); director.camp(DT, round, fresh6); fresh6 = false
    }

    // ---- The climb.
    private fun stand(s: String): Pair<P3, Float>? = Regex("""on \w+ at (\S+) (\S+) (\S+), turned (\S+) deg""").find(s)?.destructured?.let { (x, y, z, a) -> P3(x.toFloat(), y.toFloat(), z.toFloat()) to Math.toRadians(a.toDouble()).toFloat() }
    private fun begin(l: Said) {
        val id = Regex("""expedition (\d+)""").find(l.s)!!.groupValues[1].toInt(); val (foot, yaw) = stand(l.s) ?: (P3(0f, 0.85f, -0.7f) to 0f); e = events.indexOfFirst { it.t >= l.t }.let { if (it < 0) events.size else it }
        val till = lines.firstOrNull { it.t > l.t && it.s.startsWith("climb: expedition ") }?.t ?: 1e9f; val mine = events.drop(e).takeWhile { it.t < till }
        val page = if (id == 0) made(mine) else if (id == 7 && mine.any { it.kind == "FlagShown" && it.w[1].startsWith("5") }) OLD else Pages.all.first { it.level.id == id }.level
        val r = Told7(page.placed(foot, yaw)); r.stones += Ledge(0, r.level.camp.at, r.level.camp.key); var k = 0
        for (g in r.level.legs) for (w in g.way) if (r.stones.last().key != w) r.stones += Ledge(++k, r.level.ledge(w).at, w)
        for (n in 0..5) r.men += Soul(n, beside(r, 0, n)); r.level.haul?.let { h -> val a = r.level.ledge(h.bottom).at; val b = r.level.ledge(h.top).at; r.basket = Basket(0f, a, b + P3(0f, 0.08f, 0f), b + P3(0.06f, 0f, 0.05f), 0f, false) }
        starts = if (mine.isEmpty()) l.t + 3f else mine[0].t - mine[0].at; run = r; phase = 3; whirling = false; scene = 0; sceneT = 0f; gustKind = GustStage.None; iced = 0; hauled = 0; stood = false; legNode = 0; passed = 0; palmTo = 0f; fresh.clear()
    }
    private fun beside(r: Told7, node: Int, who: Int) = r.stones[node.coerceIn(0, r.stones.size - 1)].at + P3(0.014f * (who % 3 - 1), 0f, 0.010f * (who / 3))
    /** The first ledge of this stretch's way is the one after this. */
    private var legNode = 0
    /** Ropes of this stretch that were taken back again behind them. */
    private var passed = 0
    private fun goal(r: Told7) = (legNode + (r.level.legs.getOrNull(r.leg)?.way?.size ?: 1)).coerceAtMost(r.stones.size - 1)

    private fun climb(t: Float) {
        val r = run ?: return; fresh.clear()
        if (t >= starts) r.time += DT
        if (r.gustIn < 9f) { r.gustIn -= DT; if (r.gustIn < -0.3f) r.gustIn = 99f }
        while (e < events.size && events[e].t <= t) { val x = events[e]; e++; happen(r, x, t) }
        val g = t - gustAt; r.gust = when (gustKind) { GustStage.None -> Gust(GustStage.None, 0f, gustsSide, 0f); GustStage.Warn -> Gust(GustStage.Warn, g, gustsSide, 0f); GustStage.Blow -> Gust(GustStage.Blow, g, gustsSide, (min(1f, g / 0.4f) * min(1f, (3.5f - g).coerceAtLeast(0f) / 0.6f))) }
        (r.pull as? Drag)?.pulled(t); if (scene != 0) sceneT += DT
        if (stood) { if (r.still > 0f && r.still < 90f) r.still = max(0f, r.still - DT) }
        for (c in r.cords) if (c.wasted > 0f) c.wasted = min(1f, c.wasted + DT / 6f)
        r.basket?.let { b -> val goal = hauled / 6f; if (b.up < goal) r.basket = Basket(min(goal, b.up + DT * 0.35f), b.at, b.pulley, b.handle, b.notch, true) }
        carry(r, t); for (c in r.men) move(r, c)
        director.climb(r, fresh, DT, this)
    }

    private fun move(r: Told7, c: Soul) {
        c.clock += DT; val from = c.at; val rope = r.cords.firstOrNull { it.id == c.rope }
        when (c.state) {
            ClimberState.Walk, ClimberState.Zip -> if (rope == null) { c.rope = -1; arrive(r, c, c.node) } else { c.ropeT += DT / c.takes; if (c.ropeT >= 1f) { c.rope = -1; arrive(r, c, rope.node + 1) } else c.at = rope.at(c.ropeT) }
            ClimberState.Dangle -> c.left = max(0f, c.left - DT / 8f)
            // On a ledge they shuffle about a little while they wait.
            ClimberState.Wait -> { val h = beside(r, c.node, c.id); val s = (c.clock + c.id * 1.7f) % 5f; c.at = h + P3(if (s < 0.6f) 0.02f * s else if (s < 1.2f) 0.02f * (1.2f - s) else 0f, 0f, 0f) }
            else -> Unit
        }
        if (c.state == ClimberState.Walk || c.state == ClimberState.Wait) { val d = c.at.to(from); if (d < 0.02f) c.walked += d }
    }
    private fun arrive(r: Told7, c: Soul, node: Int) { c.node = node.coerceAtMost(r.stones.size - 1); c.become(ClimberState.Wait); c.since = now; c.at = beside(r, c.node, c.id) }

    /** Who goes next: whoever has waited longest where a rope leads on, Fitz before Dot, Evan last. */
    private fun next(r: Told7): Pair<Soul, Cord>? {
        for (late in listOf(false, true)) { val c = r.men.filter { m -> (if (late) m.state == ClimberState.Walk || m.state == ClimberState.Zip else m.state == ClimberState.Wait) && r.cords.any { it.node == (if (late) m.node + 1 else m.node) } }.minWithOrNull(compareBy({ if (late) -it.ropeT else it.since }, { ORDER[it.id] })) ?: continue
            if (late) arrive(r, c, c.node + 1); return c to r.cords.last { it.node == c.node } }
        return null
    }

    private fun carry(r: Told7, t: Float) {
        val aboard = r.men.filter { it.state == ClimberState.Ride }; if (t > palmTo + 0.6f && aboard.isEmpty()) { r.palm = null; return }
        val a = r.stones[palmNode].at; val b = r.stones[min(palmNode + 1, r.stones.size - 1)].at; val x = ((t - palmFrom) / (palmTo - palmFrom).coerceAtLeast(0.1f)).coerceIn(0f, 1f); val at = a + (b - a) * (x * x * (3f - 2f * x)) + P3(0f, 0.02f, 0.05f)
        r.palm = Palm(1, at, P3.UP, 1f, aboard.size, false); for (c in aboard) c.at = at + P3((c.id % 3 - 1) * 0.026f, 0f, if (c.id < 3) 0.014f else -0.014f)
    }

    private fun happen(r: Told7, x: Ev, t: Float) {
        val here = r.stones[min(legNode, r.stones.size - 1)].at; val node = legNode + passed + r.cords.count { !it.fixed }; val a = r.stones[min(node, r.stones.size - 1)]; val b = r.stones[min(node + 1, r.stones.size - 1)]
        when (x.kind) {
            "Grabbed" -> {
                val after = events.drop(e).takeWhile { it.t < x.t + 6f }.firstOrNull { it.kind == "Grabbed" || it.kind == "Tied" || it.kind == "Recoiled" || it.kind == "TakenBack" || it.kind == "Rescued" }
                r.pull = null; val hangs = r.men.firstOrNull { it.state == ClimberState.Dangle }
                when {
                    after?.kind == "Tied" || after?.kind == "Recoiled" -> { r.pull = Drag(a, b.at, x.t, after.t); fresh += Event.Grabbed(a.at, Target.Anchor) }
                    after?.kind == "Rescued" && hangs != null -> { hangs.become(ClimberState.Held); fresh += Event.Grabbed(hangs.at, Target.Climber) }
                    r.basket.let { it != null && it.up < 1f } -> fresh += Event.Grabbed(r.basket!!.handle, Target.Basket)
                    else -> { r.cords.lastOrNull()?.held = true; fresh += Event.Grabbed(r.cords.lastOrNull()?.at(0.5f) ?: here, Target.Rope) }
                }
            }
            "Tied" -> { r.pull = null; for (c in r.cords) c.held = false; r.cords += Cord(x.w[1].toInt(), a, b, node); fresh += Event.Tied(b.at, x.w[1].toInt(), Tie.values().first { it.name == x.w[2] }, x.w[3] == "steep=true") }
            "Recoiled" -> { r.pull = null; fresh += Event.Recoiled(a.at) }
            "DryClick" -> fresh += Event.DryClick(head.at + P3(0.2f, -0.3f, -0.4f))
            "TakenBack" -> { val c = r.cords.lastOrNull { !it.fixed }; if (c != null) { r.cords.remove(c); val over = r.men.any { it.node > c.node }; if (over) passed++; for (m in r.men) if (m.rope == c.id || over && m.node == c.node) { m.rope = -1; arrive(r, m, c.node + if (over) 1 else 0) } }; fresh += Event.TakenBack(c?.at(0.5f) ?: here) }
            "SteppedOn" -> { val n = next(r); if (n == null) fresh += Event.SteppedOn(here, 0) else { val (c, rope) = n; c.become(ClimberState.Walk); c.rope = rope.id; c.ropeT = 0f; c.takes = rope.length / PACE; fresh += Event.SteppedOn(rope.a.at, c.id) } }
            "Zipped" -> { val n = next(r); if (n == null) println("%.1f nobody to ride, at ${r.men.map { "${it.node} ${it.state}" }}, ropes at ${r.cords.map { it.node }}".format(x.at)) else { val (c, rope) = n; c.become(ClimberState.Zip); c.rope = rope.id; c.ropeT = 0f; c.takes = rope.length / ZIPS; fresh += Event.Zipped(rope.a.at, c.id, c.id == 4) } }
            "FlagShown" -> { r.leg = min(x.w[1].trimEnd(':').toInt() - 1, r.level.legs.size - 1); fresh += Event.FlagShown(r.stones[goal(r)].at, x.w[1].trimEnd(':').toInt(), 0, 2) }
            "FlagPlanted" -> { val at = goal(r); val f = x.w[1].toInt(); legNode = at; passed = 0; for (c in r.cords) { c.fixed = true; c.held = false; c.wasted = 0f }; r.men[0].let { if (it.state == ClimberState.Walk || it.state == ClimberState.Zip || it.state == ClimberState.Wait && it.node < at) { it.rope = -1; arrive(r, it, at) } }
                if (f < r.level.legs.size) r.leg = f; fresh += Event.FlagPlanted(r.stones[at].at, f, 0)
                if (lines.any { it.s == "music: all stands still" && it.t in x.t..x.t + 0.1f }) { r.men += Soul(6, r.stones[at].at).also { it.node = at }; r.still = STILL; stood = false } }
            "HobFound" -> { r.still = STILL; stood = true; fresh += Event.HobFound(r.stones[legNode].at) }
            "Found" -> fresh += Event.Found(r.stones[legNode].at, "")
            "Slipped" -> r.men.getOrNull(x.w[0].toInt())?.let { c -> if (c.rope < 0) { val rope = r.cords.lastOrNull(); if (rope != null) { c.rope = rope.id; c.ropeT = 0.5f; c.at = rope.at(0.5f) } }; c.left = 1f; c.become(ClimberState.Dangle); fresh += Event.Slipped(c.at, c.id) }
            "Rescued" -> r.men.getOrNull(x.w[0].toInt())?.let { c -> c.become(ClimberState.Walk); fresh += Event.Rescued(c.at, c.id) }
            "Fell" -> r.men.getOrNull(x.w[0].toInt())?.let { c -> fresh += Event.Fell(c.at, c.id); c.rope = -1; arrive(r, c, 0) }
            "Caught" -> fresh += Event.Caught(here, 0)
            "Waved" -> { val n = events.subList(0, e).count { it.kind == "Waved" }; val c = r.men.firstOrNull { it.state == ClimberState.Wait && firsts["hello_" + NAMES[it.id]].let { f -> f != null && abs(f - x.t) < 0.1f } } ?: r.men.filter { it.state == ClimberState.Wait }.let { if (it.isEmpty()) null else it[n % it.size] }; if (c != null) fresh += Event.Waved(c.at, c.id) }
            "SteppedOnPalm" -> { val c = r.men.filter { it.state == ClimberState.Wait }.minByOrNull { it.node * 10 + ORDER[it.id] }; if (c != null) {
                if (r.men.none { it.state == ClimberState.Ride }) { palmNode = c.node; val rest = events.drop(e); palmTo = (rest.firstOrNull { it.kind == "SteppedOffPalm" }?.t ?: (x.t + 8f)); palmFrom = rest.takeWhile { it.t < palmTo }.lastOrNull { it.kind == "SteppedOnPalm" }?.t ?: x.t }
                c.become(ClimberState.Ride); carry(r, t); fresh += Event.SteppedOnPalm(r.palm?.at ?: here, c.id) } }
            "SteppedOffPalm" -> { val c = r.men.filter { it.state == ClimberState.Ride }.minByOrNull { ORDER[it.id] }; if (c != null) { fresh += Event.SteppedOffPalm(c.at, c.id); arrive(r, c, palmNode + 1) } }
            "GustWarn" -> { gust(GustStage.Warn, x.t); gustsSide = side.firstOrNull { it.first >= x.t - 0.02f }?.second ?: 1; r.gustIn = 99f; fresh += Event.GustWarn(here, gustsSide) }
            "GustBlow" -> { gust(GustStage.Blow, x.t); fresh += Event.GustBlow(here, gustsSide) }
            "GustEnd" -> { gust(GustStage.None, x.t); for (c in r.cords) c.held = false; fresh += Event.GustEnd(here) }
            // Which of groan, crack and fall it was is not told: the first of each is known, the others take turns.
            "Ice" -> { fun first(s: String): Boolean { val f = firsts[s]; return f != null && abs(f - x.t) < 0.1f }; val stage = if (first("ice_fall")) 2 else if (first("ice_crack")) 1 else if (first("ice_groan")) 0 else iced % 2; iced = stage + 1
                val at = r.level.ledges.filter { it.ground == com.jamesashley.expedition.sim.Ground.Ice }.minByOrNull { it.at.to(b.at) }?.at ?: b.at; fresh += Event.Ice(at, stage) }
            "Hauled" -> { hauled++; r.basket?.let { r.basket = Basket(hauled / 6f, it.at, it.pulley, it.handle, it.notch, true) }; fresh += Event.Hauled(here, true) }
            "Wasted" -> { r.cords.lastOrNull { !it.fixed }?.wasted = 0.05f; fresh += Event.Wasted(here, r.cords.lastOrNull()?.id ?: 0) }
            "DuskWarn" -> fresh += Event.DuskWarn(here)
            "Done" -> { val dusk = x.w.last() == "dusk=true"; val there = x.w[2].toInt(); r.pull = null; r.result = Result(x.w[1].trimEnd(',').toInt(), BooleanArray(r.men.size) { it < there }, 0f, x.at, dusk); fresh += Event.Done(r.stones[legNode].at, r.result!!) }
            else -> println("not known: ${x.kind}")
        }
    }
    private fun gust(k: GustStage, t: Float) { gustKind = k; gustAt = t }

    private companion object {
        /** Metres a second along a rope, on foot and riding. */
        const val PACE = 0.115f; const val ZIPS = 0.32f; const val STILL = 3f
        val ORDER = intArrayOf(0, 1, 2, 4, 5, 3, 6); val NAMES = arrayOf("ada", "bram", "cora", "dot", "evan", "fitz", "hob")
        /** The seventh as it was until 24 December 2026, with five flags. */
        /** A mountain of Free Climb: the log tells how many ledges lead to each flag, not where they are. */
        fun made(events: List<Ev>): Level {
            val ways = events.filter { it.kind == "FlagShown" }.map { it.w[4].toInt() - 1 }.ifEmpty { listOf(2) }; val all = ways.sum(); val ledges = arrayListOf(LedgeSpec("camp", P3(-0.26f, 0.10f, 0.16f))); val legs = ArrayList<Leg>(); var k = 0
            for (n in ways) { val way = List(n) { k++; val x = k / all.toFloat(); ledges += LedgeSpec("l$k", P3((if (k % 2 == 0) -0.2f else 0.2f) * (1f - 0.7f * x), 0.12f + 0.46f * x, 0.18f - 0.14f * x)); "l$k" }; legs += Leg(way.last(), 1f, way) }
            return Level(0, "Free Climb", emptySet(), Sky.Noon, 1, ledges, emptyList(), legs)
        }
        val OLD: Level = Pages.all.first { it.level.id == 7 }.level.let { l -> fun at(k: String, x: Int, y: Int, z: Int) = LedgeSpec(k, P3(x / 100f, y / 100f, z / 100f))
            Level(7, l.name, l.ideas, l.sky, l.seed, listOf(at("camp", -30, 8, 18), at("stair", 7, 16, 22), at("lip", -12, 31, 13), at("knob", 2, 45, 16), at("gallery", 36, 46, 12), at("window", -32, 50, 16), at("crown", -7, 59, 3), at("hearth", 27, 19, 17), at("den", 15, 32, 7)), l.peaks,
                listOf(Leg("stair", 0.59f, listOf("stair")), Leg("lip", 0.45f, listOf("lip"), basket = true), Leg("hearth", 0.66f, listOf("hearth")), Leg("den", 0.36f, listOf("den")), Leg("crown", 0.80f, listOf("gallery", "crown"))), 0f, Find("campfire", "crown"), l.haul, l.diary) }
    }
}
