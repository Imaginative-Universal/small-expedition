package com.jamesashley.expedition.audio

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.figure.Lark
import com.jamesashley.expedition.figure.Larks
import com.jamesashley.expedition.film.Bot
import com.jamesashley.expedition.film.Models
import com.jamesashley.expedition.film.Skill
import com.jamesashley.expedition.film.Stage
import com.jamesashley.expedition.levels.Free
import com.jamesashley.expedition.levels.Page
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/*
 * Whole expeditions as they sound, made on the PC (tools/studio/audio.sh listen): the film's bot plays the real simulation, the app's
 * own Director, Band and Fader answer it, and [Desk] stands where SoundPool stands. Not part of the app.
 *   check         plays all expeditions and says which events and sounds were heard; fails if an event was silent
 *   mix <folder>  first.wav (90 s), storm.wav (60 s), dawn.wav, summit1.wav .. summit8.wav, pastimes.wav, launch.wav
 *                 (the first minute from the start), expedition8.wav (all of it), change.wav (Next); the last three also as four strips,
 *                 <name>-help, -voices, -music, -rest, from which audio_table.py says what is masked
 */
private const val FRAME = RATE / 60
private const val DT = 1f / 60

/** SoundPool's part: twelve streams, the least important gives way, both sides mixed. */
internal class Desk : Speaker {
    class Stream(val id: Int, val sound: Sound, val pcm: FloatArray, var l: Float, var r: Float, var rate: Float, val loop: Boolean, val rank: Int) { var at = 0.0; var nl = l; var nr = r }
    private val made = HashMap<Sound, FloatArray>(); val now = ArrayList<Stream>(); val last = HashMap<Sound, Float>(); private var next = 1
    /** When each pastime was heard. */
    val idles = ArrayList<Pair<Float, Sound>>()
    /** All that was heard, loops too. */
    val plays = ArrayList<Pair<Float, Sound>>()
    var clock = 0f; var stolen = 0; var most = 0; val count = LinkedHashMap<Sound, Int>()
    override fun ready(sound: Sound) = true
    override fun play(sound: Sound, volume: Float, pan: Float, rate: Float, gapMs: Long, loop: Boolean, priority: Int): Int {
        if (clock - (last[sound.of] ?: -9f) < gapMs / 1000f) return 0
        last[sound.of] = clock; if (Idle.values().any { it.snd === sound }) idles += clock to sound
        if (now.size >= 12) { val o = now.minWith(compareBy({ it.rank }, { it.id })); if (o.rank > priority) return 0; now.remove(o); stolen++ }
        val pcm = made.getOrPut(sound) { sound.render() }
        now.add(Stream(next, sound, pcm, side(volume, pan, -1), side(volume, pan, 1), rate, loop, priority)); most = maxOf(most, now.size); plays += clock to sound.of; count[sound.of] = (count[sound.of] ?: 0) + 1; if (sound !== sound.of) count[sound] = (count[sound] ?: 0) + 1
        return next++
    }
    private fun side(v: Float, pan: Float, s: Int) = v * (1f - (pan * -s).coerceIn(0f, 1f))
    override fun volume(stream: Int, volume: Float, pan: Float) { now.firstOrNull { it.id == stream }?.let { it.nl = side(volume, pan, -1); it.nr = side(volume, pan, 1) } }
    override fun rate(stream: Int, rate: Float) { now.firstOrNull { it.id == stream }?.rate = rate.coerceIn(0.5f, 2f) }
    override fun stop(stream: Int) { now.removeAll { it.id == stream } }
    /** Under the menu: what plays now stands still until [go]; what begins meanwhile is heard. */
    fun hold() { still = next - 1 }
    fun go() { still = 0 }
    private var still = 0
    /** Adds one frame's worth to [out] (left, right, ...); by what it is to [bus]: 0 calls for help, 1 voices, 2 all else. */
    fun mix(all: FloatArray, bus: Array<FloatArray>) {
        val gone = ArrayList<Stream>()
        for (s in now) {
            if (s.id <= still) continue
            val out = bus[if (s.sound === Snd.CALL || s.sound === Snd.YELP) 0 else if (s.sound !is Snd || s.sound === Snd.WHISTLED) 1 else 2]
            for (i in 0 until FRAME) {
                var j = s.at.toInt(); if (j >= s.pcm.size) { if (!s.loop) { gone += s; break }; s.at -= s.pcm.size; j = s.at.toInt() }
                val k = (i + 1f) / FRAME; val f = (s.at - j).toFloat(); val b = if (j + 1 < s.pcm.size) s.pcm[j + 1] else if (s.loop) s.pcm[0] else 0f
                val x = s.pcm[j] + (b - s.pcm[j]) * f; out[i * 2] += x * (s.l + (s.nl - s.l) * k); out[i * 2 + 1] += x * (s.r + (s.nr - s.r) * k); s.at += s.rate
            }
            s.l = s.nl; s.r = s.nr
        }
        for (b in bus) for (i in all.indices) all[i] += b[i]
        now.removeAll(gone); clock += DT
    }
}

internal class Head : Ear { var at = P3(0f, 0f, 0f); override val x get() = at.x; override val y get() = at.y; override val z get() = at.z; override val yaw = 0f }

/** The recordings on the PC, as plain samples: tools/studio/audio.sh decodes the app's own files to build/music/pcm. */
internal object Crate : Shelf {
    val taken = ArrayList<Record>()
    override fun open(r: Record): Groove? { val f = File("build/music/pcm/${r.file}.s16"); if (!f.exists()) { println("no recording: $f"); return null }; taken += r; return Pressed(r, java.io.RandomAccessFile(f, "r")) }
}
private class Pressed(val r: Record, val f: java.io.RandomAccessFile) : Groove {
    private var at = 0; private var b = ByteArray(0); override val broken get() = false; override fun close() = f.close()
    override fun read(to: FloatArray, frames: Int): Int {
        if (at >= r.frames) at = r.back; val n = min(frames, r.frames - at); if (b.size < n * 4) b = ByteArray(n * 4)
        f.seek(at * 4L); f.readFully(b, 0, n * 4); val s = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); for (i in 0 until n * 2) to[i] = s.get(i) / 32768f; at += n; return n
    }
}

