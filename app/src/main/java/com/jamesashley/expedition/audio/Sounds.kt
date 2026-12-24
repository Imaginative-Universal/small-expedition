package com.jamesashley.expedition.audio

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Run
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
 * Every sound of the game, synthesised in code ([Snd] says how each is made). Reads sim/Api.kt only. Call it from the
 * main thread; only the making of the sounds runs on a worker. Its clock is the [dt] it is given, so what is waiting to
 * sound waits while the menu is open; the kit pauses what is already sounding.
 */
class Sounds(private val ctx: SceneContext) {
    private val all = Snd.values()
    private val ids = AtomicIntegerArray(all.size)
    private val heard = BooleanArray(all.size)
    private val missed = BooleanArray(all.size)
    private val rnd = Random(SEED)
    private val tuning = Tuning()

    private val bed = Held(Snd.BED); private val tune = Held(Snd.TUNE, loops = false)
    private val payout = Held(Snd.PAYOUT); private val near = Held(Snd.WIND); private val body = Held(Snd.WIND)

    private var seen: Run? = null
    private var clock = 0f
    /** Where the player faced when the camp was placed: a gust's side is meant from there. */
    private var baseYaw = 0f
    private var tuneAge = 0f; private var bellIn = BELL_FIRST
    private var pulling = false; private var wasTaut = false; private var length = 0f; private var speed = 0f
    private var windStage = GustStage.None; private var windSide = -1; private var creakIn = 0f
    private var stepIn = 0f; private var stepNext = 0
    private val trodden = FloatArray(SIX); private val callAt = FloatArray(SIX)

    /** A sound waiting its turn. [who]: from that climber, wherever they are by then; else from the place. */
    private class Later { var due = -1f; var snd = Snd.CHEER; var rate = 1f; var gain = 1f; var who = -1; var placed = false; var x = 0f; var y = 0f; var z = 0f }
    private val later = Array(WAITING) { Later() }

    /** Makes the sounds, once, at the title (off the main thread). */
    fun load() {
        val mine = ++turn
        Thread({ synchronized(LOCK) { make(mine) } }, "sounds").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** Worker thread. Gives up when a restart has begun a newer one: both write the same files in the cache. */
    private fun make(mine: Int) {
        val t0 = System.nanoTime()
        var seconds = 0f
        for (s in all) {
            if (turn != mine) return
            runCatching {
                val pcm = s.render()
                ids.set(s.ordinal, ctx.sfx.synth("expedition_${s.label}", s.seconds) { t, _ -> pcm[min((t * RATE).roundToInt(), pcm.size - 1)] })
                seconds += s.seconds
            }.onFailure { Log.w(Kit.TAG, "sound: ${s.label} not made ($it)") }
        }
        val made = (System.nanoTime() - t0) / 1_000_000
        var waited = 0
        while (waited < LOAD_WAIT_MS && all.any { ctx.sfx.loaded(ids.get(it.ordinal)) == null }) {
            if (turn != mine) return
            Thread.sleep(50); waited += 50
        }
        val bad = all.filter { ctx.sfx.loaded(ids.get(it.ordinal)) != true }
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
        feet(run, dt)
        if (run.result == null) calls(run)
        air(dt, run.daylight, run.gust.stage == GustStage.None)
        tune.feed(dt, 0f, glide = 0.5f) // the title's, if it was still playing
    }

    /** Once a frame at the title. */
    fun title(dt: Float) {
        air(dt, 1f, true)
        if (tune.stream != 0) { tuneAge += dt; if (tuneAge > TUNE_EVERY) tune.stop() }
        if (tune.stream == 0) tuneAge = 0f
        tune.feed(dt, Snd.TUNE.level)
    }

    /** The climb ends or the scene goes: loops stop. */
    fun quiet() {
        bed.stop(); tune.stop(); payout.stop(); near.stop(); body.stop()
        for (l in later) l.due = -1f
        seen = null
    }

    private fun begin(run: Run) {
        seen = run; clock = 0f; baseYaw = 0f
        pulling = false; wasTaut = false; speed = 0f; creakIn = 0f; stepIn = 0f
        trodden.fill(0f); callAt.fill(0f)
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
            is Event.TooSteep -> play(Snd.GROAN, e.at)
            is Event.TakenBack -> play(Snd.TAKEBACK, e.at)
            is Event.SteppedOn -> play(Snd.SNAP, e.at)
            is Event.FlagShown -> play(Snd.FLUTTER, e.at, 1.15f, 0.7f)
            is Event.FlagPlanted -> { play(Snd.FLUTTER, e.at); play(Snd.HORN, e.at); cheers(e.climber, 0.45f) }
            is Event.GustWarn -> { windSide = e.side; Log.i(Kit.TAG, "wind: rises from the ${if (e.side < 0) "left" else "right"}, pan %.2f".format(sidePan())) }
            is Event.GustBlow -> { windSide = e.side; emit(Snd.GUST, Snd.GUST.level, sidePan(), 1f); creakIn = 0.4f }
            is Event.GustEnd -> Unit // the wind falls by itself
            is Event.Slipped -> play(Snd.YELP, e.at, voice(e.climber))
            is Event.Rescued -> { play(Snd.SIGH, e.at, voice(e.climber)); after(0.75f, Snd.CHEER, voice(e.climber), 0.7f, e.at, e.climber) }
            is Event.Fell -> { play(Snd.YELP, e.at, voice(e.climber) * 0.88f, 0.6f); play(Snd.TUMBLE, e.at) }
            is Event.Waved -> play(Snd.HM, e.at, voice(e.climber))
            is Event.DuskWarn -> { play(Snd.BELL, e.at); after(1.7f, Snd.BELL, 1f, 0.75f, e.at) }
            is Event.Done -> if (e.result.dusk) after(0.8f, Snd.GENTLE, 1f, 1f, null) else { cheers(0, 0.1f); after(1.2f, Snd.WARM, 1f, 1f, null) }
            else -> Unit // the full game's events: the sound lane's next job
        }
    }

