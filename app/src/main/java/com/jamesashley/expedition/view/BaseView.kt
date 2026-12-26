package com.jamesashley.expedition.view

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.kit.scene.BakeMesh
import com.jamesashley.expedition.kit.scene.PARKED
import com.jamesashley.expedition.kit.scene.flat
import com.jamesashley.expedition.kit.scene.move
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.scene.yawQuat
import com.jamesashley.expedition.sim.Base
import com.jamesashley.expedition.sim.Sky
import com.jamesashley.expedition.sim.Stand
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.terrain.Plinth
import com.jamesashley.expedition.terrain.RockMesh
import com.jamesashley.expedition.terrain.Tabletop
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.min

/**
 * The rock under a mountain on [Base.Rock] ([Plinth]), from the real top up to the mountain's foot: one mesh for each sky of its level, sent once. It grows out of the furniture
 * and goes back into it. Main thread; [build] once, then [draw] every frame, [close] at the end.
 */
internal class BaseView(private val ctx: SceneContext, private val stand: Stand) {
    private val meshes = Meshes(); private val root = Entity().place(PARKED); private val mat = meshes.keep(flat()); private var dim = 1f
    private val coats = arrayOfNulls<Prop>(Sky.values().size); private var now = -1; private val facing: Quat = yawQuat(stand.yaw); private var out = false

    /** Makes it for the mountain [rock]; null when nothing can stand there. What comes back is what is drawn, in the mountain's frame. */
    suspend fun build(rock: Massif): RockMesh? {
        val level = rock.level; val top = Tabletop(stand.rim ?: return null); val works = Works(meshes)
        val skies = (listOf(level.sky) + level.legs.mapNotNull { it.sky } + (if (level.day > 0f) listOf(Sky.Dusk) else emptyList())).distinct()
        val all = works.wait(works.away(kotlinx.coroutines.CoroutineScope(kotlin.coroutines.coroutineContext), "the base") { skies.map { Plinth.under(rock, stand.drop, top, it) } })
        val first = all[0] ?: return null; ctx.root.addChild(root)
        works.make(skies.indices.mapNotNull { i -> val m = all[i] ?: return@mapNotNull null; val tint = Tint().set(skies[i], Looks.key(level)); Job("base ${skies[i]}", { into(it, m, tint) }) { coats[skies[i].ordinal] = Prop(it, mat, root) } })
        return first
    }
    /** In the paints of the mountain (PeakView.rockInto), its origin on the real top. */
    private fun into(b: BakeMesh, m: RockMesh, tint: Tint) {
        val p = FloatArray(12); val c = FloatArray(12)
        for (f in 0 until m.count) { val o = (m.paint[f] * 4 + m.band[f]) * 3
            for (k in 0..3) { val q = min(k, 2); val i = f * 9 + q * 3; val a = Tint.open(m.shade[f * 3 + q]); p[k * 3] = m.pos[i]; p[k * 3 + 1] = m.pos[i + 1] + stand.drop; p[k * 3 + 2] = m.pos[i + 2]; for (r in 0..2) c[k * 3 + r] = tint.rgb[o + r] * a }
            b.quadC(p, c) }
    }

    /** [k] of its height stands over the furniture, under [sky]; [light]: how far the land steps back while the light is on a find ([PeakView.lit]). */
    fun draw(k: Float, sky: Sky, light: Float) {
        if (meshes.gone) return
        if (k < 0.01f) { if (out) { out = false; root.move(PARKED) }; return }
        if (coats[sky.ordinal] != null && now != sky.ordinal) { if (now >= 0) coats[now]?.hide(); now = sky.ordinal }
        val it = coats[now.coerceAtLeast(0)] ?: return; val g = stand.ground; it.grow(g.x, g.y, g.z, 1f, k, facing)
        if (light != dim) { dim = light; mat.setBaseColor(Color4(light, light, light, 1f)) }
        if (!out) { out = true; root.move(Vector3(0f, 0f, 0f)) }
    }
    fun close() = meshes.close(root)
}
