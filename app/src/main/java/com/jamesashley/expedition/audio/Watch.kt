package com.jamesashley.expedition.audio

import com.jamesashley.expedition.figure.Aboard
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.figure.Deed
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Guest
import com.jamesashley.expedition.figure.Lark
import com.jamesashley.expedition.figure.Tales
import com.jamesashley.expedition.sim.ClimberState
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
    override val onHand: OnHand? get() = when (cast?.aboard) {
        Aboard.Land -> OnHand.Land
        Aboard.Hold -> OnHand.Hold
        Aboard.Ride -> OnHand.Ride
        Aboard.Greet -> OnHand.Greet
        Aboard.Show -> OnHand.Show
        Aboard.Doze -> OnHand.Doze
        else -> null
    }
    override val onHandT get() = cast?.aboardT ?: 0f
    override fun trick(who: Int): Trick? = if (onHand == null) null else when (cast?.figures?.getOrNull(who)?.deed) { Deed.Toe -> Trick.Toe; Deed.Kiss -> Trick.Kiss; Deed.Handstand -> Trick.Handstand; else -> null }
    override fun trickT(who: Int) = idleT(who)
    /** For what is a state of the figure and not a [Deed]: since when, and of whom. */
    private val since = FloatArray(Tales.N)
    /** Once a frame, before the [Director] reads it. */
    fun step(dt: Float) { for (i in since.indices) if (state(i) == null) since[i] = 0f else since[i] += dt; val g = guest; out = if (g != null && g.visible && g.out > 0.9f) out + dt else 0f }
    private fun state(who: Int): Tale? { val f = cast?.figures?.getOrNull(who) ?: return null; return if (f.wild) Tale.Wild else if (f.boxed && f.slips) Tale.Slips else if (f.boxed && who == Figure.FITZ && f.bandage > 0f) Tale.Patient else null }
    override fun tale(who: Int): Tale? = state(who) ?: cast?.tale(who)?.let { TALES[it.ordinal] }
    override fun taleT(who: Int) = if (state(who) != null) since[who] else cast?.taleT(who) ?: 0f
    override val capFlies get() = cast?.capFlies ?: false
    override val capOn get() = cast?.capOn ?: -1
    override val offers get() = cast?.offers ?: false
    override val hail get() = cast?.hailT ?: -1f
    override val hob: P3? get() = cast?.figures?.getOrNull(Figure.HOB)?.let { P3(it.x, it.y, it.z) }
    override val counts get() = cast?.figures?.getOrNull(Figure.DOT)?.deed == Deed.Count
    override val teased get() = cast?.lark == Lark.Keep
    private var out = 0f
    /** Drawn with one of the figures. */
    private val guest: Guest? get() { val f = cast?.figures ?: return null; for (x in f) x.guest?.let { return it }; return null }
    override val guestAt: P3? get() = guest?.let { if (it.visible) P3(it.x, it.y, it.z) else null }
    override val spotted get() = guest?.seen ?: 99f
    override val alone get() = if (out > 0f) out else -1f
    override val touches get() = cast?.touches ?: 0
    override val touched get() = cast?.touched ?: -1
    override val answers get() = cast?.answers ?: 0
    override val answering get() = cast?.answering ?: -1
    override fun idleT(who: Int) = cast?.figures?.getOrNull(who)?.deedT ?: 0f
}

/** A [Crew] as the [Tentside] sees it. */
internal class Round : Camp {
    var crew: Crew? = null
    override var held = false
    override var down = -1f
    override var settling = 0f
    override val aboard get() = crew?.aboard ?: false
    override val clings get() = crew?.let { it.aboard && it.clings } ?: false
    override val calls get() = crew?.calls ?: -1f
    override fun at(who: Int): P3? = crew?.figures?.getOrNull(who)?.let { if (it.visible) P3(it.x, it.y, it.z) else null }
    override val stays: Boolean get() = crew?.figures?.any { it.visible && it.state == ClimberState.Wait && (it.deed == Deed.Cold || it.deed == Deed.High || it.deed == Deed.Stamp || it.deed == Deed.Stamps || it.deed == Deed.Boo) } ?: false
    override val asks: Float get() { var t = -1f; for (f in crew?.figures ?: return t) if (f.visible && f.deed == Deed.Please) t = maxOf(t, f.deedT); return t }
    override val leaps: Float get() { for (f in crew?.figures ?: return -1f) if (f.visible && f.deed == Deed.Stamps) return f.deedT; return -1f }
    override val boo: Boolean get() = crew?.figures?.any { it.deed == Deed.Boo } ?: false
    override val lift: Float get() { val b = crew?.figures?.getOrNull(Figure.BRAM) ?: return -1f; return if (b.deed == Deed.Lift) b.deedT else -1f }
}

/** By [Deed]: the [Tale] of the same name, if it can be heard. */
private val TALES: Array<Tale?> = Array(Deed.values().size) { i -> Tale.values().firstOrNull { it.name == Deed.values()[i].name } }