    /** Six little voices one after another, [first] first. */
    private fun cheers(first: Int, delay: Float) {
        for (k in 0 until SIX) {
            val c = (first.coerceAtLeast(0) + k) % SIX
            after(delay + k * CHEER_STEP + rnd.nextFloat() * 0.05f, Snd.CHEER, voice(c), 1f, null, c)
        }
    }

    private fun voice(climber: Int) = VOICE[climber.coerceIn(0, SIX - 1)]

    /** The rope running off the coil: louder the faster it runs, higher the longer it is; a creak when it goes taut. */
    private fun rope(run: Run, dt: Float) {
        val p = run.pull
        if (p == null) { pulling = false; wasTaut = false; speed = 0f; payout.feed(dt, 0f, glide = 0.06f); return }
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
        for (k in 0 until SIX) {
            val i = (stepNext + k) % SIX
            val c: Climber = run.climbers[i]
            if (c.walked < trodden[i]) trodden[i] = c.walked // walked out of the tent again
            if (c.state != ClimberState.Walk || c.walked - trodden[i] < STRIDE) continue
            trodden[i] = c.walked; stepNext = i + 1
            stepIn = 0.14f + 0.12f * rnd.nextFloat()
            play(Snd.STEP, c.at, 0.6f + 0.4f * VOICE[i], if (c.rope >= 0) 0.6f else 1f)
            return
        }
    }

    /** Whoever dangles calls from there, sooner and sooner as their time runs out; not while they are held. */
    private fun calls(run: Run) {
        for (i in 0 until SIX) {
            val c = run.climbers[i]
            if (c.state != ClimberState.Dangle) { callAt[i] = clock + 0.7f; continue } // the yelp comes first
            if (clock < callAt[i]) continue
            callAt[i] = clock + 0.95f + 1.0f * c.left + 0.25f * rnd.nextFloat()
            play(Snd.CALL, c.at, VOICE[i] * (1.06f - 0.06f * c.left), 1.2f - 0.3f * c.left)
        }
    }

    /** Mountain air, a little lower toward dusk, and now and then a bell far off. */
    private fun air(dt: Float, daylight: Float, calm: Boolean) {
        bed.feed(dt, Snd.BED.level, 0f, 0.85f + 0.15f * daylight, 1.5f)
        if (!calm) return
        bellIn -= dt
        if (bellIn > 0f) return
        bellIn = BELL_GAP + BELL_GAP * rnd.nextFloat()
        emit(Snd.BELL, FAR_BELL, rnd.nextFloat() * 1.2f - 0.6f, 1.35f, log = false) // unlogged: it must not pass for the dusk bell
    }

