@file:JvmName("DotsKt")
package com.jamesashley.expedition.film
import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.view.Between
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.refuse
/** The snow between two mountains when no upload is taken just as it should go: what is still seen of it afterwards. */
fun main() {
    val root = Entity(); val b = Between(SceneContext(android.content.Context(), root)); b.build()
    fun seen(): Int { var n = 0; fun go(e: Entity, up: Float) { val y = up + e.components.t.p.y; if (e is ModelEntity && y > -50f) { val f = e.mesh.raw.vb.duplicate().order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer(); for (i in 0 until f.limit()) if (f.get(i) != 0f) n++ }; for (c in e.kids) go(c, y) }; go(root, 0f); return n }
    b.begin(Stand(FOOT, 0f, Base.Top), Sky.Dusk, 3); repeat(120) { b.draw(1 / 60f) }; println("while it whirls: ${seen()} numbers seen"); b.end(); repeat(10) { b.draw(1 / 60f) }
    refuse = true; repeat(120) { b.draw(1 / 60f) }; println("2 s later, no upload taken since: ${seen()}"); refuse = false; repeat(300) { b.draw(1 / 60f) }; println("5 s after uploads work again: ${seen()}")
    b.begin(Stand(FOOT, 0f, Base.Top), Sky.Dusk, 4); repeat(60) { b.draw(1 / 60f) }; println("the next change: ${seen()}")
}
