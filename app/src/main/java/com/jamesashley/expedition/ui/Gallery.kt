package com.jamesashley.expedition.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.jamesashley.expedition.play.Deal
import com.jamesashley.expedition.view.Paint

/*
 * Debug only: every card in every state with made-up data, for pictures on the emulator. The lead wires it to the flag
 * file "cards": one panel of GalleryPanel.W x H dp showing GalleryPanel(index).
 */

class GalleryCard(val name: String, val w: Int, val h: Int, val content: @Composable () -> Unit)

object Gallery {
    const val W = PanelSize.JOURNAL_W
    const val H = PanelSize.JOURNAL_H

    private val names = listOf("First Rope", "The Long Way Down", "A Helping Hand", "The Windy Ridge",
        "The Night Climb", "The Icefall", "The Heavy Load", "The Seventh Climber")
    /** As levels/Pages.kt has them: the longest lines the cards must hold. */
    private val diaries = listOf(
        "Hob left before breakfast. He dropped a mitten. We follow.", "His campfire is cold. He never even finished his tea.",
        "His other mitten, with half a pancake in it. We hurried.", "His rope, cut. Something is wrong. Nobody said it out loud.",
        "His lantern, still lit. He is out there in the dark.", "Half of Hob's ski. We did not say much.",
        "Warm fire. He forgot the kettle again. We are bringing it.", "Found Hob. Very sorry about the ski. Seven cups of tea.")

    private fun entries(done: Int) = List(8) { JournalEntry(it + 1, names[it], it < done, diary = diaries[it]) }

    private fun title(name: String, journal: (() -> Unit)?) =
        GalleryCard(name, PanelSize.TITLE_W, PanelSize.TITLE_H) { TitlePanel({}, journal) }

    private fun journal(name: String, done: Int, best: Int) =
        GalleryCard(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H) { JournalPanel(entries(done), best, {}, {}) }

    /** Stand-ins for the photographs, flat cards of colour, to see how they are pasted in: expeditions 1..[done] and Free Climb. */
    private fun journalWithPhotos(name: String, done: Int, best: Int) = GalleryCard(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H) {
        val photos = remember {
            (0..done).associateWith { i ->
                Bitmap.createBitmap(560, 336, Bitmap.Config.ARGB_8888).apply { eraseColor(Paint.parkas[i % Paint.parkas.size].argb.toInt()) }.asImageBitmap()
            }
        }
        JournalPanel(entries(done), best, {}, {}, photos, if (best > 0) 61 else 0)
    }

    /** The diary after Hob is home, with the seven behind "The climbers": [met] of them known, the first with both marks. */
    private fun journalWithPeople(name: String, met: Int) = GalleryCard(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H) {
        val people = List(7) {
            if (it >= met) Person(it, null, "", "", "", false, 0)
            else Person(it, NAMES[it], ADA_SAYS[it], dealLine(Deal.Fell, it, 1), this@Gallery.names[it], it == 0, if (it == 0) 2 else 0)
        }
        val entries = entries(8).map { it.copy(hob = "Half for Evan. He likes a second rope.") }
        val page = remember { androidx.compose.runtime.mutableIntStateOf(MOUNTAINS) }
        JournalPanel(entries, 0, {}, {}, people = people, page = page.intValue, turn = { page.intValue = it })
    }

    private fun result(name: String, card: ResultCard) =
        GalleryCard(name, PanelSize.RESULT_W, PanelSize.RESULT_H) { ResultPanel(card, {}, {}, diary = {}) }

    private fun won(level: Int, there: Int = 6, of: Int = 6) = ResultCard(
        level, List(of) { it < there }, 0.16f, 114f, if (level == 0) "A new mountain. Higher than the last one." else diaries[level - 1],
        line = SAID.getOrElse(level) { "" })

    /** What a climb of each expedition might have said of itself ([Tally]); 0: Free Climb. */
    private val SAID = listOf(
        "You wasted no rope on mountain 3.", "You caught Dot at dawn.", "Three good catches going down.",
        "Cora rode your hand at dusk.", "Nobody fell in two gusts on the ridge.", "Evan fell in the dark.",
        "Five ropes tied on the ice.", "You hauled the basket all the way.",
    )

