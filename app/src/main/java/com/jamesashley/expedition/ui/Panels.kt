package com.jamesashley.expedition.ui

import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamesashley.expedition.kit.pressName
import com.jamesashley.expedition.kit.ui.Display
import com.jamesashley.expedition.kit.ui.Ink
import com.jamesashley.expedition.kit.ui.Plate
import com.jamesashley.expedition.view.Paint
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.delay

/*
 * The full game's cards (art bible, section 6). Plain data in, callbacks out: no game logic here. Buttons stand where
 * Places says. All words are English and live here and in CardData.kt: the game has no other language (brief).
 */

private val CORNER = RoundedCornerShape(12.dp)

/** The line height that goes with [size] sp. */
private fun line(size: Int) = Type.line(size).sp

/**
 * A printed card: canvas paper, corners of 12 dp and an ink frame 12 dp inside the edge. The system's font scale is held at
 * 1: the card is a fixed board in the room with fixed places, its type is already large, and larger type would be cut off.
 */
@Composable
private fun Card(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        Plate(Modifier.fillMaxSize(), corner = 12.dp, opens = false) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().padding(12.dp).border(2.dp, Ink.Text, RoundedCornerShape(4.dp)))
                content()
            }
        }
    }
}

/** A full-width band [top] dp down the card, its content centred. */
@Composable
private fun Band(top: Int, height: Int, content: @Composable () -> Unit) =
    Box(Modifier.offset(y = top.dp).fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) { content() }

