package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.sim.Target
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Where the sounds come out: the app's SoundPool ([Box]), or a file on the PC (tools/studio/audio_listen.kt). Streams are 0 when nothing played. */
internal interface Speaker {
    /** Whether [sound] can be played now. */
    fun ready(sound: Sound): Boolean
    /** [pan] -1 left .. 1 right, [rate] 0.5..2; skipped if the same sound began less than [gapMs] ago. */
    fun play(sound: Sound, volume: Float, pan: Float, rate: Float, gapMs: Long, loop: Boolean, priority: Int): Int
    fun volume(stream: Int, volume: Float, pan: Float)
    fun rate(stream: Int, rate: Float)
    fun stop(stream: Int)
}

/** Where the player's head is and the way it faces: yaw 0 along -z, positive to the left. */
internal interface Ear { val x: Float; val y: Float; val z: Float; val yaw: Float }

/** The music, as the game's thread sees it. */
internal interface Player {
    /** Times the theme has gone round since the last [cue]. */
    val pass: Int
    /** Silence, within a few times [hush] seconds, and in [wait] seconds the theme from its first bar. [over]: how a recording gives way to the next. */
    fun cue(wait: Float, hush: Float = Band.HUSH, over: Handover = Handover.Wait)
    /** [p] once over the silent theme, its second 0 in [wait] seconds; null: whatever piece plays ends. */
    fun strike(p: Piece?, wait: Float)
    /** Once a frame: how loud each part should be, and all of it. */
    fun feed(gains: FloatArray, level: Float)
    /** The recording that should play instead of the parts, [gain] 0..1 loud. */
    fun record(r: Record, gain: Float) {}
}

/**
 * Decides what is heard: every event and state of sim/Api.kt becomes a sound from its place, the music follows the game, and
 * what matters more pushes the rest down (design/sound-sheet.md). Plain Kotlin, one thread. Its clock is the [dt] it is given,
 * so what waits to sound waits while the menu is open.
 */
internal class Director(private val out: Speaker, private val ear: Ear, private val music: Player, private val log: (String) -> Unit) {
    private val heard = BooleanArray(SOUNDS.size)
    private val missed = BooleanArray(SOUNDS.size)
    /** Seconds since the start, over all climbs; when each sound was last heard, by it; which take of it that was; how often in this climb. */
    private var age = 0f; private val heardAt = FloatArray(SOUNDS.size) { -99f }; private val taken = IntArray(SOUNDS.size); private val times = IntArray(SOUNDS.size)
    private var cheered = 0
    private val rnd = Random(SEED)
    private val tuning = Tuning()

    private val bed = Held(Snd.BED); private val ridge = Held(Snd.RIDGE)
    private val payout = Held(Snd.PAYOUT); private val near = Held(Snd.WIND); private val body = Held(Snd.WIND)
    private val zip = Held(Snd.ZIPLINE); private val drift = Held(Snd.DRIFT)
    /** The room's own ([across]): beside a climb's, for one may go on while the other begins. */
    private val lines = Held(Snd.CONTOUR); private val hum = Held(Snd.HUM); private val long = Held(Snd.PAYOUT); private val over = Held(Snd.ZIPLINE); private var wayside = false

    private var seen: Run? = null
    private var clock = 0f
    /** Where the player faced when the camp was placed: a gust's side is meant from there. */
    private var baseYaw = 0f
    private var bellIn = BELL_FIRST
    private var pulling = false; private var wasTaut = false; private var length = 0f; private var speed = 0f
    private var windStage = GustStage.None; private var windSide = -1; private var creakIn = 0f
    private var stepIn = 0f; private var stepNext = 0
    private val roped = BooleanArray(MOST); private val trodden = FloatArray(MOST); private val callAt = FloatArray(MOST)
    /** What each was doing a frame ago, and where. */
    private val was = arrayOfNulls<ClimberState>(MOST); private val from = arrayOfNulls<P3>(MOST); private val sat = BooleanArray(MOST)
    private var wooden = false; private var wasAt: P3? = null; private var gliding = false; private var unsteadyAt = 0f; private var aground = false
    private var party = 0; private val greeted = BooleanArray(MOST); private var worryAt = 0f
    private var zipSpeed = 0f; private var loadIn = 0f; private var tickIn = 0f; private var hauled = 0f; private var haulSpeed = 0f

    private val mood = Mood(); private var scene = Scene.Title
    private var titled = false
    private var duckTo = 1f; private var duckFor = 0f
    /** The summit's scene that has begun, 0 none yet; when its own bars end. */
    private var found = 0; private var barsTill = 0f; private var upAt = 0f
    /** Hob has just been found: until then all stands still; they are with him; when he whistles again meanwhile. When he whistles next from far off. */
    private var stillTill = 0f; private var met = true; private var hobAt = 0f; private var talksAt = 0f; private var whistleIn = WHISTLE_FIRST
    /** One mountain is gone and the next not there; the sound of the one that rises, and whether it stands. */
    private var whirling = false; private var whirled = 0f; private var rising = 0; private var risen = false
    /** The next gust has been heard coming; where a rope was held in this one. */
    /** With this frame's flag something was found. */
    private var finds = false
    private var rushed = false; private var strained: P3? = null
    /** How far each was in their pastime a frame ago, and which; the one that is heard, whose it is, and when the next may be. */
    private val idleT = FloatArray(MOST); private val idles = arrayOfNulls<Idle>(MOST); private var idleStream = 0; private var idleWho = 0; private var idleLeft = 0f; private var idleAt = 0f

    /** A sound waiting its turn. [who]: from that climber, wherever they are by then; else from the place. */
    private class Later { var due = -1f; var snd: Sound = Snd.STEP; var rate = 1f; var gain = 1f; var who = -1; var must = false; var placed = false; var x = 0f; var y = 0f; var z = 0f }
    private val later = Array(WAITING) { Later() }

    /** A whoop that travels with the one who gives it. */
    private class Ride { var stream = 0; var who = 0; var wait = 0f; var level = 0f; var rate = 1f; var left = 0f; var far = 0f; var closing = 0f }
    private val rides = Array(RIDES) { Ride() }

    /** Once a frame in a climb. [show]: what the figures do besides. */
    fun climb(run: Run, events: List<Event>, dt: Float, show: Show? = null) {
        if (run !== seen) begin(run)
        shown = show
        clock += dt; age += dt; lit += dt
        if (run.still > 0f) stillTill = clock + run.still
        if (run.climbers.size > party) joined(run)
        finds = false; for (i in events.indices) if (events[i] is Event.Found) finds = true
        for (i in events.indices) hear(run, events[i])
        if (run.still > 0f && !met && clock >= hobAt) { hobAt = clock + HOB_AGAIN; after(0f, Snd.WHISTLED, 0.92f, 0.9f, null, HOB) }
        waiting(run)
        if (!risen && run.time > 0f) { risen = true; if (clock < RISEN - 0.4f) out.volume(rising, 0f, 0f) } // the short rise, after a Restart
        rope(run, dt)
        wind(run, dt)
        haul(run, dt)
        feet(run, dt)
        load(run, dt)
        party(run)
        whistle(run, dt)
        palm(run, dt)
        riders(run, dt)
        val hanging = run.result == null && calls(run)
        val wasted = ticks(run, dt)
        drift.feed(dt, 0f, glide = 0.35f); air(dt, run.daylight, run.gust.stage == GustStage.None)
        if (show != null) { hailed(show); offer(run, show, hanging); idle(run, show, dt, hanging || wasted); scene(run, show)
            val cue = run.cue; val flat = cue != null && cue.kind == CueKind.GhostHand && cue.flat && cue.to != null; val s = cue?.strength ?: 0f; val busy = hanging || clock < stillTill || clock < barsTill
            var asks = false; var glad = false; for (i in 0 until HOB) when (show.tale(i)) { Tale.Please -> asks = true; Tale.Hooray -> glad = true; else -> {} }
            val near = flat && s <= 0f && glad; taleside.cheers = near; pleading.step(dt, flat && asks, s, near, busy || run.gust.stage == GustStage.Blow)
            taleside.step(dt, show, busy)
            palmside.step(dt, show, hanging || wasted || run.gust.stage != GustStage.None || clock < stillTill || clock < barsTill || idleStream != 0) }
        if (upAt > 0f && clock >= upAt) { upAt = 0f; if (found == 0 && run.result != null) music.strike(Piece.UP, UP_AT) }
        val high = if (clock < stillTill) 0f else Mood.height(run); val storm = Mood.sky(run) == Sky.Storm
        ridge.feed(dt, Snd.RIDGE.level * (if (storm) 0.35f + 0.65f * high else high * high) * (if (windStage == GustStage.None) 1f else 0.3f), 0f, 0.82f + 0.36f * high, if (clock < stillTill) 0.15f else 1.2f)

        mood.climb(run, music.pass, found)
        if (mood.scene != scene) { scene = mood.scene; log("music: $scene") }
        var k = when (windStage) { GustStage.None -> 1f; GustStage.Warn -> 0.75f; GustStage.Blow -> 0.4f }
        if (hanging) k = min(k, 0.55f)
        if (wasted) k = min(k, 0.6f)
        if (duckFor > 0f) { duckFor -= dt; k = min(k, duckTo) }
        // They hold their breath with Bram: the music too, and behind the mitten there is nothing at all.
        val n = taleside.nose; if (n >= 0f) { k = min(k, if (n < NOSED) 1f - 0.6f * n / NOSED else if (n < RELIEVED) 0.06f else 0.4f); if (n > NOSED + 0.05f && n < RELIEVED - 0.05f) alone = maxOf(alone, clock + dt) }
        music.record(mood.record, mood.recordGain); music.feed(mood.gains, Mix.music * k)
    }

