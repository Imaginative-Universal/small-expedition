package com.jamesashley.expedition.view

import com.jamesashley.expedition.levels.Levels
import com.jamesashley.expedition.sim.Level
import com.jamesashley.expedition.terrain.Massif

/** [PeakChecks] on all eight expeditions: bash app/src/pc/java/com/jamesashley/expedition/view/view.sh long */
class PeakLong : PeakChecks(all) {
    /** Level 8's night is asked for while its coat is not made: the storm stays, the climb goes on, and the night comes when it can. */
    @org.junit.Test fun sky_askedBeforeItsCoat_waitsAndThenComes() = kotlinx.coroutines.runBlocking<Unit> {
        class Asked : RuntimeException()
        val page = com.jamesashley.expedition.levels.Pages.all.first { it.level.id == 8 }; val rock = com.jamesashley.expedition.terrain.Massif(page.level); val st = com.jamesashley.expedition.film.Stage(page, rock, com.jamesashley.expedition.sim.Base.Top)
        val root = com.pico.spatial.core.ecs.Entity(); val ctx = com.jamesashley.expedition.kit.SceneContext(android.content.Context(), root); ctx.scope = this
        val view = PeakView(ctx, root); view.build(st.run, rock, com.jamesashley.expedition.sim.Stand(com.jamesashley.expedition.film.FOOT, 0f, com.jamesashley.expedition.sim.Base.Top))
        fun sky() = PeakView::class.java.getDeclaredField("skyNow").also { it.isAccessible = true }.get(view)
        fun ready() = PeakView::class.java.getDeclaredField("ready").also { it.isAccessible = true }.getInt(view)
        repeat(200) { view.draw(st.run, emptyList(), 1 / 60f, 1f) }
        // Nothing could be made yet between two frames: the rise waits for the props, then goes on.
        org.junit.Assert.assertFalse(view.risen); kotlinx.coroutines.delay(1500); repeat(200) { view.draw(st.run, emptyList(), 1 / 60f, 1f) }; org.junit.Assert.assertTrue(view.risen)
        val night = page.level.legs.indexOfFirst { it.sky == com.jamesashley.expedition.sim.Sky.Night }; var frames = 0
        try { st.play(false, com.jamesashley.expedition.film.Skill.careful, 1) { b -> view.draw(st.run, b.fresh, b.dt, 1f); if (st.run.leg >= night && ++frames > 90) throw Asked() } } catch (e: Asked) {}
        org.junit.Assert.assertEquals(1, ready()); org.junit.Assert.assertEquals(com.jamesashley.expedition.sim.Sky.Storm, sky())
        val t0 = System.nanoTime(); while (ready() < 2 && System.nanoTime() - t0 < 20e9) kotlinx.coroutines.delay(10)
        repeat(10) { view.draw(st.run, emptyList(), 1 / 60f, 1f) }; org.junit.Assert.assertEquals(com.jamesashley.expedition.sim.Sky.Night, sky())
        while (ready() < 3 && System.nanoTime() - t0 < 30e9) { view.draw(st.run, emptyList(), 1 / 60f, 1f); kotlinx.coroutines.delay(10) }
        org.junit.Assert.assertEquals(3, ready()); view.dispose()
    }
    /** Thrown away while the later skies are still being made: nothing is made after that, and nothing breaks. */
    @org.junit.Test fun dispose_whileLaterSkiesAreMade_stopsThem() = kotlinx.coroutines.runBlocking<Unit> {
        val page = com.jamesashley.expedition.levels.Pages.all.first { it.level.id == 8 }; val rock = com.jamesashley.expedition.terrain.Massif(page.level); val st = com.jamesashley.expedition.film.Stage(page, rock, com.jamesashley.expedition.sim.Base.Top)
        val root = com.pico.spatial.core.ecs.Entity(); val ctx = com.jamesashley.expedition.kit.SceneContext(android.content.Context(), root); val view = PeakView(ctx, root)
        view.build(st.run, rock, com.jamesashley.expedition.sim.Stand(com.jamesashley.expedition.film.FOOT, 0f, com.jamesashley.expedition.sim.Base.Top))
        kotlinx.coroutines.supervisorScope { ctx.scope = this; repeat(200) { view.draw(st.run, emptyList(), 1 / 60f, 1f) }; kotlinx.coroutines.delay(400); view.dispose(); kotlinx.coroutines.delay(300) }
        view.draw(st.run, emptyList(), 1 / 60f, 1f)
    }
    private companion object { val all: List<Pair<Level, Massif>> by lazy { Levels.all.map { it to Massif(it) } } }
}