@Composable
private fun Title(text: String, size: Int = Type.HEADING, spacing: Int = 3) {
    Band(20, 56) {
        Text(text, fontSize = size.sp, lineHeight = line(size), fontFamily = Display, fontWeight = FontWeight.Bold, color = Ink.Text,
            letterSpacing = spacing.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
    Band(76, 4) { Box(Modifier.width(336.dp).height(4.dp).background(Ink.CyanDim)) }
}

/** One short line in the room, and under it Start where [start] is given. */
@Composable
fun SayCard(words: String, start: (() -> Unit)? = null, button: String = Say.START) {
    val w = PanelSize.SAY_W; val h = if (start == null) PanelSize.SAY_H else PanelSize.SAY_START_H
    Card {
        Band(16, 56) { Text(words, fontSize = Type.SAY.sp, lineHeight = line(Type.SAY), color = Ink.Text, textAlign = TextAlign.Center, maxLines = 1) }
        if (start != null) Push(Places.start, w, h, button, main = true, onClick = start)
    }
}

/** Puts content at [place] on a [cw] x [ch] card. */
private fun Modifier.at(place: Place, cw: Int, ch: Int) =
    offset((cw / 2f + place.dx - place.w / 2f).dp, (ch / 2f - place.up - place.h / 2f).dp).size(place.w.dp, place.h.dp)

/** A button at its place: red with canvas letters for the [main] one, pale with an ink line for the others. */
@Composable
private fun Push(
    place: Place, cw: Int, ch: Int, label: String, main: Boolean = false, size: Int = Type.BUTTON, spacing: Int = 1,
    ink: Color = Ink.Text, onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.at(place, cw, ch).pressName(place.name).then(if (main) Modifier else Modifier.border(2.dp, Ink.Text, CORNER)),
        colors = if (main) ButtonDefaults.buttonColors(containerColor = Ink.Cyan, contentColor = Ink.Ground)
        else ButtonDefaults.buttonColors(containerColor = Ink.Raised, contentColor = ink),
        contentPadding = PaddingValues(0.dp),
        shape = CORNER,
    ) { Text(label, fontSize = size.sp, lineHeight = line(size), fontWeight = FontWeight.Bold, fontFamily = Display, letterSpacing = spacing.sp, maxLines = 1) }
}

/** The name, the note Hob left and Find Hob. No picture: the mountain with the party on it stands under the card (view/TitleView). */
@Composable
fun TitlePanel(begin: () -> Unit) = TitlePanel(begin, journal = null)

/** As above; [journal] non-null (once an expedition is done) adds the quiet Journal button beside Begin. [free]: all eight are done, and what begins is Free Climb. */
@Composable
fun TitlePanel(begin: () -> Unit, journal: (() -> Unit)?, free: Boolean = false) {
    val w = PanelSize.TITLE_W; val h = PanelSize.TITLE_H
    Card {
        Title("SMALL EXPEDITION", Type.TITLE, 4)
        Box(Modifier.offset(x = 40.dp, y = 94.dp).size(480.dp, 140.dp).background(Ink.Raised).border(2.dp, Ink.Text))
        listOf("Went up early." to 108, "Back for breakfast." to 144, "Hob" to 188).forEach { (words, top) ->
            Text(words, Modifier.offset(x = 68.dp, y = top.dp), fontSize = Type.NOTE.sp, lineHeight = line(Type.NOTE), color = Ink.Text, maxLines = 1)
        }
        Cuts(remember { FindArt.tea() }, 100f, 60f, Modifier.offset(x = 384.dp, y = 122.dp).size(120.dp, 72.dp))
        Band(246, 36) { Text("That was yesterday.", fontSize = Type.SUB.sp, lineHeight = line(Type.SUB), color = Ink.Text, maxLines = 1) }
        Push(if (journal == null) Places.begin else Places.beginBesideJournal, w, h, if (free) "FREE CLIMB" else "FIND HOB", main = true, spacing = if (free) 4 else 6, onClick = begin)
        if (journal != null) Push(Places.journal, w, h, "Ada's diary", size = Type.MOVE, onClick = journal)
    }
}

/**
 * The expeditions as stamps, four to a row, and Free Climb. [choose] gets 1..8, or 0 for Free Climb. A stamp not yet
 * climbed is printed in ink on canvas; a climbed one has its colours and a heavier frame; the next one to climb wears
 * a red frame and a pennant. [freeBest] 0: nothing kept yet. [photos]: the summit photographs by expedition, 0 for Free
 * Climb; a climbed one that has its photograph shows it, pasted in. A first press on a climbed stamp chooses it (its name
 * and diary line are written below); a second press, or "Climb again", starts it. One not yet climbed starts at once.
 */
@Composable
fun JournalPanel(
    entries: List<JournalEntry>, freeBest: Int, choose: (Int) -> Unit, close: () -> Unit,
    photos: Map<Int, ImageBitmap> = emptyMap(), freeMetres: Int = 0, people: List<Person> = emptyList(),
    /** Plays a small story again, by the climber who leads it: on the first page the one told last, and on a page the one that is about them. */ retell: ((Int) -> Unit)? = null, /** The one told last, -1 none. */ last: Int = lastTale(people),
    /** What is open: [MOUNTAINS], [SEVEN] or a climber's id; and [turn] to another. */ page: Int = MOUNTAINS, turn: (Int) -> Unit = {},
) {
    val w = PanelSize.JOURNAL_W; val h = PanelSize.JOURNAL_H
    Card {
        Title("ADA'S DIARY")
        val tale = retell != null && last >= 0
        if (page != MOUNTAINS && people.isNotEmpty()) {
            val one = people.firstOrNull { it.id == page }
            if (one == null) {
                for (p in people) {
                    val place = Places.people.getOrNull(p.id) ?: continue
                    key(p.id) { Portrait(place, p) { turn(p.id) } }
                }
            } else {
                PersonPage(one)
                val told = one.tale >= 0 && retell != null
                if (told) Push(Places.retell, w, h, Say.again(one.tale), size = Type.MOVE) { retell!!(one.tale) }
                Push(if (told) Places.climbers else Places.climbersAlone, w, h, "The climbers", size = Type.MOVE) { turn(SEVEN) }
            }
            Push(Places.mountains, w, h, "The mountains", size = Type.MOVE) { turn(MOUNTAINS) }
            Push(Places.close, w, h, "Close", onClick = close)
            return@Card
        }
        if (people.isNotEmpty()) Push(if (tale) Places.climbers else Places.climbersAlone, w, h, "The climbers", size = Type.MOVE) { turn(SEVEN) }
        if (tale) Push(Places.retell, w, h, Say.again(last), size = Type.MOVE) { retell!!(last) }
        var picked by remember { mutableStateOf<Int?>(null) }
        val chosen = entries.firstOrNull { it.done && it.id == picked } ?: entries.lastOrNull { it.done }
        val next = nextToClimb(entries)
        for (e in entries) {
            val place = Places.stamps.getOrNull(e.id - 1) ?: continue
            key(e.id) {
                Stamp(place, e, e.id == next, e.id == chosen?.id, photos[e.id]) {
                    if (!e.done || e.id == chosen?.id) choose(e.id) else picked = e.id
                }
            }
        }
        if (chosen == null) {
            Band(416, 72) { Text("Nothing in the diary yet.", fontSize = Type.LABEL.sp, lineHeight = line(Type.LABEL), color = Ink.Text, maxLines = 1) }
        } else {
            if (chosen.hob.isEmpty()) Column(Modifier.offset(32.dp, 408.dp).size(440.dp, 90.dp), verticalArrangement = Arrangement.Center) {
                Text(chosen.name, fontSize = Type.CHOSEN.sp, lineHeight = line(Type.CHOSEN), fontFamily = Display, fontWeight = FontWeight.Bold, color = Ink.Text, maxLines = 1)
                Text(chosen.diary, fontSize = Type.CHOSEN.sp, lineHeight = line(Type.CHOSEN), color = Ink.Text, maxLines = 2)
            } else {
                // Ada's two lines and Hob's two need the whole height: the name is on the chosen stamp, in its heavy frame.
                Column(Modifier.offset(32.dp, 402.dp).size(440.dp, 96.dp)) {
                    Text(chosen.diary, fontSize = Type.CHOSEN.sp, lineHeight = Type.ADA_TIGHT.sp, color = Ink.Text, maxLines = 2)
                    Text(chosen.hob, fontSize = Type.LABEL.sp, lineHeight = Type.HOB_LINE.sp, fontStyle = FontStyle.Italic, color = Ink.Text, maxLines = 2)
                }
                // His colour beside his hand: turquoise letters would not read on the paper.
                Box(Modifier.offset(21.dp, 450.dp).size(6.dp, 44.dp).background(Color(Paint.hob.argb)))
            }
            Push(Places.climbAgain, w, h, "Climb again", size = Type.MOVE) { choose(chosen.id) }
        }
        val f = Places.free
        Box(Modifier.at(f, w, h).background(Ink.Raised, CORNER).border(2.dp, Ink.Text, CORNER)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                val picture = photos[0]
                val thumb = Modifier.padding(start = 6.dp).width(100.dp).height(60.dp)
                if (picture == null) Woodcut(0, thumb) else Image(picture, contentDescription = null, modifier = thumb, contentScale = ContentScale.Crop)
                Column {
                    Text(if (freeBest > 0 && freeMetres <= 0) "Free Climb · Best $freeBest" else "Free Climb", fontSize = Type.BUTTON.sp,
                        lineHeight = line(Type.BUTTON), fontWeight = FontWeight.Bold, fontFamily = Display, color = Ink.Text, maxLines = 1)
                    if (freeMetres > 0) Text(freeRecord(freeMetres, freeBest), fontSize = Type.LABEL.sp, lineHeight = line(Type.LABEL),
                        fontWeight = FontWeight.Bold, fontFamily = Display, color = Ink.Text, maxLines = 1)
                }
            }
            Cover(f.name) { choose(0) }
        }
        Push(Places.close, w, h, "Close", onClick = close)
    }
}