    /** The card is laid down. The scene's last bars are heard out under it; called up early, by a pinch, it cuts them short and brings the theme. */
    fun card() {
        emit(Snd.PAPER, Snd.PAPER.level, 0f, 1f); duck(0.7f, 0.5f)
        if (barsTill - clock > CARD_WAITS) { barsTill = 0f; music.strike(null, 0f); music.cue(CARD_THEME) }
    }

    /** What was found is stamped on the photograph, now. */
    fun stamped() { emit(Snd.SEAL, Snd.SEAL.level, 0f, 1f) }

    /** The mountain goes down, and until the next climb begins snow whirls where it stood ([whirl]). */
    fun sink() {
        whirling = true; emit(Snd.SINK, Snd.SINK.level, 0f, 1f); for (l in later) l.due = -1f
        music.strike(null, 0f); music.cue(NEVER, over = Handover.Fade); log("sound: the mountain sinks") // still to be heard when the next climb's recording comes in
    }

    /** Once a frame, always: heard only between [sink] and the next climb. */
    fun whirl(dt: Float) {
        if (!whirling || seen != null) return
        whirled += dt; age += dt; air(dt, 1f, false)
        near.feed(dt, Snd.WIND.level * 0.30f, 0.55f * sin(whirled * 2.1f), 0.92f + 0.10f * sin(whirled * 1.3f), 0.25f)
        music.feed(mood.gains, Mix.music)
    }

    private val tentside = Tentside { snd, p, rate, gain -> play(snd, p, rate, gain) }

    /** The figures of this frame. */
    private var shown: Show? = null
    private val palmside = Palmside { snd, who, rate, gain -> seen?.let { r ->
        val c = r.climbers.getOrNull(who)?.at; val p = (if (snd === Snd.OH) r.palm?.at else null) ?: c ?: return@let
        if (snd === Snd.PAT) boot(r, p, rate, gain) else { play(snd, p, rate, gain); idleAt = maxOf(idleAt, clock + IDLE_GAP) }
    } }

    private val pleading = Pleading { word, who, wait, gain -> after(wait, word.by(who), 1f, gain, null, who, true) }
    /**
     * The hand of light (view/Guide.kt) has appeared at [at], or, [steps], the climber of light steps on its palm: once each time it comes, not in every round. The same hand is not heard again
     * within [LIGHT_REST] seconds, for a hint blinks while the player tries.
     */
    fun light(at: P3, steps: Boolean) {
        val k = if (steps) 1 else 0; val now = lit; if (now - litAt[k] < LIGHT_REST && at.to(litBy[k]) < 0.05f) return
        litAt[k] = now; litBy[k] = at; play(if (steps) Snd.LIGHTER else Snd.LIGHT, at, 1f, 1f)
    }
    /** Seconds since this began, whatever goes on: [clock] starts anew with each mountain. */
    private var lit = 0f; private val litAt = FloatArray(2) { -99f }; private val litBy = Array(2) { P3.ZERO }

    private val taleside = Taleside({ snd, p -> play(snd, p) }) { snd, who, rate, gain -> seen?.climbers?.getOrNull(who)?.at?.let { play(snd, it, rate, gain); idleAt = maxOf(idleAt, clock + IDLE_GAP) } }

    private var step = 0f
    private val roomside = Roomside({ snd, p, rate, gain -> play(snd, p, rate, gain) }) { snd, k, p, rate, glide ->
        val h = when (snd) { Snd.CONTOUR -> lines; Snd.HUM -> hum; Snd.PAYOUT -> long; else -> over }
        h.feed(step, if (p == null) 0f else snd.level * k * nearness(p.x, p.y, p.z), if (p == null) 0f else panOf(p.x, p.z), rate, glide)
    }

    /** Once a frame while the room is looked at, or a rope goes across it, beside [title] or [climb]; [fresh]: another scan or another rope. */
    fun across(dt: Float, way: Wayfare, fresh: Boolean) { if (fresh) roomside.reset(way); wayside = true; step = dt; roomside.step(dt, way) }

    /** Once a frame while the six are at the folded tent, also while the mountain rises already; [fresh]: another tent, they greet again. */
    fun camp(dt: Float, camp: Camp, fresh: Boolean) { if (fresh) tentside.reset(); tentside.step(dt, camp)
        if (seen != null) return // the mountain comes, and [climb] lets it go
        // As it is seen to swell and to breathe (view/Swell.kt).
        val w = tentside.waits; val p = camp.at(0); val full = 1f - exp(-w.coerceAtLeast(0f) / 2.2f)
        drift.feed(dt, if (w < 0f) 0f else Snd.DRIFT.level * (0.25f + 0.75f * full) * (0.8f + 0.2f * sin(TAU * (w - 0.42f) / BREATH)), if (p == null) 0f else panOf(p.x, p.z), 0.80f + 0.45f * full, 0.25f) }

    /** Once a frame at the title, and in front of the folded tent. */
    fun title(dt: Float) {
        if (whirling) { whirling = false; near.stop() }
        age += dt; lit += dt; air(dt, 1f, true)
        ridge.feed(dt, 0f, glide = 0.5f)
        mood.title(); scene = Scene.Title
        if (!titled) { titled = true; music.strike(null, 0f); music.cue(0f, over = Handover.Over) }
        music.record(mood.record, mood.recordGain); music.feed(mood.gains, Mix.music * (1f - HOLDS * tentside.hush))
    }

    /** The climb ends or the scene goes: loops stop. The music goes on into whatever comes next, and stops by itself if nothing does. */
    fun quiet() {
        if (seen != null) { log("sound: heard in this climb: " + SOUNDS.filter { times[it.slot] > 0 }.joinToString { "${it.label} ${times[it.slot]}" }); times.fill(0) }
        bed.stop(); ridge.stop(); payout.stop(); near.stop(); body.stop(); zip.stop(); drift.stop(); lines.stop(); hum.stop(); long.stop(); over.stop()
        for (l in later) l.due = -1f
        for (r in rides) { out.stop(r.stream); r.stream = 0; r.wait = 0f }
        seen = null; stillTill = 0f; shown = null
    }