    private fun after(delay: Float, snd: Snd, rate: Float, gain: Float, at: P3?, who: Int = -1) {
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
                l.who >= 0 -> play(l.snd, run.climbers[l.who].at, l.rate, l.gain)
                l.placed -> place(l.snd, l.x, l.y, l.z, l.rate, l.gain)
                else -> emit(l.snd, l.snd.level * l.gain, 0f, l.rate)
            }
        }
    }

    private fun play(snd: Snd, at: P3, rate: Float = 1f, gain: Float = 1f) = place(snd, at.x, at.y, at.z, rate, gain)

    private fun place(snd: Snd, x: Float, y: Float, z: Float, rate: Float, gain: Float) =
        emit(snd, snd.level * gain * nearness(x, y, z), panOf(x, z), rate)

    private fun emit(snd: Snd, volume: Float, pan: Float, rate: Float, log: Boolean = true) {
        val id = ids.get(snd.ordinal)
        if (ctx.sfx.loaded(id) != true) { if (log) miss(snd); return }
        val stray = 1f + (rnd.nextFloat() - 0.5f) * snd.wobble
        val stream = ctx.sfx.play(id, volume.coerceIn(0f, LOUDEST), pan, rate * stray, snd.gapMs, false, snd.priority)
        if (stream != 0 && log) note(snd)
    }

    /** The first time each is heard, for the log's proof of coverage. */
    private fun note(snd: Snd) { if (!heard[snd.ordinal]) { heard[snd.ordinal] = true; Log.i(Kit.TAG, "sound: ${snd.label}") } }
    private fun miss(snd: Snd) { if (!missed[snd.ordinal]) { missed[snd.ordinal] = true; Log.w(Kit.TAG, "sound: ${snd.label} was due but is not ready") } }

    /** -[PAN]..[PAN]: how far to the player's right it is as they face now. Never all in one ear. */
    private fun panOf(x: Float, z: Float): Float {
        val dx = x - ctx.eye.x; val dz = z - ctx.eye.z
        val flat = sqrt(dx * dx + dz * dz)
        // yaw 0 faces -z and turns left, so the right hand points along (cos yaw, -sin yaw).
        return if (flat < 0.05f) 0f else PAN * (dx * cos(ctx.yaw) - dz * sin(ctx.yaw)) / flat
    }

    /** 1 at half a metre, about half at the far flag. */
    private fun nearness(x: Float, y: Float, z: Float): Float {
        val dx = x - ctx.eye.x; val dy = y - ctx.eye.y; val dz = z - ctx.eye.z
        return (0.9f / (0.4f + sqrt(dx * dx + dy * dy + dz * dz))).coerceIn(0.35f, 1.15f)
    }

    /** One long sound whose level, side and pitch follow the game. Retried until SoundPool has it ready; stops at silence. */
    private inner class Held(private val snd: Snd, private val loops: Boolean = true) {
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
                volume = if (loops) SILENT else target
                val id = ids.get(snd.ordinal)
                if (ctx.sfx.loaded(id) != true) { if (snd != Snd.BED && snd != Snd.TUNE) miss(snd); return } // those two are always early
                stream = ctx.sfx.play(id, volume, pan, rate, 0, loops, LOOP_PRIORITY)
                if (stream != 0) note(snd)
                return
            }
            volume += (target - volume) * (1f - exp(-dt / glide))
            if (target < SILENT && volume < SILENT) { stop(); return }
            ctx.sfx.setVolume(stream, volume, pan)
            if (loops) ctx.sfx.setRate(stream, rate)
        }

        fun stop() { ctx.sfx.stop(stream); stream = 0; volume = 0f; retry = 0f }
    }

    private companion object {
        /** The newest [load]; older ones stop. */
        @Volatile var turn = 0
        val LOCK = Any()
        const val SEED = 11
        const val SIX = 6
        const val WAITING = 24
        const val LOAD_WAIT_MS = 8000
        /** Pitch by climber: Ada, Bram (low), Cora, Dot (high), Evan, Fitz. */
        val VOICE = floatArrayOf(1f, 0.76f, 1.18f, 1.45f, 0.87f, 1.08f)
        const val CHEER_STEP = 0.15f
        const val PAN = 0.75f
        const val WIND_PAN = 0.8f
        const val LOUDEST = 0.5f
        /** Metres of rope a second at which the pay-out is loudest. */
        const val PAYOUT_FULL = 0.6f
        /** Metres between the footsteps of one climber that may be heard. */
        const val STRIDE = 0.014f
        const val TUNE_EVERY = 26f
        const val BELL_FIRST = 18f
        const val BELL_GAP = 24f
        const val FAR_BELL = 0.05f
        const val LOOP_PRIORITY = 5
        const val RETRY = 0.25f
        const val SILENT = 0.003f
    }
}
