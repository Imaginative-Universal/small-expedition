package com.jamesashley.expedition.figure.sdk

import android.util.Log
import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.Rig
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.sim.ClimberState
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Not part of the game: seven climbers 0.6 m before the eye while each way of drawing them takes its turn for [EACH] seconds: first all
 * walk on the spot; then, as in a real wait, two take turns at walking for 3 s and all stand for 2.5 s, five or more at rest (ways D and E).
 *  After each turn one line in the log, `bench: <way>: ...`; after the last `bench: done`, and it goes
 * round again, so that a run can be left alone and the later rounds compared. The first [SETTLE] seconds of a turn are not
 * counted: meshes are made then, and the first uploads send everything.
 */
class Bench : Chapter() {
    override val name get() = "bench"
    private lateinit var figures: List<Figure>
    private var draw: FigureDraw? = null
    private var way = -1; private var t = 0f; private var round = 1; private var last = 0L
    private class Sum { var n = 0; var all = 0L; var worst = 0L; fun add(x: Long) { n++; all += x; worst = max(worst, x) }; val mean get() = if (n == 0) 0.0 else all / 1e6 / n; fun say() = "%.2f (worst %.2f)".format(mean, worst / 1e6); fun clear() { n = 0; all = 0; worst = 0 } }
    private val pose = Sum(); private val write = Sum(); private val calls = Sum(); private val update = Sum(); private val frame = Sum()
    private var bytes = 0L; private var refused = 0; private var sends = 0; private var made = 0.0

    override suspend fun build() {
        val t0 = System.nanoTime()
        val rigs: List<Rig> = withContext(Dispatchers.Default) { Models.rigs(ctx.context.assets) }
        figures = rigs.map { Figure(it) }
        Log.i(Kit.TAG, "bench: seven models read in %.0f ms, %s quads".format((System.nanoTime() - t0) / 1e6, rigs.joinToString { "${it.quads}" }))
    }

    private fun make(i: Int): FigureDraw {
        val at = place(3); val half = Vector3(0.4f, 0.15f, 0.2f)
        return when (i) { 0 -> OneMesh(root, CAP, at, half); 1 -> ManyParts(root, figures.map { it.rig }); 2 -> OneMesh(root, CAP, at, half, near = 2); 4 -> TwoMeshes(root, CAP, at, half); else -> OneMesh(root, CAP, at, half) }
    }
    private fun place(i: Int) = ctx.ahead(AHEAD, ctx.eyeHeight - 0.10f, (i - 3) * 0.055f)

    override fun update(dt: Float) {
        val t0 = System.nanoTime()
        if (way < 0 || t >= EACH) { if (way >= 0) tell(); next(); return }
        t += dt
        val eye = ctx.eye
        for (i in figures.indices) { val f = figures[i]; val p = place(i)
            val goes = way < WAITS || t % 5.5f < 3f && (i == (t / 5.5f).toInt() % 7 || i == ((t / 5.5f).toInt() + 3) % 7)
            f.state = if (goes && way < WAITS) ClimberState.Walk else ClimberState.Wait; if (goes) f.walked += 0.07f * dt; f.faceX = eye.x - p.x; f.faceZ = eye.z - p.z; f.place(p.x, p.y, p.z); f.fade = game.fade; f.step(dt, eye.x, eye.y, eye.z) }
        val t1 = System.nanoTime()
        val d = draw ?: return
        d.begin(eye); for (i in figures.indices) d.add(figures[i]); val ok = d.end()
        val t2 = System.nanoTime()
        if (t > SETTLE) { pose.add(t1 - t0); write.add(d.writeNs); calls.add(d.callNs); update.add(t2 - t0); if (last != 0L) frame.add(t0 - last); bytes += d.bytes; if (d.bytes > 0) sends++; if (!ok) refused++ }
        last = t0
    }

    private fun next() {
        draw?.close(); way++; if (way == WAYS.size) { Log.i(Kit.TAG, "bench: done, round $round"); way = 0; round++ }
        val t0 = System.nanoTime(); draw = make(way); made = (System.nanoTime() - t0) / 1e6
        t = 0f; last = 0L; for (s in arrayOf(pose, write, calls, update, frame)) s.clear(); bytes = 0; refused = 0; sends = 0
        Log.i(Kit.TAG, "bench: now ${WAYS[way]}")
    }

    private fun tell() {
        val d = draw ?: return; val n = max(1, update.n)
        Log.i(Kit.TAG, "bench: ${WAYS[way]}: ms a frame: poses ${pose.say()}, writing ${write.say()}, SDK calls ${calls.say()}, update in all ${update.say()}, from frame to frame ${frame.say()}; " +
            "${bytes / n / 1024} KB a frame, ${d.entities} entities${if (d is OneMesh) ", ${d.quads} quads, ${d.lost} lost" else if (d is TwoMeshes) ", ${d.idle} frames sent nothing, ${d.taken} went to the resters" else ""}, ${sends * 100 / n}%% of the frames sent, $refused of $n refused, made in %.0f ms, round $round".format(made))
    }

    override fun dispose() { draw?.close(); draw = null }

    private companion object {
        const val EACH = 12f; const val SETTLE = 2f; const val AHEAD = 0.6f; const val CAP = 3400
        /** From this way on most of them wait. */
        const val WAITS = 3
        val WAYS = arrayOf("A one mesh", "B many parts", "C one mesh, plain beyond the nearest two", "D waiting, one mesh", "E waiting, movers and resters in two meshes")
    }
}
