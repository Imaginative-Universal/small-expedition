package com.jamesashley.expedition.play

import android.util.Log
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.P3
import com.pico.spatial.core.math.Vector3
import kotlin.math.acos

/** Whom the player means among the climbers on the title's mountain. Knows no SDK. */
internal object Meant {
    /** How far beside a climber's middle a look still means them, degrees; and how near a pinch must be, metres. */
    const val LOOK = 3f; const val TOUCH = 0.045f

    /** The one of [at] nearest to the [look] (unit) from [eye], or -1. */
    fun looked(eye: P3, look: P3, at: List<P3>): Int = nearest(at.map { Math.toDegrees(acos((look dot (it - eye).unit()).coerceIn(-1f, 1f)).toDouble()).toFloat() }, LOOK)
    /** The one of [at] nearest to the fingers at [hand], or -1. */
    fun touched(hand: P3, at: List<P3>): Int = nearest(at.map { it.to(hand) }, TOUCH)
    private fun nearest(off: List<Float>, most: Float): Int { var b = -1; for (i in off.indices) if (off[i] <= most && (b < 0 || off[i] < off[b])) b = i; return b }
}

/**
 * The climbers on the title can be met: whoever is looked at waves and has their name over them, and a pinch, by hand or by look, opens their page in Ada's
 * diary ([open]). Design: design/gdd/full-game-rules.md, "Knowing the seven" 6. [name] shows climber's name at a place, or takes it away. Main thread, once a frame.
 */
internal class Greeting(private val ctx: SceneContext, private val name: (Int, Vector3?) -> Unit, private val open: (Int) -> Unit) {
    /** Whom the player looks at, -1 nobody. */
    var who = -1; private set
    private var next = -1; private var time = 0f; private var rest = 0f
    private val shut = BooleanArray(2) { true }; private var told = ctx.pinch.count

    private data class Caller(val id: Int)

    /** [at]: the middle of each climber by id; empty while nobody can be met. [names]: whether the player knows their name, by id. */
    fun step(dt: Float, at: List<P3>, names: (Int) -> Boolean) {
        rest -= dt; all = at
        val eye = P3(ctx.eye.x, ctx.eye.y, ctx.eye.z); val seen = Meant.looked(eye, P3(ctx.look.x, ctx.look.y, ctx.look.z), at)
        // For a moment is no looking: eyes run over them all on the way to a button.
        if (seen != next) { next = seen; time = 0f } else time += dt
        if (seen != who && time > (if (seen < 0) LINGERS else DWELLS)) { who = seen; name(who, null) }
        at.getOrNull(who)?.let { if (names(who)) name(who, Vector3(it.x, it.y + OVER, it.z + BEFORE)) }
        at.forEachIndexed { i, p -> ctx.targets.put(made.getOrPut(i) { Caller(i) }, p.x, p.y, p.z, BALL) }
        for (k in 0..1) {
            val p = ctx.pinches[k]; val was = shut[k]; shut[k] = p?.closed ?: true; if (p == null) continue
            val m = Meant.touched(P3(p.point.x, p.point.y, p.point.z), at); if (m < 0) continue
            ctx.atThing[k] = true; if (p.closed && !was) call(m, "by hand")
        }
        if (ctx.pinch.count != told) { told = ctx.pinch.count; (ctx.pinch.key as? Caller)?.let { if (it.id < at.size) call(it.id, "by look") } }
    }
    private val made = HashMap<Int, Caller>()
    /** One pinch, told by the fingers and by the system, is one call. */
    private fun call(id: Int, how: String) { if (rest > 0f) return; rest = ONCE; Log.i(Kit.TAG, "title: climber $id called $how"); open(id) }
    private var all: List<P3> = emptyList()
    /** Where climber [id] stands now, null: nowhere. */
    fun at(id: Int): P3? = all.getOrNull(id)
    /** For whoever plays by itself: a look and a pinch on climber [id], as the system tells it. */
    fun play(id: Int) { made[id]?.let { ctx.pinch.press(it, "tap"); ctx.pinch.lift() } }
    /** Nobody can be met for now: a pinch made meanwhile was meant for something else. */
    fun hide() { shut.fill(true); told = ctx.pinch.count; next = -1; time = 0f; if (who >= 0) { who = -1; name(-1, null) } }

    private companion object {
        /** Seconds until a look counts, and until it is over; and between two calls. */
        const val DWELLS = 0.12f; const val LINGERS = 0.5f; const val ONCE = 0.6f
        /** The unseen ball the system's look must meet, metres; the name's middle so far over theirs, clear of the head beside it, and a little before it. */
        const val BALL = 0.018f; const val OVER = 0.050f; const val BEFORE = 0.02f
    }
}
