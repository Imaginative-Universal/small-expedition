package com.jamesashley.expedition.figure

import com.jamesashley.expedition.figure.TwoLeftTest.Hill
import com.jamesashley.expedition.sim.P3
import org.junit.Test

/** Pictures of In Front, to look at: shots/figures/front/. `SKIP=MarksTest ONLY="sim figure" SIM_OUT=front bash tools/studio/simtest.sh figure.InFrontSheets`. */
class InFrontSheets {
    private val e = TwoLeftTest.EYE
    private fun hill() = Hill(tale = Figure.DOT)
    private fun shot(p: Shot, i: Int, h: Hill, a: P3, span: Float, say: String, far: Float = 0.65f) {
        val yaw = kotlin.math.atan2(e.x - a.x, e.z - a.z); val pitch = kotlin.math.atan2(e.y - a.y, kotlin.math.hypot(e.x - a.x, e.z - a.z)); val b = Batch(9000)
        val o = p.open(a.x, a.y + 0.020f, a.z, span, yaw, pitch.coerceAtLeast(0.12f), far)
        for (l in h.run.anchors) if (l.at.to(a) < span) p.floor(l.at.x, l.at.y, l.at.z, 0.062f)
        b.begin(); b.eye(o[0], o[1], o[2]); for (f in h.c.figures) if (f.visible) f.write(b); p.draw(b); p.close(i, say) }
    private fun film(name: String, h: Hill, a: P3, span: Float, n: Int, step: Float, cols: Int = 5, px: Int = 330) { val p = Shot(cols, (n + cols - 1) / cols, px); for (i in 0 until n) { shot(p, i, h, a, span, "%.1f s".format(i * step)); h.run(step) }; p.save("front/$name") }

    @Test fun camp() { val h = hill(); film("camp", h, h.camp.at, 0.12f, 20, 0.35f) }
    /** The camp with the basket, seen from seven sides: a tent's and a basket's place are marked by floors. */
    @Test fun basket() { val p = Shot(4, 2, 420); for ((i, deg) in listOf(-75, -50, -25, 0, 25, 50, 75).withIndex()) { val w = Math.toRadians(deg.toDouble()); val eye = P3(0.7f * kotlin.math.sin(w).toFloat(), 0.55f, 0.7f * kotlin.math.cos(w).toFloat())
        val h = Hill(tale = Figure.DOT, eye = eye); h.run.basket = com.jamesashley.expedition.sim.Basket(0f, P3(0f, 0.004f, 0.036f), P3(-0.35f, 0.4f, -0.05f), P3.ZERO, 0f, false); h.until(12f) { h.deed(Figure.DOT) == Deed.Bar }; h.run(0.6f); val b = Batch(9000)
        val o = p.open(0f, 0.015f, 0f, 0.13f, kotlin.math.atan2(eye.x, eye.z), 0.65f, 0.65f); p.floor(0f, 0f, 0f, 0.062f); b.begin(); b.eye(o[0], o[1], o[2]); for (f in h.c.figures) if (f.visible) f.write(b)
        val m = Mat(); val t = FloatArray(12); m.one(t, 0); m.shift(t, 0, 0f, 0f, 0.036f); m.scale(t, 0, 0.0058f, 0.0048f, 0.0058f); b.add(Kit.rigs[0].toys.tin, t, 0, 1f, 1f, 1f); p.draw(b); p.close(i, "from $deg") }; p.save("front/basket") }
    @Test fun fork() { val h = hill(); h.before(); film("throw", h, h.low.at + P3(0f, 0.05f, 0f), 0.46f, 12, 0.3f, 4, 480) }
    private fun end(way: Int) { val h = hill(); h.before(); h.run(3.6f); h.tie(way); h.run(0.4f); h.over(way); val a = (if (way == 1) h.one else h.two).at; film("ledge$way", h, a, 0.145f, 20, 0.45f); h.flag(way); film("top$way", h, h.high.at, 0.145f, 10, 0.55f)
        val p = Shot(2, 1, 700); h.run(1f); val f = h.c.figures[Figure.DOT]; shot(p, 0, h, P3(f.x, f.y, f.z), 0.06f, "afterwards"); shot(p, 1, h, P3(f.x, f.y, f.z), 0.4f, "from the seat"); p.save("front/after$way") }
    @Test fun dotsWay() = end(1)
    @Test fun evansWay() = end(2)
    /** What stays, from the front, from both sides and from behind. */
    @Test fun worn() { val p = Shot(4, 2, 400); val b = Batch(3000)
        for (r in 0..1) for (k in 0..3) { val f = Figure(Kit.rigs[Figure.DOT]); f.worn = Worn(belt = k == 1, patches = if (k == 1) 2 else 0, roll = k == 2, front = r == 0, lamp = r == 1); f.state = com.jamesashley.expedition.sim.ClimberState.Wait; val a = floatArrayOf(0f, 0.7f, -0.7f, 2.8f)[k]; f.faceX = kotlin.math.sin(a); f.faceZ = kotlin.math.cos(a); for (i in 0..120) f.step(1f / 72f, 0f, 0.18f, 0.6f)
            val o = p.open(0f, 0.021f, 0f, 0.056f, 0f, 0.28f, 0.65f); p.floor(0f, 0f, 0f, 0.02f); b.begin(); b.eye(o[0], o[1], o[2]); f.write(b); p.draw(b); p.close(r * 4 + k, if (r == 0) "her way" else "his way") }
        p.save("front/worn") }
}