/** The diary's pages that are no climber's: the first, with the expeditions, and the one with all seven. */
const val MOUNTAINS = -1; const val SEVEN = -2


/** One of the seven on the spread: the portrait, and the name once it is known. */
@Composable
private fun Portrait(place: Place, p: Person, press: () -> Unit) {
    Box(Modifier.at(place, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H).background(Ink.Raised, CORNER).border(2.dp, if (p.name == null) Ink.Line else Ink.Text, CORNER)) {
        Column(Modifier.fillMaxSize().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Drawn(p, Modifier.size(120.dp, 144.dp))
            if (p.name != null) Text(p.name, fontSize = Type.LABEL.sp, lineHeight = line(Type.LABEL), fontWeight = FontWeight.Bold, fontFamily = Display, color = Ink.Text, maxLines = 1)
        }
        Cover(place.name, press)
    }
}

@Composable
private fun Drawn(p: Person, modifier: Modifier) {
    val cuts = remember(p.id, p.name == null, p.belt, p.patches, p.hand, p.strap, p.roll, p.pencil, p.ring, p.front, p.lamp, p.knot, p.high) { if (p.name == null) Portraits.unmet(p.id) else Portraits.of(p.id, p.belt, p.patches, p.hand, p.strap, p.roll, p.pencil, p.ring, p.front, p.lamp, p.knot, p.high) }
    Cuts(cuts, Portraits.W, Portraits.H, modifier)
}

