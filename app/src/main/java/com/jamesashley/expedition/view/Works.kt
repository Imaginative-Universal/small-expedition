package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.BakeMesh
import com.pico.spatial.core.ecs.resource.MeshResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

/** A static mesh to be made: [draw] fills it, on any thread; [use] gets it, on the main thread. */
internal class Job(val name: String, val draw: (BakeMesh) -> Unit, val use: (MeshResource) -> Unit)

/**
 * Makes many meshes without holding a frame: their corners are written on another thread, and the main thread, which alone may call
 * the SDK, goes on making them until its slice of the frame is spent, then lets a frame pass. Counts where the time went ([told]).
 * One for each stretch of work, used from the main thread.
 */
internal class Works(private val meshes: Meshes) {
    private val from = System.nanoTime(); private var since = from
    private val far = AtomicLong(); private var main = 0L; private var frames = 0L; private var idle = 0L; private var longest = 0L; private var slices = 0; private var slice = SLICE
    var made = 0; private set

    private fun stop(): Long { val now = System.nanoTime(); val own = now - since; main += own; longest = max(longest, own); return now }

    /** The dearest of the other threads' work. */
    private var dear = ""; private var dearest = 0L
    @Synchronized private fun count(name: String, ns: Long) { far.addAndGet(ns); if (ns > dearest) { dearest = ns; dear = name } }
    /** Work for another thread, begun now; get it with [wait]. */
    fun <T> away(scope: CoroutineScope, name: String, work: suspend () -> T): Deferred<T> = scope.async(Dispatchers.Default) { val t = System.nanoTime(); work().also { count(name, System.nanoTime() - t) } }
    /** Until [d] is ready; the frames go on meanwhile. */
    suspend fun <T> wait(d: Deferred<T>): T { val t = stop(); return d.await().also { since = System.nanoTime(); idle += since - t } }
    /** Between two calls of the SDK: lets a frame pass when this one's slice is spent. Where frames are long already the slice is a quarter of one, [MOST] at most. */
    suspend fun breathe() {
        if (System.nanoTime() - since < slice) return
        val t = stop(); slices++; delay(PAUSE); since = System.nanoTime(); frames += since - t; slice = ((since - t) / 4).coerceIn(SLICE, MOST)
    }

    /** Makes all [jobs], in their order. With [gently] one at a time and that many milliseconds between two, for work beside a climb. */
    suspend fun make(jobs: List<Job>, gently: (() -> Long)? = null) = coroutineScope {
        val free = Channel<BakeMesh>(PRESSES); val full = Channel<Pair<Job, BakeMesh>>(PRESSES)
        launch(Dispatchers.Default) {
            for ((n, j) in jobs.withIndex()) { val b = if (n < PRESSES) BakeMesh() else free.receive(); val t = System.nanoTime(); b.clear(); j.draw(b); count(j.name, System.nanoTime() - t); full.send(j to b) }
            full.close()
        }
        while (true) {
            var next = full.tryReceive().getOrNull()
            if (next == null) { val t = stop(); next = full.receiveCatching().getOrNull(); since = System.nanoTime(); idle += since - t }
            val (j, b) = next ?: break
            val m = meshes.keep(checkNotNull(b.build(j.name)) { "nothing baked for ${j.name}" }); free.trySend(b); j.use(m); made++
            if (gently == null) breathe() else { val t = stop(); slices++; delay(gently()); since = System.nanoTime(); frames += since - t }
        }
    }

    /** Where the time went, for the log. */
    fun told(): String { stop().also { since = it }; fun ms(n: Long) = n / 1000000
        return "%d ms: main thread %d in %d slices, the longest %.1f; frames let pass %d; waiting for the other threads %d, which worked %d, most on %s, %d; %d meshes".format(ms(System.nanoTime() - from), ms(main), slices + 1, longest / 1e6, ms(frames), ms(idle), ms(far.get()), dear, ms(dearest), made) }

    private companion object { /** Nanoseconds. */ const val SLICE = 4_000_000L; const val MOST = 12_000_000L; const val PAUSE = 12L; /** Meshes filled ahead of the main thread. */ const val PRESSES = 6 }
}
