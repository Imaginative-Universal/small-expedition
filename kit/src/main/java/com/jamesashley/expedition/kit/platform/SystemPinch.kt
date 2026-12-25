package com.jamesashley.expedition.kit.platform

import com.pico.spatial.core.math.Vector3

/**
 * The system's own look-and-pinch on one of [com.jamesashley.expedition.kit.PickTargets], as one state read once a frame. It needs no hand
 * data and no permission, so it is what is left when no hand is seen. The runtime tells of one pinch up to three ways (the
 * pointer going down and up, the drag, the tap at the end); whichever comes first starts it and the first end ends it. A
 * pinch shorter than a frame still shows as [down] for one frame.
 */
class SystemPinch {
    /** A pinch is on [key]. */
    var down = false
        private set
    /** What it took: the key given to the pick target. */
    var key: Any? = null
        private set
    /** How far it has been carried since, metres, root frame. */
    var moved = Vector3(0f, 0f, 0f)
        private set
    /** Seconds it has been down. */
    var held = 0f
        private set
    /** Which way it was told of, for the log. */
    var by = ""
        private set
    /** Pinches so far. */
    var count = 0
        private set

    /** One pinch as told so far; [over] once its end was told. */
    private class Told(val key: Any, val way: String) { var x = 0f; var y = 0f; var z = 0f; var over = false }
    private var now: Told? = null
    private var next: Told? = null
    private var quiet = 0f; private var since = 99f

    /**
     * The runtime says a pinch went down on [k]. [way]: "pointer", "drag" or "tap". False when one is down already: the drag of
     * that same pinch, or the other hand's, whose end must not end the first one's.
     */
    fun press(k: Any, way: String): Boolean {
        quiet = 0f
        // The drag of a pinch the pointer has already told of.
        if (next != null || now?.over == false) return false
        if (poked && (way == "drag" || way == "tap")) return false
        next = Told(k, way); return true
    }
    /**
     * The pointer went down on [k], [finger]: only because a fingertip got into its ball, which the runtime calls Poke. With hands [seen] that is no pinch: on
     * the headset (2026-12-24) it took a rope 14 times from fingers that were still open, let it go after 0.1 to 0.9 s, and the pinch the player then made was
     * spent. The fingers tell of themselves. Its drag and its tap are not heard either. With no hand seen it is all there is, and counts.
     */
    fun pointer(k: Any, finger: Boolean, seen: Boolean): Boolean {
        if (finger && seen) { touching = true; touched = 0f; return false }
        return press(k, "pointer")
    }
    /** That fingertip is out again. */
    fun out() { touching = false; touched = 0f }
    private var touching = false; private var touched = 99f
    private val poked get() = touching && touched < STALE || !touching && touched < TOLD

    /** The pinch that is down is on [k]. */
    fun holds(k: Any) = (next ?: now)?.let { !it.over && it.key == k } == true
    /** It was carried on by [d] metres. */
    fun carry(d: Vector3) { quiet = 0f; (next ?: now)?.let { it.x += d.x; it.y += d.y; it.z += d.z } }
    fun lift() { (next ?: now)?.over = true }
    /** A tap: the whole pinch told at its end. Nothing when it has been told already. */
    fun tap(k: Any) { if (now != null || next != null || since < TOLD) return; press(k, "tap"); lift() }

    /** Once a frame, before anybody reads it. */
    fun frame(dt: Float) {
        val n = now; val s = next; touched += dt
        since = if (n != null) 0f else since + dt
        if (n != null) {
            held += dt; quiet += dt
            if (n.over || quiet > STALE) { now = null; down = false } else moved = Vector3(n.x, n.y, n.z)
        } else if (s != null) {
            now = s; next = null; down = true; key = s.key; by = s.way; held = 0f; quiet = 0f; count++; moved = Vector3(s.x, s.y, s.z)
        }
    }
    internal fun drop() { down = false; now = null; next = null }

    companion object {
        /** A pinch nothing was heard of for this long is over: its end was lost. */
        const val STALE = 12f
        /** A tap this soon after a pinch is the same one. */
        const val TOLD = 0.4f
    }
}
