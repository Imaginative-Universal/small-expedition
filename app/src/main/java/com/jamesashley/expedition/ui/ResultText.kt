package com.jamesashley.expedition.ui

import com.jamesashley.expedition.sim.Result
import java.util.Locale

/** The result panel's words: the heading and the line under it. No Compose, so it is unit-tested. */
data class ResultText(val heading: String, val detail: String)

private val NUMBERS = arrayOf("NO ONE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX")
private const val SUMMIT = 3

/** GDD rule 15: highest flag, how many reached it, rope left and run time. "DUSK · " leads when daylight ended it. */
fun resultText(r: Result): ResultText {
    val n = r.count.coerceIn(0, NUMBERS.lastIndex)
    val words = when {
        r.flag <= 0 -> "NO FLAG REACHED"
        r.flag >= SUMMIT && n == r.there.size -> "ALL ${NUMBERS[n]} ON THE SUMMIT"
        r.flag >= SUMMIT && n > 0 -> "${NUMBERS[n]} ON THE SUMMIT"
        n == r.there.size -> "ALL ${NUMBERS[n]} REACHED FLAG ${r.flag}"
        else -> "${NUMBERS[n]} REACHED FLAG ${r.flag}"
    }
    val s = r.seconds.toInt().coerceAtLeast(0)
    return ResultText(
        heading = if (r.dusk) "DUSK · $words" else words,
        detail = String.format(Locale.US, "Rope left %.2f m · %d:%02d", r.ropeLeft.coerceAtLeast(0f), s / 60, s % 60),
    )
}