/** The app's MusicOut without a speaker. */
internal class Deck : Player {
    override fun record(r: Record, gain: Float) = band.record(r, gain)
    val band = Band(Crate).apply { tune() }; private val fader = Fader(); private var level = 0f
    override val pass get() = band.pass
    /** What was struck, and when the band began it. */
    val struck = ArrayList<Piece>()
    override fun cue(wait: Float, hush: Float, over: Handover) = band.cue((wait - LATE).coerceAtLeast(0f), hush, over)
    override fun strike(p: Piece?, wait: Float) { if (p != null) struck += p; band.strike(p, wait - LATE) }
    /** What is made ahead, as in the app. */
    private val ahead = ArrayDeque<FloatArray>()
    override fun feed(gains: FloatArray, level: Float) { band.want(gains); this.level = level }
    /** [open]: not under the menu. Shut and silent it stands still. */
    fun mix(to: FloatArray, open: Boolean = true) { val a = fader.now; val b = fader.step(open, level, DT); if (!open && fader.shut) return; while (ahead.size <= Fader.AHEAD / FRAME) ahead.addLast(FloatArray(FRAME * 2).also { band.render(it, FRAME) }); val out = ahead.removeFirst(); for (i in 0 until FRAME) { val g = a + (b - a) * (i + 1) / FRAME; to[i * 2] += out[i * 2] * g; to[i * 2 + 1] += out[i * 2 + 1] * g } }
}

/** One take: everything that plays goes to one strip. */
private class Take(private val quiet: Boolean = false, told: ((String) -> Unit)? = null) {
    val desk = Desk(); val head = Head(); val log = ArrayList<Pair<Float, String>>(); val deck = Deck()
    /** The figures, as in the app: their pastimes and the summit's scene. */
    private val watch = Watch().apply { cast = Cast(Models.rigs) }
    fun climb(run: Run, events: List<Event>) { watch.cast!!.step(run, DT, head.x, head.y, head.z); watch.step(DT); director.climb(run, events, DT, watch) }
    val scene get() = watch.scene; var carded = -1f
    val director = Director(if (told == null) desk else Wire(desk, { (desk.clock * 1000).toLong() }, told), head, if (told == null) deck else WiredPlayer(deck, told)) { log += desk.clock to it }
    private val parts = ArrayList<FloatArray>(); val clock get() = desk.clock
    /** The same as [parts], one by one: help, voices, all else, music. */
    private val strips = Array(4) { ArrayList<FloatArray>() }
    fun frame() { val f = FloatArray(FRAME * 2); val m = FloatArray(FRAME * 2); if (!quiet) deck.mix(m); m.copyInto(f); val bus = Array(3) { FloatArray(FRAME * 2) }; desk.mix(f, bus); if (!quiet) { parts += f; for (i in 0..2) strips[i] += bus[i]; strips[3] += m } }
    /** The mountain comes up and nobody moves yet, as in the app. */
    fun rise(run: Run) { repeat(180) { climb(run, emptyList()); going?.invoke(); frame() }; going = null }
    /** The six, whom the mountain surprises outside their tent. */
    var going: (() -> Unit)? = null
    /** Written: the memory back, a take is a megabyte and a half a second. */
    fun done() { parts.clear(); for (x in strips) x.clear() }
    /** [name].wav and its four strips. */
    fun save(dir: File, name: String, from: Float, seconds: Float) { wav(File(dir, "$name.wav"), strip(from, seconds)); for ((i, n) in listOf("help", "voices", "rest", "music").withIndex()) wav(File(dir, "$name-$n.wav"), strip(from, seconds, strips[i]), tell = false) }
    fun strip(from: Float, seconds: Float, parts: List<FloatArray> = this.parts): FloatArray {
        val a = (from * 60).toInt(); val n = min((seconds * 60).toInt(), parts.size - a); val x = FloatArray(n * FRAME * 2); for (i in 0 until n) parts[a + i].copyInto(x, i * FRAME * 2)
        val ramp = RATE / 2; for (i in 0 until ramp) { val g = i / ramp.toFloat(); for (c in 0..1) { x[i * 2 + c] *= g; x[x.size - 2 - i * 2 + c] *= g } }
        return x
    }
}

fun main(args: Array<String>) = if (args[0] == "film") film(args.drop(1)) else if (args[0] == "again") again() else if (args[0] == "whole") whole(args[1]) else if (args[0] == "free") free() else if (args[0] == "score") score(File(args[1]), File(args[2]), args[2].endsWith("room.md")) else if (args[0] == "game") { game(false, Skill.average); game(true, Skill.clumsy) } else if (args[0] == "check") check(args.drop(1).mapNotNull { it.toIntOrNull() }) else mix(File(args[1]))

private fun play(id: Int, gaze: Boolean, skill: Skill, take: Take, seed: Int = 1, rocks: HashMap<Int, Massif>, rise: Boolean = false, free: Page? = null, each: (Stage, Bot, Take) -> Unit): Stage {
    val page = free ?: Pages.all.first { it.level.id == id }; val st = Stage(page, rocks.getOrPut(id) { Massif(page.level) })
    if (rise) { take.head.at = P3(0f, 0.45f, 0.75f); take.rise(st.run) }
    st.play(gaze, skill, seed) { b -> take.head.at = b.eye; take.climb(st.run, b.fresh); take.frame(); each(st, b, take) }
    return st
}