    private fun begin(run: Run) {
        run.level?.let { if (it.id == 0) mood.mountain(it.seed) }
        pleading.reset(); seen = run; clock = 0f; cry = 0f; snapAt = -9f; strode = 0; offers = false; offerAt = 0f; offered = 0; baseYaw = 0f; whirling = false; whirled = 0f; stillTill = 0f; barsTill = 0f; upAt = 0f; whistleIn = WHISTLE_FIRST; strained = null; met = true; hailT = -1f; alone = 0f; notches = 0; greets = false; palmside.reset(); taleside.reset()
        rising = emit(Snd.RISE, Snd.RISE.level, 0f, 1f); risen = false
        pulling = false; wasTaut = false; speed = 0f; creakIn = 0f; stepIn = 0f
        trodden.fill(0f); roped.fill(false); callAt.fill(0f); was.fill(null); from.fill(null); greeted.fill(false)
        party = run.climbers.size; worryAt = 0f; zipSpeed = 0f; loadIn = 2f; tickIn = 0f; hauled = 0f; haulSpeed = 0f
        wooden = false; wasAt = null; gliding = false; unsteadyAt = 0f; aground = false
        titled = false; duckFor = 0f; found = 0; idles.fill(null); idleT.fill(0f); idleStream = 0; idleAt = 0f; music.strike(null, 0f); music.cue(RISEN, over = Handover.Over) // the title's tune goes while the climb's recording comes in; the band alone starts at its first bar, when the mountain stands
        for (l in later) l.due = -1f
    }

    private fun hear(run: Run, e: Event) {
        when (e) {
            is Event.Grabbed -> play(Snd.GRAB, e.at, when (e.target) { Target.Anchor -> 1f; Target.Rope, Target.Basket -> 0.8f; Target.Climber -> 1.25f })
            is Event.DryClick -> play(Snd.DRY, e.at)
            is Event.Tied -> {
                if (e.tie == Tie.Peg) { play(Snd.KNOCK, e.at); after(0.15f, Snd.CLINK, 1.1f, 1f, e.at) }
                else play(Snd.CLINK, e.at, if (e.tie == Tie.Catch) 0.9f else 1f)
                if (e.steep) after(0.25f, Snd.CREAK, 0.8f, 1f, e.at)
            }
            is Event.Recoiled -> play(Snd.RECOIL, e.at)
            is Event.TooSteep -> { play(Snd.GROAN, e.at); worry(e.climber, 0.5f) }
            is Event.TakenBack -> play(Snd.TAKEBACK, e.at)
            is Event.SteppedOn -> snap(e.at)
            is Event.FlagShown -> play(Snd.FLUTTER, e.at, 1.15f, 0.7f)
            is Event.FlagPlanted -> {
                play(Snd.FLUTTER, e.at)
                when {
                    clock < stillTill -> Unit // Hob
                    run.result?.dusk == false -> Unit // the last flag: Done has the band and the cheers
                    dawn(run) -> { // the storm stops, a breath, and the light comes down; they are quiet about it
                        cheers(run, e.climber, 0.7f, 0.6f, 0.28f, all = true); music.strike(Piece.LIGHT, 0f); music.cue(DAWN, 0.3f); log("music: dawn")
                    }
                    finds -> cheers(run, e.climber, 0.7f) // what lies there is heard instead, and the horn when all are up, a moment later
                    // The horn for a flag after a while; for the next ones, close behind it, the cloth and two glad voices are enough.
                    else -> { if (play(Snd.HORN, e.at) != 0) duck(0.45f, 1.5f); cheers(run, e.climber, 0.45f) }
                }
            }
            is Event.GustWarn -> { windSide = e.side; log("wind: rises from the ${if (e.side < 0) "left" else "right"}, pan %.2f".format(sidePan())); if (!rushed) emit(Snd.RUSH, Snd.RUSH.level, sidePan(), 1f); rushed = false; worry(onRope(run), 0.8f) }
            is Event.GustBlow -> { windSide = e.side; gust = emit(Snd.GUST, Snd.GUST.level, sidePan(), 1f); creakIn = 0.4f }
            is Event.GustEnd -> strained?.let { p -> strained = null; place(Snd.EASE, p.x, p.y, p.z, 1f, 1f); val c = onRope(run); if (c >= 0) after(0.45f, Word.THANKS.by(c), 1f, 0.7f, null, c) } // the wind falls by itself
            is Event.Slipped -> { play(Snd.YELP, e.at, voice(e.climber)); cry = CRY }
            is Event.Rescued -> { say(Word.THANKS, e.climber, e.at); after(0.85f, Word.JOY.by(e.climber), 1f, 0.7f, e.at, e.climber) }
            is Event.Fell -> { play(Snd.YELP, e.at, voice(e.climber) * 0.88f, 0.6f); play(Snd.TUMBLE, e.at) }
            is Event.Waved -> say(Word.HELLO, e.climber, e.at)
            is Event.DuskWarn -> { duck(0.3f, 3f); play(Snd.BELL, e.at); after(1.7f, Snd.BELL, 1f, 0.75f, e.at) }
            is Event.Done -> if (e.result.dusk) { after(0.8f, Snd.GENTLE, 1f, 1f, null); music.cue(DUSK_REST) }
                else { anew(Snd.HORN); play(Snd.HORN, e.at); cheers(run, 0, 0.1f, 0.85f, all = true); if (Mix.music > 0f) { music.strike(null, 0f); upAt = clock + UP_WAITS } else after(1.2f, Snd.WARM, 1f, 1f, null); music.cue(SUMMIT_REST) }
            is Event.Zipped -> { play(Snd.SNAP, e.at); ride(e.climber, e.at, e.last) }
            is Event.Caught -> { play(Snd.PAT, e.at, 0.85f); say(Word.THANKS, e.climber, e.at, 0.25f) }
            is Event.SteppedOnPalm -> {
                val told = shown?.let { palmside.boards(e.climber, it) } == true; if (!told) boot(run, e.at, step(e.climber), 1f)
                if (home(run, e.at)) { palmside.rest(2f); say(if (e.climber == HOB) Word.JOY else Word.THANKS, e.climber, e.at, 0.3f) }
                else if (!told && !greeted[at(e.climber)]) { greeted[at(e.climber)] = true; if (shown?.onHand != null) palmside.word(Word.HELLO.by(e.climber), e.climber, 0.5f) else say(Word.HELLO, e.climber, e.at, 0.3f) }
            }
            is Event.SteppedOffPalm -> { boot(run, e.at, step(e.climber) * 1.25f, 0.6f); if (rnd.nextInt(3) == 0) palmside.word(Word.THANKS.by(e.climber), e.climber, 0.8f) }
            is Event.Ice -> when (e.stage) {
                0 -> { play(Snd.ICE_GROAN, e.at); worry(nearest(run, e.at), 0.7f) }
                1 -> {
                    val last = run.anchors.any { it.at.to(e.at) < 0.01f && it.crack > 0.6f } // the second time: two, and higher
                    play(Snd.ICE_CRACK, e.at, if (last) 1.22f else 0.95f); if (last) after(0.17f, Snd.ICE_CRACK, 1.45f, 1f, e.at); worry(nearest(run, e.at), 0.5f)
                }
                else -> play(Snd.ICE_FALL, e.at)
            }
            is Event.Hauled -> if (e.up) { play(Snd.RATCHET, run.basket?.pulley ?: e.at, 0.88f + 0.4f * (run.basket?.up ?: 0f)); if (shown?.counts == true || run.level?.id == HOB_AT && run.climbers.size > HOB && stands(run.climbers[DOT])) together(run) } else play(Snd.SLIPBACK, e.at)
            is Event.HobFound -> found(run)
            is Event.Wasted -> { tickIn = 0f; ticked = 0 } // [ticks] does the rest; another rope says it again
            is Event.Found -> if (clock >= stillTill) { play(Snd.FOUND, e.at); duck(0.45f, 2f) } // Hob is the find himself
        }
    }

    /** The first onto a rope clips in for all to hear; those behind them quieter, and not all of them. */
    private var snapAt = -9f
    private fun snap(at: P3) {
        val since = clock - snapAt; if (since < SNAPS) return
        must = since >= 4f; if (play(Snd.SNAP, at, 1f, if (since < 4f) 0.8f else 1f) != 0) snapAt = clock; must = false
    }

