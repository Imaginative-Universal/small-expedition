# Code review: faults a player would meet

2026-12-24, lead-programmer. By reading `app/src/main` and `kit/src/main`, plus logs already kept in `shots/`. No build, test, emulator or headset run was made for this review. Others were editing while I read: line numbers are from the working tree as I finished, and each finding quotes its line.

Sureness: **proved** (follows from the code read), **likely**, **guess**. Timings are from the emulator; none are from the headset.

| # | Fault | Level | Sureness |
|---|---|---|---|
| 1 | A mountain that fails to build freezes the whole game, Menu and Quit included | Blocking | effect proved, trigger never seen |
| 2 | A second press on "Next expedition" skips an expedition | Blocking | proved |
| 3 | The bar's Restart starts a different expedition | Blocking | proved, partly in a log |
| 4 | "Next" pressed early leaves an empty room until the mountain is ready | High | proved, length on the headset unknown |
| 5 | A far pinch does nothing while the other hand rests near the mountain | High | proved |
| 6 | Closed by the system and opened again: no title, no diary, no Free Climb choice | Medium | likely |
| 7 | With the system's pinch, a second hand ends the first hand's pull | Medium | code proved, two pointers a guess |
| 8 | The next Free Climb mountain is thought up on the main thread during the cheer | Low | proved, cost unknown |
| 9 | Music does not come back after its audio track fails | Low | code proved, trigger a guess |
| 10 | Garbage every frame in the host loop | Low | proved, harm not shown |

## Blocking

### 1. A mountain that fails to build freezes the whole game

- **Player:** puts the tent down, or wins and the next mountain is being made. Something in that build throws.
- **Then:** everything stands still for good. The bar's Menu hides the bar and opens nothing, because the dead loop is what places the menu. Restart and Quit are gone; only the system can close the app.
- **Why:** the frame loop and every build share one scope with an ordinary Job. A failed `async` cancels its parent, and with it the loop.
  - `kit/.../Host.kt:259` `val scope = rememberCoroutineScope()`, `:402` `ctx.scope = scope`, `:405` `scope.launch {` (the loop)
  - `play/Mountain.kt:75` `return the.ctx.scope.async { m.build(id, quick); m }.also { making = it }`
  - `play/Trip.kt:101` `return scope.async(Dispatchers.Default) { Massif(levelOf(e, s)) }.also { rocks[which] = it }`
  - `play/Place.kt:40` `ctx.scope.launch(Dispatchers.Default) { rock.await().mesh(Base.Wall) }` (new today). An error in a `launch` such as this one, or the photograph's at `play/Climb.kt:68`, can also end the app.
- **Two dead ends behind it,** which remain even if the loop survives:
  - `Place.kt:46` `else Log.w(Kit.TAG, "place: no mountain", it)`: the tent waits for ever, since `went` stays true.
  - `kit/.../Chapters.kt:120` `runCatching { next.build() }.onFailure {` then `:123` `building = false; live = true`: a Climb without its `view` runs, throws every frame and shows an empty room.
- **Sure:** the chain is proved by reading. The trigger is not: a search of the 87 logs in `shots/` finds no failed build or frame. What can throw: `check(...) { "vertex write refused" }` (`BakeMesh.kt:135`, `Dyn.kt:57`), `checkNotNull` (`PeakView.kt:193`, `Baked.kt:28`), `require` in `Tabletop.kt:17`, lack of memory. Free Climb makes endless shapes nobody has tried, with rock code still being changed.
- **Smallest fix:** give `ctx.scope` its own `SupervisorJob` (child of the present Job) and a `CoroutineExceptionHandler` that logs. In Place, on failure set `went = false` and lift the tent again. In Chapters, on failure do not set `live`; go back to a chapter that works. Test it with a flag file that makes one build throw.

### 2. A second press on "Next expedition" skips an expedition