/** The climb is over, and they stand there: [seconds] more. */
private fun stay(st: Stage, t: Take, seconds: Float) { val fresh = ArrayList<Event>(); val to = t.clock + seconds; val won = t.log.lastOrNull { it.second == "music: Summit" }?.first ?: 0f; while (t.clock < to) {
    if (t.clock >= won + CARD && t.carded != won) { t.carded = won; t.director.card() } // play/Climb.kt
    st.run.step(DT); fresh.clear(); st.run.drain(fresh); t.climb(st.run, fresh); t.frame() } }

private class Rider(override val id: Int) : Climber {
    override var at = P3.ZERO; override var state = ClimberState.Wait; override var clock = 5f; override val facing = P3(0f, 0f, 1f); override val slope = 0f; override val walked = 0f; override val rope = -1; override val ropeT = 0f; override val grip = 1f; override val left = 1f
    override val cheer = 0f; override val wave = 0f; override val pointing: P3? = null; override val gazing: P3? = null; override val front = false
}
private class Ground(override val at: P3) : Anchor { override val id = 0; override val key = "camp"; override val kind = AnchorKind.Stone; override val normal = P3.UP; override val real = false; override val flag = 0; override val planted = false }
/** A mountain without rules: six, a ledge and a hand. */
private class Bare : Run {
    val men = List(6) { Rider(it) }; override val climbers: List<Climber> get() = men; override val anchors: List<Anchor> = listOf(Ground(P3(-0.12f, 0f, 0.1f))); override val coilOn get() = anchors[0]
    override val level: Level? = null; override val leg = 0; override val phase = Phase.Climb; override var time = 1f; override val daylight = 1f; override val meter = 1f; override val coil = 1f; override val ropes = emptyList<Rope>(); override var palm: Palm? = null
    override val basket: Basket? = null; override val gust = Gust(GustStage.None, 0f, 1, 0f); override val result: Result? = null; override val pull: Pull? = null; override val hover: Hover? = null; override val cue: Cue? = null
    override fun way(flag: Int) = emptyList<Anchor>(); override fun drain(to: MutableList<Event>) {}
}
/** On an open right hand, with the real figures: they step on (3 s), are carried, too fast at 9 s, before the face at 12 s, away again at 20 s and still until they sleep. */
private fun aloft(t: Take) {
    val r = Bare(); var hand = P3(0f, 0f, 0.1f); for (i in 0 until 60 * 48) { val s = i * DT; val e = ArrayList<Event>(); var steady = 1f
        when { s < 6f -> {}; s < 9f -> hand += P3(0.10f * DT, 0f, 0f); s < 9.8f -> { hand += P3(-0.45f * DT, 0f, 0f); steady = 0.2f }; s < 12f -> hand += P3(0.03f * DT, 0f, 0f) }
        t.head.at = if (s in 12f..20f) hand + P3(0f, 0.17f, 0.24f) else P3(0f, 0.45f, 0.75f); r.time += DT; r.palm = if (s < 2f) null else Palm(1, hand, P3.UP, steady, r.men.count { it.state == ClimberState.Ride }, false)
        for ((k, m) in r.men.withIndex()) { m.clock += DT; if (m.state == ClimberState.Wait && s >= 3f + 0.35f * k) { m.state = ClimberState.Ride; e += Event.SteppedOnPalm(hand, k) }
            m.at = if (m.state == ClimberState.Ride) hand + P3((k % 3 - 1) * 0.026f, 0f, if (k < 3) 0.0143f else -0.0143f) else P3(-0.10f - 0.016f * k, 0f, 0.1f) }
        t.climb(r, e); t.frame() }
}

/** What is always there or answers the player's own hand or their feet; all else asks to be noticed. */
private val PLAIN = setOf<Sound>(Snd.STEP, Snd.CRUNCH, Snd.ICESTEP, Snd.SNAP, Snd.CREAK, Snd.PAYOUT, Snd.GRAB, Snd.CLINK, Snd.KNOCK, Snd.RECOIL, Snd.TAKEBACK, Snd.DRY, Snd.PAT, Snd.RATCHET, Snd.SLIPBACK, Snd.ZIPLINE, Snd.FIVE, Snd.STRAIN)

/** The whole game in one go, and what of it tires: how often each sound, how close together, and how long without anything new or without a pause. */
private fun game(gaze: Boolean, skill: Skill) {
    val t = Take(quiet = true); val rocks = HashMap<Int, Massif>(); t.head.at = P3(0f, 0.45f, 0.75f); repeat(60 * 4) { t.director.title(DT); t.frame() }
    camp(t); val starts = ArrayList<Pair<Float, Int>>()
    for (id in 1..8) { starts += t.clock to id; val st = play(id, gaze, skill, t, 1, rocks, rise = true) { _, _, _ -> }; stay(st, t, 9f); t.director.sink(); stay(st, t, 0.45f); t.director.quiet(); repeat(54) { t.director.whirl(DT); t.frame() } }
    val all = t.desk.plays; val minutes = t.clock / 60f; println("\n== the whole game ${if (gaze) "by looks" else "by hand"}, $skill: %.1f minutes, ${all.size} sounds, ${all.map { it.second }.toSet().size} different; ".format(minutes) + starts.joinToString { "%d at %.0f".format(it.second, it.first) })
    val by = all.groupBy({ it.second }, { it.first }); println("sound: times; in 12 minutes; shortest and middle gap, s")
    for ((s, at) in by.entries.sortedByDescending { it.value.size }) { val gaps = at.zipWithNext { a, b -> b - a }.sorted(); println("  %-14s %4d %5.0f  %s".format(s.label, at.size, at.size * 12f / minutes, if (gaps.isEmpty()) "" else "%.1f %.1f".format(gaps[0], gaps[gaps.size / 2]))) }
    println("more than 25 in 12 minutes: " + by.filter { it.value.size * 12f / minutes > 25f }.keys.joinToString { it.label })
    val soon = ArrayList<String>(); for ((s, at) in by) if (s !in PLAIN && s !== Snd.CALL && s !== Snd.YELP && s.seam == 0f) { val n = at.zipWithNext().filter { (a, b) -> b - a < 20f }; if (n.isNotEmpty()) soon += "${s.label} ${n.size}x (%.1f s at %.0f)".format(n.minOf { it.second - it.first }, n.minBy { it.second - it.first }.first) }
    println("asks to be noticed twice within 20 s: ${soon.size}: " + soon.joinToString())
    val fresh = ArrayList<Float>(); val lately = HashMap<Sound, Float>(); for ((at, s) in all) { if (at - (lately[s] ?: -999f) > 90f) fresh += at; lately[s] = at }
    val (a, b) = (fresh + t.clock).zipWithNext().maxBy { it.second - it.first }; println("longest without a sound that was not heard in the last 90 s: %.0f s, from %.0f".format(b - a, a))
    var from = 0f; var end = 0f; var best = 0f; var bestAt = 0f; for ((at, s) in all) { if (s.seam > 0f) continue; if (at - end > 1.5f) from = at; end = maxOf(end, at + s.seconds); if (end - from > best) { best = end - from; bestAt = from } }; println("longest without 1.5 s in which only air and music are heard: %.0f s, from %.0f".format(best, bestAt))
    for (w in Word.values()) { val at = all.filter { p -> (0..6).any { w.by(it) === p.second } }.map { it.first }; println("  all ${w.name.lowercase()}: ${at.size}, in 12 minutes %.0f".format(at.size * 12f / minutes)) }
}