    private fun duck(to: Float, seconds: Float) { duckTo = if (duckFor > 0f) min(duckTo, to) else to; duckFor = maxOf(duckFor, seconds) }

    private fun say(word: Word, who: Int, at: P3, delay: Float = 0f) = if (delay > 0f) after(delay, word.by(who), 1f, 1f, at, who) else play(word.by(who), at)

    /** One of them is afraid; never two close together, and nobody if [who] is below 0. */
    private fun worry(who: Int, delay: Float) {
        if (who < 0 || clock < worryAt) return
        worryAt = clock + delay + WORRY_GAP
        after(delay, Word.WORRY.by(who), 1f, 1f, null, who)
    }

    /** Somebody on a rope, or -1. */
    private fun onRope(run: Run): Int { val c = run.climbers; for (i in c.indices) if (c[i].rope >= 0) return i; return -1 }

    private fun nearest(run: Run, p: P3): Int {
        var best = -1; var least = 0.15f; val c = run.climbers
        for (i in c.indices) { val d = dist(c[i].at.x - p.x, c[i].at.y - p.y, c[i].at.z - p.z); if (d < least && c[i].state != ClimberState.Tent) { least = d; best = i } }
        return best
    }

    /** Their little voices one after another, [first] first; Hob comes late, as if he had to be asked. Only [all] of them for a summit; else two who were not heard lately. */
    private fun cheers(run: Run, first: Int, delay: Float, gain: Float = 1f, step: Float = CHEER_STEP, all: Boolean = false) {
        for (l in later) if (l.due >= 0f && l.who >= 0 && l.snd === Word.JOY.by(l.who)) l.due = -1f // the last flag ends the climb too: one cheer each
        val n = run.climbers.size; var left = if (all) n else CHEERERS; cheered++
        for (k in 0 until n) {
            val c = if (all || k == 0) (first.coerceAtLeast(0) + k) % n else (first.coerceAtLeast(0) + 1 + (k - 1 + cheered) % (n - 1)) % n
            if (left <= 0) return
            if (all) anew(Word.JOY.by(c)) else if (!rested(Word.JOY.by(c))) continue
            left--
            after(delay + k * step + rnd.nextFloat() * 0.05f + (if (c == HOB) 0.7f else 0f), Word.JOY.by(c), 1f, gain, null, c, all)
        }
    }

    /** This stretch brings the morning after the storm. */
    private fun dawn(run: Run): Boolean {
        val legs = run.level?.legs ?: return false; if (run.leg < 1 || legs.getOrNull(run.leg)?.sky != Sky.Dawn) return false
        for (i in run.leg - 1 downTo 0) legs[i].sky?.let { return it == Sky.Storm }
        return run.level?.sky == Sky.Storm
    }

    /** Ada holds the first rope's end up: she calls the moment it is there, the band steps back for her and nobody else talks. Not taken, she calls again, later each time. */
    private var offers = false; private var offerAt = 0f; private var offered = 0
    private fun offer(run: Run, show: Show, trouble: Boolean) {
        val now = show.offers && run.pull == null && run.result == null
        if (now && !offers && clock > offerAt) { offered = 0; offerAt = clock }
        offers = now; if (!now || trouble || clock < offerAt) return
        val p = run.climbers.getOrNull(0)?.at ?: return
        if (play(Snd.HERE, p) != 0) { duck(0.35f, 1.3f); idleAt = maxOf(idleAt, clock + IDLE_GAP); worryAt = maxOf(worryAt, clock + 1.5f) }
        offered++; offerAt = clock + 5f + 3f * offered
    }

    /** The summit's scene has its own few bars, and the theme after them; without any of its own the theme begins with it. */
    private fun scene(run: Run, show: Show) {
        val s = show.scene
        if (s == 0 || found != 0 || run.result?.dusk != false) return
        found = s; val p = Piece.of(s); val wait = -show.sceneT; barsTill = if (p == null) 0f else clock + wait + p.seconds
        music.strike(p, wait); music.cue(wait + (if (p == null) 0f else p.seconds + AFTER_SCENE))
        // The scenes of Free Climb are glad ones, and loud: three hurrahs from a huddle, or Dot thrown up three times.
        if (s == HURRAH) for (k in 0..3) for (i in 0..(if (k < 3) 1 else 5)) after(wait + 0.62f * (k + 1) + 0.07f * i, Word.JOY.by((k * 2 + i) % 6), 1f, 0.8f, null, (k * 2 + i) % 6, true)
        if (s == TOSS) { for (k in 0..1) after(wait + 0.75f + 0.95f * k, Word.JOY.by(DOT), 1f + 0.05f * k, 1f, null, DOT, true); after(wait + 2.65f, Word.WHOOP.by(DOT), 1f, 1f, null, DOT, true) }
        log("music: scene $s, ${p ?: "the theme"} in %.2f s".format(wait))
    }

    /** One of those who wait does something that can be heard: never two close together, and never while [trouble], wind or a hint wants the ear. */
    private fun idle(run: Run, show: Show, dt: Float, trouble: Boolean) {
        val hint = run.cue.let { it != null && it.kind != CueKind.Coil }
        val hush = trouble || hint || clock < stillTill || run.result != null || run.pull != null || windStage != GustStage.None || run.gust.stage != GustStage.None
        if (hush) idleAt = maxOf(idleAt, clock + IDLE_REST)
        if (idleStream != 0) {
            idleLeft -= dt
            if (idleLeft <= 0f) idleStream = 0 else if (hush || show.idle(idleWho) == null) { out.volume(idleStream, 0f, 0f); idleStream = 0 } // called away
        }
        for (i in 0 until min(run.climbers.size, MOST)) {
            val d = show.idle(i); val t = show.idleT(i); val before = if (d == idles[i] && t >= idleT[i]) idleT[i] else -1f
            idles[i] = d; idleT[i] = t
            if (d == null || hush || clock < idleAt || !(before < d.at && t >= d.at && t < d.at + 0.3f)) continue
            val p = run.climbers[i].at; val n = place(d.snd, p.x, p.y, p.z, 1f, 1f)
            if (n != 0) { idleAt = clock + IDLE_GAP; idleStream = n; idleWho = i; idleLeft = d.snd.seconds }
        }
    }

    private fun at(climber: Int) = climber.coerceIn(0, MOST - 1)
    private fun voice(climber: Int) = VOICE[at(climber)]
    /** A small climber's step is higher, a little. */
    private fun step(climber: Int) = 0.6f + 0.4f * voice(climber)

    /**
     * The seventh is there. All stands still from now on, and while the others come up (4 s at most) he sits and whistles his three notes, the ones that were
     * heard from far off since the first morning. The band is silent: it waits for [found].
     */
    private fun joined(run: Run) {
        party = run.climbers.size; if (party <= HOB) return
        if (run.still <= 0f) { after(0.8f, Word.HELLO.by(HOB), 1f, 1.1f, null, HOB, true); return }
        met = false; talksAt = clock + NEVER; hobAt = clock + 0.35f; for (l in later) l.due = -1f
        near.stop(); body.stop(); duckFor = 0f; music.strike(null, 0f); music.cue(NEVER, 0.12f, Handover.Cut); log("music: all stands still")
    }

    /**
     * Before anybody is with him: he jumps up and calls ([Snd.HAIL]), and for as long as that lasts nobody else speaks; the storm stands back, and goes on. Then the six answer, one after
     * the other. If nobody comes he calls again, every [HAIL_AGAIN] seconds. With the first who is there all stands still, and he whistles: [joined].
     */
    private fun hailed(show: Show) {
        val h = show.hail; val from = if (h >= hailT && hailT >= 0f) hailT else -1f; hailT = h; if (h < HAIL_AT) return
        val k = ((h - HAIL_AT) / HAIL_AGAIN).toInt(); if (from >= HAIL_AT && ((from - HAIL_AT) / HAIL_AGAIN).toInt() == k) return
        val p = show.hob ?: return; play(Snd.HAIL, p, 1f, if (k == 0) 1f else 0.7f); alone = clock + Snd.HAIL.seconds; cry = maxOf(cry, Snd.HAIL.seconds); duck(0.45f, Snd.HAIL.seconds + 0.2f)
        if (k == 0) { log("sound: Hob calls"); for (i in ANSWER.indices) after(Snd.HAIL.seconds + 0.02f + 0.11f * i, Word.JOY.by(ANSWER[i]), 1f, 1f, null, ANSWER[i], true) }
    }
    private var hailT = -1f; private var alone = 0f; private var notches = 0

