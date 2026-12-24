package com.jamesashley.expedition.audio

import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Deed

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