/** One mountain of Free Climb for each story it can tell (figure/Larks.kt): what is heard that no expedition has, and when. */
private fun free() {
    val dir = File("shots/audio/listen").apply { mkdirs() }
    for (lark in Lark.values()) {
        val page = (0 until 60).asSequence().flatMap { s -> (1..3).asSequence().map { s to it } }.map { (s, n) -> Free.page(s, n) }.firstOrNull { Larks.of(it.level) == lark } ?: run { println("$lark: no mountain"); null } ?: continue
        val t = Take(); val st = play(-1 - lark.ordinal, false, if (lark == Lark.Tower || lark == Lark.Argue) Skill.careful else Skill.average, t, 1, HashMap(), rise = true, free = page) { _, _, _ -> }; stay(st, t, 14f)
        val own = setOf<Sound>(Snd.GIGGLE, Snd.SHY, Snd.SHY_WAVES, Snd.FLIT, Snd.HEAVE, Snd.OH, Snd.SCUFF, Snd.CHATTER, Snd.SLURP, Snd.PHEW, Snd.PUFF)
        println("$lark (seed ${page.level.seed}): %.0f s, won ${st.run.result?.dusk == false}: ".format(t.clock) + t.desk.plays.filter { it.second in own }.joinToString { "%.1f ${it.second.label}".format(it.first) })
        if (lark == Lark.Guest) wav(File(dir, "somebody.wav"), t.strip(0f, t.clock))
    }
}

/** The six at the folded tent (figure/Crew.kt): eight seconds they wait, two and a half it is carried; it stands, they wait two seconds for their mountain, and it comes. */
private fun camp(d: Take) {
    val crew = Crew(Models.rigs); val round = Round().also { it.crew = crew }; val spot = P3(0f, 0f, 0f); val rest = P3(0f, 0.25f, 0.25f)
    var i = 0; fun step() { val t = i * DT; val k = ((t - 8f) / 2.5f).coerceIn(0f, 1f); round.held = t >= 8f && t < 10.5f; round.down = if (t < 10.5f) -1f else t - 10.5f
        crew.step(DT, P3(0.1f * kotlin.math.sin(6f * k), rest.y * (1f - k), rest.z * (1f - k)), round.held, false, spot, 0f, round.down, 0f, 0.45f, 0.75f, rising = if (round.down < 3f) -1f else round.down - 3f); d.director.camp(DT, round, i == 0); i++ }
    while (i < 60 * 13.5f) { d.director.title(DT); step(); d.frame() }; d.going = ::step
}

/** The first quarter of a minute: a hand comes near (2 s), lies open under them (4.6), they leap onto it and are carried, too fast for a moment (8.2), over to the place, where it keeps still (11), and off they hop (11.6). */
private fun hand(d: Take) {
    val crew = Crew(Models.rigs); val round = Round().also { it.crew = crew }; val spot = P3(0.05f, -0.15f, 0.06f); val rest = P3(0f, 0.25f, 0.25f); val perch = com.jamesashley.expedition.figure.Perch(); val calm = 11f; val off = calm + 0.5f; var at = P3(0.9f, -0.2f, 0.7f); var tent = rest
    for (i in 0 until 60 * 19) { val t = i * DT; val on = t >= 4.6f && t < off
        val goal = when { t < 1.6f -> at; t < 3.4f -> P3(0.20f, 0.12f, 0.30f); t < 7f -> rest - P3(0f, 0.06f, 0f); t < 8.2f -> P3(-0.12f, 0.16f, 0.22f); t < 9f -> P3(0.20f, 0.14f, 0.20f); else -> spot + P3(0f, 0.03f, 0f) }
        val fast = if (t in 8.2f..9f || t < 3f) 0.75f else 0.22f; val way = goal - at; val l = way.len(); if (l > 1e-4f) at = at + way * min(1f, fast * DT / l * min(1f, l / 0.03f + 0.15f)); if (on) tent = at + P3(0f, 0.02f, 0f)
        perch.at = at; crew.near(if (t < off) at else null); round.held = on; round.down = if (t < off) -1f else t - off; round.settling = if (on && t >= calm) ((t - calm) / 0.5f).coerceAtMost(1f) else 0f
        crew.step(DT, if (t < off) tent else tent + (spot - tent) * min(1f, round.down / 0.4f), on, false, spot, 0f, round.down, d.head.x, d.head.y, d.head.z, rising = if (round.down < 3f) -1f else round.down - 3f, perch = if (on) perch else null)
        d.director.title(DT); d.director.camp(DT, round, i == 0); d.frame() }
}