    /** One notch more, with Hob in the basket: Dot counts, a step of the scale higher each time; at every other one somebody pulls with all they have; and when he is nearly there Ada, over the edge, greets him. */
    private fun together(run: Run) {
        val up = run.basket?.up ?: return; val all = run.climbers; val n = notches++
        if (DOT < all.size) after(COUNTS, Snd.COUNT, 2f.pow(SCALE[min((up * SCALE.size).toInt(), SCALE.size - 1)] / 12f), 1f, null, DOT)
        if (n % 2 == 0) { val who = PULLERS[n / 2 % PULLERS.size]; if (who < all.size) play(Snd.HEAVE, all[who].at, voice(who) / voice(PULLERS[0]), 0.7f) }
        if (up >= 0.7f && !greets) { greets = true; after(0.45f, Word.HELLO.by(0), 1f, 1f, null, 0, true) }
    }
    private var greets = false

    /** They are with him, and he looks up: he breaks off, and the band has the fourth note, when he is held. */
    private fun found(run: Run) {
        if (run.still <= 0f) return; met = true; talksAt = clock + HOB_SPEAKS - 0.02f // no wave of his comes before it
        if (clock - hobAt + HOB_AGAIN > 0.6f) after(HOB_WHISTLES, Snd.WHISTLED, 1f, 1f, null, HOB) // else he is at it
        after(HOB_SPEAKS, Word.HELLO.by(HOB), 1f, 1.15f, null, HOB, true)
        after(HOB_FLIES, Word.JOY.by(0), 1f, 0.7f, null, 0, true); after(HOB_FLIES + 0.18f, Word.JOY.by(DOT), 1f, 0.7f, null, DOT, true)
        music.strike(Piece.HOB, 0f); music.cue(run.still, 0.12f); log("music: Hob is found")
    }

    /** Now and then, far off, from where the way leads: Hob, nearer with every expedition, until he is found. */
    private fun whistle(run: Run, dt: Float) {
        val l = run.level ?: return; if (hailT >= 0f || l.id !in 1..HOB_AT || run.climbers.size > HOB || run.result != null || run.time <= 0f) return
        whistleIn -= dt; if (whistleIn > 0f) return
        val busy = run.gust.stage != GustStage.None || run.ropes.any { it.wasted > 0f } || run.climbers.any { it.state == ClimberState.Dangle || it.state == ClimberState.Held } || till.count { it > age } > 2 // the mountain is full of noise
        if (busy) { whistleIn = 2f; return }
        whistleIn = WHISTLE_GAP * (0.8f + 0.5f * rnd.nextFloat()); idleAt = maxOf(idleAt, clock + IDLE_GAP)
        val from = l.find?.ledge; val to = l.ledges.firstOrNull { it.key == from }?.at ?: return
        emit(Snd.WHISTLE, Snd.WHISTLE.level * (WHISTLE_LEAST + (1f - WHISTLE_LEAST) * (l.id - 1f) / (HOB_AT - 1f)), panOf(to.x, to.z), 1f)
    }

    /** Who has lost the light, who has landed in the snow. */
    private fun party(run: Run) {
        val all = run.climbers
        for (i in 0 until min(all.size, MOST)) {
            val c = all[i]; val old = was[i]; was[i] = c.state
            // They come down in the snow, and are heard where they sit.
            val sits = c.landed > 0f; if (sits && !sat[i]) play(Snd.PUFF, c.at, step(i), if (c.state == ClimberState.Fly) 1f else 0.6f); sat[i] = sits
            if (old == null || old == c.state) continue
            if (c.state == ClimberState.Freeze) worry(i, 0.15f)
        }
        // The basket is up: Hob climbs out and says so.
        val b = run.basket
        if (b != null && !aground && b.up >= 1f) { aground = true; if (all.size > HOB) say(Word.THANKS, HOB, all[HOB].at, 0.5f) }
    }

    /** A boot on the palm; on the carved hand, wood on wood. */
    private fun boot(run: Run, at: P3, rate: Float, gain: Float) { play(Snd.PAT, at, rate, gain); if (run.palm?.wooden == true) play(Snd.STEP, at, rate, 1.4f * gain) }

    /** At the end of the way home, where they all step onto the hand to be set down. */
    private fun home(run: Run, p: P3): Boolean {
        val leg = run.level?.legs?.getOrNull(run.leg) ?: return false
        if (leg.flag) return false
        val all = run.anchors; for (i in all.indices) if (all[i].key == leg.goal) return all[i].at.to(p) < 0.01f
        return false
    }

    /** The carved hand creaks as it sets out and knocks as it arrives; on a hand that will not keep still somebody is afraid. */
    private fun palm(run: Run, dt: Float) {
        val p = run.palm
        if (p == null || run.result != null) { wooden = false; wasAt = null; gliding = false; return }
        if (p.wooden) {
            val o = wasAt; val fast = o != null && wooden && o.to(p.at) / dt.coerceAtLeast(0.001f) > 0.03f
            if (!wooden || fast && !gliding) play(Snd.CREAK, p.at, 0.75f, 0.9f)
            if (gliding && !fast) play(Snd.KNOCK, p.at, 0.8f, 0.6f)
            gliding = fast; wasAt = p.at
        } else { wasAt = null; gliding = false }
        wooden = p.wooden
        if (p.wooden || p.aboard == 0 || p.steady > UNSTEADY || clock < unsteadyAt || shown?.onHand != null) return // else they say it themselves: [Palmside]
        val all = run.climbers
        for (i in all.indices) if (all[i].state == ClimberState.Ride && all[i].at.to(p.at) < ON_PALM) { unsteadyAt = clock + UNSTEADY_GAP; worry(i, 0.05f); return }
    }

    /** The whoop of [who], riding: [last], the one who will not brake, is afraid first and then louder. */
    private fun ride(who: Int, at: P3, last: Boolean) {
        val snd = Word.WHOOP.by(who)
        if (last) say(Word.WORRY, who, at)
        var r = rides[0]; for (o in rides) { if (o.stream == 0 && o.wait <= 0f) { r = o; break }; if (o.left < r.left) r = o }
        val rate = if (last) 1.08f else 1f
        r.level = snd.level * (if (last) 1.2f else 1f); r.rate = rate; r.who = who; r.left = snd.seconds / 0.8f
        r.far = far(at.x, at.y, at.z); r.closing = 0f
        r.stream = 0; r.wait = if (last) Word.WORRY.by(who).seconds else 0f
        if (!last) r.stream = emit(snd, r.level * close(r.far), panOf(at.x, at.z), rate)
    }

    /** The whoops and the wheel's whizz go with the riders: they swell as they pass the face, and drop in pitch once past. */
    private fun riders(run: Run, dt: Float) {
        val all = run.climbers
        for (r in rides) if (r.wait > 0f && r.who < all.size) {
            r.wait -= dt
            if (r.wait <= 0f) { val p = all[r.who].at; r.far = far(p.x, p.y, p.z); r.stream = emit(Word.WHOOP.by(r.who), r.level * close(r.far), panOf(p.x, p.z), r.rate) }
        }
        for (r in rides) if (r.stream != 0) {
            r.left -= dt
            if (r.left <= 0f || r.who >= all.size) { r.stream = 0; continue }
            val p = all[r.who].at; val d = far(p.x, p.y, p.z)
            r.closing += ((r.far - d) / dt.coerceAtLeast(0.001f) - r.closing) * (1f - exp(-dt / 0.06f)); r.far = d
            out.volume(r.stream, (r.level * close(d)).coerceAtMost(LOUDEST) * Mix.sound, panOf(p.x, p.z))
            out.rate(r.stream, r.rate * pass(r.closing))
        }
        var best = -1; var least = 9f
        for (i in 0 until min(all.size, MOST)) {
            val c = all[i]
            if (c.state == ClimberState.Zip || c.state == ClimberState.Fly) { val d = far(c.at.x, c.at.y, c.at.z); if (d < least) { least = d; best = i } }
        }
        if (best >= 0) {
            val c = all[best]; val p = c.at; val o = from[best]
            val v = if (o == null) 0f else min(o.to(p) / dt.coerceAtLeast(0.001f), 2f)
            zipSpeed += (v - zipSpeed) * (1f - exp(-dt / 0.08f))
            val fast = min(1f, zipSpeed / ZIP_FULL)
            zip.feed(dt, Snd.ZIPLINE.level * fast * close(least) * (if (c.state == ClimberState.Fly || clock < stillTill) 0.3f else 1f), panOf(p.x, p.z), 0.7f + 0.55f * fast, 0.05f)
        } else { zipSpeed = 0f; zip.feed(dt, 0f, glide = 0.12f) }
        for (i in 0 until min(all.size, MOST)) from[i] = all[i].at
    }