- **Player:** wins expedition 1 and presses the red button twice, as people do when nothing happens at once.
- **Then:** expedition 3 opens. Expedition 2, with its lesson, was passed over. The mountain made ready is thrown away, so the wait is longer too. In Free Climb a mountain is skipped. "Next" and then "Move the mountain" does the same.
- **Why:** `TheGame.kt:53` `next = { trip.onward(); go(CLIMB) }, move = { if (result.value?.lost == null) trip.onward(); go(PLACE) }`. The card stays pressable for the whole fade (`Chapters.kt`, `FADE = 0.45f`) and is hidden only in `Climb.dispose`. Neither the button (`ui/Panels.kt:262`) nor `go` has a guard.
- **Sure:** proved by reading. How often people press twice within 0.45 s is not known.
- **Smallest fix:** take the first press only: a flag set by `next`, `move` and `again`, cleared in `showResult`.

### 3. The bar's Restart starts a different expedition

- **Player:** (a) climbs expedition 2 again from the diary, (b) plays Free Climb, or (c) has just won. Presses Restart on the bar and confirms "The party goes back to the camp."
- **Then:** (a) the first expedition not yet done begins instead. (b) With expeditions still open, Free Climb is gone, and it can be chosen only on the title, which Restart does not show; with all eight done, it is a new row from its first mountain. (c) The next expedition begins.
- **Why:** `Host.kt:389` `else { Save.reset(); Kit.generation++ }` makes a new `TheGame` and `Trip`, and `Trip.kt:43` is `init { choose(next()) }`. Nothing carries the current expedition over.
- **Sure:** proved. The Free Climb case is in `shots/j8/full.log`: `free climb: row 1`, then `menu: restart` at 14:10:59, then `free climb: row 2`.
- **Smallest fix:** keep id, seed and stage beside `TheGame.begun` and start the new `Trip` from them; without them, `next()` as now.

## Not blocking

### 4. "Next" pressed early leaves an empty room

- **Player:** wins and presses "Next expedition" straight away.
- **Then:** old mountain and card fade out, and nothing at all is shown until the new mountain is built.
- **Why:** the next one is begun only 2.5 s after the result (`Climb.kt:71` `if (was < NEXT_AFTER && since >= NEXT_AFTER && !it.dusk) the.mountains.prepare(`), and `go(CLIMB)` clears the scene before `Climb.build` waits for it. Place does it right: it waits for the mountain first.
- **Sure:** proved. In `shots/j8/full.log` the press is at 14:09:10.7 and the mountain comes at 14:09:31, on a slow emulator run and even with 15 s between win and press. Unknown on the headset: measure it.
- **Smallest fix:** as in Place: on "Next" call `prepare(...)` and `go(CLIMB)` when it completes, with the old mountain and a waiting card still there. The guard of finding 2 belongs in the same place.

### 5. A far pinch does nothing while the other hand rests near the mountain

- **Player:** sits at the table with the left hand lying open beside the mountain, looks at a ledge and pinches with the right hand in the lap.
- **Then:** nothing: no rope, no click, no hint, until that hand opens; and the next pinch goes the same way.
- **Why:** `play/Grabber.kt:88` `else if (!near && resting(to, k, at)) { spent[k] = true;`. `resting` (`:183`) asks only whether the other hand is 15 cm nearer to an anchor (`return its + NEARER < mine`), not whether it is doing anything. The system's own pinch does not help: `system()` returns while any hand is closed.
- **Sure:** proved by reading. The rule is there on purpose, against a loose fist in the lap.
- **Smallest fix:** treat the pinch as resting only if the other hand holds something (`down[1 - k]`) or is within `REACH` of an anchor. Re-run the first-rope test, which covers the fist in the lap.

### 6. After the system closed the game, the title does not come back

- **Player:** closes the app from the system's list instead of with Quit, and opens it again soon.
- **Then:** if Android has kept the process, the game opens at the tent. The diary and the choice of Free Climb are only on the title, so they cannot be reached.
- **Why:** `TheGame.kt:127` `var begun = false` lives as long as the process, and `:96` is `override fun first() = if (begun) PLACE else 0`.
- **Sure:** likely; not seen. The game's own Quit is fine: the log shows the process killed 1.6 s later.
- **Smallest fix:** clear `begun` when the activity is finishing, and leave it set only for the bar's Restart.

