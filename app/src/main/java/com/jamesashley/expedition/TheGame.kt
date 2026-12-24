package com.jamesashley.expedition

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamesashley.expedition.kit.Chapter
import com.jamesashley.expedition.kit.Game
import com.jamesashley.expedition.kit.Kit
import com.jamesashley.expedition.kit.Panel
import com.jamesashley.expedition.kit.platform.FakeHand
import com.jamesashley.expedition.kit.platform.FakePose
import com.jamesashley.expedition.kit.scene.DynLines
import com.jamesashley.expedition.kit.scene.SegFont
import com.jamesashley.expedition.kit.scene.TAU
import com.jamesashley.expedition.kit.scene.hand
import com.jamesashley.expedition.kit.scene.light
import com.jamesashley.expedition.kit.scene.place
import com.jamesashley.expedition.kit.t
import com.jamesashley.expedition.kit.ui.Display
import com.jamesashley.expedition.kit.ui.Ink
import com.jamesashley.expedition.kit.ui.Palette
import com.jamesashley.expedition.kit.ui.Plate
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.SortAsUIElementComponent
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import kotlin.math.cos
import kotlin.math.sin

/**
 * The starter: a title chapter and an empty first chapter, to replace. Shows the patterns the game builds on:
 * chapters (kit Chapters.kt), the hands drawn every frame (shared), a panel per chapter, 3D text, autoplay by fake hands.
 */
class TheGame : Game() {
    override val title = "Small Expedition"
    override val palette = Palette()
    override val panels = listOf(Panel(TITLE, 520, 300) { TitlePanel(this) })
    override val chapters: List<() -> Chapter> = listOf({ TitleChapter() }, { FirstChapter() })

    /** Both hands, drawn every frame in every chapter. */
    lateinit var hands: DynLines

    override suspend fun shared() {
        ctx.skeleton = true
        hands = DynLines(400, Vector3(0f, ctx.eyeHeight - 0.3f, -0.4f), Vector3(1.2f, 1.2f, 1.2f), "hands")
        lines(ctx.root, hands, -100f)
    }

    override fun always(dt: Float) {
        hands.begin()
        hands.color(Ink.palette.accent.red, Ink.palette.accent.green, Ink.palette.accent.blue, 0.9f)
        for (k in 0..1) hands.hand(ctx.jointPos, k)
        hands.end()
    }

    /** Always start at the title; the title offers to continue from the saved chapter. */
    override fun first() = 0
    override fun saves(i: Int) = i > 0

    companion object {
        const val TITLE = "title"

        /** A DynLines mesh drawn as additive light under [parent]. */
        fun lines(parent: Entity, d: DynLines, sort: Float) {
            val e = ModelEntity(d.mesh, light(Color4(1f, 1f, 1f, 1f)))
            e.components.set(SortAsUIElementComponent(sort))
            parent.addChild(e.place(Vector3(0f, 0f, 0f)))
        }
    }
}

/** The title: the name in 3D light, a turning ring, the panel with Begin. Autoplay presses Begin after 3 s. */
class TitleChapter : Chapter() {
    private lateinit var fx: DynLines
    private var spin = 0f

    override suspend fun build() {
        fx = DynLines(600, ctx.ahead(1.2f), Vector3(1f, 1f, 1f), "title-fx")
        TheGame.lines(root, fx, -90f)
        ctx.show(TheGame.TITLE, ctx.ahead(0.75f, ctx.eyeHeight - 0.3f, 0.32f))
        Log.i(Kit.TAG, "title: ready")
    }

    override fun update(dt: Float) {
        spin += dt * 0.4f
        val c = ctx.ahead(1.2f, ctx.eyeHeight + 0.05f)
        val k = game.fade
        fx.begin()
        fx.color(Ink.palette.accent.red * k, Ink.palette.accent.green * k, Ink.palette.accent.blue * k, 1f)
        val n = 72
        for (i in 0 until n) {
            val a0 = spin + i * TAU / n; val a1 = spin + (i + 1) * TAU / n
            val r = 0.32f
            fx.rod(Vector3(c.x + cos(a0) * r, c.y + sin(a0) * r, c.z), Vector3(c.x + cos(a1) * r, c.y + sin(a1) * r, c.z), 0.004f)
        }
        SegFont.draw(fx, game.title.uppercase(), Vector3(c.x, c.y - 0.03f, c.z + 0.01f), Vector3(1f, 0f, 0f), Vector3(0f, 1f, 0f), 0.06f, 0.004f, align = 0.5f, glow = true)
        fx.end()
    }

    override fun autoplay(t: Float, dt: Float) {
        // A fake right hand points at the ring, then Begin is pressed.
        val target = ctx.ahead(1.2f, ctx.eyeHeight + 0.05f)
        ctx.fake[1] = FakeHand.aim(FakePose.point(Vector3(0f, 0f, 0f)), Vector3(0.18f, ctx.eyeHeight - 0.25f, -0.35f), target, gap = 0.75f)
        if (age > 3f && game.index == 0) { Log.i(Kit.TAG, "autoplay: step 0 (begin)"); game.go(1) }
    }

    override fun dispose() { ctx.show(TheGame.TITLE, null); ctx.fake[1] = null }
}

/** The first chapter: replace it with the game. */
class FirstChapter : Chapter() {
    private lateinit var fx: DynLines

    override suspend fun build() {
        fx = DynLines(200, ctx.ahead(0.8f), Vector3(1f, 1f, 1f), "ch1-fx")
        TheGame.lines(root, fx, -90f)
        Log.i(Kit.TAG, "chapter 1: live")
    }

    override fun update(dt: Float) {
        val c = ctx.ahead(0.8f, ctx.eyeHeight - 0.15f)
        val k = game.fade
        fx.begin()
        fx.color(Ink.palette.warm.red * k, Ink.palette.warm.green * k, Ink.palette.warm.blue * k, 1f)
        SegFont.draw(fx, "CHAPTER 1", c, Vector3(1f, 0f, 0f), Vector3(0f, 1f, 0f), 0.05f, 0.004f, align = 0.5f, glow = true)
        fx.end()
    }

    override fun autoplay(t: Float, dt: Float) {
        if (age > 2f && age - dt <= 2f) Log.i(Kit.TAG, "autoplay: step 1 (chapter 1)")
    }
}

@Composable
private fun TitlePanel(game: TheGame) {
    @Suppress("UNUSED_VARIABLE") val tick = Kit.tick
    Plate(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(game.title.uppercase(), fontSize = 34.sp, fontFamily = Display, fontWeight = FontWeight.Bold, color = Ink.Cyan, letterSpacing = 5.sp)
            Text(t("A game for your room.", "一款在你房间里玩的游戏。"), fontSize = 18.sp, color = Ink.Text2)
            Button(onClick = { game.go(1) }, modifier = Modifier.width(300.dp).height(60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink.Cyan, contentColor = Ink.Ground),
            ) { Text(t("Begin", "开始"), fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
