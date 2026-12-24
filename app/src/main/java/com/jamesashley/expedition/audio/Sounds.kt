package com.jamesashley.expedition.audio

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Ground
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Target
import com.jamesashley.expedition.sim.Tie
import com.jamesashley.expedition.sim.Tuning
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Every sound of the game and its music, synthesised in code (design/sound-sheet.md; [Snd] and [FOLK] say how each sound is
 * made, [Theme] what the [Band] plays). Reads sim/Api.kt only. Call it from the main thread; only the making of the sounds runs
 * on a worker. Its clock is the [dt] it is given, so what is waiting to sound waits while the menu is open; the kit pauses what
 * is already sounding, and the music stands still by itself. How loud the player wants it: [Mix].
 */
class Sounds(private val ctx: SceneContext) {
    private val all = SOUNDS
    private val ids = AtomicIntegerArray(all.size)
    private val heard = BooleanArray(all.size)
    private val missed = BooleanArray(all.size)
    private val rnd = Random(SEED)
    private val tuning = Tuning()

    private val bed = Held(Snd.BED); private val ridge = Held(Snd.RIDGE)
    private val payout = Held(Snd.PAYOUT); private val near = Held(Snd.WIND); private val body = Held(Snd.WIND)
    private val zip = Held(Snd.ZIPLINE)

    private var seen: Run? = null
    private var clock = 0f
    /** Where the player faced when the camp was placed: a gust's side is meant from there. */
    private var baseYaw = 0f
    private var bellIn = BELL_FIRST
    private var pulling = false; private var wasTaut = false; private var length = 0f; private var speed = 0f
    private var windStage = GustStage.None; private var windSide = -1; private var creakIn = 0f
    private var stepIn = 0f; private var stepNext = 0
    private val trodden = FloatArray(MOST); private val callAt = FloatArray(MOST)
    /** What each was doing a frame ago, and where. */
    private val was = arrayOfNulls<ClimberState>(MOST); private val from = arrayOfNulls<P3>(MOST)
    private var party = 0; private val greeted = BooleanArray(MOST); private var worryAt = 0f
    private var zipSpeed = 0f; private var loadIn = 0f; private var tickIn = 0f; private var hauled = 0f; private var haulSpeed = 0f

    private val mood = Mood(); private var scene = Scene.Title
    private var titled = false
    private var duckTo = 1f; private var duckFor = 0f

    /** A sound waiting its turn. [who]: from that climber, wherever they are by then; else from the place. */
    private class Later { var due = -1f; var snd: Sound = Snd.STEP; var rate = 1f; var gain = 1f; var who = -1; var placed = false; var x = 0f; var y = 0f; var z = 0f }
    private val later = Array(WAITING) { Later() }

    /** A whoop that travels with the one who gives it. */
    private class Ride { var stream = 0; var who = 0; var wait = 0f; var level = 0f; var rate = 1f; var left = 0f; var far = 0f; var closing = 0f }
    private val rides = Array(RIDES) { Ride() }

