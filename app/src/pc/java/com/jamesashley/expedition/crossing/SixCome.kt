package com.jamesashley.expedition.film

import com.jamesashley.expedition.figure.Figure
import com.jamesashley.expedition.figure.sdk.OneMesh
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.NoSurfaces
import com.jamesashley.expedition.sim.P3
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.sim.Trek
import com.jamesashley.expedition.sim.Tuning
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.Hold
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.copies
import com.pico.spatial.core.ecs.resource.refuse
import com.pico.spatial.core.ecs.resource.sentBy
import com.pico.spatial.core.ecs.resource.sentBytes
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.runBlocking
import java.nio.ByteOrder

/**
 * When the six of a new mountain are seen and whether whole, frame by frame, with a renderer that goes round 2, 3 or 4 copies which begin full of rubbish. For each
 * way to come: the frame in which the mesh is blank in every copy, the first in which somebody should be seen and the first in which they are, quads that should not be there,
 * and the largest frame. `tools/studio/across-pic.sh six`. The headset's own copies are not known: that they are no more than four is what the kit's meshes count on.
 */
fun main() {
    val dt = 1 / 72f; val eye = FOOT + P3(0f, .45f, .75f)
    fun <T> get(o: Any, n: String): T = o.javaClass.getDeclaredField(n).let { it.isAccessible = true; @Suppress("UNCHECKED_CAST") (it.get(o) as T) }
    for (id in listOf(2, 5)) for (on in listOf(Base.Top, Base.Cloud, Base.Wall)) for (how in listOf("new", "new, quick", "again", "new, each third refused")) for (n in 2..4) {
        copies = n; val l = Pages.all.first { it.level.id == id }.level; val rock = Massif(l); val s = Stand(FOOT, 0f, on); val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = Vector3(eye.x, eye.y, eye.z)
        fun run() = Trek(l.placed(s.foot, s.yaw), rock.placed(s, NoSurfaces), eye, Tuning(), 0); var run = run(); val v = PeakView(ctx, root); runBlocking { v.build(run, rock, s); v.finish() }
        if (how == "again") { repeat(200) { Hold.reset(); v.draw(run, emptyList(), dt, 1f) }; run = run(); v.reset(run) }; if (how == "new, quick") v.quick = true
        val men = get<OneMesh>(v, "figures"); val mesh = get<MeshResource>(men, "mesh"); val body = get<Entity>(men, "entity"); val raw = mesh.raw.vb.duplicate().order(ByteOrder.nativeOrder())
        var blank = -1; var due = -1; var seen = -1; var rubbish = 0; var short = 0; var most = 0; var own = 0; var held = 0
        for (f in 0 until 260) {
            Hold.reset(); sentBytes = 0; sentBy.clear(); refuse = how.endsWith("refused") && f % 3 == 1; val upBefore = men.quads; v.draw(run, emptyList(), dt, 1f); refuse = false
            val drop = get<Float>(v, "drop"); val want = v.cast.figures.count { g: Figure -> g.visible && (drop >= 0f || g.y + drop > s.foot.y - 0.004f) }
            var q = 0; var beyond = 0; val total = raw.capacity() / 64; for (i in 0 until total) { var any = false; for (k in 0 until 16) if (raw.getFloat(i * 64 + k * 4) != 0f) { any = true; break }; if (any) { q++; if (i >= maxOf(men.quads, upBefore)) beyond++ } }
            val sight = body.components[TransformComponent::class.java]!!.p.y > PARKED.y / 2
            if (blank < 0 && get<Int>(men, "whole") == 0) blank = f; if (due < 0 && want > 0) due = f
            if (sight) { rubbish = maxOf(rubbish, beyond); if (seen < 0 && q > 0 && beyond == 0) seen = f }
            if (want > 0 && (!sight || q == 0)) held++; if (sight && want > 0 && q > 0 && q < men.quads - 1 && f > due + 2) short = maxOf(short, men.quads - q)
            most = maxOf(most, sentBytes / 1024); own = maxOf(own, (sentBy["figures"] ?: 0) / 1024)
        }
        println("six: level $id on $on, $how, $n copies: blank in frame $blank; due in $due, seen in $seen, $held frames without them; at most $rubbish quads of rubbish seen, $short missing; largest frame $most KB, of it figures $own; lost ${men.lost}")
    }
}
