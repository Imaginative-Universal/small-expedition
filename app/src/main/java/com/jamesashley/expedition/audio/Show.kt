package com.jamesashley.expedition.audio

/** What the figures do that the simulation knows nothing of. Read once a frame, after they have moved. */
internal interface Show {
    /** The summit's scene that is on, 1..8 for the expeditions, more for others; 0 none. */
    val scene: Int
    /** Its clock, seconds: below 0 while they walk to their places. */
    val sceneT: Float
    /** What climber [who] passes the time with, if it can be heard, else null; [idleT]: seconds into it. */
    fun idle(who: Int): Idle?
    fun idleT(who: Int): Float
}

/** The pastimes that have a sound (figure/Deeds.kt draws them): [snd] begins [at] seconds into it, when it is seen to happen. */
internal enum class Idle(val snd: Snd, val at: Float) {
    /** The snowball flies over whoever ducked, and lands behind them. */
    Ducked(Snd.PLOP, 1.72f),
    Tea(Snd.POUR, 0.50f),
    Nap(Snd.SNORE, 1.15f),
    /** Ada, out of the tent, over the guy rope. */
    Trip(Snd.TRIP, 0.04f),
    /** The pancake is back in the pan. */
    Pancake(Snd.SLAP, 1.73f),
    Knit(Snd.NEEDLES, 0.60f),
    /** The ski falls off the nose. */
    Balance(Snd.CLACK, 3.05f),
}