### 7. With the system's pinch, a second hand ends the first hand's pull

- **Player:** plays by look and pinch, holds a rope with one hand, and pinches and opens the other.
- **Then:** the first rope is let go where it is: tied in the wrong place or sprung back.
- **Why:** `Host.kt:349` `if (e.isDownEvent()) { if (!menuOpen) c.targets.keyOf(e.targetedEntity)?.let { k -> id = e.pointerId.value;` takes over the id although `SystemPinch.press` ignores the second pinch. Its up then matches `:350` and lifts the first.
- **Sure:** the code is proved; that the runtime reports two pointers at once is a guess.
- **Smallest fix:** set `id` only when no pinch is down.

### 8. The next Free Climb mountain is thought up on the main thread

- **Player:** wins expedition 8 or a Free Climb mountain and watches the cheer.
- **Then:** a possible hitch 2.5 s later.
- **Why:** `Climb.kt:71` ends in `the.trip.levelOf(the.trip.after)`, on the main thread. `Trip.kt:49` says each "takes tens of milliseconds", and up to 60 tries are made.
- **Sure:** proved that it runs there; the cost on the headset is not measured.
- **Smallest fix:** `ctx.scope.launch { the.trip.think(the.trip.after); ... prepare(...) }`.

### 9. Music does not come back after its audio track fails

- **Player:** the sound output dies in play.
- **Then:** effects may return, the music does not, until Restart on the bar.
- **Why:** `audio/MusicOut.kt:90` `if (n < 0) { ...; break }` leaves `play` for the silent loop, and `:33` `if (running) return` stops a new start.
- **Sure:** proved in the code; Android usually restores a track by itself, so the trigger is a guess.
- **Smallest fix:** in `loop`, make a new track after a pause and call `play` again.

### 10. Garbage every frame in the host loop

- **Player:** at most a rare short hitch.
- **Why:** `Host.kt:490` `for (what in listOf("", "settings", "restart", "quit")) ctx.show(if (what == "") MENU else "$MENU.$what",` builds a list and three strings a frame. `:455` `if (!floorFound) runCatching { walls.floor(root) }` goes through all planes every frame for as long as no floor is found. `Hands.read` makes several lists a frame.
- **Sure:** proved; no harm shown.
- **Smallest fix:** constant names, and ask for the floor once a second.

## Mended by others while I read

Both are in the working tree, not yet committed, and I have not seen them run.

- **Restart after a Free Climb win built the next mountain instead of the same one.** `shots/j8/full.log` shows it: 8123 facets under Dusk, then "again", then 8186 facets under Dawn. Now `Trip.begin()` is called in `Climb.build`; by reading, that closes it.
- **The rock for a wall was cut on the main thread.** Now `Mountain.kt:35` `withContext(Dispatchers.Default) { rock.mesh(stand.on) }` comes first.

## Looked for and not found

- **Leaving during a build:** Restart or Quit while a mountain is made cancels it, and its meshes are closed.
- **Growth with the climbs:** mountains kept are bounded to about three, rocks to two, thought-up levels to four; figures and title close their mesh and material.
- **Pausing:** the host calls no hand, autoplay or update while held; pulls are dropped without effect; music and effects stop by themselves.
- **Input:** two hands on one rope, a hand lost in a pull (0.5 s grace) and the left-handed layout read correctly.
- **Saved data:** photographs are written beside and renamed; a damaged one is skipped. No key of the `trip` settings has changed its type in the git history.
- **SDK and permissions:** no Material import and no `internal` PICO package found by search; three permissions, all used. I did not check every SDK call against PICO's documentation.

## Not settled

- **Carrying the tent:** the place is worked out on the main thread up to 25 times a second (`CampPlacer.kt:89`). Its cost on the headset is not measured.
- **Late photograph:** it could show on the next card if it took longer than the fade after an early "Next". It took 79 to 638 ms on the emulator, so I expect not on the headset.
- **Chapter roots:** they are taken off the scene, not destroyed. Whether the SDK then frees them I could not tell; the brief's test of twenty Restarts would show it.
