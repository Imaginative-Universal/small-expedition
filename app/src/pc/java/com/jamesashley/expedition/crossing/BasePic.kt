package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.play.Camps
import com.jamesashley.expedition.play.Furniture
import com.jamesashley.expedition.play.Lift
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.NoSurfaces
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.sim.Tuning
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Plinth
import com.jamesashley.expedition.terrain.Tabletop
import com.jamesashley.expedition.view.BaseView
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.sentBytes
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mountains lifted over low furniture on their base of rock, put together as play/Mountain.kt does it and drawn by view/BaseView.kt and PeakView.kt.
 * `tools/studio/across-pic.sh base`. Upper two rows on the sofa of RoomPic.kt (wide), lower two on a stool of 50 by 44 cm (small); in each expedition 2 while it rises, twice,
 * then standing, for the player and from the side; below it expeditions 5 and 8, for the player and from the side.
 */
fun main(a: Array<String>) {
    val w = 640; val h = 480; val room = LivingRoom(false); val r = Raster(w, h); val im = BufferedImage(w * 4, h * 4, 1); var n = 0; val floor = room.floor
    val stool = P3(-1.75f, floor, 0.45f); val more = FloatArray(90); var k9 = 0
    fun side(p: P3, q: P3, u: P3, v: P3) { for (c in listOf(p, q, u, p, u, v)) { more[k9++] = c.x; more[k9++] = c.y; more[k9++] = c.z } }
    run { val x0 = stool.x - 0.25f; val x1 = stool.x + 0.25f; val z0 = stool.z - 0.22f; val z1 = stool.z + 0.22f; val y = floor + 0.42f; side(P3(x0, y, z0), P3(x0, y, z1), P3(x1, y, z1), P3(x1, y, z0))
        side(P3(x1, floor, z1), P3(x1, floor, z0), P3(x1, y, z0), P3(x1, y, z1)); side(P3(x0, floor, z1), P3(x1, floor, z1), P3(x1, y, z1), P3(x0, y, z1)); side(P3(x1, floor, z0), P3(x0, floor, z0), P3(x0, y, z0), P3(x1, y, z0)); side(P3(x0, floor, z0), P3(x0, floor, z1), P3(x0, y, z1), P3(x0, y, z0)) }
    val f = Furniture(room.scan + more, emptyList(), P3(-0.9f, floor + 1.65f, 0.2f)); f.pieces.forEach { println("base: ${it.said(P3(-0.9f, floor + 1.65f, 0.2f))}") }
    fun shot(top: Entity, e: Eye) { room.paint(r, e); for (k in 0 until more.size / 9) { val o = k * 9; r.tri(more[o], more[o + 1], more[o + 2], more[o + 3], more[o + 4], more[o + 5], more[o + 6], more[o + 7], more[o + 8], if (k < 2) 0xC79A62 else 0x9A7040, true) }
        paintAll(top, r); r.into(im, n % 4 * w, n / 4 * h); n++ }
    fun show(id: Int, what: com.jamesashley.expedition.play.Piece, eye: P3, rises: Boolean) {
        val level = Levels.of(id); val s = checkNotNull(f.fit(what, eye, Camps.Asks(level))).stand; println("base: expedition $id on ${s.on}, %.2f m of rock".format(s.drop)); check(s.on == Base.Rock)
        val top = Entity(); val ctx = SceneContext(android.content.Context(), top); ctx.eye = Vector3(eye.x, eye.y, eye.z); val rock = Massif(level); val b = BaseView(ctx, s); val under = checkNotNull(runBlocking { b.build(rock) }) { "no base" }
        val standing = rock.standing(Plinth.rim(rock, s.drop, Tabletop(s.rim!!))); println("base: ${under.count} facets under it; the foot ${if (standing.mesh === rock.mesh) "as built" else "spills over"}, ${standing.mesh.count} facets")
        fun at(x: Float, y: Float, z: Float): P3 { val c = cos(s.yaw); val q = sin(s.yaw); return P3(s.foot.x + c * x + q * z, s.foot.y + y, s.foot.z - q * x + c * z) }
        val side = Eye(at(1.05f, 0.18f, 1.0f), at(0f, -0.10f, 0f), 60f); val front = Eye(eye, at(0f, -0.02f, 0f), 80f)
        val root = Entity(); top.addChild(root); val run = Trek(level.placed(s.foot, s.yaw), rock.placed(s, NoSurfaces), eye, Tuning(), 0, s); val v = PeakView(SceneContext(android.content.Context(), root).also { it.eye = ctx.eye }, root); runBlocking { v.build(run, rock, s, standing); v.finish() }
        val dt = 1 / 72f; var t = 0f; fun go(sec: Float) { val to = t + sec; while (t < to) { t += dt; Hold.reset(); val k = (t / 0.9f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }; b.draw(k, level.sky, v.lit); root.move(Vector3(0f, -(1f - k) * s.drop, 0f)); v.draw(run, emptyList(), dt, 1f) } }
        go(0.55f); if (rises) shot(top, side); go(0.5f); if (rises) shot(top, side); go(3.2f); shot(top, front); shot(top, side)
    }
    val sofa = f.pieces.filter { it.x < -1f && it.z < -1f }.minBy { it.over }; val small = f.pieces.minBy { kotlin.math.hypot(it.x - stool.x, it.z - stool.z) }
    for ((what, eye) in listOf(sofa to P3(-1.62f, floor + 1.65f, -1.18f), small to P3(-1.02f, floor + 1.65f, 0.45f))) { show(2, what, eye, true); show(5, what, eye, false); show(8, what, eye, false) }
    File(a[0]).parentFile.mkdirs(); javax.imageio.ImageIO.write(im, "png", File(a[0]))
}