/** One climber's page: the large portrait, and beside it the name, Ada's line, what happened and where. Not met: the outline, and that. */
@Composable
private fun PersonPage(p: Person) {
    val x = if (p.name == null) (PanelSize.JOURNAL_W - PageFace.PORTRAIT_W) / 2 else PageFace.PORTRAIT_X
    Box(Modifier.offset(x.dp, PageFace.PORTRAIT_Y.dp).size(PageFace.PORTRAIT_W.dp, PageFace.PORTRAIT_H.dp).background(Ink.Raised).border(2.dp, Ink.Text)) {
        Drawn(p, Modifier.fillMaxSize().padding(2.dp))
    }
    if (p.name == null) {
        Band(PageFace.UNMET_Y, PageFace.UNMET_H) { Text(NOT_MET, fontSize = Type.NOTE.sp, lineHeight = line(Type.NOTE), color = Ink.Text, maxLines = 1) }
        return
    }
    @Composable
    fun words(text: String, y: Int, h: Int, size: Int, lines: Int, style: FontStyle = FontStyle.Normal) {
        if (text.isNotEmpty()) Box(Modifier.offset(PageFace.WORDS_X.dp, y.dp).size(PageFace.WORDS_W.dp, h.dp), contentAlignment = Alignment.CenterStart) {
            Text(text, fontSize = size.sp, lineHeight = line(size), fontStyle = style, color = Ink.Text, maxLines = lines)
        }
    }
    Box(Modifier.offset(PageFace.WORDS_X.dp, PageFace.NAME_Y.dp).size(PageFace.WORDS_W.dp, PageFace.NAME_H.dp), contentAlignment = Alignment.CenterStart) {
        Text(p.name, fontSize = Type.HEADING.sp, lineHeight = line(Type.HEADING), fontWeight = FontWeight.Bold, fontFamily = Display, color = Ink.Text, maxLines = 1)
    }
    words(p.says, PageFace.SAYS_Y, PageFace.SAYS_H, Type.NOTE, 3)
    if (p.deal.isNotEmpty()) Box(Modifier.offset(PageFace.WORDS_X.dp, PageFace.RULE_Y.dp).size(120.dp, 3.dp).background(Ink.CyanDim))
    words(p.deal, PageFace.DEAL_Y, PageFace.DEAL_H, Type.SIGN, 3)
    words(p.where, PageFace.WHERE_Y, PageFace.WHERE_H, Type.LABEL, 1, FontStyle.Italic)
}

/** A clear button over a drawn thing: the system's look and press washes show through it. */
@Composable
private fun Cover(name: String, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = Modifier.fillMaxSize().pressName(name),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Ink.Text),
        contentPadding = PaddingValues(0.dp), shape = CORNER,
    ) {}
}

