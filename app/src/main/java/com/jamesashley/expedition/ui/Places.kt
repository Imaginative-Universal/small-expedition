package com.jamesashley.expedition.ui

/**
 * A button's place on a card: [dx] dp right of and [up] dp above the card's middle to the button's middle, [w] x [h] dp.
 * In metres at panel scale s: `Boards.on(ctx, centre, place.dx * s * ctx.mPerDp, place.up * s * ctx.mPerDp)`.
 */
data class Place(val name: String, val dx: Float, val up: Float, val w: Int, val h: Int)

/** Card sizes in dp (art bible, section 6). */
object PanelSize {
    const val TITLE_W = 560; const val TITLE_H = 390
    const val JOURNAL_W = 720; const val JOURNAL_H = 676
    /**
     * The name beside a figure, 66 x 29 mm at [TAG_SCALE] and 0.8 mm a dp: the name (32 sp) is then 14 mm, a degree at 0.8 m
     * and more nearer, beside a figure 35 mm tall.
     */
    const val TAG_W = 120; const val TAG_H = 52; const val TAG_SCALE = 0.55f
    /** The name over one of two ledges, [TAG_H] high. */ const val WAY_W = 200
    const val RESULT_W = 620; const val RESULT_H = 540
    /**
     * The result card's size in the room, against a panel at 1: 273 x 238 mm at 0.8 mm a dp. The diary (30 sp) is then 13 mm
     * and its figures (24 sp) 10.6 mm, a degree at the farthest place a card stands (0.58 m); Climb again and the main button
     * are 12.5 cm apart.
     */
    const val RESULT_SCALE = 0.55f
    const val SETTINGS_W = 560; const val SETTINGS_H = 480
    const val HINT_W = 200; const val HINT_H = 150
    /** A line that stands by itself, and the same with Start under it. */
    const val SAY_W = 520; const val SAY_H = 88; const val SAY_START_H = 184
}

/**
 * Type sizes in sp. Every text is given [line] as its line height and a band at least that high: a band lower than its line
 * cuts the tails off p and g. Nothing is below 22 sp but the stamps' names and the diary line in the journal.
 */
internal object Type {
    const val TITLE = 44; const val NOTE = 28; const val SAY = 32; const val HEADING = 34; const val HEADING_LONG = 30; const val SUB = 22
    const val DIARY = 30; const val SIGN = 26; const val FIGURES_ALONE = 26; const val FIGURES = 24; const val BELOW = 24
    const val NEXT = 30; const val BUTTON = 26; const val MOVE = 24; const val QUIT = 22
    const val STAMP = 18; const val CHOSEN = 20; const val LABEL = 22
    fun line(size: Int) = size * 5 / 4 + 1
    const val DIARY_LINE = 38
    /** In the diary, Ada's line at [CHOSEN] and Hob's at [LABEL] under it, set closer so that four lines fit above Free Climb. */
    const val ADA_TIGHT = 24; const val HOB_LINE = 24
}

/** Where the things on one climber's page stand, dp from the diary's top left. */
internal object PageFace {
    const val PORTRAIT_X = 32; const val PORTRAIT_Y = 108; const val PORTRAIT_W = 240; const val PORTRAIT_H = 288
    const val WORDS_X = 296; const val WORDS_W = 392
    const val NAME_Y = 108; const val NAME_H = 44
    const val SAYS_Y = 160; const val SAYS_H = 112
    const val RULE_Y = 284
    const val DEAL_Y = 296; const val DEAL_H = 102
    const val WHERE_Y = 404; const val WHERE_H = 30
    /** Under the outline of one not met yet. */
    const val UNMET_Y = 408; const val UNMET_H = 40
}

/** Where the result card's things stand, dp from its top left. The buttons start at 444. */
internal object Face {
    const val PHOTO_X = 180; const val PHOTO_Y = 88; const val PHOTO_W = 260; const val PHOTO_H = 156
    /** Ada's diary line, the card's width, two lines of it; and her name under it. */
    const val WORDS_X = 24; const val WORDS_Y = 256; const val WORDS_W = 572; const val WORDS_H = 76
    const val SIGN_Y = 332; const val SIGN_H = 34
    /** The figures alone, when there is nothing more to say; else the figures and, under them, who is where. */
    const val ALONE_Y = 376; const val ALONE_H = 54
    const val FIGURES_Y = 366; const val FIGURES_H = 32; const val BELOW_Y = 398; const val BELOW_H = 32
    /** A lost card has less to say: its line and who is where stand together in the middle of the room there is. */
    const val LOST_Y = 272; const val LOST_BELOW_Y = 356
    /**
     * The find's stamp over the photograph's lower right corner, about a third of its height: its middle, its size with the white
     * rim, and its turn. It hangs out to the side of the photograph, where the card is empty, and ends above the words under it.
     */
    const val STAMP_X = 482; const val STAMP_Y = 208; const val STAMP_W = 98; const val STAMP_H = 62; const val STAMP_TURN = 6f
    /** In the diary, on a photograph of 138 x 84. */
    const val SMALL_W = 52; const val SMALL_H = 32
    /** How far it hangs below the photograph: no farther, or it covers a name of two lines. */
    const val SMALL_DOWN = 1
}