    /** What moving [closing] metres a second nearer does to the pitch. Far more than in the world: they are small and slow. */
    private fun pass(closing: Float) = (1f + 0.16f * closing).coerceIn(0.82f, 1.2f)

    /** A rope with climbers on it creaks: the more, the lower, louder and sooner. */
    private fun load(run: Run, dt: Float) {
        loadIn -= dt
        if (loadIn > 0f || clock < stillTill || windStage == GustStage.Blow || run.result != null) return
        val ropes = run.ropes; val all = run.climbers; var most = 0; var on = -1
        for (i in ropes.indices) { var n = 0; for (k in all.indices) if (all[k].rope == ropes[i].id && all[k].state != ClimberState.Zip) n++; if (n > most) { most = n; on = i } }
        if (on < 0) { loadIn = 0.4f; return }
        loadIn = (3.4f / (0.7f + 0.45f * most)).coerceAtLeast(1f) * (0.8f + 0.4f * rnd.nextFloat())
        val a = ropes[on].a.at; val b = ropes[on].b.at
        place(Snd.CREAK, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, 1.12f - 0.07f * most, 0.45f + 0.08f * most)
    }

    /** A wasted rope asks for a hand: two small notes, sooner and sooner. True while it does. */
    private var ticked = 0; private var tickedAt = -99f
    private fun ticks(run: Run, dt: Float): Boolean {
        val ropes = run.ropes; var on = -1; var most = 0f
        for (i in ropes.indices) if (ropes[i].wasted > most) { most = ropes[i].wasted; on = i }
        if (on < 0 || run.result != null) return false
        tickIn -= dt
        // Three to say it, and again when it is about to go: not all the while between.
        if (tickIn <= 0f && most < TICKS_LAST && ticked >= TICKS) { if (age - tickedAt < REST) return true; ticked = 0 }
        if (tickIn <= 0f) {
            ticked++; tickedAt = age
            tickIn = 1.3f - 0.75f * most.coerceIn(0f, 1f)
            val a = ropes[on].a.at; val b = ropes[on].b.at
            place(Snd.TICK, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, 1f, 0.8f + 0.3f * most)
        }
        return true
    }

    /** The haul's rope runs through the hand as the basket moves: the sound of the pay-out. */
    private fun haul(run: Run, dt: Float) {
        val b = run.basket
        if (b == null || run.pull != null) { haulSpeed = 0f; return }
        val now = min(abs(b.up - hauled) / dt.coerceAtLeast(0.001f), HAUL_FULL); hauled = b.up
        haulSpeed += (now - haulSpeed) * (1f - exp(-dt / 0.07f))
        payout.feed(dt, Snd.PAYOUT.level * 0.8f * haulSpeed / HAUL_FULL * nearness(b.handle.x, b.handle.y, b.handle.z),
            panOf(b.handle.x, b.handle.z), if (b.held) 0.85f + 0.3f * b.up else 0.7f, 0.05f)
    }

    /** The rope running off the coil: louder the faster it runs, higher the longer it is; a creak when it goes taut. */
    private fun rope(run: Run, dt: Float) {
        val p = run.pull
        if (p == null) { pulling = false; wasTaut = false; speed = 0f; if (run.basket == null) payout.feed(dt, 0f, glide = 0.06f); return }
        val l = p.length
        if (!pulling) { pulling = true; length = l }
        val now = min(abs(l - length) / dt.coerceAtLeast(0.001f), PAYOUT_FULL)
        length = l
        speed += (now - speed) * (1f - exp(-dt / 0.07f))
        val end = p.end
        payout.feed(dt, Snd.PAYOUT.level * (speed / PAYOUT_FULL) * nearness(end.x, end.y, end.z), panOf(end.x, end.z), 0.75f + 0.55f * l, 0.05f)
        if (p.taut && !wasTaut) play(Snd.CREAK, end, 1.2f)
        wasTaut = p.taut
    }

    /** The warning swells on the gust's own side; the blow fills in from the other side too. */
    /** Seconds for which the wind gives way to a cry for help; the gust's own stream. */
    private var cry = 0f; private var gust = 0

    private fun wind(run: Run, dt: Float) {
        val g = run.gust
        val stage = if (run.result == null) g.stage else GustStage.None // no wind under the result
        var a = 0f; var b = 0f; var rate = 0.8f
        when (stage) {
            GustStage.None -> if (run.result == null && run.gustIn < 9f) { // it is certain, and nothing moves yet
                windSide = run.gustSide; a = 0.12f * (1f - run.gustIn).coerceIn(0f, 1f)
                if (!rushed) { rushed = true; emit(Snd.RUSH, Snd.RUSH.level, sidePan(), 1f); log("wind: heard %.1f s before it shows".format(run.gustIn)) }
            } else rushed = false
            GustStage.Warn -> { val k = (g.clock / tuning.gustWarn).coerceIn(0f, 1f); a = 0.12f + 0.58f * k * k; rate = 0.8f + 0.25f * k; windSide = g.side }
            GustStage.Blow -> { val k = g.strength.coerceIn(0f, 1f); a = 0.65f + 0.35f * k; b = 0.25f + 0.35f * k; rate = 1.05f + 0.15f * k; windSide = g.side }
        }
        val side = sidePan()
        val give = if (cry > 0f) GIVES else 1f
        val glide = if (cry > 0f) 0.03f else if (stage == GustStage.None) 0.7f else 0.2f
        if (cry > 0f) { cry -= dt; out.volume(gust, Snd.GUST.level * Mix.sound * (if (cry > 0f) GIVES else 1f), side) }
        near.feed(dt, a * give * Snd.WIND.level, side, rate, glide)
        body.feed(dt, b * give * Snd.WIND.level, -side * 0.6f, rate * 0.78f, glide)
        if (stage != windStage) { // measured, for the log: how loud each wind was as the stage before it ended
            log("wind: $windStage ends, $stage begins: near %.3f, body %.3f, pan %.2f".format(near.volume, body.volume, side)); windStage = stage
        }
        if (stage != GustStage.Blow) return
        creakIn -= dt
        val held = run.ropes.firstOrNull { it.held }; if (held != null) { val p = held.a.at; val q = held.b.at; strained = P3((p.x + q.x) / 2, (p.y + q.y) / 2, (p.z + q.z) / 2) }
        if (creakIn > 0f) return
        // A rope that a hand holds groans under the load, as long as the wind pulls at it.
        val s = strained
        if (held != null && s != null) { creakIn = 0.85f + 0.2f * rnd.nextFloat(); place(Snd.STRAIN, s.x, s.y, s.z, 0.92f + 0.2f * g.strength, 0.75f + 0.35f * g.strength); return }
        creakIn = 0.8f + 0.6f * rnd.nextFloat()
        var at = -1; var most = tuning.swayMin
        val ropes = run.ropes
        for (i in ropes.indices) if (!ropes[i].held && ropes[i].exposure >= most) { most = ropes[i].exposure; at = i }
        if (at >= 0) { val r = ropes[at]; val p = r.a.at; val q = r.b.at; place(Snd.CREAK, (p.x + q.x) / 2, (p.y + q.y) / 2, (p.z + q.z) / 2, 0.9f, 1f) }
    }