@Composable
private fun Stamp(place: Place, e: JournalEntry, next: Boolean, chosen: Boolean, photo: ImageBitmap?, press: () -> Unit) {
    Box(Modifier.at(place, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H).background(Ink.Raised, CORNER)
        .border(if (next) 6.dp else if (chosen) 5.dp else 2.dp, if (next) Ink.CyanDim else if (e.done) Ink.Text else Ink.Line, CORNER)) {
        Column(Modifier.fillMaxSize().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.width(138.dp).height(84.dp)) {
                if (e.done && photo != null) Pasted(photo, e.id)
                else Woodcut(e.id, Modifier.width(138.dp).height(84.dp), climbed = e.done)
                // A won expedition's find, stamped on its corner: the eight read as one trail to Hob.
                if (e.done) FindStamp(e.id, Modifier.align(Alignment.BottomEnd).offset(4.dp, Face.SMALL_DOWN.dp).size(Face.SMALL_W.dp, Face.SMALL_H.dp)
                    .rotate(if (e.id % 2 == 0) -5f else 6f))
            }
            // Two lines: the longest names do not fit one at the smallest size allowed.
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text(e.name, fontSize = Type.STAMP.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, fontFamily = Display, color = Ink.Text,
                    textAlign = TextAlign.Center, maxLines = 2)
            }
        }
        if (e.open) Cover(place.name, press)
    }
    if (next) Pennant(place)
}

/** A photograph pasted into the book: a white edge, four ink corners, and never quite straight. */
@Composable
private fun Pasted(photo: ImageBitmap, id: Int) {
    val ink = Ink.Text
    Box(Modifier.width(138.dp).height(84.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.rotate(((id * 3) % 7 - 3) * 0.9f).size(132.dp, 80.dp).background(Color(Paint.SNOW.argb))) {
            Image(photo, contentDescription = null, modifier = Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Crop)
            Canvas(Modifier.fillMaxSize()) {
                val c = 13.dp.toPx()
                for ((x, y, dx, dy) in listOf(floatArrayOf(0f, 0f, 1f, 1f), floatArrayOf(size.width, 0f, -1f, 1f),
                    floatArrayOf(0f, size.height, 1f, -1f), floatArrayOf(size.width, size.height, -1f, -1f))) {
                    drawPath(Path().apply { moveTo(x, y); lineTo(x + dx * c, y); lineTo(x, y + dy * c); close() }, ink)
                }
            }
        }
    }
}

/** A red pennant planted on the stamp's top right corner, standing out above it: found by shape as well as colour. */
@Composable
private fun Pennant(place: Place) {
    val left = PanelSize.JOURNAL_W / 2f + place.dx + place.w / 2f - 30f
    val top = PanelSize.JOURNAL_H / 2f - place.up - place.h / 2f - 14f
    val ink = Ink.Text; val red = Ink.CyanDim; val snow = Color(Paint.SNOW.argb)
    Canvas(Modifier.offset(left.dp, top.dp).size(44.dp, 56.dp)) {
        fun at(x: Float, y: Float) = Offset(x.dp.toPx(), y.dp.toPx())
        val cloth = Path().apply { moveTo(9.dp.toPx(), 4.dp.toPx()); lineTo(43.dp.toPx(), 15.dp.toPx()); lineTo(9.dp.toPx(), 27.dp.toPx()); close() }
        drawPath(cloth, snow, style = Stroke(5.dp.toPx()))
        drawPath(cloth, red)
        drawLine(ink, at(8f, 3f), at(8f, 54f), 4.dp.toPx())
        drawCircle(Color(Paint.BRASS.argb), 4.dp.toPx(), at(8f, 4f))
    }
}

/**
 * The end of an expedition; [card] null: nothing to show yet. Won: [again] as Climb again and [next] (the last expedition's is
 * Free Climb). Lost: [again] as Try again. [move] and [quit] are no longer on the card (the menu and the bar have them), so
 * that it is small enough to stand beside the mountain. [photo] fills the 260 x 156 place for the photograph.
 */
