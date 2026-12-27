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

/** A static mesh to be made: [draw] fills it, on any thread; [use] gets it, on the main thread. [none]: called instead when nothing was drawn; without it that is a fault. */
internal class Job(val name: String, val draw: (BakeMesh) -> Unit, val none: (() -> Unit)? = null, val use: (MeshResource) -> Unit)

/**
 * Makes many meshes without holding a frame: their corners are written on another thread, and the main thread, which alone may call
 * the SDK, goes on making them until its slice of the frame is spent, then lets a frame pass. Counts where the time went ([told]).
 * One for each stretch of work, used from the main thread.
 */
internal class Works(private val meshes: Meshes) {
    private val from = System.nanoTime(); private var since = from
    private val far = AtomicLong(); private var main = 0L; private var frames = 0L; private var idle = 0L; private var longest = 0L; private var doing = ""; private var long = ""; /** Main thread, by size of mesh: how many, quads, nanoseconds. */ private val sizes = LongArray(6); private var slices = 0; private var slice = SLICE
    var made = 0; private set

    private fun stop(): Long { val now = System.nanoTime(); val own = now - since; main += own; if (own > longest) { longest = own; long = doing.ifEmpty { "the start" } }; return now }

    /** The dearest of the other threads' work. */
    private var dear = ""; private var dearest = 0L
    @Synchronized private fun count(name: String, ns: Long) { far.addAndGet(ns); if (ns > dearest) { dearest = ns; dear = name } }
    /** Work for another thread, begun now; get it with [wait]. */
    fun <T> away(scope: CoroutineScope, name: String, work: suspend () -> T): Deferred<T> = scope.async(Dispatchers.Default) { val t = System.nanoTime(); work().also { count(name, System.nanoTime() - t) } }
    /** Until [d] is ready; the frames go on meanwhile. */
    suspend fun <T> wait(d: Deferred<T>): T { val t = stop(); return d.await().also { since = System.nanoTime(); idle += since - t } }
    /** Between two calls of the SDK: lets a frame pass when this one's slice is spent. Where frames are long already the slice is a quarter of one, [MOST] at most. */
    suspend fun breathe(what: String) {
        doing = if (doing.isEmpty()) what else "$doing, $what"
        if (System.nanoTime() - since < slice) return
        val t = stop(); doing = ""; slices++; delay(PAUSE); since = System.nanoTime(); frames += since - t; slice = ((since - t) / 4).coerceIn(SLICE, MOST)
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
            val t0 = System.nanoTime(); val quads = b.verts / 4
            val drawn = b.build(j.name); if (drawn == null) { checkNotNull(j.none) { "nothing baked for ${j.name}" }(); free.trySend(b); continue }
            val m = meshes.keep(drawn); free.trySend(b); j.use(m); made++; val s = if (quads < 200) 0 else 3; sizes[s]++; sizes[s + 1] += quads.toLong(); sizes[s + 2] += System.nanoTime() - t0
            val apart = gently?.invoke() ?: 0L; if (apart == 0L) breathe(j.name) else { doing = j.name; val t = stop(); doing = ""; slices++; delay(apart); since = System.nanoTime(); frames += since - t }
        }
    }

    /** Where the time went, for the log. */
    fun told(): String { stop().also { since = it }; fun ms(n: Long) = n / 1000000
        return "%d ms: main thread %d in %d slices, the longest %.1f (%s); frames let pass %d; waiting for the other threads %d, which worked %d, most on %s, %d; %d meshes, %s".format(ms(System.nanoTime() - from), ms(main), slices + 1, longest / 1e6, long, ms(frames), ms(idle), ms(far.get()), dear, ms(dearest), made, size(0, "small") + ", " + size(3, "big")) }

    private fun size(s: Int, name: String) = "%d $name of %d quads %.1f ms each".format(sizes[s], sizes[s + 1] / max(1L, sizes[s]), sizes[s + 2] / 1e6 / max(1L, sizes[s]))

    private companion object { /** Nanoseconds. */ const val SLICE = 4_000_000L; const val MOST = 12_000_000L; const val PAUSE = 12L; /** Meshes filled ahead of the main thread. */ const val PRESSES = 6 }
}
