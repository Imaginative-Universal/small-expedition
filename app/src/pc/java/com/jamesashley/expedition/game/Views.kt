@file:Suppress("unused", "UNUSED_PARAMETER")
package com.jamesashley.expedition.view

import android.graphics.Bitmap
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Crew
import com.jamesashley.expedition.figure.Worn
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Event
import com.jamesashley.expedition.sim.LedgeSpec
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Standing
import com.jamesashley.expedition.terrain.Tabletop
import com.pico.spatial.core.ecs.Entity

/* What the climb draws, for play/WalkGame.kt: nothing is drawn, only told. The shapes are those of PeakView.kt, Between.kt and CampView.kt. */

/** Rises for as long as the real one does; [all] are those that are not disposed of. */
class PeakView(ctx: SceneContext, root: Entity) {
    init { all += this }
    internal val cast: Cast = blank(); var quick = false; var uploadNs = 0L; var crossed = false; var homeward = false; var gave = 0; private set
    private var t = 0f; var at: Stand? = null; val risen get() = t >= 2.2f
    internal val lit get() = 1f; var worn: (Int) -> Worn = { Worn.NONE }; var teaches: (com.jamesashley.expedition.sim.Cue) -> Boolean = { true }
    suspend fun prepare(rock: Massif, on: Base) {}
    suspend fun stand(run: Run, rock: Massif, stand: Stand, standing: Standing?, table: Tabletop?) { at = stand; made++ }
    fun reset(run: Run) { t = 0f; crossed = false }
    fun draw(run: Run, events: List<Event>, dt: Float, fade: Float) { t += dt }
    suspend fun photograph(run: Run, result: Result): Bitmap? = null
    fun dispose() { all -= this }
    companion object { val all = ArrayList<PeakView>(); var made = 0
        private val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").let { it.isAccessible = true; it.get(null) as sun.misc.Unsafe }
        /** Seven whom nobody looks at: no name stands beside them (play/Tag.kt). */
        private fun blank(): Cast = (unsafe.allocateInstance(Cast::class.java) as Cast).also { c -> unsafe.putObject(c, unsafe.objectFieldOffset(Cast::class.java.getDeclaredField("notice")), com.jamesashley.expedition.figure.Notice()); /* tells nothing */ unsafe.putObject(c, unsafe.objectFieldOffset(Cast::class.java.getDeclaredField("two")), unsafe.allocateInstance(com.jamesashley.expedition.figure.TwoLeft::class.java)) } }
}

/** The rock under a lifted mountain: the real shape, and how high it stands out of the furniture. */
internal class BaseView(ctx: SceneContext, val stand: Stand) {
    init { all += this }
    var high = 0f; private set
    suspend fun build(rock: Massif) = com.jamesashley.expedition.terrain.Plinth.under(rock, stand.drop, Tabletop(stand.rim!!))
    fun draw(k: Float, sky: Sky, light: Float) { high = k }
    fun close() { all -= this }
    companion object { val all = ArrayList<BaseView>() }
}

/** Which mountains have been sent into the snow. */
class Between(ctx: SceneContext) {
    val gone = ArrayList<Stand>()
    fun build() {}
    fun take(v: TitleView) {}
    fun take(v: CampView) {}
    fun begin(stand: Stand, sky: Sky, level: Int) { gone += stand }
    fun end() {}
    fun draw(dt: Float) {}
    fun dispose() {}
}

class CampView(ctx: SceneContext, root: Entity) {
    suspend fun build(sky: Sky, level: Level?) {}
    var worn: (Int) -> Worn = { Worn.NONE }
    fun scout(dt: Float, look: P3, risen: P3?, over: Boolean, fade: Float, ahead: Float?, goal: P3?) {}
    val raftAt: P3? get() = null
    fun draw(tent: P3, held: Boolean, hot: Boolean, offer: Stand?, dt: Float, fade: Float, placed: Stand?, camp: LedgeSpec?, palm: P3?, showPalm: P3?, settling: Float, normal: P3, ahead: P3?, right: Boolean, near: P3?, mark: P3?, nowhere: Boolean) {}
    val standing get() = false
    var heard: ((Float, Crew, Boolean, Float) -> Unit)? = null
    fun dispose() {}
}