@Composable
fun ResultPanel(
    card: ResultCard?, next: () -> Unit, again: () -> Unit,
    photo: @Composable (Modifier) -> Unit = { m -> Woodcut(card?.level ?: 0, m) },
    /** Whether [photo] shows the photograph by now: then what was found is stamped over its corner. */ developed: Boolean = false,
    /** The stamp has landed: for its thump. */ stamped: () -> Unit = {},
    /** Opens Ada's diary; null: no button. */ diary: (() -> Unit)? = null,
) {
    if (card == null) return
    val words = remember(card) { cardWords(card) }
    val w = PanelSize.RESULT_W; val h = PanelSize.RESULT_H
    key(card) {
        ResultFace(words.heading, card.there, words.figures, words.story, photo, signed = card.lost == null,
            hob = card.lost == null && card.level == LAST, height = card.free?.takeIf { card.level == 0 && card.lost == null }?.let(::heightLine),
            stamp = card.stamp.takeIf { it > 0 && card.lost == null } ?: card.level.takeIf { developed && card.lost == null && it in 1..8 }, stamped = stamped, dusk = card.lost == Lost.Dusk) {
            if (card.lost == null) {
                Push(Places.restart, w, h, "Climb again", onClick = again)
                Push(Places.next, w, h, words.main, main = true, size = Type.NEXT, onClick = next)
            } else Push(Places.tryAgain, w, h, words.main, main = true, size = Type.NEXT, onClick = again)
            if (diary != null) Push(Places.diary, w, h, "Ada's diary", size = Type.QUIT, onClick = diary)
        }
    }
}

@Composable
private fun ResultFace(
    heading: String, there: List<Boolean>, figures: String, story: String,
    photo: @Composable (Modifier) -> Unit, signed: Boolean = false, hob: Boolean = false, height: String? = null,
    stamp: Int? = null, stamped: () -> Unit = {}, dusk: Boolean = false,
    buttons: @Composable () -> Unit,
) {
    Card {
        // The longest heading is wider than the frame at full size with its spacing.
        val long = heading.length > 18
        Title(heading, if (long) Type.HEADING_LONG else Type.HEADING, if (long) 2 else 3)
        Box(Modifier.offset(Face.PHOTO_X.dp, Face.PHOTO_Y.dp).size(Face.PHOTO_W.dp, Face.PHOTO_H.dp)) {
            CompositionLocalProvider(LocalWonCard provides signed, LocalDuskCard provides dusk) { photo(Modifier.fillMaxSize()) }
            Box(Modifier.fillMaxSize().border(2.dp, Ink.Text))
        }
        if (stamp != null) Landing(stamp, stamped)
        val who = below(there)
        if (!signed) {
            Band(Face.LOST_Y, Face.WORDS_H) { Diary(story) }
            if (who != null) Band(Face.LOST_BELOW_Y, Face.BELOW_H) { Words(who) }
            buttons()
            return@Card
        }
        val under = who ?: figures
        // Ada's line, the whole width under the picture.
        Band(Face.WORDS_Y, Face.WORDS_H) { Diary(story) }
        // Who is writing: without it "we" is nobody.
        Band(Face.SIGN_Y, Face.SIGN_H) {
            Text("Ada", fontSize = Type.SIGN.sp, lineHeight = line(Type.SIGN), fontStyle = FontStyle.Italic, color = Ink.Text)
        }
        if (height != null) {
            Band(if (under.isEmpty()) Face.ALONE_Y else Face.FIGURES_Y, if (under.isEmpty()) Face.ALONE_H else Face.FIGURES_H) {
                Text(height, fontSize = Type.FIGURES.sp, lineHeight = line(Type.FIGURES), fontWeight = FontWeight.Bold, color = Ink.Text, maxLines = 1)
            }
            if (under.isNotEmpty()) Band(Face.BELOW_Y, Face.BELOW_H) { Figures(under, Type.FIGURES) }
        } else if (who == null && !hob) {
            Band(Face.ALONE_Y, Face.ALONE_H) { Figures(figures, Type.FIGURES_ALONE) }
        } else {
            Band(Face.FIGURES_Y, Face.FIGURES_H) { Figures(figures, Type.FIGURES) }
            Band(Face.BELOW_Y, Face.BELOW_H) { if (who != null) Words(who) else HobIsBack() }
        }
        buttons()
    }
}

