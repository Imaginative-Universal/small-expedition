package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Solids

/**
 * One pause for all moving meshes. When the renderer has no free copy an upload waits up to 500 ms on the main thread and is refused; meshes that each pause
 * for themselves then block one after another, and no frame gets through in which a copy could come free (g16, 20:34:12: fourteen seconds). So one that
 * waited stops them all, longer each time it is refused again. Main thread only.
 */
internal object Hold {
    private var until = Long.MIN_VALUE; private var pause = FIRST
    /** Uploads that waited over 100 ms, since the start. */
    var blocks = 0; private set
    fun open(now: Long = System.nanoTime()) = now >= until
    /** An upload took [ns] and was taken or not. */
    fun after(ns: Long, ok: Boolean, now: Long = System.nanoTime()) {
        if (ns > LONG) { blocks++; until = now + pause; pause = if (ok) FIRST else minOf(pause * 2, MOST) } else if (ok) pause = FIRST
    }
    /** For tests. */
    fun reset() { until = Long.MIN_VALUE; pause = FIRST; blocks = 0 }
    private const val LONG = 100_000_000L; private const val FIRST = 200_000_000L; private const val MOST = 800_000_000L
}

/** Sends a mesh of the kit unless all hold. True when it was taken. */
internal fun Solids.go(): Boolean { val t = System.nanoTime(); if (!Hold.open(t)) return false; send(); val ok = sent > 0; val now = System.nanoTime(); if (ok || now - t > 100_000_000L) Hold.after(now - t, ok, now); return ok }