/** Is what the log tells (audio/Wire.kt) enough to hear it again? Expedition 4, once as it is played and once from its own log lines; the difference, in dB under it. */
private fun again() {
    val dir = File("shots/audio/again").apply { mkdirs() }; val said = StringBuilder("12-24 12:00:00.000  1  1 I SmallExpedition: music: plays\n"); lateinit var t: Take
    t = Take(told = { said.append("12-24 12:%02d:%06.3f  1  1 I SmallExpedition: ".format(java.util.Locale.ROOT, (t.clock / 60).toInt(), t.clock % 60)).append(it).append('\n') }); val st = play(4, true, Skill.clumsy, t, 1, HashMap(), rise = true) { _, _, _ -> }; stay(st, t, 15f)
    File(dir, "log.txt").writeText(said.toString()); wav(File(dir, "played.wav"), t.strip(0f, t.clock)); film(listOf("${dir.path}/log.txt", "12:00:00.000", "${t.clock}", "${dir.path}/again.wav"))
    println("${said.count { it == '\n' }} lines for %.0f s".format(t.clock))
}

private fun check(ids: List<Int>) {
    val rocks = HashMap<Int, Massif>(); val events = LinkedHashMap<String, Int>(); val states = LinkedHashMap<String, Int>(); val sounds = LinkedHashMap<Sound, Int>(); var most = 0; val silent = LinkedHashMap<String, Int>()
    var pastimes = 0; val near = ArrayList<String>(); val scenes = ArrayList<String>()
    // The careful one holds ropes in the wind.
    for (id in ids.ifEmpty { Pages.all.map { it.level.id } }) for ((gaze, skill) in listOf(false to Skill.average, true to Skill.clumsy) + (if (id == 4 || id == 8) listOf(false to Skill.careful) else emptyList())) {
        val take = Take(quiet = true); val waiting = ArrayList<Triple<Float, String, Sound>>()
        val st = play(id, gaze, skill, take, 1, rocks) { st, b, t ->
            for (c in st.run.climbers) states.merge(c.state.name, 1, Int::plus)
            // Every event's own sound must begin within a second and a half, or have begun just before (two at once are one).
            for (e in b.fresh) { val n = e::class.java.simpleName; events.merge(n, 1, Int::plus); if (st.run.result == null || e is Event.Done) (if (e is Event.FlagPlanted && (b.fresh.any { it is Event.Found } || Mood.sky(st.run) == Sky.Dawn && id == 8 || st.run.still > 0f)) Snd.FLUTTER else if ((e is Event.Found || e is Event.Zipped || e is Event.Waved) && st.run.still > 0f) null else sound(e))?.let { waiting += Triple(t.clock, n, it) } }
            waiting.removeAll { (at, _, s) -> (0..6).any { s === Word.WHOOP.by(it) } && (0..6).any { (t.desk.last[Word.WHOOP.by(it)] ?: -9f) > at - 1.2f } } // three voices are enough
            waiting.removeAll { (at, _, s) -> s !is Snd && at - (t.desk.last[Snd.HAIL] ?: -9f) in 0f..Snd.HAIL.seconds } // nobody talks while Hob calls (Director.emit)
            waiting.removeAll { (at, _, s) -> s.rest > 0f && t.desk.last[s].let { it != null && it < at && at - it < s.rest } } // it was heard a short while ago
            waiting.removeAll { (at, n, s) -> val h = t.desk.last[s]; (h != null && h > at - (if (s === Snd.RUSH) 1.4f else if (s === Snd.SNAP) 5f else 0.6f)) || (t.clock - at > 1.5f).also { if (it) silent.merge("$n (${s.label}) on $id at %.1f, heard then: ".format(at) + t.desk.plays.filter { p -> p.first in at - 1.5f..at + 1.5f }.joinToString { p -> "%.1f ${p.second.label}".format(p.first) }, 1, Int::plus) } }
        }
        stay(st, take, 14f)
        // The summit's own bars, and the pastimes: never two within four seconds.
        val won = st.run.result?.dusk == false; val p = Piece.of(id); if (won && (p != null && p !in take.deck.struck || Piece.UP in take.deck.struck || id == 8 && Piece.LIGHT !in take.deck.struck)) scenes += "$id ${if (gaze) "by looks" else "by hand"}: ${take.deck.struck}"
        pastimes += take.desk.idles.size; take.desk.idles.zipWithNext().filter { (x, y) -> y.first - x.first < 3.98f }.forEach { near += "$id: $it" }; println("  they ask for a hand at: " + take.desk.plays.filter { x -> x.second.label.startsWith("ask_") }.joinToString { x -> "%.1f ${x.second.label.drop(4)}".format(x.first) }); println("  pastimes heard: " + take.desk.idles.joinToString { "%s %.0f".format(it.second.label, it.first) } + "; bars: ${take.deck.struck}")
        for ((s, n) in take.desk.count) sounds.merge(s, n, Int::plus); most = maxOf(most, take.desk.most)
        println("expedition $id ${if (gaze) "by looks" else "by hand"}, $skill: %.0f s, ${take.desk.count.size} different sounds, ${take.desk.count.values.sum()} in all, at most ${take.desk.most} at once, ${take.desk.stolen} dropped; music ${take.log.filter { it.second.startsWith("music") }.joinToString { "%s %.0f".format(it.second.drop(7), it.first) }}".format(st.run.time))
    }
    val hand = Take(quiet = true); aloft(hand); val on = listOf(Snd.OH, Snd.KISS, Snd.APPLAUSE, Snd.SNORE, Snd.DREAM); val mute = on.filter { it !in hand.desk.count }; println("on the hand: " + hand.log.filter { it.second.startsWith("sound") }.joinToString { "%.1f %s".format(it.first, it.second.substring(7)) } + "; not heard: ${mute.map { it.label }}"); check(mute.isEmpty())
    println("events: " + events.entries.joinToString { "${it.key} ${it.value}" })
    val all = Event::class.java.declaredClasses.map { it.simpleName }.filter { it.isNotEmpty() && it != "Companion" }; println("events that never came: " + (all - events.keys).joinToString())
    println("states: ${states.keys.joinToString()}; never: ${(ClimberState.values().map { it.name } - states.keys).joinToString()}")
    println("sounds never heard: " + (SOUNDS - sounds.keys).joinToString { it.label }); println("silent events: $silent"); println("pastimes: $pastimes, two within 4 s: $near; summits without their bars: $scenes"); check(silent.isEmpty() && near.isEmpty() && scenes.isEmpty() && pastimes > 0)
}