/** What Hob left, cut out like a postage stamp: its picture in a white rim with an ink edge. */
@Composable
private fun FindStamp(id: Int, modifier: Modifier) {
    Box(modifier.background(Color(Paint.SNOW.argb)).border(1.dp, Ink.Text).padding(4.dp)) {
        Cuts(remember(id) { FindArt.picture(id) }, Art.W, Art.H, Modifier.fillMaxSize())
    }
}

private const val STAMP_WAITS_MS = 700L
private const val STAMP_MS = 220f

/** The stamp comes down on the photograph once that has been seen, and presses: large to its size, a hair under, and back. */
@Composable
private fun Landing(id: Int, landed: () -> Unit) {
    var k by remember(id) { mutableFloatStateOf(0f) }
    // By the clock, as the diary writes.
    LaunchedEffect(id) {
        delay(STAMP_WAITS_MS)
        val start = System.nanoTime(); var down = false
        while (k < 1.5f) {
            delay(16)
            k = ((System.nanoTime() - start) / 1e6f / STAMP_MS).coerceAtMost(1.5f)
            if (!down && k >= 1f) { down = true; landed() }
        }
    }
    if (k <= 0f) return
    FindStamp(id, Modifier.offset((Face.STAMP_X - Face.STAMP_W / 2).dp, (Face.STAMP_Y - Face.STAMP_H / 2).dp).size(Face.STAMP_W.dp, Face.STAMP_H.dp)
        .graphicsLayer {
            val s = if (k < 1f) 1f + 0.5f * (1f - k * k) else 1f - 0.06f * sin((k - 1f) * 2f * PI.toFloat())
            scaleX = s; scaleY = s; rotationZ = Face.STAMP_TURN; alpha = (k * 3f).coerceAtMost(1f)
        })
}

@Composable
private fun Figures(text: String, size: Int) =
    Text(text, fontSize = size.sp, lineHeight = line(size), color = Ink.Text, maxLines = 1)

@Composable
private fun Words(text: String) =
    Text(text, fontSize = Type.BELOW.sp, lineHeight = line(Type.BELOW), fontWeight = FontWeight.Bold, color = Ink.Text, maxLines = 1)

/** The one dot that is news, on the last card: his turquoise parka and cap. */
@Composable
private fun HobIsBack() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.size(30.dp)) {
            val r = 10.dp.toPx()
            val at = Offset(size.width / 2f, size.height - r - 1.dp.toPx())
            parka(Paint.hob, at, r, true)
            val cap = Path().apply {
                moveTo(at.x - r, at.y - r * 0.45f); lineTo(at.x + r * 0.15f, at.y - r * 1.75f); lineTo(at.x + r, at.y - r * 0.45f); close()
            }
            drawPath(cap, Color(Paint.hob.argb))
            drawPath(cap, Color(Paint.INK.argb), style = Stroke(2.dp.toPx()))
        }
        Words("Hob is coming home.")
    }
}

/** Handwriting's pace and the pause before the pen starts, in which the photograph is looked at. */
private const val LETTERS_PER_SECOND = 14f
private const val PEN_WAITS_MS = 600L

/** Writes itself a letter at a time; a tap shows it all. The unwritten rest is laid out unseen, so no word jumps. */
@Composable
private fun Diary(line: String) {
    var shown by remember(line) { mutableIntStateOf(0) }
    // By the clock, not Compose's frame clock: see the kit's Plate on panels that were parked.
    LaunchedEffect(line) {
        delay(PEN_WAITS_MS)
        val start = System.nanoTime()
        while (shown < line.length) {
            delay(30)
            shown = maxOf(shown, ((System.nanoTime() - start) / 1e9f * LETTERS_PER_SECOND).toInt().coerceAtMost(line.length))
        }
    }
    val n = shown.coerceAtMost(line.length)
    Text(
        buildAnnotatedString {
            append(line.substring(0, n))
            withStyle(SpanStyle(color = Color.Transparent)) { append(line.substring(n)) }
        },
        fontSize = Type.DIARY.sp, lineHeight = Type.DIARY_LINE.sp, color = Ink.Text, maxLines = 2, textAlign = TextAlign.Center,
        modifier = Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { shown = line.length },
    )
}

