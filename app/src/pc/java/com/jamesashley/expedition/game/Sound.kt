@file:Suppress("unused", "UNUSED_PARAMETER")
package com.jamesashley.expedition.audio

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.Run

/** Silence in the shape of audio/Sounds.kt, for play/WalkGame.kt. */
class Sounds(ctx: SceneContext) {
    var settling = 0f
    fun load() {}
    fun climb(run: Run, events: List<Event>, dt: Float, cast: Cast?) {}
    fun card() {}
    fun stamped() {}
    fun sink() {}
    fun whirl(dt: Float) {}
    fun title(dt: Float) {}
    fun camp(dt: Float, crew: Crew, held: Boolean, k: Float) {}
    internal fun across(dt: Float, way: Wayfare, fresh: Boolean) {}
    fun quiet() {}
    fun sample(music: Boolean) {}
    fun release() {}
}
