package com.jamesashley.expedition.figure

import com.jamesashley.expedition.sim.P3
import org.junit.Test

/** Pictures of Two Left, to look at: shots/figures/two/. `SKIP=MarksTest ONLY="sim figure" SIM_OUT=two bash tools/studio/simtest.sh figure.TwoLeftSheets`. */
class TwoLeftSheets {
    private val e = TwoLeftTest.EYE
    /** What the player sees of [h] round [a], [span] metres of it. */
    private fun shot(p: Shot, i: Int, h: TwoLeftTest.Hill, a: P3, span: Float, say: String, far: Float = 0.65f) {
        val yaw = kotlin.math.atan2(e.x - a.x, e.z - a.z); val pitch = kotlin.math.atan2(e.y - a.y, kotlin.math.hypot(e.x - a.x, e.z - a.z)); val b = Batch(9000)
        val o = p.open(a.x, a.y + 0.020f, a.z, span, yaw, pitch.coerceAtLeast(0.12f), far)
        for (l in h.run.anchors) if (l.at.to(a) < span) p.floor(l.at.x, l.at.y, l.at.z, 0.062f)
        b.begin(); b.eye(o[0], o[1], o[2]); for (f in h.c.figures) if (f.visible) f.write(b); p.draw(b); p.close(i, say) }
    private fun film(name: String, h: TwoLeftTest.Hill, a: P3, span: Float, n: Int, step: Float, cols: Int = 5, px: Int = 330) { val p = Shot(cols, (n + cols - 1) / cols, px); for (i in 0 until n) { shot(p, i, h, a, span, "%.1f s".format(i * step)); h.run(step) }; p.save("two/$name") }

    @Test fun camp() { val h = TwoLeftTest.Hill(); film("camp", h, h.camp.at, 0.15f, 15, 0.5f) }
    @Test fun fork() { val h = TwoLeftTest.Hill(); h.before(); val m = h.low.at + P3(0f, 0.05f, 0f); film("throw", h, m, 0.46f, 12, 0.3f, 4, 480)
        val p = Shot(2, 2, 700); shot(p, 0, h, m, 0.46f, "waiting"); h.run.pull = TwoLeftTest.Reach(h.low, h.one.at + P3(-0.05f, 0f, 0f), null); h.run(0.75f); shot(p, 1, h, h.low.at, 0.15f, "rope to Cora's"); h.run.pull = TwoLeftTest.Reach(h.low, h.two.at, h.two); h.run(0.75f); shot(p, 2, h, h.low.at, 0.15f, "rope to Evan's"); h.tie(2); h.run(0.3f); shot(p, 3, h, m, 0.46f, "tied to Evan's"); p.save("two/pull") }
    private fun end(way: Int) { val h = TwoLeftTest.Hill(); h.before(); h.run(3.6f); h.tie(way); h.run(0.4f); h.over(way); val a = (if (way == 1) h.one else h.two).at; film("ledge$way", h, a, 0.13f, 15, 0.5f); h.flag(way); film("top$way", h, h.high.at, 0.12f, 10, 0.45f)
        val p = Shot(2, 1, 700); h.run(1f); val f = h.c.figures[Figure.EVAN]; shot(p, 0, h, P3(f.x, f.y, f.z), 0.06f, "afterwards"); shot(p, 1, h, P3(f.x, f.y, f.z), 0.4f, "from the seat"); p.save("two/after$way") }
    @Test fun corasWay() = end(1)
    @Test fun evansWay() = end(2)
    /** The four hands, from the front, from the side and small. */
    @Test fun hands() { val p = Shot(4, 2, 360); val b = Batch(3000)
        for (h in Hand.entries) for (r in 0..1) { val f = Figure(Kit.rigs[Figure.EVAN]); f.worn = Worn(hand = h); f.state = com.jamesashley.expedition.sim.ClimberState.Wait; f.faceX = if (r == 0) 0f else -0.8f; f.faceZ = 1f; for (i in 0..80) f.step(1f / 72f, 0f, 0.18f, 0.6f)
            val o = p.open(0f, 0.021f, 0f, 0.056f, 0f, 0.28f, 0.65f); p.floor(0f, 0f, 0f, 0.02f); b.begin(); b.eye(o[0], o[1], o[2]); f.write(b); p.draw(b); p.close(r * 4 + h.ordinal, h.name) }
        p.save("two/hands") }
}
