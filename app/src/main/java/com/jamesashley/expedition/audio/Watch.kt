package com.jamesashley.expedition.audio

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.figure.Deed
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.sim.P3

/** A [Cast] as the [Director] sees it. */
internal class Watch : Show {
    var cast: Cast? = null
    override val scene get() = cast?.scene ?: 0
    override val sceneT get() = cast?.sceneT ?: 0f
    override fun idle(who: Int): Idle? = when (cast?.figures?.getOrNull(who)?.deed) {
        Deed.Duck -> Idle.Ducked
        Deed.Tea -> Idle.Tea
        Deed.Nap -> Idle.Nap
        Deed.Trip -> Idle.Trip
        Deed.Pancake -> Idle.Pancake
        Deed.Knit -> Idle.Knit
        Deed.Balance -> Idle.Balance
        else -> null
    }
    override fun idleT(who: Int) = cast?.figures?.getOrNull(who)?.deedT ?: 0f
}

/** A [Crew] as the [Tentside] sees it. */
internal class Round : Camp {
    var crew: Crew? = null
    override var held = false
    override var down = -1f
    override fun at(who: Int): P3? = crew?.figures?.getOrNull(who)?.let { if (it.visible) P3(it.x, it.y, it.z) else null }
    override val lift: Float get() { val b = crew?.figures?.getOrNull(Figure.BRAM) ?: return -1f; return if (b.deed == Deed.Lift) b.deedT else -1f }
}
