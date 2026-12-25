package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.figure.Cast
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.Climber
import com.jamesashley.expedition.sim.ClimberState
import com.jamesashley.expedition.sim.GustStage
import com.jamesashley.expedition.sim.Run
import com.jamesashley.expedition.ui.PanelSize
import com.pico.spatial.core.math.Vector3

/**
 * The name beside a climber (design/story.md 3), over their head and turned to the player, as long as [Names] says. [show] tells the panel whose name it is, -1 nobody.
 * It never stands there while there is something to do. Main thread only.
 */
internal class Tag(private val ctx: SceneContext, lives: Lives, private val id: String, private val show: (Int) -> Unit) {
    private val names = Names(lives); private var on = -1

    /** [taught]: the guide hand is out. */
    fun step(dt: Float, run: Run, cast: Cast, taught: Boolean) {
        val all = run.climbers; val busy = run.result != null || run.pull != null || run.basket?.held == true || run.gust.stage != GustStage.None || taught || all.any { it.state in TROUBLE }
        if (names.step(dt, cast.looked, touched(run, cast), busy)) Log.i(Kit.TAG, "name: ${names.who}")
        // Over the figure as it is drawn: while they wait they stroll about, away from where the rules have them.
        val f = if (names.who < 0) null else cast.figures.firstOrNull { it.id == names.who && it.visible }
        if (f == null) { hide(); return }
        if (on != f.id) { on = f.id; show(on) }
        val half = PanelSize.TAG_H * ctx.mPerDp * PanelSize.TAG_SCALE / 2f
        ctx.show(id, Vector3(f.x, over(f, cast.figures) + half + GAP, f.z), PanelSize.TAG_SCALE)
    }
    /** Whom a hand asks about: a fingertip that rests near them, or whoever stands alone on the palm. */
    private fun touched(run: Run, cast: Cast): Int {
        if (cast.fingered >= 0) return cast.fingered
        val p = run.palm ?: return -1; if (p.aboard != 1) return -1
        return run.climbers.filter { it.state == ClimberState.Ride }.minByOrNull { c: Climber -> c.at.to(p.at) }?.takeIf { it.at.to(p.at) < ON_PALM }?.id ?: -1
    }
    fun hide() { if (on >= 0) { on = -1; ctx.show(id, null); show(-1) } }

    private companion object {
        val TROUBLE = setOf(ClimberState.Dangle, ClimberState.Held, ClimberState.Fall, ClimberState.Tug)
        /** Metres: the air over a hat; how far from the palm's middle somebody still stands on it. */
        const val GAP = 0.008f; const val ON_PALM = 0.12f
    }
}

/** A climber's height with the hat, metres; and how near somebody must be, seen from above, to be standing on their shoulders. */
private const val TALL = 0.044f
private const val STACKED = 0.022f

/** How high the lower edge of [f]'s name may begin: over the hat, and over whoever stands on their shoulders. */
internal fun over(f: Figure, all: List<Figure>): Float {
    var top = f.y + TALL * f.big
    for (o in all) if (o !== f && o.visible && o.y > f.y + TALL * f.big * 0.3f && kotlin.math.abs(o.x - f.x) < STACKED * f.big && kotlin.math.abs(o.z - f.z) < STACKED * f.big) top = maxOf(top, o.y + TALL * o.big)
    return top
}
