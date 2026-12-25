package com.jamesashley.expedition.play

import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Level

/** The crossing without a picture, for play/WalkGame.kt. */
@Suppress("UNUSED_PARAMETER")
class PassageView(ctx: SceneContext, party: () -> List<Figure>?, private val left: () -> Unit, load: () -> Int, private val back: () -> Unit) : PassageSight {
    private var here = false
    override suspend fun build() = true
    override fun begin(level: Level) {}
    override fun leave() { here = true; left() }
    override fun draw(dt: Float, c: Crossing, sunk: Boolean, ups: Float) {}
    override fun hide() { if (here) { here = false; back() } }
    override fun close() {}
}
