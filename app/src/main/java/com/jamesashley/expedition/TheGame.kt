package com.jamesashley.expedition

import android.util.Log
import androidx.compose.runtime.mutableStateOf
import com.jamesashley.expedition.audio.Sounds
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Game
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.Panel
import com.jamesashley.expedition.play.Autoplay
import com.jamesashley.expedition.play.Climb
import com.jamesashley.expedition.play.RoomSurfaces
import com.jamesashley.expedition.sim.Result
import com.jamesashley.expedition.ui.PanelSize
import com.jamesashley.expedition.ui.ResultPanel
import com.jamesashley.expedition.ui.TitlePanel
import com.jamesashley.expedition.ui.posterPalette
import com.jamesashley.expedition.view.TitleView

/** Small Expedition: the title, then the climb. Shared by both: the room, the sounds, the autoplayer. */
class TheGame : Game() {
    override val title = "Small Expedition"
    override val palette = posterPalette()
    override val panels = listOf(
        Panel(TITLE, PanelSize.TITLE_W, PanelSize.TITLE_H) { TitlePanel { go(CLIMB) } },
        Panel(RESULT, PanelSize.RESULT_W, PanelSize.RESULT_H) { ResultPanel(result.value, again = { go(CLIMB) }, quit = { ctx.quit() }) },
    )
    override val chapters: List<() -> Chapter> = listOf({ Title(this) }, { Climb(this) })

    lateinit var surfaces: RoomSurfaces
        private set
    lateinit var sounds: Sounds
        private set
    val auto = Autoplay(this)
    val result = mutableStateOf<Result?>(null)

    override suspend fun shared() {
        ctx.skeleton = true
        surfaces = RoomSurfaces(ctx).also { it.start() }
        sounds = Sounds(ctx).also { it.load() }
    }

    override fun always(dt: Float) = surfaces.poll(dt)

    /** The title once a launch; after it, Restart lands at the camp (architecture.md, "Restart"). */
    override fun first() = if (begun) CLIMB else 0
    override fun saves(i: Int) = false

    fun showResult(r: Result) {
        result.value = r
        // To the left of the mountain and near: a panel hides 3D behind it.
        ctx.show(RESULT, ctx.ahead(0.72f, ctx.eyeHeight - 0.05f, -0.50f), 0.8f)
    }
    fun hideResult() { ctx.show(RESULT, null); result.value = null }

    override fun dispose() { super.dispose(); surfaces.stop() }

    companion object {
        const val TITLE = "title"; const val RESULT = "result"; const val CLIMB = 1
        /** The title has been passed in this process. */
        var begun = false
    }
}

/** The title: the name, one line, Begin. */
class Title(private val the: TheGame) : Chapter() {
    override val name get() = "title"
    private lateinit var view: TitleView
    override suspend fun build() {
        view = TitleView(ctx, root).also { it.build() }
        ctx.show(TheGame.TITLE, ctx.ahead(0.75f, ctx.eyeHeight - 0.12f))
        Log.i(Kit.TAG, "title: ready")
    }
    override fun update(dt: Float) { view.draw(dt, game.fade); the.sounds.title(dt) }
    override fun autoplay(t: Float, dt: Float) = the.auto.title(age, dt)
    override fun dispose() { if (::view.isInitialized) view.dispose(); ctx.show(TheGame.TITLE, null); ctx.fake[0] = null; ctx.fake[1] = null; ctx.fakeLook = null }
}
