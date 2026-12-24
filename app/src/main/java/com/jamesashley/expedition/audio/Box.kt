package com.jamesashley.expedition.audio

import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.jamesashley.expedition.kit.Kit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicIntegerArray

/**
 * All sounds in one SoundPool that lives as long as the process: a Restart finds them ready. (The kit's own is thrown away with its
 * host.) They come from the [Store]; what is not there yet is made, the first minute's sounds first ([ORDER]). The kit cannot
 * pause this pool, so the music's thread does it ([hold]).
 */
internal object Box : Speaker {
    private val pool = SoundPool.Builder().setMaxStreams(STREAMS)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = AtomicIntegerArray(SOUNDS.size)
    /** By SoundPool's id: whether it could be decoded. */
    private val done = ConcurrentHashMap<Int, Boolean>()
    private val last = LongArray(SOUNDS.size)
    /** The newest streams, to stop them all by. */
    private val streams = IntArray(24); private var at = 0
    private var held = false
    private var busy = false

    init { pool.setOnLoadCompleteListener { _, id, status -> done[id] = status == 0 } }

    override fun ready(sound: Sound) = done[ids.get(sound.slot)] == true

    /** Gets every sound that is not ready yet, on a worker. At any time, again and again. */
    @Synchronized fun load(cache: File) {
        if (busy) return
        val open = ORDER.filter { !ready(it) }
        if (open.isEmpty()) { Log.i(Kit.TAG, "sounds: all ${SOUNDS.size} still ready"); return }
        busy = true
        Thread({
            android.os.Process.setThreadPriority(WORKER) // from 10 up Android gives a thread only a small share of the processor
            try { fill(Store(cache), open) } finally { synchronized(this) { busy = false } }
        }, "sounds").apply { isDaemon = true; start() }
    }

    private fun fill(store: Store, open: List<Sound>) {
        val t0 = System.nanoTime(); fun ms() = (System.nanoTime() - t0) / 1_000_000
        var made = 0; var first = 0L
        for ((i, s) in open.withIndex()) {
            runCatching { val f = store.find(s) ?: store.make(s).also { made++ }; ids.set(s.slot, pool.load(f.path, 1)) }.onFailure { Log.w(Kit.TAG, "sound: ${s.label} not made ($it)") }
            if (i == FIRST - 1) first = ms()
        }
        val all = ms(); var waited = 0
        while (waited < LOAD_WAIT_MS && open.any { val id = ids.get(it.slot); id != 0 && done[id] == null }) { Thread.sleep(50); waited += 50 }
        val bad = open.filter { !ready(it) }
        Log.i(Kit.TAG, "sounds: ${SOUNDS.size - bad.size} ready, ${bad.size} failed; $made made and ${open.size - made} from the cache; the first $FIRST after $first ms, all after $all ms, decoded after ${ms()} ms" + bad.joinToString("") { " " + it.label })
        runCatching { store.tidy() }
    }

    override fun play(sound: Sound, volume: Float, pan: Float, rate: Float, gapMs: Long, loop: Boolean, priority: Int): Int {
        if (!ready(sound)) return 0
        val now = System.nanoTime() / 1_000_000
        if (gapMs > 0 && now - last[sound.of.slot] < gapMs) return 0
        last[sound.of.slot] = now
        val stream = pool.play(ids.get(sound.slot), left(volume, pan), right(volume, pan), priority, if (loop) -1 else 0, rate.coerceIn(0.5f, 2f))
        if (stream != 0) { streams[at] = stream; at = (at + 1) % streams.size }
        return stream
    }
    override fun volume(stream: Int, volume: Float, pan: Float) { if (stream != 0) pool.setVolume(stream, left(volume, pan), right(volume, pan)) }
    override fun rate(stream: Int, rate: Float) { if (stream != 0) pool.setRate(stream, rate.coerceIn(0.5f, 2f)) }
    override fun stop(stream: Int) { if (stream != 0) pool.stop(stream) }

    /** Stops everything, also what stands still under the menu. */
    fun hush() { for (i in streams.indices) { stop(streams[i]); streams[i] = 0 } }

    /** Under the menu, or away: all of it stands still, and goes on after. What is played while held is heard ([Sounds.sample]). */
    fun hold(on: Boolean) {
        if (on == held) return
        held = on
        if (on) pool.autoPause() else pool.autoResume()
        Log.i(Kit.TAG, if (on) "sounds: stand still" else "sounds: go on")
    }

    private fun left(v: Float, pan: Float) = v * (if (pan > 0f) 1f - pan.coerceAtMost(1f) else 1f)
    private fun right(v: Float, pan: Float) = v * (if (pan < 0f) 1f + pan.coerceAtLeast(-1f) else 1f)

    private const val STREAMS = 12
    private const val WORKER = 5
    private const val LOAD_WAIT_MS = 8000
}
