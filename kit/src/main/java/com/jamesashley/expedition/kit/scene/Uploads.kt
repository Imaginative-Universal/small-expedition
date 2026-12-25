package com.jamesashley.expedition.kit.scene

/**
 * One pause for every mesh that is rewritten while the game runs. When the renderer has no free copy, an upload waits up to
 * 500 ms on the main thread and is refused. Meshes that each pause for themselves then block one after another, the main
 * thread never comes free, and no picture appears (up to 40 s on the emulator, 24 December). So one that waited stops them
 * all, longer each time it is refused again. Main thread only.
 */
object Uploads {
    private var until = Long.MIN_VALUE
    private var pause = FIRST
    /** Uploads that waited over 100 ms, since the start. */
    var blocks = 0
        private set

    /** Whether a mesh may be sent at [now] (System.nanoTime). */
    fun open(now: Long = System.nanoTime()) = now >= until

    /** An upload took [ns] and was taken ([ok]) or refused. */
    fun after(ns: Long, ok: Boolean, now: Long = System.nanoTime()) {
        if (ns > LONG) { blocks++; until = now + pause; pause = if (ok) FIRST else minOf(pause * 2, MOST) } else if (ok) pause = FIRST
    }

    /** For tests. */
    fun reset() { until = Long.MIN_VALUE; pause = FIRST; blocks = 0 }

    private const val LONG = 100_000_000L
    private const val FIRST = 200_000_000L
    private const val MOST = 800_000_000L
}
