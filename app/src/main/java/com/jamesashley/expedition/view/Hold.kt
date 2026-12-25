package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.scene.Solids
import com.jamesashley.expedition.kit.scene.Uploads

/**
 * One pause for all moving meshes. When the renderer has no free copy an upload waits up to 500 ms on the main thread and is refused; meshes that each pause
 * for themselves then block one after another, and no frame gets through in which a copy could come free (g16, 20:34:12: fourteen seconds). So one that
 * waited stops them all, longer each time it is refused again. Main thread only.
 */
internal object Hold {
    val blocks get() = Uploads.blocks
    fun open(now: Long = System.nanoTime()) = Uploads.open(now)
    /** An upload took [ns] and was taken or not. */
    fun after(ns: Long, ok: Boolean, now: Long = System.nanoTime()) = Uploads.after(ns, ok, now)
    /** For tests. */
    fun reset() = Uploads.reset()
}

/** Sends a mesh of the kit unless all hold. True when it was taken. */
internal fun Solids.go(): Boolean = Hold.open() && send()
