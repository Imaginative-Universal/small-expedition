package com.jamesashley.expedition.ui

/**
 * A button's place on a card: [dx] dp right of and [up] dp above the card's middle to the button's middle, [w] x [h] dp.
 * In metres at panel scale s: `Boards.on(ctx, centre, place.dx * s * ctx.mPerDp, place.up * s * ctx.mPerDp)`.
 */
data class Place(val name: String, val dx: Float, val up: Float, val w: Int, val h: Int)

/** Card sizes in dp (art bible, section 6). */
object PanelSize {
    const val TITLE_W = 560; const val TITLE_H = 240
    const val JOURNAL_W = 720; const val JOURNAL_H = 592
    const val RESULT_W = 620; const val RESULT_H = 472
    /**
     * The result card's size in the room, against a panel at 1: 297 x 227 mm at 0.8 mm a dp. Its smallest text (22 sp) is
     * then 10.6 mm, a degree at the farthest place a card stands (0.58 m), and Climb again and the main button are 13.7 cm apart.
     */
    const val RESULT_SCALE = 0.6f
    const val SETTINGS_W = 560; const val SETTINGS_H = 480
    const val HINT_W = 200; const val HINT_H = 150
}

/**
 * Type sizes in sp. Every text is given [line] as its line height and a band at least that high: a band lower than its line
 * cuts the tails off p and g. Nothing is below 22 sp but the stamps' names and the diary line in the journal.
 */
internal object Type {
    const val TITLE = 44; const val HEADING = 34; const val HEADING_LONG = 30; const val SUB = 22
    const val DIARY = 26; const val SIGN = 22; const val FIGURES_ALONE = 28; const val FIGURES = 24; const val BELOW = 24
    const val NEXT = 30; const val BUTTON = 26; const val MOVE = 24; const val QUIT = 22
    const val STAMP = 18; const val CHOSEN = 20; const val LABEL = 22
    fun line(size: Int) = size * 5 / 4 + 1
    const val DIARY_LINE = 32
    /** When the figures are all there is under the photograph, the diary has more room. */
    const val DIARY_BIG = 28; const val DIARY_BIG_LINE = 35
}

/** Where the result card's things stand, dp from its top left. The buttons start at 376. */
internal object Face {
    const val PHOTO_X = 32; const val PHOTO_Y = 88; const val PHOTO_W = 300; const val PHOTO_H = 180
    const val WORDS_X = 348; const val WORDS_Y = 82; const val WORDS_W = 244; const val WORDS_H = 192; const val WORDS_BIG_H = 216
    /** The figures alone, when there is nothing more to say; else the figures and, under them, who is where. */
    const val ALONE_Y = 300; const val ALONE_H = 68
    const val FIGURES_Y = 286; const val FIGURES_H = 34; const val BELOW_Y = 320; const val BELOW_H = 52
    /**
     * The find's stamp over the photograph's lower right corner, about a third of its height: its middle, its size with the white
     * rim, and its turn. Its top is below the climbers' faces, which a photograph has in the upper three quarters, and it hangs a
     * little under the photograph, clear of the words beside it and the figures under it.
     */
    const val STAMP_X = 295; const val STAMP_Y = 254; const val STAMP_W = 98; const val STAMP_H = 62; const val STAMP_TURN = 6f
    /** In the diary, on a photograph of 138 x 84. */
    const val SMALL_W = 52; const val SMALL_H = 32
}

/** Every button of every card. The cards are laid out from these, so autoplay and layout cannot drift apart. No Compose here. */
object Places {
    /** From a top-left corner on a [cw] x [ch] card. */
    private fun at(cw: Int, ch: Int, name: String, left: Int, top: Int, w: Int, h: Int) =
        Place(name, left + w / 2f - cw / 2f, ch / 2f - top - h / 2f, w, h)

    private fun title(name: String, left: Int, w: Int) = at(PanelSize.TITLE_W, PanelSize.TITLE_H, name, left, 144, w, 72)
    /** Before any expedition is done: Begin alone. */
    val begin = title("begin", 100, 360)
    /** With the Journal beside it. */
    val beginBesideJournal = title("begin", 32, 280)
    val journal = title("journal", 328, 200)

    private fun book(name: String, left: Int, top: Int, w: Int, h: Int) = at(PanelSize.JOURNAL_W, PanelSize.JOURNAL_H, name, left, top, w, h)
    /** Expeditions 1..8, four to a row. */
    val stamps = List(8) { book("journal/${it + 1}", 32 + it % 4 * 168, 92 + it / 4 * 164, 152, 148) }
    val free = book("journal/0", 32, 500, 440, 72)
    val close = book("journal/close", 488, 500, 200, 72)
    /** Beside the chosen diary line: climb that one once more. */
    val climbAgain = book("journal/again", 488, 416, 200, 72)

    private fun end(name: String, left: Int, top: Int, w: Int) = at(PanelSize.RESULT_W, PanelSize.RESULT_H, name, left, top, w, 72)
    /** Next expedition, on a won card, and Climb again at its left: one row, so that no two targets are above one another. */
    val next = end("result/next", 228, 376, 360)
    /** Try again, on a lost card. */
    val tryAgain = end("again", 32, 376, 556)
    val restart = end("again", 32, 376, 180)

    private fun set(name: String, left: Int, top: Int, w: Int) = at(PanelSize.SETTINGS_W, PanelSize.SETTINGS_H, name, left, top, w, 72)
    val sound = List(6) { set("settings/sound/$it", 108 + it * 72, 100, 72) }
    val music = List(6) { set("settings/music/$it", 108 + it * 72, 188, 72) }
    val handLeft = set("settings/hand/left", 124, 276, 192)
    val handRight = set("settings/hand/right", 332, 276, 192)
    val done = set("settings/done", 100, 376, 360)
    /** When there is a mountain to move. */
    val moveMountain = set("settings/move", 32, 376, 300)
    val doneBesideMove = set("settings/done", 348, 376, 180)
}