/**
 * Sound and music in steps 0..5 and the hand. Every press calls [change] with all three; the caller keeps them. [look]
 * non-null puts "Look around again" on the card, which starts the guided scan of the room anew.
 */
@Composable
fun SettingsPanel(
    sound: Int, music: Int, leftHanded: Boolean, change: (sound: Int, music: Int, leftHanded: Boolean) -> Unit, done: () -> Unit,
    move: (() -> Unit)? = null, look: (() -> Unit)? = null,
) {
    val w = PanelSize.SETTINGS_W; val h = PanelSize.SETTINGS_H
    Card {
        Title("SETTINGS")
        Label("Sound", 100)
        Places.sound.forEachIndexed { i, p -> Step(p, i, sound) { change(i, music, leftHanded) } }
        Label("Music", 188)
        Places.music.forEachIndexed { i, p -> Step(p, i, music) { change(sound, i, leftHanded) } }
        Label("Hand", 276)
        Push(Places.handLeft, w, h, "Left", main = leftHanded) { change(sound, music, true) }
        Push(Places.handRight, w, h, "Right", main = !leftHanded) { change(sound, music, false) }
        if (look != null) {
            if (move != null) Push(Places.moveBesideLook, w, h, "Move the mountain", size = Type.QUIT, onClick = move)
            Push(if (move == null) Places.lookAlone else Places.lookBesideMove, w, h, "Look around again", size = Type.QUIT, onClick = look)
            Push(Places.doneCorner, w, h, "Done", size = Type.QUIT, onClick = done)
        } else if (move == null) Push(Places.done, w, h, "Done", onClick = done)
        else {
            Push(Places.moveMountain, w, h, "Move the mountain", onClick = move)
            Push(Places.doneBesideMove, w, h, "Done", onClick = done)
        }
    }
}

@Composable
private fun Label(text: String, top: Int) =
    Box(Modifier.offset(28.dp, top.dp).size(80.dp, 72.dp), contentAlignment = Alignment.CenterStart) {
        Text(text, fontSize = Type.LABEL.sp, lineHeight = line(Type.LABEL), fontWeight = FontWeight.Bold, color = Ink.Text, maxLines = 1)
    }

/**
 * One step of a stepped bar: the first is "Off", then bars that rise. Filled up to [value]; the chosen step also has a red
 * line under it, so that no message is in colour alone.
 */
@Composable
private fun Step(place: Place, step: Int, value: Int, choose: () -> Unit) {
    val on = if (step == 0) value == 0 else step <= value
    val ink = Ink.Text; val fill = Ink.CyanDim
    Box(Modifier.at(place, PanelSize.SETTINGS_W, PanelSize.SETTINGS_H)) {
        Canvas(Modifier.fillMaxSize()) {
            val pad = 6.dp.toPx(); val foot = size.height - 12.dp.toPx()
            if (step > 0) {
                val tall = (16 + step * 9).dp.toPx()
                val at = Offset(pad, foot - tall); val box = Size(size.width - pad * 2, tall); val r = CornerRadius(4.dp.toPx())
                if (on) drawRoundRect(fill, at, box, r)
                drawRoundRect(ink, at, box, r, style = Stroke(2.dp.toPx()))
            }
            if (step == value) drawRect(fill, Offset(pad, foot + 4.dp.toPx()), Size(size.width - pad * 2, 5.dp.toPx()))
        }
        if (step == 0) Box(Modifier.fillMaxSize().padding(bottom = 12.dp), contentAlignment = Alignment.BottomCenter) {
            Text("Off", fontSize = Type.LABEL.sp, lineHeight = line(Type.LABEL), fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = Ink.Text, maxLines = 1)
        }
        Cover(place.name, choose)
    }
}