    /** The gust's side as the player hears it now, however they have turned since the camp was placed. */
    private fun sidePan() = windSide * WIND_PAN * cos(ear.yaw - baseYaw)

    /** A few footsteps, not all: one climber after another gets to be heard. The first on a ledge, off a rope, always is. */
    private fun feet(run: Run, dt: Float) {
        val all = run.climbers
        for (i in 0 until min(all.size, MOST)) { val c = all[i]; val off = roped[i] && c.rope < 0 && stands(c); roped[i] = c.rope >= 0; if (off) { trodden[i] = c.walked; play(under(run, c.at), c.at, step(i), 1.15f) } }
        stepIn -= dt
        if (stepIn > 0f) return
        val n = min(run.climbers.size, MOST)
        for (k in 0 until n) {
            val i = (stepNext + k) % n
            val c: Climber = run.climbers[i]
            if (c.walked < trodden[i]) trodden[i] = c.walked // walked out of the tent again
            if (c.state != ClimberState.Walk && !(c.rope < 0 && stands(c)) || c.walked - trodden[i] < STRIDE) continue // on a ledge they shuffle about while they wait
            trodden[i] = c.walked; stepNext = i + 1
            stepIn = 0.23f + 0.18f * rnd.nextFloat()
            if (++strode >= STROLL) { strode = rnd.nextInt(3); stepIn += 0.6f + 0.6f * rnd.nextFloat() } // now and then nobody is heard for a moment
            if (c.rope >= 0) play(Snd.STEP, c.at, step(i), 0.6f)
            else play(under(run, c.at), c.at, step(i))
            return
        }
    }

    private var strode = 0
    private fun stands(c: Climber) = c.state == ClimberState.Wait || c.state == ClimberState.Cheer || c.state == ClimberState.Walk
    private fun under(run: Run, p: P3) = when (ground(run, p)) { Ground.Rock -> Snd.STEP; Ground.Snow -> Snd.CRUNCH; Ground.Ice -> Snd.ICESTEP }

    /** What is under a foot at [p]: the nearest ledge of the level. */
    private fun ground(run: Run, p: P3): Ground {
        val ledges = run.level?.ledges ?: return Ground.Rock
        var g = Ground.Rock; var least = 9f
        for (i in ledges.indices) { val q = ledges[i].at; val d = dist(q.x - p.x, q.y - p.y, q.z - p.z); if (d < least) { least = d; g = ledges[i].ground } }
        return g
    }

    /** Whoever dangles calls from there, sooner and sooner as their time runs out; not while they are held. True if anyone hangs. */
    private fun calls(run: Run): Boolean {
        var any = false
        for (i in 0 until min(run.climbers.size, MOST)) {
            val c = run.climbers[i]
            if (c.state != ClimberState.Dangle) { callAt[i] = clock + 0.7f; any = any || c.state == ClimberState.Held; continue } // the yelp comes first
            any = true
            if (clock < callAt[i]) continue
            callAt[i] = clock + 0.95f + 1.0f * c.left + 0.25f * rnd.nextFloat()
            play(Snd.CALL, c.at, VOICE[i] * (1.06f - 0.06f * c.left), 1.2f - 0.3f * c.left); cry = CRY
        }
        return any
    }

    /** Mountain air, a little lower toward dusk, and now and then a bell far off. */
    private fun air(dt: Float, daylight: Float, calm: Boolean) {
        bed.feed(dt, Snd.BED.level, 0f, 0.85f + 0.15f * daylight, 1.5f)
        if (!wayside) { lines.feed(dt, 0f); hum.feed(dt, 0f); long.feed(dt, 0f); over.feed(dt, 0f) }; wayside = false // nobody tells of it any more
        if (!calm) return
        bellIn -= dt
        if (bellIn > 0f) return
        bellIn = BELL_GAP + BELL_GAP * rnd.nextFloat()
        emit(Snd.BELL, FAR_BELL, rnd.nextFloat() * 1.2f - 0.6f, 1.5f, tell = false) // a G, as the music; unlogged: it must not pass for the dusk bell
    }

    private fun after(delay: Float, snd: Sound, rate: Float, gain: Float, at: P3?, who: Int = -1, must: Boolean = false) {
        for (l in later) if (l.due < 0f) {
            l.due = clock + delay; l.snd = snd; l.rate = rate; l.gain = gain; l.who = who; l.must = must
            l.placed = at != null; l.x = at?.x ?: 0f; l.y = at?.y ?: 0f; l.z = at?.z ?: 0f
            return
        }
    }

    private fun waiting(run: Run) {
        for (l in later) if (l.due >= 0f && clock >= l.due) {
            l.due = -1f; if (l.must) anew(l.snd); must = l.must
            when {
                l.who >= 0 && l.who < run.climbers.size -> play(l.snd, run.climbers[l.who].at, l.rate, l.gain)
                l.placed -> place(l.snd, l.x, l.y, l.z, l.rate, l.gain)
                else -> emit(l.snd, l.snd.level * l.gain, 0f, l.rate)
            }
            must = false
        }
    }

    private fun play(snd: Sound, at: P3, rate: Float = 1f, gain: Float = 1f): Int = place(snd, at.x, at.y, at.z, rate, gain)

    private fun place(snd: Sound, x: Float, y: Float, z: Float, rate: Float, gain: Float) =
        emit(snd, snd.level * gain * nearness(x, y, z), panOf(x, z), rate)

    private fun emit(snd: Sound, volume: Float, pan: Float, rate: Float, tell: Boolean = true): Int {
        if (!out.ready(snd)) { if (tell) miss(snd); return 0 }
        // While all stands still for Hob nobody else calls or cheers, and what they do is far away.
        val still = clock < stillTill && snd !== Snd.WHISTLED && !(snd === Word.HELLO.by(HOB) && clock >= talksAt) && snd !== Word.JOY.by(0) && snd !== Word.JOY.by(DOT)
        if (still && (snd !is Snd || snd === Snd.CALL || snd === Snd.YELP)) return 0
        // While he calls, only who hangs on a rope is heard besides, and what else there is stands back.
        val his = clock < alone && snd !== Snd.HAIL && snd !== Snd.CALL && snd !== Snd.YELP; if (his && snd !is Snd) return 0
        if (!rested(snd)) return 0
        // An ear follows three voices and four things. Beyond that nobody else speaks up, and steps, clips and creaks are left out; a summit's cheer is a crowd and may be one.
        val talk = snd !is Snd; var voices = 0; var things = 0; for (i in till.indices) if (till[i] > age) { things++; if (told[i]) voices++ }
        if (zip.volume > LOUD_LOOP) things++; if (payout.volume > LOUD_LOOP) things++; if (near.volume > LOUD_LOOP) things++
        if (talk && !must && voices >= VOICES || !must && things >= THINGS && (snd.priority == 0 || snd === Snd.SNAP || snd === Snd.CREAK)) return 0
        val stray = 1f + (rnd.nextFloat() - 0.5f) * snd.wobble
        val stream = out.play(another(snd), volume.coerceIn(0f, LOUDEST) * (if (still) 0.35f else if (his) 0.45f else 1f) * Mix.sound, pan, rate * stray, snd.gapMs, false, snd.priority)
        if (stream != 0) { var k = 0; for (i in till.indices) if (till[i] < till[k]) k = i; till[k] = age + (if (talk) 0.95f else 0.75f) * snd.seconds / rate; told[k] = talk; heardAt[snd.slot] = age; times[snd.slot]++; if (tell) note(snd) }
        return stream
    }

    /** Until when, by [age], each of the last sounds is still in the ear, and whether it is somebody's voice. What waited and must be heard is due now. */
    private val till = FloatArray(12) { -1f }; private val told = BooleanArray(12); private var must = false
    /** Whether [snd] may be heard already: [Sound.rest]. */
    private fun rested(snd: Sound) = snd.rest <= 0f || age - heardAt[snd.slot] >= snd.rest
    /** It is heard whenever it was last: a summit, a scene, Hob; only not a moment ago. */
    private fun anew(snd: Sound) { if (age - heardAt[snd.slot] > JUST) heardAt[snd.slot] = -99f }

