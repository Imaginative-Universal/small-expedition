package com.jamesashley.expedition.ui

import com.jamesashley.expedition.play.Deal
import com.jamesashley.expedition.view.Paint
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.TextAttribute
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * The cards' layout and type on the PC, 2 pixels a dp, into shots/cards/card-*.png, and a check that every line fits its
 * box. A stand-in for Compose, not Compose: it takes [Places], [Type], [Face] and the words from the game, but the placing
 * is written again here. Titles are in the game's Rajdhani; body text is in Verdana, which is wider than the system face,
 * so what fits here has room on the device. The proof on the device is the flag file `cards`.
 * Photographs: shots/cards/photo-1.png .. photo-8.png where they exist, else the wood-cut.
 */
class CardsRenderTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() || File(it, "settings.gradle").exists() }
    private val dir = File(root, "shots/cards").also { it.mkdirs() }
    private val display = Font.createFont(Font.TRUETYPE_FONT, File(root, "kit/src/main/res/font/rajdhani_bold.ttf"))
    private val cut = mutableListOf<String>()

    private val ink = Color(Paint.INK.argb.toInt(), true)
    private val canvas = Color(Paint.CANVAS.argb.toInt(), true)
    private val red = Color(Paint.RED.argb.toInt(), true)
    private val textRed = Color(0xB3241A)
    private val raised = Color(0xF8F1DC)

    private inner class Sheet(val name: String, val w: Int, val h: Int) {
        val image = BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB)
        val g: Graphics2D = image.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            scale(2.0, 2.0)
            color = canvas; fillRect(0, 0, w, h)
            color = ink; stroke = BasicStroke(2f); drawRect(13, 13, w - 26, h - 26)
        }

        fun font(size: Int, title: Boolean, bold: Boolean = false, spacing: Int = 0): Font {
            val base = if (title) display.deriveFont(size.toFloat()) else Font("Verdana", if (bold) Font.BOLD else Font.PLAIN, size)
            return if (spacing == 0) base else base.deriveFont(mapOf(TextAttribute.TRACKING to spacing.toFloat() / size))
        }

        private fun wrap(text: String, f: Font, width: Int): List<String> {
            val m = g.getFontMetrics(f)
            val lines = mutableListOf<String>()
            for (word in text.split(' ')) {
                val tried = if (lines.isEmpty()) word else lines.last() + " " + word
                if (lines.isNotEmpty() && m.stringWidth(tried) <= width) lines[lines.lastIndex] = tried else lines.add(word)
            }
            return lines
        }

        /** [text] centred (or from the left) in a box, on lines of [line] dp; noted when it does not fit. */
        fun text(
            text: String, x: Int, y: Int, bw: Int, bh: Int, size: Int, line: Int = Type.line(size), maxLines: Int = 1,
            title: Boolean = false, bold: Boolean = false, color: Color = ink, left: Boolean = false, spacing: Int = 0,
        ): Int {
            val f = font(size, title, bold, spacing)
            val m = g.getFontMetrics(f)
            val lines = wrap(text, f, bw)
            val widest = lines.maxOf { m.stringWidth(it) }
            if (lines.size > maxLines || widest > bw || lines.size * line > bh) cut.add("$name: \"$text\" needs ${widest} x ${lines.size * line} in $bw x $bh")
            g.font = f; g.color = color
            var top = y + (bh - lines.size * line) / 2
            for (l in lines) {
                val lx = if (left) x else x + (bw - m.stringWidth(l)) / 2
                g.drawString(l, lx.toFloat(), top + (line - m.ascent - m.descent) / 2f + m.ascent)
                top += line
            }
            return lines.size * line
        }

        fun box(x: Int, y: Int, bw: Int, bh: Int, fill: Color?, edge: Color?, width: Float = 2f) {
            if (fill != null) { g.color = fill; g.fillRoundRect(x, y, bw, bh, 24, 24) }
            if (edge != null) { g.color = edge; g.stroke = BasicStroke(width); g.drawRoundRect(x, y, bw, bh, 24, 24) }
        }

        fun left(p: Place) = (w / 2f + p.dx - p.w / 2f).toInt()
        fun top(p: Place) = (h / 2f - p.up - p.h / 2f).toInt()

        fun button(p: Place, label: String, size: Int = Type.BUTTON, main: Boolean = false, color: Color = ink, spacing: Int = 1) {
            box(left(p), top(p), p.w, p.h, if (main) textRed else raised, if (main) null else ink)
            text(label, left(p) + 6, top(p), p.w - 12, p.h, size, title = true, color = if (main) canvas else color, spacing = spacing)
        }

        fun title(text: String, size: Int, spacing: Int) {
            text(text, 16, 20, w - 32, 56, size, title = true, spacing = spacing)
            g.color = red; g.fillRect((w - 336) / 2, 76, 336, 4)
        }

        fun cuts(cuts: List<Cut>, fw: Float, fh: Float, x: Int, y: Int, bw: Int, bh: Int) {
            val k = maxOf(bw / fw, bh / fh)
            val h2 = g.create() as Graphics2D
            h2.clipRect(x, y, bw, bh); h2.translate((x + (bw - fw * k) / 2).toDouble(), (y + (bh - fh * k) / 2).toDouble()); h2.scale(k.toDouble(), k.toDouble())
            for (c in cuts) {
                val path = Path2D.Float()
                path.moveTo(c.pts[0], c.pts[1])
                for (i in 2 until c.pts.size step 2) path.lineTo(c.pts[i], c.pts[i + 1])
                h2.color = Color(c.argb, true)
                if (c.line > 0f) { h2.stroke = BasicStroke(c.line, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); h2.draw(path) } else { path.closePath(); h2.fill(path) }
            }
            h2.dispose()
        }

        fun photo(id: Int, x: Int, y: Int, bw: Int, bh: Int) {
            val f = File(dir, "photo-$id.png")
            if (f.exists()) g.drawImage(ImageIO.read(f), x, y, bw, bh, null) else cuts(Art.picture(id), Art.W, Art.H, x, y, bw, bh)
        }

        /** The find's stamp, its middle at [cx], [cy]. */
        fun find(id: Int, cx: Int, cy: Int, bw: Int, bh: Int, turn: Float) {
            val old = g.transform; g.rotate(Math.toRadians(turn.toDouble()), cx.toDouble(), cy.toDouble())
            val x = cx - bw / 2; val y = cy - bh / 2
            g.color = Color(Paint.SNOW.argb.toInt(), true); g.fillRect(x, y, bw, bh); g.color = ink; g.stroke = BasicStroke(1f); g.drawRect(x, y, bw, bh)
            cuts(FindArt.picture(id), Art.W, Art.H, x + 4, y + 4, bw - 8, bh - 8)
            g.transform = old
        }

        fun save() = ImageIO.write(image, "png", File(dir, "card-$name.png"))
    }

    private val diaries = listOf(
        "Hob left before breakfast. He dropped a mitten. We follow.", "His campfire is cold. He never even finished his tea.",
        "His other mitten, with half a pancake in it. We hurried.", "His rope, cut. Something is wrong. Nobody said it out loud.",
        "His lantern, still lit. He is out there in the dark.", "Half of Hob's ski. We did not say much.",
        "Warm fire. He forgot the kettle again. We are bringing it.", "Found Hob. Very sorry about the ski. Seven cups of tea.")
    private val names = listOf("First Rope", "The Long Way Down", "A Helping Hand", "The Windy Ridge",
        "The Night Climb", "The Icefall", "The Heavy Load", "The Seventh Climber")

    /** [stand]: what stands in the photograph's place, for a card drawn without one. */
    private fun result(name: String, card: ResultCard, stand: List<Cut>? = null) = Sheet(name, PanelSize.RESULT_W, PanelSize.RESULT_H).run {
        val words = cardWords(card)
        val long = words.heading.length > 18
        title(words.heading, if (long) Type.HEADING_LONG else Type.HEADING, if (long) 2 else 3)
        // A lost run has no photograph: the wood-cut.
        if (stand != null) cuts(stand, Art.W, Art.H, Face.PHOTO_X, Face.PHOTO_Y, Face.PHOTO_W, Face.PHOTO_H)
        else if (card.lost == null) photo(card.level, Face.PHOTO_X, Face.PHOTO_Y, Face.PHOTO_W, Face.PHOTO_H)
        else cuts(if (card.lost == Lost.Dusk) Art.dusk(card.level) else Art.picture(card.level), Art.W, Art.H, Face.PHOTO_X, Face.PHOTO_Y, Face.PHOTO_W, Face.PHOTO_H)
        g.color = ink; g.stroke = BasicStroke(2f); g.drawRect(Face.PHOTO_X, Face.PHOTO_Y, Face.PHOTO_W, Face.PHOTO_H)
        if (stand == null && card.lost == null && card.level in 1..8 && File(dir, "photo-${card.level}.png").exists())
            find(card.level, Face.STAMP_X, Face.STAMP_Y, Face.STAMP_W, Face.STAMP_H, Face.STAMP_TURN)
        if (card.stamp > 0) find(card.stamp, Face.STAMP_X, Face.STAMP_Y, Face.STAMP_W, Face.STAMP_H, Face.STAMP_TURN)
        val signed = card.lost == null
        val free = card.free?.takeIf { card.level == 0 && card.lost == null }
        text(words.story, Face.WORDS_X, if (signed) Face.WORDS_Y else Face.LOST_Y, Face.WORDS_W, Face.WORDS_H, Type.DIARY, Type.DIARY_LINE, 2)
        if (signed) text("Ada", Face.WORDS_X, Face.SIGN_Y, Face.WORDS_W, Face.SIGN_H, Type.SIGN)
        val who = below(card.there)
        val hob = card.lost == null && card.level == LAST
        val under = who ?: words.figures
        if (!signed) { if (who != null) text(who, 24, Face.LOST_BELOW_Y, w - 48, Face.BELOW_H, Type.BELOW, bold = true) }
        else if (free != null) {
            text(heightLine(free), 24, if (under.isEmpty()) Face.ALONE_Y else Face.FIGURES_Y, w - 48, if (under.isEmpty()) Face.ALONE_H else Face.FIGURES_H, Type.FIGURES, bold = true)
            if (under.isNotEmpty()) text(under, 24, Face.BELOW_Y, w - 48, Face.BELOW_H, Type.FIGURES)
        } else if (who == null && !hob) text(words.figures, 24, Face.ALONE_Y, w - 48, Face.ALONE_H, Type.FIGURES_ALONE)
        else {
            text(words.figures, 24, Face.FIGURES_Y, w - 48, Face.FIGURES_H, Type.FIGURES)
            if (who != null) text(who, 24, Face.BELOW_Y, w - 48, Face.BELOW_H, Type.BELOW, bold = true)
            else {
                val label = "Hob is coming home."
                val tw = g.getFontMetrics(font(Type.BELOW, false, true)).stringWidth(label)
                val x = (w - 48 - 14 - tw) / 2
                val cx = x + 24; val cy = Face.BELOW_Y + Face.BELOW_H / 2 + 4; val r = 10
                g.color = Color(Paint.hob.argb.toInt(), true); g.fillOval(cx - r, cy - r, r * 2, r * 2)
                g.color = ink; g.stroke = BasicStroke(2f); g.drawOval(cx - r, cy - r, r * 2, r * 2)
                val cap = Path2D.Float().apply { moveTo(cx - r.toFloat(), cy - r * 0.45f); lineTo(cx + r * 0.15f, cy - r * 1.75f); lineTo(cx + r.toFloat(), cy - r * 0.45f); closePath() }
                g.color = Color(Paint.hob.argb.toInt(), true); g.fill(cap); g.color = ink; g.draw(cap)
                text(label, x + 62, Face.BELOW_Y, tw + 2, Face.BELOW_H, Type.BELOW, bold = true, left = true)
            }
        }
        if (card.lost == null) {
            button(Places.restart, "Climb again")
            button(Places.next, words.main, Type.NEXT, main = true)
        } else button(Places.tryAgain, words.main, Type.NEXT, main = true)
        button(Places.diary, "Ada's diary", Type.QUIT)
        save()
    }

    private fun won(level: Int, up: Int = 6, of: Int = 6) = ResultCard(
        level, List(of) { it < up }, 0.16f, 114f, if (level == 0) "A new mountain. Higher than the last one." else diaries[level - 1],
        line = SAID.getOrElse(level) { "" })

    private val SAID = listOf(
        "You wasted no rope on mountain 128.", "You caught Dot at dawn.", "Three good catches going down.",
        "Cora rode your hand at dusk.", "Nobody fell in two gusts on the ridge.", "Evan fell in the dark.",
        "Five ropes tied on the ice.", "You hauled the basket all the way.",
    )

    /** Every form of the tally's line with every ending (ui/Tally), in both places it can stand, not only the sampled ones. */
    @Test fun everyTallyLine_fits() {
        val forms = listOf("You caught Cora", "Seven good catches", "Evan fell", "Nobody fell in three gusts", "Cora rode your hand",
            "You wasted no rope", "Not a centimeter to spare", "Seven ropes tied", "Seven at the flag")
        val ends = listOf("at dawn", "going down", "at dusk", "on the ridge", "in the dark", "on the ice", "before nightfall", "in the storm", "on mountain 128")
        val lines = forms.flatMap { f -> ends.map { "$f $it." } } + "You hauled the basket all the way." + "You hauled the basket in a storm."
        Sheet("tally-lines", PanelSize.RESULT_W, PanelSize.RESULT_H).run {
            for (l in lines) {
                // Alone under the diary on expeditions 1..7; the smaller row on 8 and on Free Climb.
                if ("mountain" !in l && "in the storm" !in l) text(l, 24, Face.ALONE_Y, w - 48, Face.ALONE_H, Type.FIGURES_ALONE)
                text(l, 24, Face.FIGURES_Y, w - 48, Face.FIGURES_H, Type.FIGURES)
            }
        }
        assertTrue(cut.joinToString("\n"), cut.isEmpty())
    }

    @Test fun everyResultCard_fits() {
        for (id in 1..7) result("result-$id", won(id))
        result("result-8", won(8, 7, 7))
        // Without the photograph: the wood-cut that was there, and what Hob left.
        val found = (1..8).map { id ->
            val card = if (id == 8) won(8, 7, 7) else won(id)
            result("nophoto-$id", card, Art.picture(id)); result("find-$id", card, FindArt.picture(id))
            ImageIO.read(File(dir, "card-nophoto-$id.png")) to ImageIO.read(File(dir, "card-find-$id.png"))
        }
        val cw = PanelSize.RESULT_W; val ch = PanelSize.RESULT_H
        val sheet = BufferedImage(cw * 4 + 30, ch * 4 + 30, BufferedImage.TYPE_INT_RGB); val s = sheet.createGraphics()
        s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        found.forEachIndexed { i, (was, now) -> val x = i % 2 * (cw * 2 + 30); val y = i / 2 * (ch + 10)
            s.drawImage(was, x, y, cw, ch, null); s.drawImage(now, x + cw, y, cw, ch, null) }
        s.dispose(); ImageIO.write(sheet, "png", File(dir, "sheet-finds.png"))
        result("result-some", won(4, up = 4))
        result("result-few", won(3, up = 2))
        result("result-free", won(0).copy(free = FreeClimb(3, 61, 58, 2)))
        for ((id, name) in listOf(2 to "story", 1 to "strap", 0 to "page", 3 to "front", 4 to "knot")) for (way in 1..2) result("result-$name-$way", won(0).copy(free = FreeClimb(2, 47, 41, 1), line = "Nobody fell in two gusts on mountain 2.", story = storyLine(id, way), stamp = storyStamp(id, way), took = storyWay(id, way)))
        result("result-free-long", won(0).copy(free = FreeClimb(128, 100, 100, 5)))
        result("result-free-lower", won(0, up = 2).copy(free = FreeClimb(128, 100, 100, 5)))
        for (i in FREE_LINES.indices) result("free-line-$i", won(0).copy(free = FreeClimb(i + 1, 47, 68, i)))
        result("result-dusk", ResultCard(3, List(6) { it < 2 }, 0.02f, 300f, lost = Lost.Dusk))
        result("result-storm", ResultCard(8, List(7) { it < 3 }, 0.30f, 5999f, lost = Lost.Storm))
        result("result-storm-none", ResultCard(8, List(7) { false }, 1.20f, 5999f, lost = Lost.Storm))
        assertTrue(cut.joinToString("\n"), cut.isEmpty())
    }

    private val hobs = listOf("I hung it there. The thumb points up.", "I was practicing. It was not good.",
        "The pancake was for whoever came last.", "Half for Evan. He likes a second rope.", "I left it on for Dot.",
        "That one I did drop.", "I had a feeling there was something.", "Seven cups. I counted them twice.")

    /** The chosen diary text with Hob's line under Ada's, as Panels lays it. */
    private fun journalHob(id: Int) = Sheet("journal-hob-$id", PanelSize.JOURNAL_W, PanelSize.JOURNAL_H).run {
        title("ADA'S DIARY", Type.HEADING, 3)
        button(Places.climbers, "The climbers", Type.MOVE); button(Places.retell, Say.again(1), Type.MOVE)
        for (i in 1..8) {
            val p = Places.stamps[i - 1]; val x = left(p); val y = top(p)
            box(x, y, p.w, p.h, raised, ink, if (i == id) 5f else 2f)
            cuts(Art.picture(i), Art.W, Art.H, x + 7, y + 4, 138, 84)
            text(names[i - 1], x + 10, y + 90, p.w - 20, p.h - 90, Type.STAMP, 22, 2, title = true)
            find(i, x + 7 + 138 + 4 - Face.SMALL_W / 2, y + 4 + 84 + Face.SMALL_DOWN - Face.SMALL_H / 2, Face.SMALL_W, Face.SMALL_H, if (i % 2 == 0) -5f else 6f)
        }
        val used = text(diaries[id - 1], 32, 402, 440, 2 * Type.ADA_TIGHT, Type.CHOSEN, Type.ADA_TIGHT, 2, left = true)
        val f = font(Type.LABEL, false).deriveFont(Font.ITALIC)
        val words = hobs[id - 1]; val m = g.getFontMetrics(f)
        val lines = mutableListOf<String>()
        for (w in words.split(' ')) { val t = if (lines.isEmpty()) w else lines.last() + " " + w; if (lines.isNotEmpty() && m.stringWidth(t) <= 440) lines[lines.lastIndex] = t else lines.add(w) }
        if (lines.size > 2) cut.add("$name: \"$words\" needs ${lines.size} lines")
        g.font = f; g.color = ink
        lines.forEachIndexed { i, l -> g.drawString(l, 32f, 402f + 2 * Type.ADA_TIGHT + i * Type.HOB_LINE + m.ascent - 2) }
        g.color = Color(Paint.hob.argb.toInt(), true); g.fillRect(21, 450, 6, 44)
        button(Places.climbAgain, "Climb again", Type.MOVE)
        val free = Places.free
        box(left(free), top(free), free.w, free.h, raised, ink)
        photo(0, left(free) + 6, top(free) + 6, 100, 60)
        text("Free Climb", left(free) + 126, top(free), free.w - 132, free.h, Type.BUTTON, title = true, left = true)
        button(Places.close, "Close")
        check(used > 0)
        save()
    }

    private fun drawn(p: Person) = if (p.name == null) Portraits.unmet(p.id) else Portraits.of(p.id, p.belt, p.patches, p.hand, p.strap, p.roll, p.pencil, p.ring, p.front, p.lamp, p.knot, p.high)

    private fun spread(name: String, people: List<Person>) = Sheet(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H).run {
        title("ADA'S DIARY", Type.HEADING, 3)
        button(Places.mountains, "The mountains", Type.MOVE)
        for (p in people) {
            val at = Places.people[p.id]; val x = left(at); val y = top(at)
            box(x, y, at.w, at.h, raised, if (p.name == null) Color(0x8A96A3) else ink)
            cuts(drawn(p), Portraits.W, Portraits.H, x + 16, y + 4, 120, 144)
            if (p.name != null) text(p.name, x, y + 148, at.w, Type.line(Type.LABEL), Type.LABEL, title = true)
        }
        button(Places.close, "Close")
        save()
    }

    private fun page(name: String, p: Person) = Sheet(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H).run {
        title("ADA'S DIARY", Type.HEADING, 3)
        button(if (p.tale >= 0) Places.climbers else Places.climbersAlone, "The climbers", Type.MOVE)
        button(Places.mountains, "The mountains", Type.MOVE)
        val x = if (p.name == null) (w - PageFace.PORTRAIT_W) / 2 else PageFace.PORTRAIT_X
        g.color = raised; g.fillRect(x, PageFace.PORTRAIT_Y, PageFace.PORTRAIT_W, PageFace.PORTRAIT_H)
        cuts(drawn(p), Portraits.W, Portraits.H, x + 2, PageFace.PORTRAIT_Y + 2, PageFace.PORTRAIT_W - 4, PageFace.PORTRAIT_H - 4)
        g.color = ink; g.stroke = BasicStroke(2f); g.drawRect(x, PageFace.PORTRAIT_Y, PageFace.PORTRAIT_W, PageFace.PORTRAIT_H)
        if (p.name == null) text(NOT_MET, 24, PageFace.UNMET_Y, w - 48, PageFace.UNMET_H, Type.NOTE)
        if (p.name != null) {
            val wx = PageFace.WORDS_X; val ww = PageFace.WORDS_W
            text(p.name, wx, PageFace.NAME_Y, ww, PageFace.NAME_H, Type.HEADING, title = true, left = true)
            if (p.says.isNotEmpty()) text(p.says, wx, PageFace.SAYS_Y, ww, PageFace.SAYS_H, Type.NOTE, maxLines = 3, left = true)
            if (p.deal.isNotEmpty()) { g.color = red; g.fillRect(wx, PageFace.RULE_Y, 120, 3)
                text(p.deal, wx, PageFace.DEAL_Y, ww, PageFace.DEAL_H, Type.SIGN, maxLines = 3, left = true) }
            if (p.where.isNotEmpty()) text(p.where, wx, PageFace.WHERE_Y, ww, PageFace.WHERE_H, Type.LABEL, left = true)
        }
        if (p.tale >= 0) button(Places.retell, Say.again(p.tale), Type.MOVE)
        button(Places.close, "Close")
        save()
    }

    private fun person(id: Int, met: Boolean, belt: Boolean = false, patches: Int = 0, deal: Deal = Deal.Fell, times: Int = 0) =
        if (!met) Person(id, null, "", "", "", false, 0)
        else Person(id, NAMES[id], ADA_SAYS[id], dealLine(deal, id, times), names[(id + times) % names.size], belt, patches)

    @Test fun theSevenAndTheirPages_fit() {
        spread("people-none", List(7) { person(it, false) })
        spread("people-three", List(7) { person(it, it == 0 || it == 1 || it == 4) })
        spread("people-all-marks", List(7) { person(it, true, belt = it % 2 == 0 || it == 1, patches = listOf(2, 1, 1, 2, 0, 1, 2)[it]) })
        page("page-unmet", person(3, false))
        page("page-knitted", Person(4, NAMES[4], ADA_SAYS[4], dealLine(Deal.Fell, 4, 1), names[1], true, 1, com.jamesashley.expedition.figure.Hand.Knitted))
        page("page-left", Person(4, NAMES[4], storyLine(2, 2), dealLine(Deal.Fell, 4, 1), names[1], true, 1, com.jamesashley.expedition.figure.Hand.Left, tale = 2))
        page("page-strap", Person(1, NAMES[1], storyLine(1, 1), dealLine(Deal.Caught, 1, 1), names[1], true, 1, strap = true, tale = 1))
        page("page-pencil", Person(0, NAMES[0], storyLine(0, 1), dealLine(Deal.Flag, 0, 1), names[1], true, 2, pencil = true, tale = 0))
        page("page-ring", Person(0, NAMES[0], ADA_SAYS[0], dealLine(Deal.Flag, 0, 1), names[1], true, 0, ring = true, tale = 0))
        page("page-stain", Person(5, NAMES[5], storyLine(0, 2), dealLine(Deal.Fell, 5, 1), names[1], false, 1, ring = true, tale = 0))
        page("page-front", Person(3, NAMES[3], storyLine(3, 1), dealLine(Deal.Flag, 3, 1), names[1], true, 1, front = true, tale = 3))
        page("page-front-roll", Person(3, NAMES[3], storyLine(3, 1), dealLine(Deal.Flag, 3, 1), names[1], true, 2, roll = true, front = true, tale = 3))
        page("page-lamp", Person(3, NAMES[3], ADA_SAYS[3], dealLine(Deal.Flag, 3, 1), names[1], true, 1, roll = true, lamp = true, tale = 3))
        page("page-knot", Person(4, NAMES[4], storyLine(4, 1), dealLine(Deal.Fell, 4, 1), names[1], true, 1, com.jamesashley.expedition.figure.Hand.Left, knot = true, tale = 4))
        page("page-knot-bram", Person(1, NAMES[1], storyLine(1, 1), dealLine(Deal.Fell, 1, 1), names[1], true, 1, strap = true, knot = true, tale = 1))
        page("page-knot-dot", Person(3, NAMES[3], storyLine(3, 1), dealLine(Deal.Flag, 3, 1), names[1], true, 1, roll = true, lamp = true, knot = true, tale = 3))
        page("page-goggles", Person(4, NAMES[4], storyLine(4, 2), dealLine(Deal.Fell, 4, 1), names[1], true, 1, com.jamesashley.expedition.figure.Hand.Knitted, high = true, tale = 4))
        page("page-lamp-evan", Person(4, NAMES[4], storyLine(3, 2), dealLine(Deal.Fell, 4, 1), names[1], true, 1, com.jamesashley.expedition.figure.Hand.Left, tale = 3))
        page("page-roll", Person(3, NAMES[3], storyLine(1, 2), dealLine(Deal.Fell, 3, 1), names[1], true, 1, roll = true, tale = 1))
        page("page-new", Person(2, NAMES[2], ADA_SAYS[2], "", "", false, 0))
        for (id in 0..6) page("page-$id", person(id, true, belt = true, patches = 1 + id % 2))
        // Every line there is, on the page's own measures.
        for (deal in Deal.entries) for (times in 0..3) page("page-line-${deal.name.lowercase()}-$times", person(0, true, deal = deal, times = times).copy(where = names[1]))
        for (id in 1..8) journalHob(id)
        for (id in 0..6) Sheet("tag-$id", PanelSize.TAG_W, PanelSize.TAG_H).run {
            g.color = canvas; g.fillRect(0, 0, w, h)
            box(0, 0, w, h, canvas, ink)
            g.color = Color((if (id < 6) Paint.parkas[id] else Paint.hob).argb.toInt(), true); g.stroke = BasicStroke(6f); g.drawRoundRect(5, 5, w - 10, h - 10, 20, 20)
            text(NAMES[id], 8, 0, w - 16, h, Type.SAY, title = true)
            save()
        }
        assertTrue(cut.joinToString("\n"), cut.isEmpty())
    }

    private fun journal(name: String, done: Int, best: Int) = Sheet(name, PanelSize.JOURNAL_W, PanelSize.JOURNAL_H).run {
        title("ADA'S DIARY", Type.HEADING, 3)
        val chosen = if (done == 0) null else done
        val next = if (done < 8) done + 1 else null
        for (i in 1..8) {
            val p = Places.stamps[i - 1]; val x = left(p); val y = top(p); val climbed = i <= done
            box(x, y, p.w, p.h, raised, if (i == next) red else if (climbed) ink else Color(0x152F4A).brighter().brighter(),
                if (i == next) 6f else if (i == chosen) 5f else 2f)
            if (climbed && File(dir, "photo-$i.png").exists()) {
                g.color = Color.WHITE; g.fillRect(x + 10, y + 6, 132, 80); photo(i, x + 13, y + 9, 126, 74)
            } else cuts(if (climbed) Art.picture(i) else Art.unclimbed(i), Art.W, Art.H, x + 7, y + 4, 138, 84)
            text(names[i - 1], x + 10, y + 90, p.w - 20, p.h - 90, Type.STAMP, 22, 2, title = true)
            // On the corner of the picture, as Panels lays it: bottom end of the 138 x 84, 4 right and SMALL_DOWN down.
            if (climbed) find(i, x + 7 + 138 + 4 - Face.SMALL_W / 2, y + 4 + 84 + Face.SMALL_DOWN - Face.SMALL_H / 2, Face.SMALL_W, Face.SMALL_H, if (i % 2 == 0) -5f else 6f)
            if (i == next) {
                val px = x + p.w - 30; val py = y - 14
                val cloth = Path2D.Float().apply { moveTo(px + 9f, py + 4f); lineTo(px + 43f, py + 15f); lineTo(px + 9f, py + 27f); closePath() }
                g.color = red; g.fill(cloth); g.color = ink; g.stroke = BasicStroke(4f); g.drawLine(px + 8, py + 3, px + 8, py + 54)
            }
        }
        if (chosen == null) text("Nothing in the diary yet.", 24, 416, w - 48, 72, Type.LABEL)
        else {
            val n = Type.line(Type.CHOSEN)
            text(names[chosen - 1], 32, 408 + (90 - 3 * n) / 2, 440, n, Type.CHOSEN, title = true, left = true)
            text(diaries[chosen - 1], 32, 408 + (90 - 3 * n) / 2 + n, 440, 2 * n, Type.CHOSEN, maxLines = 2, left = true)
            button(Places.climbAgain, "Climb again", Type.MOVE)
        }
        val f = Places.free
        box(left(f), top(f), f.w, f.h, raised, ink)
        photo(0, left(f) + 6, top(f) + 6, 100, 60)
        if (best > 0) {
            text("Free Climb", left(f) + 126, top(f) + 5, f.w - 132, Type.line(Type.BUTTON), Type.BUTTON, title = true, left = true)
            text(freeRecord(100, best), left(f) + 126, top(f) + 5 + Type.line(Type.BUTTON), f.w - 132, Type.line(Type.LABEL), Type.LABEL, title = true, left = true)
        } else text("Free Climb", left(f) + 126, top(f), f.w - 132, f.h, Type.BUTTON, title = true, left = true)
        button(Places.climbersAlone, "The climbers", Type.MOVE)
        button(Places.close, "Close")
        save()
    }

    @Test fun journalAtEveryStage_fits() {
        journal("journal-none", 0, 0)
        journal("journal-three", 3, 0)
        for (i in 4..7) journal("journal-chosen-$i", i, 9)
        journal("journal-all", 8, 999)
        assertTrue(cut.joinToString("\n"), cut.isEmpty())
    }

    @Test fun titleAndSettings_fit() {
        for (more in listOf(false, true)) Sheet(if (more) "title-journal" else "title", PanelSize.TITLE_W, PanelSize.TITLE_H).run {
            title("SMALL EXPEDITION", Type.TITLE, 4)
            box(40, 94, 480, 140, Color.WHITE, ink)
            for ((words, top) in listOf("Went up early." to 108, "Back for breakfast." to 144, "Hob" to 188)) text(words, 68, top, 300, Type.line(Type.NOTE), Type.NOTE, left = true)
            cuts(FindArt.tea(), 100f, 60f, 384, 122, 120, 72)
            text("That was yesterday.", 16, 246, w - 32, 36, Type.SUB)
            button(if (more) Places.beginBesideJournal else Places.begin, "FIND HOB", main = true, spacing = 6)
            if (more) button(Places.journal, "Ada's diary", Type.MOVE)
            save()
        }
        Sheet("title-free", PanelSize.TITLE_W, PanelSize.TITLE_H).run { button(Places.beginBesideJournal, "FREE CLIMB", main = true, spacing = 4); save() }
        for ((id, words) in listOf(2, 4, 1, 3, 0, 5).map { it to Say.way(it) }) Sheet("way-$id", PanelSize.WAY_W, PanelSize.TAG_H).run {
            box(0, 0, w, h, canvas, ink); g.color = Color(Paint.parkas[id].argb.toInt(), true); g.stroke = BasicStroke(6f); g.drawRoundRect(5, 5, w - 10, h - 10, 20, 20)
            text(words, 8, 0, w - 16, h, Type.SAY, title = true); save()
        }
        for ((name, words) in listOf("two-left" to Say.TWO_LEFT, "two-ways" to Say.TWO_WAYS, "page" to Say.PAGE, "page-ways" to Say.PAGE_WAYS, "front" to Say.FRONT, "front-ways" to Say.FRONT_WAYS, "knot" to Say.KNOT, "knot-ways" to Say.KNOT_WAYS, "strap" to Say.STRAP, "strap-ways" to Say.STRAP_WAYS, "look" to Say.LOOK, "one" to Say.places(1), "start" to Say.places(3), "carry" to Say.CARRY, "palm" to Say.PALM)) {
            val start = name == "start"
            Sheet("say-$name", PanelSize.SAY_W, if (start) PanelSize.SAY_START_H else PanelSize.SAY_H).run {
                text(words, 16, 16, w - 32, 56, Type.SAY)
                if (start) button(Places.start, Say.START, main = true)
                save()
            }
        }
        Sheet("settings", PanelSize.SETTINGS_W, PanelSize.SETTINGS_H).run {
            title("SETTINGS", Type.HEADING, 3)
            for ((label, y) in listOf("Sound" to 100, "Music" to 188, "Hand" to 276)) text(label, 28, y, 80, 72, Type.LABEL, bold = true, left = true)
            for ((row, value) in listOf(Places.sound to 4, Places.music to 0)) row.forEachIndexed { i, p ->
                val x = left(p); val foot = top(p) + p.h - 12
                if (i == 0) text("Off", x, top(p), p.w, p.h - 12 - 0, Type.LABEL, bold = value == 0)
                else {
                    val tall = 16 + i * 9
                    if (i <= value) { g.color = red; g.fillRect(x + 6, foot - tall, p.w - 12, tall) }
                    g.color = ink; g.stroke = BasicStroke(2f); g.drawRect(x + 6, foot - tall, p.w - 12, tall)
                }
                if (i == value) { g.color = red; g.fillRect(x + 6, foot + 4, p.w - 12, 5) }
            }
            button(Places.handLeft, "Left")
            button(Places.handRight, "Right", main = true)
            button(Places.done, "Done")
            save()
        }
        Sheet("settings-move", PanelSize.SETTINGS_W, PanelSize.SETTINGS_H).run {
            title("SETTINGS", Type.HEADING, 3)
            button(Places.moveMountain, "Move the mountain")
            button(Places.doneBesideMove, "Done")
            save()
        }
        Sheet("settings-look", PanelSize.SETTINGS_W, PanelSize.SETTINGS_H).run {
            title("SETTINGS", Type.HEADING, 3)
            button(Places.moveBesideLook, "Move the mountain", Type.QUIT)
            button(Places.lookBesideMove, "Look around again", Type.QUIT)
            button(Places.doneCorner, "Done", Type.QUIT)
            save()
        }
        assertTrue(cut.joinToString("\n"), cut.isEmpty())
    }
}
