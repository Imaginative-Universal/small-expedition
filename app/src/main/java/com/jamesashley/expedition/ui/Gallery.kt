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
import com.jamesashley.expedition.view.Paint

/*
 * Debug only: every card in every state with made-up data, for pictures on the emulator. The lead wires it to the flag
 * file "cards": one panel of GalleryPanel.W x H dp showing GalleryPanel(index).
 */

class GalleryCard(val name: String, val w: Int, val h: Int, val content: @Composable () -> Unit)

object Gallery {
    const val W = PanelSize.JOURNAL_W
    const val H = PanelSize.RESULT_H

    private val names = listOf("First Rope", "The Long Way Down", "A Helping Hand", "The Windy Ridge",
        "The Night Climb", "The Icefall", "The Heavy Load", "The Seventh Climber")
    private val diaries = listOf(
        "Found Hob's mitten on the ridge. Still warm. We go on.", "His campfire is cold. He did not stop long.",
        "His other mitten. His hands will be cold. Hurry.", "Hob cut his rope here. He was in a hurry.",
        "Hob's lantern, still lit. He is climbing without it.", "Half of Hob's ski. We did not say anything.",
        "His fire is still warm. Bram put the kettle on.", "Found Hob. Ski broken, cheeks red. Seven of us go home.")

    private fun entries(done: Int) = List(8) { JournalEntry(it + 1, names[it], it < done, diary = diaries[it]) }

    private fun title(name: String, journal: (() -> Unit)?) =
        GalleryCard(name, PanelSize.TITLE_W, PanelSize.TITLE_H) { TitlePanel({}, journal) }

    private fun journal(name: String, done: Int, best: Int) =
        GalleryCard(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H) { JournalPanel(entries(done), best, {}, {}) }

    /** Stand-ins for the photographs: flat cards of colour, to see how they are pasted in. */
    private fun journalWithPhotos() = GalleryCard("journal-photos", PanelSize.JOURNAL_W, PanelSize.JOURNAL_H) {
        val photos = remember {
            listOf(0, 1, 2, 3).associateWith { i ->
                Bitmap.createBitmap(560, 336, Bitmap.Config.ARGB_8888).apply { eraseColor(Paint.parkas[i].argb.toInt()) }.asImageBitmap()
            }
        }
        JournalPanel(entries(3), 2, {}, {}, photos)
    }

    private fun result(name: String, card: ResultCard) =
        GalleryCard(name, PanelSize.RESULT_W, PanelSize.RESULT_H) { ResultPanel(card, {}, {}, {}, {}) }

    private fun won(level: Int, there: Int = 6, of: Int = 6) = ResultCard(
        level, List(of) { it < there }, 0.16f, 114f, if (level == 0) "A new mountain. Higher than the last one." else diaries[level - 1])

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
        journal("journal-new", 0, 0), journal("journal-three", 3, 0), journal("journal-all", 8, 4), journalWithPhotos(),
    ) + (1..7).map { result("result-$it", won(it)) } + listOf(
        result("result-some", won(4, there = 4)),
        result("result-last", won(8, there = 7, of = 7)),
        result("result-free", won(0)),
        result("result-dusk", ResultCard(3, List(6) { it < 2 }, 0.02f, 300f, lost = Lost.Dusk)),
        result("result-storm", ResultCard(8, List(7) { it < 3 }, 0.30f, 210f, lost = Lost.Storm)),
        settings("settings", 4, 3, false), settings("settings-off-left", 0, 5, true),
    ) + Hint.entries.flatMap { idea -> listOf(hint(idea, false), hint(idea, true)) }
}

/** Card [index] of the gallery (it wraps round), centred in the panel at its own size. */
@Composable
fun GalleryPanel(index: Int) {
    val i = index.mod(Gallery.cards.size)
    val c = Gallery.cards[i]
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { key(i) { Box(Modifier.size(c.w.dp, c.h.dp)) { c.content() } } }
}
