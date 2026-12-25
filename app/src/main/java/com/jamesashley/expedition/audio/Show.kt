package com.jamesashley.expedition.audio

import com.jamesashley.expedition.sim.P3

/** What the figures do that the simulation knows nothing of. Read once a frame, after they have moved. */
internal interface Show {
    /** The summit's scene that is on, 1..8 for the expeditions, more for others; 0 none. */
    val scene: Int
    /** Its clock, seconds: below 0 while they walk to their places. */
    val sceneT: Float
    /** What climber [who] passes the time with, if it can be heard, else null; [idleT]: seconds into it. */
    fun idle(who: Int): Idle?
    fun idleT(who: Int): Float
    /** What those on the player's hand are at, null while nobody is on it or nothing in particular; for how long, seconds. */
    val onHand: OnHand? get() = null
    val onHandT: Float get() = 0f
    /** What climber [who] does there that can be heard, else null; [trickT]: seconds into it. */
    fun trick(who: Int): Trick? = null
    fun trickT(who: Int): Float = 0f
    /** Their part in a small story of this expedition, else null; [taleT]: seconds into it. The cap of 4: in the air; whose head it is on, or was. */
    fun tale(who: Int): Tale? = null
    fun taleT(who: Int): Float = 0f
    val capFlies: Boolean get() = false
    val capOn: Int get() = -1
    /** The first rope's end is held up to the player, now ([Snd.HERE]). */
    val offers: Boolean get() = false
    /** Hob, alone on his ledge, has jumped up and calls: since when, seconds, below 0 else; and where he is. Then: Dot counts how far up he has come. */
    val hail: Float get() = -1f
    val hob: P3? get() = null
    val counts: Boolean get() = false
    /** The cap is not the wind's but thrown about. */
    val teased: Boolean get() = false
    /** Somebody at the tent: where, null if nobody; seconds since one of the six saw them; seconds since they came out, when all had left, below 0 before. */
    val guestAt: P3? get() = null
    val spotted: Float get() = 99f
    val alone: Float get() = -1f
    /** How often a mitten has met the player's fingertip, and whose it was, -1 nobody's; how often a long look was answered, and by whom. */
    val touches: Int get() = 0
    val touched: Int get() = -1
    val answers: Int get() = 0
    val answering: Int get() = -1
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