/** Every button of every card. The cards are laid out from these, so autoplay and layout cannot drift apart. No Compose here. */
object Places {
    /** From a top-left corner on a [cw] x [ch] card. */
    private fun at(cw: Int, ch: Int, name: String, left: Int, top: Int, w: Int, h: Int) =
        Place(name, left + w / 2f - cw / 2f, ch / 2f - top - h / 2f, w, h)

    private fun title(name: String, left: Int, w: Int) = at(PanelSize.TITLE_W, PanelSize.TITLE_H, name, left, 296, w, 72)
    /** Before any expedition is done: Begin alone. */
    val begin = title("begin", 100, 360)
    /** With the Journal beside it. */
    val beginBesideJournal = title("begin", 32, 280)
    val journal = title("journal", 328, 200)

    /** Under "3 places to climb.": enough, begin. */
    val start = at(PanelSize.SAY_W, PanelSize.SAY_START_H, "say/start", 160, 94, 200, 72)

    private fun book(name: String, left: Int, top: Int, w: Int, h: Int) = at(PanelSize.JOURNAL_W, PanelSize.JOURNAL_H, name, left, top, w, h)
    /** Expeditions 1..8, four to a row. */
    val stamps = List(8) { book("journal/${it + 1}", 32 + it % 4 * 168, 96 + it / 4 * 156, 152, 140) }
    val free = book("journal/0", 32, 584, 440, 72)
    val close = book("journal/close", 488, 584, 200, 72)
    /** To the seven, from the first page and from a climber's own; beside it [retell], once a small story has been told, else the whole row. */
    val climbers = book("journal/climbers", 32, 500, 320, 72)
    val climbersAlone = book("journal/climbers", 32, 500, 656, 72)
    val retell = book("journal/retell", 368, 500, 320, 72)
    /** On the seven's pages, where Free Climb is on the first: back to the mountains. */
    val mountains = book("journal/mountains", 32, 584, 440, 72)
    /** The seven, four and then three. */
    val people = List(7) { book("journal/person/$it", if (it < 4) 32 + it * 168 else 116 + (it - 4) * 168, if (it < 4) 96 else 286, 152, 180) }
    /** Beside the chosen diary line: climb that one once more. */
    val climbAgain = book("journal/again", 488, 416, 200, 72)

    private fun end(name: String, left: Int, top: Int, w: Int) = at(PanelSize.RESULT_W, PanelSize.RESULT_H, name, left, top, w, 72)
    /** Next expedition, on a won card, and Climb again at its left: one row, so that no two targets are above one another. */
    val next = end("result/next", 228, 444, 360)
    /** Try again, on a lost card. */
    val tryAgain = end("again", 32, 444, 556)
    val restart = end("again", 32, 444, 180)
    /** Ada's diary, beside the photograph: far from the two under it. */
    val diary = at(PanelSize.RESULT_W, PanelSize.RESULT_H, "result/diary", 28, 130, 140, 72)

    private fun set(name: String, left: Int, top: Int, w: Int) = at(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H, name, left, top, w, 72)
    val sound = List(6) { set("settings/sound/$it", 108 + it * 72, 100, 72) }
    val music = List(6) { set("settings/music/$it", 108 + it * 72, 188, 72) }
    val handLeft = set("settings/hand/left", 124, 276, 192)
    val handRight = set("settings/hand/right", 332, 276, 192)
    val done = set("settings/done", 100, 376, 360)
    /** When there is a mountain to move. */
    val moveMountain = set("settings/move", 32, 376, 300)
    val doneBesideMove = set("settings/done", 348, 376, 180)
    /** With "Look around again" on the card: it takes the bottom row, and Done goes to the top corner. */
    val lookAlone = set("settings/look", 100, 376, 360)
    val moveBesideLook = set("settings/move", 32, 376, 240)
    val lookBesideMove = set("settings/look", 288, 376, 240)
    val doneCorner = at(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H, "settings/done", 456, 14, 76, 72)
}