private fun sound(e: Event): Sound? = when (e) {
    is Event.Grabbed -> Snd.GRAB; is Event.DryClick -> Snd.DRY; is Event.Tied -> if (e.tie == Tie.Peg) Snd.KNOCK else Snd.CLINK; is Event.Recoiled -> Snd.RECOIL; is Event.TooSteep -> Snd.GROAN; is Event.TakenBack -> Snd.TAKEBACK
    is Event.SteppedOn -> Snd.SNAP; is Event.FlagShown -> Snd.FLUTTER; is Event.FlagPlanted -> Snd.HORN; is Event.GustWarn -> Snd.RUSH; is Event.GustBlow -> Snd.GUST; is Event.GustEnd -> null; is Event.Slipped -> Snd.YELP
    is Event.Rescued -> Word.THANKS.by(e.climber); is Event.Fell -> Snd.TUMBLE; is Event.Waved -> Word.HELLO.by(e.climber); is Event.DuskWarn -> Snd.BELL; is Event.Done -> if (e.result.dusk) Snd.GENTLE else Word.JOY.by(0)
    is Event.Zipped -> Word.WHOOP.by(e.climber); is Event.Caught -> Snd.PAT; is Event.SteppedOnPalm -> Snd.PAT; is Event.SteppedOffPalm -> Snd.PAT; is Event.Ice -> arrayOf(Snd.ICE_GROAN, Snd.ICE_CRACK, Snd.ICE_FALL)[e.stage]
    is Event.Hauled -> if (e.up) Snd.RATCHET else Snd.SLIPBACK; is Event.Wasted -> Snd.TICK; is Event.Found -> Snd.FOUND; is Event.HobFound -> Snd.WHISTLED
}

/** hand.wav. On its own, so that its minutes are let go of again. */
/** The whole game as one player has it, from the six on the open hand to seven for tea: its log, as a run on the emulator would have written it, to [to]. */
private fun whole(to: String) {
    val said = StringBuilder("12-24 12:00:00.000  1  1 I SmallExpedition: music: plays\n"); lateinit var t: Take; val rocks = HashMap<Int, Massif>()
    fun say(s: String) { said.append("12-24 12:%02d:%06.3f  1  1 I SmallExpedition: ".format(java.util.Locale.ROOT, (t.clock / 60).toInt(), t.clock % 60)).append(s).append('\n') }
    t = Take(quiet = true, told = { say(it) }); t.head.at = P3(0f, 0.45f, 0.75f); hand(t); t.director.quiet()
    for (id in 1..8) { say("whole: expedition $id"); val st = play(id, false, Skill.average, t, 1, rocks, rise = true) { _, _, _ -> }; stay(st, t, if (id == 8) 24f else 12f); if (id < 8) { t.director.sink(); stay(st, t, 0.45f); t.director.quiet(); repeat(54) { t.director.whirl(DT); t.frame() } } }
    File(to).writeText(said.toString()); println("whole: %.1f s, ${t.desk.plays.size} sounds".format(java.util.Locale.ROOT, t.clock))
}

private fun opening(dir: File, rocks: HashMap<Int, Massif>) {
    val o = Take(); o.head.at = P3(0f, 0.45f, 0.75f); hand(o); o.director.quiet()
    // And the first mountain, with nobody who takes the rope that Ada holds up.
    val lazy = Stage(Pages.all.first(), rocks.getOrPut(1) { Massif(Pages.all.first().level) }).run; o.rise(lazy); repeat(60 * 14) { lazy.step(DT); o.climb(lazy, emptyList()); o.frame() }
    println("hand: " + o.desk.plays.filter { it.second.seam == 0f }.joinToString { "%.1f ${it.second.label}".format(it.first) }); wav(File(dir, "hand.wav"), o.strip(0f, o.clock)); o.done()
}

/** The room as design/across-the-room.md has it, made up, for nobody plays it yet: lines over floor and furniture, three flags (2.5, 4.5, 6.5 s), a rope carried over (10 to 13 s), six who slide. Only measured. */
private fun room(dir: File) {
    val t = Take(); t.head.at = P3(0f, 1.2f, 0f)
    val w = object : Wayfare { var c = 0f; val spots = listOf(P3(-0.8f, 0.5f, -1.2f), P3(0.9f, 0.4f, -1.4f), P3(1.8f, 0.8f, 0.3f)); fun k(a: Float, b: Float) = ((c - a) / (b - a)).coerceIn(0f, 1f)
        override val lines get() = if (c < 7.5f) 0.35f + 0.6f * abs(kotlin.math.sin(c * 1.1f)) else 0f; override val linesAt get() = P3(1.5f * kotlin.math.sin(c * 0.8f), 0f, -1.2f)
        override val places get() = if (c < 2.5f) 0 else if (c < 4.5f) 1 else if (c < 6.5f) 2 else 3; override val placeAt get() = if (tied) spots[1] else spots[(places - 1).coerceAtLeast(0)]; override val looked get() = c > 7.8f
        override val ropeAt get() = if (c in 10f..13f) spots[0] + (spots[1] - spots[0]) * k(10.2f, 12.6f) else null; override val ropeLong get() = 1.8f * k(10.2f, 12.6f); override val tight get() = k(11.4f, 13f); override val tied get() = c > 13f
        override fun slides(who: Int): P3? { val x = k(14f + 0.55f * who, 15.5f + 0.55f * who); return if (who > 5 || x <= 0f || x >= 1f) null else spots[0] + (spots[1] - spots[0]) * (x * x) } }
    for (i in 0 until 60 * 20) { w.c = i * DT; t.director.title(DT); t.director.across(DT, w, i == 0 || i == 600); t.frame() }
    println("room: " + t.desk.plays.filter { it.second.seam == 0f }.joinToString { "%.1f ${it.second.label}".format(it.first) }); wav(File(dir, "room.wav"), t.strip(0f, t.clock)); t.done()
}