    private fun settings(name: String, sound: Int, music: Int, left: Boolean) =
        GalleryCard(name, PanelSize.SETTINGS_W, PanelSize.SETTINGS_H) {
            // Live, so that the bars can be tried.
            var s by remember { mutableStateOf(Triple(sound, music, left)) }
            SettingsPanel(s.first, s.second, s.third, { a, b, c -> s = Triple(a, b, c) }, {})
        }

    private fun hint(idea: Hint, gaze: Boolean) =
        GalleryCard("hint-${idea.name.lowercase()}${if (gaze) "-gaze" else ""}", PanelSize.HINT_W, PanelSize.HINT_H) { HintCard(idea, gaze) }

    val cards: List<GalleryCard> = listOf(
        title("title-first", null), title("title-journal", {}),
        GalleryCard("say-look", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.LOOK) },
        GalleryCard("say-start", PanelSize.SAY_W, PanelSize.SAY_START_H) { SayCard(Say.places(3), {}) },
        GalleryCard("say-carry", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.CARRY) },
        GalleryCard("say-palm", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.PALM) },
        GalleryCard("say-two-left", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.TWO_LEFT) },
        GalleryCard("say-page", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.PAGE) },
        GalleryCard("say-page-ways", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.PAGE_WAYS) },
        GalleryCard("say-front", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.FRONT) },
        GalleryCard("say-front-ways", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.FRONT_WAYS) },
        GalleryCard("say-knot", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.KNOT) },
        GalleryCard("say-knot-ways", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.KNOT_WAYS) },
        GalleryCard("say-strap", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.STRAP) },
        GalleryCard("say-strap-ways", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.STRAP_WAYS) },
        GalleryCard("say-two-ways", PanelSize.SAY_W, PanelSize.SAY_H) { SayCard(Say.TWO_WAYS) },
        journal("journal-new", 0, 0), journal("journal-three", 3, 0), journal("journal-all", 8, 4),
        journalWithPhotos("journal-photos-three", 3, 0), journalWithPhotos("journal-photos-all", 8, 12),
        journalWithPeople("journal-hob", 3),
    ) + (1..7).map { result("result-$it", won(it)) } + listOf(
        result("result-some", won(4, there = 4)),
        result("result-last", won(8, there = 7, of = 7)),
        result("result-free", won(0).copy(free = FreeClimb(3, 61, 58, 2))),
        result("result-free-lower", won(0, there = 5).copy(free = FreeClimb(12, 47, 68, 5))),
        result("result-story-1", won(0).copy(free = FreeClimb(2, 61, 58, 1), story = storyLine(2, 1), stamp = storyStamp(2, 1), took = storyWay(2, 1))),
        result("result-story-2", won(0).copy(free = FreeClimb(2, 61, 58, 1), story = storyLine(2, 2), stamp = storyStamp(2, 2), took = storyWay(2, 2))),
        result("result-dusk", ResultCard(3, List(6) { it < 2 }, 0.02f, 300f, lost = Lost.Dusk)),
        result("result-storm", ResultCard(8, List(7) { it < 3 }, 0.30f, 210f, lost = Lost.Storm)),
        settings("settings", 4, 3, false), settings("settings-off-left", 0, 5, true),
        GalleryCard("settings-move", PanelSize.SETTINGS_W, PanelSize.SETTINGS_H) { SettingsPanel(3, 3, false, { _, _, _ -> }, {}, {}) },
        GalleryCard("settings-look", PanelSize.SETTINGS_W, PanelSize.SETTINGS_H) { SettingsPanel(3, 3, false, { _, _, _ -> }, {}, {}, {}) },
    ) + Hint.entries.flatMap { idea -> listOf(hint(idea, false), hint(idea, true)) }
}

/** Card [index] of the gallery (it wraps round), centred in the panel at its own size. */
@Composable
fun GalleryPanel(index: Int) {
    val i = index.mod(Gallery.cards.size)
    val c = Gallery.cards[i]
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { key(i) { Box(Modifier.size(c.w.dp, c.h.dp)) { c.content() } } }
}