    /** One of the takes of [snd] that are ready: of the third of them that was heard the longest ago. */
    private fun another(snd: Sound): Sound {
        val all = TAKES[snd.slot] ?: return snd; var k = (taken[snd.slot] + 1 + rnd.nextInt(all.size - 1)) % all.size
        if (all.size > 3) { var left = 9; while (left-- > 0 && lately(all[k], all.size * 2 / 3)) k = (k + 1) % all.size }
        if (!out.ready(all[k])) return snd
        taken[snd.slot] = k; takenAt[all[k].slot] = ++takes; return all[k]
    }
    /** Which play of all each take was last in; whether [take] is among the last [n] of its sound. */
    private val takenAt = IntArray(SOUNDS.size); private var takes = 0
    private fun lately(take: Sound, n: Int): Boolean { val at = takenAt[take.slot]; if (at == 0) return false; val all = TAKES[take.of.slot] ?: return false; var since = 0; for (o in all) if (takenAt[o.slot] > at) since++; return since < n }

    /** The first time each is heard, for the log's proof of coverage. */
    private fun note(snd: Sound) { if (!heard[snd.slot]) { heard[snd.slot] = true; log("sound: ${snd.label}") } }
    private fun miss(snd: Sound) { if (!missed[snd.slot]) { missed[snd.slot] = true; log("sound: ${snd.label} was due but is not ready") } }

    /** -[PAN]..[PAN]: how far to the player's right it is as they face now. Never all in one ear. */
    private fun panOf(x: Float, z: Float): Float {
        val dx = x - ear.x; val dz = z - ear.z
        val flat = sqrt(dx * dx + dz * dz)
        // yaw 0 faces -z and turns left, so the right hand points along (cos yaw, -sin yaw).
        return if (flat < 0.05f) 0f else PAN * (dx * cos(ear.yaw) - dz * sin(ear.yaw)) / flat
    }

    /** 1 at half a metre, about half at the far flag. */
    private fun nearness(x: Float, y: Float, z: Float) = (0.9f / (0.4f + far(x, y, z))).coerceIn(0.35f, 1.15f)

    /** The same for what flies past the face: it swells more. */
    private fun close(far: Float) = (0.75f / (0.25f + far)).coerceIn(0.3f, 1.3f)

    /** Metres from the eye. */
    private fun far(x: Float, y: Float, z: Float) = dist(x - ear.x, y - ear.y, z - ear.z)
    private fun dist(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)

    /** One long sound whose level, side and pitch follow the game. Retried until SoundPool has it ready; stops at silence. */
    private inner class Held(private val snd: Snd) {
        var stream = 0
            private set
        var volume = 0f; private set
        private var retry = 0f

        /** [target] 0 lets it go; [glide]: seconds to get most of the way there. */
        fun feed(dt: Float, target: Float, pan: Float = 0f, rate: Float = 1f, glide: Float = 0.1f) {
            if (stream == 0) {
                retry -= dt
                if (target < SILENT || retry > 0f) return
                retry = RETRY
                volume = SILENT
                if (!out.ready(snd)) { if (snd != Snd.BED) miss(snd); return } // that one is always early
                stream = out.play(snd, volume * Mix.sound, pan, rate, 0, true, LOOP_PRIORITY)
                if (stream != 0) note(snd)
                return
            }
            volume += (target - volume) * (1f - exp(-dt / glide))
            if (target < SILENT && volume < SILENT) { stop(); return }
            out.volume(stream, volume * Mix.sound, pan)
            out.rate(stream, rate)
        }

        fun stop() { out.stop(stream); stream = 0; volume = 0f; retry = 0f }
    }

    private companion object {
        const val SEED = 11
        /** Climbers at the most, and the last of them. */
        const val MOST = 7
        const val HOB = 6
        const val DOT = 3
        /** Two of Free Climb's summits, by their numbers in figure/Finale.kt. */
        const val TOSS = 10
        const val HURRAH = 11
        const val WAITING = 32
        /** How long the wind gives way to a cry, seconds, and to how much. */
        const val CRY = 0.45f; const val GIVES = 0.5f
        const val RIDES = 3
        const val WORRY_GAP = 6f
        /** How many cheer for a flag; how many ticks for a rope that is wrong, and how far gone it is when they begin again. */
        const val CHEERERS = 2; const val TICKS = 3; const val TICKS_LAST = 0.8f; const val JUST = 0.5f
        /** A palm less steady than this frightens them, this often at the most, seconds; metres within which they stand on it. */
        const val UNSTEADY = 0.35f
        const val UNSTEADY_GAP = 4f
        const val ON_PALM = 0.12f
        /** Seconds from the end to the theme's first bar if the figures have no scene by then; after GENTLE; from a scene's last bar to it. */
        const val SUMMIT_REST = 5f
        const val AFTER_SCENE = 0.4f
        /** Seconds after the last flag: if the figures have announced no scene by then the band has a fanfare, begun as soon as the buffer lets it. */
        const val UP_WAITS = 0.6f
        const val UP_AT = 0.5f
        /** Seconds until the mountain stands (Rise in view/Cut.kt), and the theme begins. */
        const val RISEN = 2.6f
        /** The card leaves the scene's bars alone if they end within this, seconds; if not, the theme comes this soon. */
        const val CARD_WAITS = 3f
        const val CARD_THEME = 1.2f
        const val NEVER = 9999f
        /** How far the music stands back while the six hold their breath on the player's hand. */
        const val HOLDS = 0.65f
        /** Hob's whistle: seconds until the first, between two; how loud in the first expedition against the last; where he is found. */
        const val WHISTLE_FIRST = 14f
        const val WHISTLE_GAP = 38f
        const val WHISTLE_LEAST = 0.35f
        const val HOB_AT = 8
        /** Hob calls so long after his leap, and again; who answers, in turn; Dot's count after the notch (Deed.Count); who pulls; her scale. */
        const val HAIL_AT = 0.08f; const val HAIL_AGAIN = 4.8f; const val COUNTS = 0.16f
        val ANSWER = intArrayOf(0, 3, 2, 1, 5, 4); val PULLERS = intArrayOf(1, 2, 5); val SCALE = intArrayOf(0, 2, 4, 7, 9, 12)
        /** Seconds between his whistles while the others come up to him. */
        const val LIGHT_REST = 20f; const val HOB_AGAIN = 2.1f
        /** Seconds between two pastimes that are heard, and after trouble. */
        const val IDLE_GAP = 4f
        const val IDLE_REST = 1.5f
        const val DUSK_REST = 4.6f
        /** Pitch by climber: Ada, Bram (low), Cora, Dot (high), Evan, Fitz, Hob (lowest). */
        val VOICE = floatArrayOf(1f, 0.76f, 1.18f, 1.45f, 0.87f, 1.08f, 0.66f)
        const val CHEER_STEP = 0.19f
        /** Voices at once, and things at once, before the least of them are left out; seconds between two clips; steps before a pause. */
        const val VOICES = 3; const val THINGS = 4; const val SNAPS = 0.9f; const val STROLL = 9; const val LOUD_LOOP = 0.04f
        const val PAN = 0.75f
        const val WIND_PAN = 0.8f
        const val LOUDEST = 0.5f
        /** Metres of rope a second at which the pay-out is loudest. */
        const val PAYOUT_FULL = 0.6f
        /** Metres a second at which a rider is loudest; the basket's way a second for the same. */
        const val ZIP_FULL = 0.6f
        const val HAUL_FULL = 0.5f
        /** Metres between the footsteps of one climber that may be heard. */
        const val STRIDE = 0.014f
        const val BELL_FIRST = 18f
        const val BELL_GAP = 24f
        const val FAR_BELL = 0.05f
        const val LOOP_PRIORITY = 5
        const val RETRY = 0.25f
        const val SILENT = 0.003f
    }
}