private fun mix(dir: File) {
    dir.mkdirs(); val rocks = HashMap<Int, Massif>()
    // The sounds and their levels as they are now, for the table.
    val sfx = File(dir.parentFile, "sfx").apply { mkdirs() }; val sheet = StringBuilder("file,level,loop,seconds\n")
    for (s in SOUNDS) { File(sfx, "${s.label}.wav").writeBytes(Store.wav(s.render())); sheet.append("${s.label},${s.level},${if (s.seam > 0f) 1 else 0},${s.seconds}\n") }
    File(dir.parentFile, "sfx.csv").writeText(sheet.toString())
    opening(dir, rocks); room(dir)
    // What the music box says of Hob as each find is held up, one after another, and the tune whole when he is found.
    val k = Take(); val from8 = ArrayList<Float>(); k.director.title(DT); k.deck.cue(9999f); repeat(60) { k.frame() }
    for (p in (1..7).map { Piece.of(it)!! } + Piece.HOB) { k.deck.strike(p, 0.5f); from8 += k.clock + 0.5f; repeat(((if (p == Piece.HOB) 4.5f else 3.1f) * 60).toInt()) { k.frame() }; k.deck.strike(null, 0f); repeat(45) { k.frame() } }
    println("finds: " + from8.joinToString { "%.1f".format(it) }); wav(File(dir, "finds.wav"), k.strip(0f, k.clock)); k.done()
    // A minute with all that a day has: from the second rope of expedition 2 on, with the ride home on the wire.
    val y = Take(); val two = play(2, false, Skill.average, y, 1, rocks) { _, _, _ -> }; if (y.clock < 48f) stay(two, y, 48f - y.clock); println("climb: " + said(y, 0f, y.clock)); wav(File(dir, "climb.wav"), y.strip(maxOf(0f, y.clock - 60f), 60f)); y.done()
    // The first expedition: the title, the camp, the climb and what comes after, as long as it takes.
    val a = Take(); a.head.at = P3(0f, 0.45f, 0.75f)
    repeat(60 * TITLE) { a.director.title(DT); a.frame() }
    val st = play(1, false, Skill.average, a, 1, rocks) { _, _, _ -> }
    if (a.clock < 90f) stay(st, a, 90f - a.clock)
    println("first: title 0 to $TITLE s, climb done at %.0f s; %s".format(TITLE + (st.run.result?.seconds ?: 0f), said(a, 0f, 90f))); wav(File(dir, "first.wav"), a.strip(0f, 90f)); a.done()
    // The storm: the minute of expedition 8 with the most of it.
    val b = Take(); val gusts = ArrayList<Float>(); val from = ArrayList<Float>()
    play(8, false, Skill.average, b, 1, rocks) { s, bot, t -> if (Mood.sky(s.run) == Sky.Storm) from += t.clock; for (e in bot.fresh) if (e is Event.GustWarn || e is Event.GustBlow || e is Event.Slipped || e is Event.Rescued || e is Event.Hauled) gusts += t.clock }
    val best = from.filter { it + 60f <= b.clock }.maxByOrNull { f -> gusts.count { it in f..f + 58f } } ?: from.first()
    println("storm: from %.0f s of expedition 8 (storm from %.0f to %.0f s); %s".format(best, from.first(), from.last(), said(b, best, best + 60f))); b.save(dir, "storm", best, 60f)
    // The morning after it: from 6 s before the flag on the summit to 14 s after the light has reached the camp.
    val dawn = b.log.first { it.second == "music: dawn" }.first; wav(File(dir, "dawn.wav"), b.strip(dawn - 6f, 6f + DAWN + 14f)); b.done(); println("dawn: the flag at 6.0 s, the light at the camp at %.1f s".format(6f + DAWN))
    // Every summit: the last flag, the fanfare, the scene's own bars and the theme after them; 8 as long as they sing.
    for (id in 1..8) {
        val t = Take(); val s = play(id, false, Skill.average, t, 1, rocks) { _, _, _ -> }; stay(s, t, if (id == 8) 52f else 20f); val end = t.log.first { it.second == "music: Summit" }.first
        val at = t.log.firstOrNull { it.second.startsWith("music: scene") }; println("summit $id: ${at?.second} at %.1f s of the file".format((at?.first ?: 0f) - end + 1f)); wav(File(dir, "summit$id.wav"), t.strip(end - 1f, if (id == 8) 50f else 17f)); t.done()
    }
    // The pastimes one by one, as loud as in the game, over the camp's air and its one voice.
    val c = Take(); c.head.at = P3(0f, 0.45f, 0.75f); val page = Pages.all.first(); val run = Stage(page, rocks.getOrPut(1) { Massif(page.level) }).run; var next = 0
    while (c.clock < 3.5f * (Idle.values().size + 1)) { run.step(DT); c.director.climb(run, emptyList(), DT); if (next < Idle.values().size && c.clock >= 3f + 3.5f * next) { val x = Idle.values()[next++].snd; c.desk.play(x, x.level, 0f, 1f, 0, false, 9) }; c.frame() }
    println("pastimes: " + Idle.values().withIndex().joinToString { (i, x) -> "%.1f ${x.snd.label}".format(3f + 3.5f * i) }); wav(File(dir, "pastimes.wav"), c.strip(0f, c.clock)); c.done()
    // The small stories, one after another: each at its own seconds, spoken by whom it is told of.
    val v = Take(quiet = false); val told = ArrayList<Pair<Float, () -> Unit>>(); val names = ArrayList<String>(); var due = 1f
    fun tell(x: Tale, who: Int) { names += "%.1f $x".format(due); for (y in x.beats) { val snd = y.snd ?: y.word!!.by(who); told += due + y.at to { v.desk.play(snd, snd.level * y.gain, 0f, y.rate, 0L, false, 9) } }; due += x.beats.last().at + 1.8f }
    listOf(Tale.Down to 3, Tale.Push to 1, Tale.Pushed to 4, Tale.Brink to 4, Tale.Post to 4, Tale.Wild to 4).forEach { tell(it.first, it.second) }
    names += "%.1f cap".format(due); told += due to { v.desk.play(Snd.FLIT, Snd.FLIT.level, 0f, 1f, 0L, false, 9) }; told += due + 1.4f to { v.desk.play(Snd.PAT, Snd.PAT.level * 0.6f, 0f, 1.3f, 0L, false, 9) }; due += 3f
    listOf(Tale.Stamp to 2, Tale.Ear to 2, Tale.Alarm to 2, Tale.Gape to 0, Tale.Phew to 0, Tale.King to 5, Tale.Heft to 1, Tale.Eek to 0, Tale.Slips to 6).forEach { tell(it.first, it.second) }
    while (v.clock < due) { while (told.isNotEmpty() && v.clock >= told[0].first) told.removeAt(0).second(); v.director.title(DT); v.frame() }
    println("stories: " + names.joinToString()); wav(File(dir, "stories.wav"), v.strip(0f, v.clock)); v.done()
    val q = Take(); aloft(q); println("palm: " + said(q, 0f, q.clock)); wav(File(dir, "palm.wav"), q.strip(0f, q.clock)); q.done()
    // From the start: the title, the camp being put down, the first mountain rising, and the climb, to the end of the first minute.
    val d = Take(); d.head.at = P3(0f, 0.45f, 0.75f); repeat(60 * 4) { d.director.title(DT); d.director.whirl(DT); d.frame() }
    camp(d)
    d.director.quiet()
    val first = play(1, false, Skill.average, d, 1, rocks, rise = true) { _, _, _ -> }; if (d.clock < 60f) stay(first, d, 60f - d.clock)
    println("launch: title 0 to 4 s, the six at the tent, carried at 12, put down at 14.5, they wait, 17.5 the mountain comes (a gasp), stands at 20.5 s; " + said(d, 0f, 60f)); d.save(dir, "launch", 0f, 60f); d.done()
    // Not to be listened to, only measured: the clumsy one lets them fall, and they call.
    val w = Take(); play(4, true, Skill.clumsy, w, 1, rocks) { _, _, _ -> }; println("trouble: " + w.desk.plays.filter { it.second !in PLAIN || it.second === Snd.STRAIN }.joinToString { "%.1f ${it.second.label}".format(it.first) }); w.save(dir, "trouble", 0f, w.clock)
    // Three quarters of a minute of it, where they call most, in the wind.
    val cries = w.desk.plays.filter { it.second === Snd.CALL || it.second === Snd.YELP }.map { it.first }; check(cries.size > 3) { "help: nobody calls in expedition 4 any more, take another" }; val a0 = cries.filter { it + 40f <= w.clock }.maxByOrNull { c -> cries.count { it in c..c + 38f } } ?: 5f
    println("help: calls at " + cries.filter { it in a0 - 5f..a0 + 40f }.joinToString { "%.1f".format(it - a0 + 5f) }); wav(File(dir, "help.wav"), w.strip(maxOf(0f, a0 - 5f), 45f)); w.done()
    // The eighth, whole.
    val e = Take(); val s = play(8, false, Skill.careful, e, 1, rocks, rise = true) { _, _, _ -> }; stay(s, e, 24f); println("expedition8: " + said(e, 0f, e.clock)); e.save(dir, "expedition8", 0f, e.clock); e.done()
    // Next: from the summit of the first to the camp of the second, nine tenths of a second of snow between them (view/Between.kt).
    val h = Take(); val one = play(1, false, Skill.average, h, 1, rocks) { _, _, _ -> }; stay(one, h, 12f); val at = h.clock; h.director.sink(); stay(one, h, 0.45f); h.director.quiet(); repeat(54) { h.director.whirl(DT); h.frame() }
    val up = h.clock; play(2, false, Skill.average, h, 1, rocks, rise = true) { _, _, _ -> }; println("change: goes at 5.0 s, the next comes at %.1f s, stands at %.1f s".format(up - at + 5f, up - at + 8f)); h.save(dir, "change", at - 5f, 20f)
}
private const val TITLE = 12
/** Seconds from the last flag to the card: CARD_AFTER in play/Climb.kt. */
private const val CARD = 5.6f
/** Seconds the band's work lies ahead of the ear. */
private const val LATE = (Fader.AHEAD / FRAME) * DT

private fun said(t: Take, a: Float, b: Float) = t.log.filter { it.first in a..b && !it.second.startsWith("wind: N") }.joinToString("; ") { "%.0f %s".format(it.first - a, it.second.substringBefore(": near").substringBefore(", pan")) }

internal fun wav(f: File, x: FloatArray, tell: Boolean = true) {
    val top = x.maxOf { abs(it) }; if (tell) println("${f.name}: peak %.1f dBFS, %.1f s".format(20 * Math.log10(top.toDouble()), x.size / 2f / RATE))
    val d = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    d.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(RATE).putInt(RATE * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(x.size * 2)
    for (v in x) d.putShort((v.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
    f.writeBytes(d.array())
}
