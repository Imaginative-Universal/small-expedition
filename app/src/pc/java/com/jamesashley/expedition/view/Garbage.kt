@file:JvmName("GarbageKt")

package com.jamesashley.expedition.film

import com.jamesashley.expedition.kit.SceneContext
import com.jamesashley.expedition.levels.Pages
import com.jamesashley.expedition.sim.*
import com.jamesashley.expedition.terrain.Massif
import com.jamesashley.expedition.view.PeakView
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import java.lang.management.ManagementFactory
import kotlinx.coroutines.runBlocking

/** What the mountain's view allocates in a frame of a climb, by class of work, bytes: run with -XX:-DoEscapeAnalysis, for ART takes few objects away. [ids] as "1,8". */
fun main(a: Array<String>) {
    val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean; val me = Thread.currentThread().id; fun now() = bean.getThreadAllocatedBytes(me)
    com.pico.spatial.core.ecs.resource.weigh = false
    val self = run { val t = now(); now() - t }
    for (id in a.getOrElse(0) { "1,2,3,4,5,6,7,8" }.split(',').map { it.toInt() }) {
        val page = Pages.all.first { it.level.id == id }; val rock = Massif(page.level); val st = Stage(page, rock, Base.Top); val run = st.run; val root = Entity(); val ctx = SceneContext(android.content.Context(), root); ctx.eye = (FOOT + P3(0f, .45f, .75f)).let { Vector3(it.x, it.y, it.z) }
        val view = PeakView(ctx, root); runBlocking { view.build(run, rock, Stand(FOOT, 0f, Base.Top)); view.finish() }; repeat(220) { view.draw(run, emptyList(), 1 / 72f, 1f) }
        val by = LinkedHashMap<String, LongArray>(); for (n in PeakView.STEPS) by[n] = LongArray(1); val cells = by.values.toTypedArray(); var last = 0L; view.probe = { i -> val t = now(); cells[i][0] += t - last - self; last = now() }
        var n = 0; var all = 0L; var most = 0L
        st.play(false, Skill.careful, 1) { b -> ctx.eye = Vector3(b.eye.x, b.eye.y, b.eye.z); ctx.look = Vector3(b.look.x, b.look.y, b.look.z); val t = now(); last = now(); view.draw(run, b.fresh, b.dt, 1f); val u = now() - t - self; all += u; most = maxOf(most, u); n++ }
        println("$id: ${all / n} bytes a frame, at most $most, $n frames: " + by.entries.filter { it.value[0] / n > 0 }.sortedByDescending { it.value[0] }.joinToString { "${it.key} ${it.value[0] / n}" }); view.dispose()
    }
}