    /** Makes the sounds, once, at the title (off the main thread). */
    fun load() {
        val mine = ++turn
        Thread({ synchronized(LOCK) { make(mine) } }, "sounds").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** Worker thread. Gives up when a restart has begun a newer one: both write the same files in the cache. */
    private fun make(mine: Int) {
        val t0 = System.nanoTime()
        // The band first: the title opens with it. One for the whole process: a restart finds it playing.
        runCatching { if (!tuned) { band.tune(); tuned = true }; music.start() }.onFailure { Log.w(Kit.TAG, "music: not made ($it)") }
        Log.i(Kit.TAG, "music: ready in ${(System.nanoTime() - t0) / 1_000_000} ms")
        var seconds = 0f
        for (s in all) {
            if (turn != mine) return
            runCatching {
                val pcm = s.render()
                ids.set(s.slot, ctx.sfx.synth("expedition_${s.label}", s.seconds) { t, _ -> pcm[min((t * RATE).roundToInt(), pcm.size - 1)] })
                seconds += s.seconds
            }.onFailure { Log.w(Kit.TAG, "sound: ${s.label} not made ($it)") }
        }
        val made = (System.nanoTime() - t0) / 1_000_000
        var waited = 0
        while (waited < LOAD_WAIT_MS && all.any { ctx.sfx.loaded(ids.get(it.slot)) == null }) {
            if (turn != mine) return
            Thread.sleep(50); waited += 50
        }
        val bad = all.filter { ctx.sfx.loaded(ids.get(it.slot)) != true }
        Log.i(Kit.TAG, "sounds: ${all.size - bad.size} ready, ${bad.size} failed (%.1f s of audio, made in $made ms)".format(seconds) + bad.joinToString("") { " " + it.label })
    }

    /** Once a frame in a climb. */
    fun climb(run: Run, events: List<Event>, dt: Float) {
        if (run !== seen) begin(run)
        clock += dt
        for (i in events.indices) hear(run, events[i])
        waiting(run)
        rope(run, dt)
        wind(run, dt)
        haul(run, dt)
        feet(run, dt)
        load(run, dt)
        party(run)
        riders(run, dt)
        val hanging = run.result == null && calls(run)
        val wasted = ticks(run, dt)
        air(dt, run.daylight, run.gust.stage == GustStage.None)
        val high = Mood.height(run); val storm = run.level?.sky == Sky.Storm
        ridge.feed(dt, Snd.RIDGE.level * (if (storm) 0.35f + 0.65f * high else high * high) * (if (windStage == GustStage.None) 1f else 0.3f), 0f, 0.82f + 0.36f * high, 1.2f)

        mood.climb(run, band.pass)
        if (mood.scene != scene) { scene = mood.scene; Log.i(Kit.TAG, "music: $scene") }
        var k = when (windStage) { GustStage.None -> 1f; GustStage.Warn -> 0.75f; GustStage.Blow -> 0.4f }
        if (hanging) k = min(k, 0.55f)
        if (wasted) k = min(k, 0.6f)
        if (duckFor > 0f) { duckFor -= dt; k = min(k, duckTo) }
        music.feed(mood.gains, Mix.music * k)
    }

    /** Once a frame at the title. */
    fun title(dt: Float) {
        air(dt, 1f, true)
        ridge.feed(dt, 0f, glide = 0.5f)
        mood.title(); scene = Scene.Title
        if (!titled) { titled = true; band.cue(0f) }
        music.feed(mood.gains, Mix.music)
    }

    /** The climb ends or the scene goes: loops stop. The music goes on into whatever comes next, and stops by itself if nothing does. */
    fun quiet() {
        bed.stop(); ridge.stop(); payout.stop(); near.stop(); body.stop(); zip.stop()
        for (l in later) l.due = -1f
        for (r in rides) { ctx.sfx.stop(r.stream); r.stream = 0; r.wait = 0f }
        seen = null
    }

    /** The app is done with sound: ends the music's thread. [load] starts it again. */
    fun release() { quiet(); music.stop() }

    private fun begin(run: Run) {
        seen = run; clock = 0f; baseYaw = 0f
        pulling = false; wasTaut = false; speed = 0f; creakIn = 0f; stepIn = 0f
        trodden.fill(0f); callAt.fill(0f); was.fill(null); from.fill(null); greeted.fill(false)
        party = run.climbers.size; worryAt = 0f; zipSpeed = 0f; loadIn = 2f; tickIn = 0f; hauled = 0f; haulSpeed = 0f
        titled = false; duckFor = 0f; band.cue(0.5f) // every climb starts at the theme's first bar
        for (l in later) l.due = -1f
    }

    private fun hear(run: Run, e: Event) {
        when (e) {
            is Event.Grabbed -> play(Snd.GRAB, e.at, when (e.target) { Target.Anchor -> 1f; Target.Rope -> 0.8f; Target.Climber -> 1.25f })
            is Event.DryClick -> play(Snd.DRY, e.at)
            is Event.Tied -> {
                if (e.tie == Tie.Peg) { play(Snd.KNOCK, e.at); after(0.15f, Snd.CLINK, 1.1f, 1f, e.at) }
                else play(Snd.CLINK, e.at, if (e.tie == Tie.Catch) 0.9f else 1f)
                if (e.steep) after(0.25f, Snd.CREAK, 0.8f, 1f, e.at)
            }
            is Event.Recoiled -> play(Snd.RECOIL, e.at)
            is Event.TooSteep -> { play(Snd.GROAN, e.at); worry(e.climber, 0.5f) }
            is Event.TakenBack -> play(Snd.TAKEBACK, e.at)
            is Event.SteppedOn -> play(Snd.SNAP, e.at)
            is Event.FlagShown -> play(Snd.FLUTTER, e.at, 1.15f, 0.7f)
            is Event.FlagPlanted -> { play(Snd.FLUTTER, e.at); play(Snd.HORN, e.at); cheers(run, e.climber, 0.45f); duck(0.45f, 1.5f) }
            is Event.GustWarn -> { windSide = e.side; Log.i(Kit.TAG, "wind: rises from the ${if (e.side < 0) "left" else "right"}, pan %.2f".format(sidePan())); worry(onRope(run), 0.8f) }
            is Event.GustBlow -> { windSide = e.side; emit(Snd.GUST, Snd.GUST.level, sidePan(), 1f); creakIn = 0.4f }
            is Event.GustEnd -> Unit // the wind falls by itself
            is Event.Slipped -> play(Snd.YELP, e.at, voice(e.climber))
            is Event.Rescued -> { say(Word.THANKS, e.climber, e.at); after(0.85f, Word.JOY.by(e.climber), 1f, 0.7f, e.at, e.climber) }
            is Event.Fell -> { play(Snd.YELP, e.at, voice(e.climber) * 0.88f, 0.6f); play(Snd.TUMBLE, e.at) }
            is Event.Waved -> say(Word.HELLO, e.climber, e.at)
            is Event.DuskWarn -> { duck(0.3f, 3f); play(Snd.BELL, e.at); after(1.7f, Snd.BELL, 1f, 0.75f, e.at) }
            is Event.Done -> if (e.result.dusk) { after(0.8f, Snd.GENTLE, 1f, 1f, null); band.cue(DUSK_REST) }
                else { cheers(run, 0, 0.1f); after(1.2f, Snd.WARM, 1f, 1f, null); band.cue(SUMMIT_REST) }
            is Event.Zipped -> { play(Snd.SNAP, e.at); ride(e.climber, e.at, e.last) }
            is Event.Caught -> { play(Snd.PAT, e.at, 0.85f); say(Word.THANKS, e.climber, e.at, 0.25f) }
            is Event.SteppedOnPalm -> {
                play(Snd.PAT, e.at, step(e.climber))
                if (!greeted[at(e.climber)]) { greeted[at(e.climber)] = true; say(Word.HELLO, e.climber, e.at, 0.3f) }
            }
            is Event.SteppedOffPalm -> { play(Snd.PAT, e.at, step(e.climber) * 1.25f, 0.6f); if (rnd.nextInt(3) == 0) say(Word.THANKS, e.climber, e.at, 0.35f) }
            is Event.Ice -> when (e.stage) {
                0 -> { play(Snd.ICE_GROAN, e.at); worry(nearest(run, e.at), 0.7f) }
                1 -> { play(Snd.ICE_CRACK, e.at); worry(nearest(run, e.at), 0.4f) }
                else -> play(Snd.ICE_FALL, e.at)
            }
            is Event.Hauled -> if (e.up) play(Snd.RATCHET, e.at, 0.88f + 0.4f * (run.basket?.up ?: 0f)) else play(Snd.SLIPBACK, e.at)
            is Event.Wasted -> tickIn = 0f // [ticks] does the rest, for as long as it pulses
            is Event.Found -> { play(Snd.FOUND, e.at); duck(0.45f, 2f) }
        }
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

    /** Their little voices one after another, [first] first; Hob comes late, as if he had to be asked. */
    private fun cheers(run: Run, first: Int, delay: Float) {
        for (l in later) if (l.due >= 0f && l.who >= 0 && l.snd === Word.JOY.by(l.who)) l.due = -1f // the last flag ends the climb too: one cheer each
        val n = run.climbers.size
        for (k in 0 until n) {
            val c = (first.coerceAtLeast(0) + k) % n
            after(delay + k * CHEER_STEP + rnd.nextFloat() * 0.05f + (if (c == HOB) 0.7f else 0f), Word.JOY.by(c), 1f, 1f, null, c)
        }
    }

    private fun at(climber: Int) = climber.coerceIn(0, MOST - 1)
    private fun voice(climber: Int) = VOICE[at(climber)]
    /** A small climber's step is higher, a little. */
    private fun step(climber: Int) = 0.6f + 0.4f * voice(climber)

    /** Who has joined, who has lost the light, who has landed in the snow. */
    private fun party(run: Run) {
        val all = run.climbers
        if (all.size > party) { party = all.size; if (party > HOB) after(0.8f, Word.HELLO.by(HOB), 1f, 1.1f, null, HOB) }
        for (i in 0 until min(all.size, MOST)) {
            val c = all[i]; val old = was[i]; was[i] = c.state
            if (old == null || old == c.state) continue
            if (c.state == ClimberState.Freeze) worry(i, 0.15f)
            if (old == ClimberState.Fly && (c.state == ClimberState.Walk || c.state == ClimberState.Wait || c.state == ClimberState.Tent)) play(Snd.PUFF, c.at, step(i))
        }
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
            ctx.sfx.setVolume(r.stream, (r.level * close(d)).coerceAtMost(LOUDEST) * Mix.sound, panOf(p.x, p.z))
            ctx.sfx.setRate(r.stream, r.rate * pass(r.closing))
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
            zip.feed(dt, Snd.ZIPLINE.level * fast * close(least) * (if (c.state == ClimberState.Fly) 0.3f else 1f), panOf(p.x, p.z), 0.7f + 0.55f * fast, 0.05f)
        } else { zipSpeed = 0f; zip.feed(dt, 0f, glide = 0.12f) }
        for (i in 0 until min(all.size, MOST)) from[i] = all[i].at
    }

    /** What moving [closing] metres a second nearer does to the pitch. Far more than in the world: they are small and slow. */
    private fun pass(closing: Float) = (1f + 0.16f * closing).coerceIn(0.82f, 1.2f)

    /** A rope with climbers on it creaks: the more, the lower, louder and sooner. */
    private fun load(run: Run, dt: Float) {
        loadIn -= dt
        if (loadIn > 0f || windStage == GustStage.Blow || run.result != null) return
        val ropes = run.ropes; val all = run.climbers; var most = 0; var on = -1
        for (i in ropes.indices) { var n = 0; for (k in all.indices) if (all[k].rope == ropes[i].id && all[k].state != ClimberState.Zip) n++; if (n > most) { most = n; on = i } }
        if (on < 0) { loadIn = 0.4f; return }
        loadIn = (3.4f / (0.7f + 0.45f * most)).coerceAtLeast(1f) * (0.8f + 0.4f * rnd.nextFloat())
        val a = ropes[on].a.at; val b = ropes[on].b.at
        place(Snd.CREAK, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, 1.12f - 0.07f * most, 0.45f + 0.08f * most)
    }

    /** A wasted rope asks for a hand: two small notes, sooner and sooner. True while it does. */
    private fun ticks(run: Run, dt: Float): Boolean {
        val ropes = run.ropes; var on = -1; var most = 0f
        for (i in ropes.indices) if (ropes[i].wasted > most) { most = ropes[i].wasted; on = i }
        if (on < 0 || run.result != null) return false
        tickIn -= dt
        if (tickIn <= 0f) {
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
    private fun wind(run: Run, dt: Float) {
        val g = run.gust
        val stage = if (run.result == null) g.stage else GustStage.None // no wind under the result
        var a = 0f; var b = 0f; var rate = 0.8f
        when (stage) {
            GustStage.None -> {}
            GustStage.Warn -> { val k = (g.clock / tuning.gustWarn).coerceIn(0f, 1f); a = 0.12f + 0.58f * k * k; rate = 0.8f + 0.25f * k; windSide = g.side }
            GustStage.Blow -> { val k = g.strength.coerceIn(0f, 1f); a = 0.65f + 0.35f * k; b = 0.25f + 0.35f * k; rate = 1.05f + 0.15f * k; windSide = g.side }
        }
        val side = sidePan()
        val glide = if (stage == GustStage.None) 0.7f else 0.2f
        near.feed(dt, a * Snd.WIND.level, side, rate, glide)
        body.feed(dt, b * Snd.WIND.level, -side * 0.6f, rate * 0.78f, glide)
        if (stage != windStage) { // measured, for the log: how loud each wind was as the stage before it ended
            Log.i(Kit.TAG, "wind: $windStage ends, $stage begins: near %.3f, body %.3f, pan %.2f".format(near.volume, body.volume, side)); windStage = stage
        }
        if (stage != GustStage.Blow) return
        creakIn -= dt
        if (creakIn > 0f) return
        creakIn = 0.8f + 0.6f * rnd.nextFloat()
        var at = -1; var most = tuning.swayMin
        val ropes = run.ropes
        for (i in ropes.indices) if (!ropes[i].held && ropes[i].exposure >= most) { most = ropes[i].exposure; at = i }
        if (at >= 0) { val r = ropes[at]; val p = r.a.at; val q = r.b.at; place(Snd.CREAK, (p.x + q.x) / 2, (p.y + q.y) / 2, (p.z + q.z) / 2, 0.9f, 1f) }
    }

    /** The gust's side as the player hears it now, however they have turned since the camp was placed. */
    private fun sidePan() = windSide * WIND_PAN * cos(ctx.yaw - baseYaw)

    /** A few footsteps, not all: one climber after another gets to be heard. */
    private fun feet(run: Run, dt: Float) {
        stepIn -= dt
        if (stepIn > 0f) return
        val n = min(run.climbers.size, MOST)
        for (k in 0 until n) {
            val i = (stepNext + k) % n
            val c: Climber = run.climbers[i]
            if (c.walked < trodden[i]) trodden[i] = c.walked // walked out of the tent again
            if (c.state != ClimberState.Walk || c.walked - trodden[i] < STRIDE) continue
            trodden[i] = c.walked; stepNext = i + 1
            stepIn = 0.14f + 0.12f * rnd.nextFloat()
            if (c.rope >= 0) play(Snd.STEP, c.at, step(i), 0.6f)
            else play(when (ground(run, c.at)) { Ground.Rock -> Snd.STEP; Ground.Snow -> Snd.CRUNCH; Ground.Ice -> Snd.ICESTEP }, c.at, step(i))
            return
        }
    }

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
            play(Snd.CALL, c.at, VOICE[i] * (1.06f - 0.06f * c.left), 1.2f - 0.3f * c.left)
        }
        return any
    }

    /** Mountain air, a little lower toward dusk, and now and then a bell far off. */
    private fun air(dt: Float, daylight: Float, calm: Boolean) {
        bed.feed(dt, Snd.BED.level, 0f, 0.85f + 0.15f * daylight, 1.5f)
        if (!calm) return
        bellIn -= dt
        if (bellIn > 0f) return
        bellIn = BELL_GAP + BELL_GAP * rnd.nextFloat()
        emit(Snd.BELL, FAR_BELL, rnd.nextFloat() * 1.2f - 0.6f, 1.5f, log = false) // a G, as the music; unlogged: it must not pass for the dusk bell
    }

    private fun after(delay: Float, snd: Sound, rate: Float, gain: Float, at: P3?, who: Int = -1) {
        for (l in later) if (l.due < 0f) {
            l.due = clock + delay; l.snd = snd; l.rate = rate; l.gain = gain; l.who = who
            l.placed = at != null; l.x = at?.x ?: 0f; l.y = at?.y ?: 0f; l.z = at?.z ?: 0f
            return
        }
    }

    private fun waiting(run: Run) {
        for (l in later) if (l.due >= 0f && clock >= l.due) {
            l.due = -1f
            when {
                l.who >= 0 && l.who < run.climbers.size -> play(l.snd, run.climbers[l.who].at, l.rate, l.gain)
                l.placed -> place(l.snd, l.x, l.y, l.z, l.rate, l.gain)
                else -> emit(l.snd, l.snd.level * l.gain, 0f, l.rate)
            }
        }
    }

    private fun play(snd: Sound, at: P3, rate: Float = 1f, gain: Float = 1f) = place(snd, at.x, at.y, at.z, rate, gain)

    private fun place(snd: Sound, x: Float, y: Float, z: Float, rate: Float, gain: Float) =
        emit(snd, snd.level * gain * nearness(x, y, z), panOf(x, z), rate)

    private fun emit(snd: Sound, volume: Float, pan: Float, rate: Float, log: Boolean = true): Int {
        val id = ids.get(snd.slot)
        if (ctx.sfx.loaded(id) != true) { if (log) miss(snd); return 0 }
        val stray = 1f + (rnd.nextFloat() - 0.5f) * snd.wobble
        val stream = ctx.sfx.play(id, volume.coerceIn(0f, LOUDEST) * Mix.sound, pan, rate * stray, snd.gapMs, false, snd.priority)
        if (stream != 0 && log) note(snd)
        return stream
    }

    /** The first time each is heard, for the log's proof of coverage. */
    private fun note(snd: Sound) { if (!heard[snd.slot]) { heard[snd.slot] = true; Log.i(Kit.TAG, "sound: ${snd.label}") } }
    private fun miss(snd: Sound) { if (!missed[snd.slot]) { missed[snd.slot] = true; Log.w(Kit.TAG, "sound: ${snd.label} was due but is not ready") } }

    /** -[PAN]..[PAN]: how far to the player's right it is as they face now. Never all in one ear. */
    private fun panOf(x: Float, z: Float): Float {
        val dx = x - ctx.eye.x; val dz = z - ctx.eye.z
        val flat = sqrt(dx * dx + dz * dz)
        // yaw 0 faces -z and turns left, so the right hand points along (cos yaw, -sin yaw).
        return if (flat < 0.05f) 0f else PAN * (dx * cos(ctx.yaw) - dz * sin(ctx.yaw)) / flat
    }

    /** 1 at half a metre, about half at the far flag. */
    private fun nearness(x: Float, y: Float, z: Float) = (0.9f / (0.4f + far(x, y, z))).coerceIn(0.35f, 1.15f)

    /** The same for what flies past the face: it swells more. */
    private fun close(far: Float) = (0.75f / (0.25f + far)).coerceIn(0.3f, 1.6f)

    /** Metres from the eye. */
    private fun far(x: Float, y: Float, z: Float) = dist(x - ctx.eye.x, y - ctx.eye.y, z - ctx.eye.z)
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
                val id = ids.get(snd.slot)
                if (ctx.sfx.loaded(id) != true) { if (snd != Snd.BED) miss(snd); return } // that one is always early
                stream = ctx.sfx.play(id, volume * Mix.sound, pan, rate, 0, true, LOOP_PRIORITY)
                if (stream != 0) note(snd)
                return
            }
            volume += (target - volume) * (1f - exp(-dt / glide))
            if (target < SILENT && volume < SILENT) { stop(); return }
            ctx.sfx.setVolume(stream, volume * Mix.sound, pan)
            ctx.sfx.setRate(stream, rate)
        }

        fun stop() { ctx.sfx.stop(stream); stream = 0; volume = 0f; retry = 0f }
    }

    private companion object {
        /** The newest [load]; older ones stop. */
        @Volatile var turn = 0
        val LOCK = Any()
        const val SEED = 11
        /** Climbers at the most, and the last of them. */
        const val MOST = 7
        const val HOB = 6
        const val WAITING = 32
        const val RIDES = 3
        const val WORRY_GAP = 1.5f
        /** The band and its way out belong to the process: a restart must not make a second. */
        val band = Band(); val music = MusicOut(band)
        /** Only read and set under [LOCK]. */
        var tuned = false
        /** Seconds from the end to the theme's first bar: a bar after WARM's last chord; after GENTLE. */
        const val SUMMIT_REST = 4.1f
        const val DUSK_REST = 4.6f
        const val LOAD_WAIT_MS = 8000
        /** Pitch by climber: Ada, Bram (low), Cora, Dot (high), Evan, Fitz, Hob (lowest). */
        val VOICE = floatArrayOf(1f, 0.76f, 1.18f, 1.45f, 0.87f, 1.08f, 0.66f)
        const val CHEER_STEP = 0.15f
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
