package com.jamesashley.expedition.kit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Shared state for the kit: the log tag (each app sets its own), a frame tick panels read to redraw, settings. */
object Kit {
    var TAG = "SmallExpedition"
    /** Bumped by the frame loop each frame; a composable that reads it redraws with the scene. */
    private val tickState = mutableLongStateOf(0L)
    var tick: Long
        get() = tickState.longValue
        set(v) { tickState.longValue = v }
    /** Bumped by Restart: the whole Stage content is rebuilt. */
    var generation by mutableIntStateOf(0)
    var chinese by mutableStateOf(false)
    /** The player's main hand is the left: the menu's bar stands on the right, out of its way, and the game mirrors its own panels. */
    var leftHanded by mutableStateOf(false)
    /** True while the host's menu is open or the player is [away] (the scene is paused): live sound ([audio.Voices]) fades out. */
    @Volatile var paused = false
    /** True while the app is not in front: the player went home, took the headset off, or the system asks something. */
    @Volatile var away = false
    /** What the host shows over the scene: "" nothing, "menu", "settings", "restart" or "quit" (the last two ask). */
    @Volatile var menu = ""
}
