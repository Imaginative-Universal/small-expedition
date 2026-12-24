# QA lead review: rope-and-party, stories 001-009

2026-12-24. 27 criteria: **22 COVERED, 5 PARTLY, 0 UNTESTED**. Parts marked DEFERRED are pending owner headset review.
Unit tests: 117 run, 0 failed, 0 skipped (XML of 05:46, newer than every source file at 01573b5). I read the assertions.
Runs: **full** = r4-full, **wide** = r4-wide (camera stepped back), **wind** = r5-wind (starts at `Third`).
Pictures are named story/number. "Recording" = frames I cut from `shots/<run>/raw.mp4`; they are not kept as evidence.

## Not fully proven

| Criterion | Verdict | What is there | What is missing | What would settle it |
|---|---|---|---|---|
| AC-1 first rope | PARTLY | full + wide, steps 1 and 2: 0.750 to 0.311, planted by climber 0 after 8.6 s | "No words are on screen" fails as written: 001/01, 001/02 and 002/01 show the menu bar's "Restart" and "Menu"; the player's-eye 002/02 shows its edge. No step checks it | The GDD's author exempts the menu bar in the text, or the bar is hidden in `First`; then a new picture |
| AC-2 too steep | PARTLY | Red in 004/01; tug in 004/02 and step 3; `SteepTest.directRope_isTuggedOnce_andNobodyCrossesIt` covers the return and 40 s without a crossing | The climber's own return to flag 1 on the emulator. Step 3 passes at the tug. The "0.01 m from flag 1" of step 4 is read after the rope was pulled away, which sends him home (`scurry`). In the recording he had turned back but was still on the rope when the hand took it | Autoplay waits after step 3 until climber 0 stands at flag 1 with the rope still tied, and logs it |
| AC-S3a real surfaces | PARTLY | Every flag logs its count, and all three runs play to the end | Every count is "0 of 2", so only zero was shown. No anchor has yet sat on a scanned surface in a running app. Other counts: `WholeRunTest.randomRooms` only (200 made-up rooms) | An emulator run started where a surface is in reach, with a count above 0; else the headset |
| AC-S8a a sound for everything | PARTLY | "26 ready, 0 failed" in all runs; 25 of 26 named across the three | `gentle` (the dusk result) never played: no run ended at dusk. One full run names 20; `dry` comes from wide, and `tumble`, `knock`, `recoil`, `bell` only from wind, which is not a full run | A run that ends at dusk, logging `sound: gentle`; and accept in the text that several runs together count |
| AC-S8b wind bed | PARTLY | Warning 2.5 s before the blow, side and pan logged; wind step 26: menu opened 1.77 s into a warning, "all sounds paused" | "Rises" is not measured: the line "wind: rises from the left" is printed by the `GustWarn` event, not from a volume. The swell is seen only in the code (`Sounds.wind`). The menu line is printed beside the pause call. Hearing it: DEFERRED | Log the wind loop's volume and pan at the start and end of the warning and in the blow; the owner listens |

## Covered

| Criterion | Evidence | Reservation |
|---|---|---|
| AC-11 | `RopeTest.workedTable_everyRow_matches`, `coils_emptyRoom_matchTheDesign` | - |
| AC-15 | `GrabTest` hand1-hand5, gaze1-gaze4, `objectAt14cm_theHandDecides_at16cm_theGaze` | - |
| AC-16 | `GrabTest.lostFor04s_*` (3), `lostFor06s_*` | - |
| AC-S1a | wide recording, 28 frames in a row: rope droops from camp to hand, coil shrinks; peg 001/03, wind step 23 | In the first frames the hand hides the rope. 001/01 is taken with the end already at the flag: keep a mid-pull still. The peg was pulled from flag 2, not the camp |
| AC-18 | `PartyTest.thousandWildRuns_*`, seeds 1-1000, checked every frame | Each run stops at 60 s of the 150 s day; nothing checks that a climber leaves the tent again |
| AC-12 | `MountainTest.emptyRoom_everyAnchor_*`, `RopeTest.nearPull_overAPeg_*`, `WholeRunTest.emptyRoom_scriptedRun_*` | - |
| AC-13 | `MountainTest.shelfSixCentimetresAway_*`, `shelfTwelveCentimetresAway_*` | - |
| AC-14 | `MountainTest.goodSpotNearFlag3_*`, `spotThatMakesOneRopeEnough_*`, `spotThatNeedsThreeStones_*`, `table_campStandsOnIt_*` | Three stones cannot occur with default knobs, so that case uses `hopRise` 0.20 |
| AC-3 | full + wide step 4: 0.7899 before and after, off after 0.9 s | Hand moved 0.17 m; exactly 0.15 m is in `SteepTest.steepRopeWithATuggerOut_*` |
| AC-4 | full + wide steps 5 and 6: coil 1.248, 0 frames after the tie, planted after 22.4 and 22.8 s; 004/03 | Step 5 only reads the `fixed` flag; the attempt to take a rope back is in `SteepTest.bothHops_*` |
| AC-5 | full + wide step 7 (ghost at the stone, end within 0.03 m of the hand, tied); 005/01 | The hand hides most of the ghost in 005/01. The 0.4 s is timed only in `LookTest.ghost_after04sOfLooking_*` |
| AC-6 | full + wide step 8: hand 0.24 and 0.67 m from everything; 005/02, 005/03 | - |
| AC-7 | Not held: full + wide step 9, one `Slipped` before `GustEnd`. Held: wind step 21, first gust, no slip | In 006/01 the hanging climber cannot be seen (finding 1) |
| AC-8 | full + wide step 10; wind step 22: fell after 8.0 s, out 4.0 s later; 006/02, 006/04 | Autoplay lifts 0.05 m; exactly 0.04 m is in `WindTest.lifted4cm_*` |
| AC-17 | `WindTest.afterTheFirstGust_atE06_*`, `atE05_*`, `onePinchThroughTwoGusts_*` | - |
| AC-20 | `SteepTest.third_emptyRopeCanBeHalvedByAPeg_*`; also wind step 23 | - |
| AC-9 | full + wide steps 13 and 14: six at flag 3, new run in `Camp`, title not shown; 007/03, 007/04 | The press is a touch event sent to the button's centre while the fake hand pinches there. A real pinch hitting the button: DEFERRED |
| AC-10 | full + wide step 12: open 7.2 and 7.5 s, daylight equal, climbers moved 0.00000 m; 007/02 | - |
| AC-19 | `RunTest.duskInSecond_*`, `duskInThird_*`, `duskWithSomebodyHanging_*` | The dusk result panel has never been seen on screen |
| AC-S7a | Step 0 in all runs; 007/01, 007/02, 007/03 | Panels are being changed now: see Age. The left edge of the result panel is outside 007/03 |
| AC-S9a | 009/01; 004/02 shows six colours, rope, flags and camp from the player's eye | 009/02 and 009/03 are enlarged crops and 009/04 is the stepped-back camera. "At a glance" at real size: DEFERRED |
| AC-S9b | 45 mesh entities; largest upload 195 KB; means: sim up to 0.22 ms, writing up to 1.20 ms | By architecture.md's definitions: draw calls are counted entities, not profiled; writing leaves out 10-12 ms a frame inside the SDK's upload call; autoplay's hands add up to 55 KB. Headset frame rate: DEFERRED |

## Findings outside the criteria

1. **A hanging climber can be hidden.** In the full recording the first climber to slip hangs behind flag 2's ledge; from the
   player's eye only the ring shows, until the rescue. This is the moment that teaches the rescue. Needs a bug report.
2. **Log headers name the wrong commit.** `evidence.py` writes the commit at packing time. The r4 runs (05:40-05:45) are
   labelled 36d29e9, committed at 05:47; the last code commit before them is 338d636.
3. **Story files are out of date.** All nine say "Not yet created" and name folders like `001-rope`, not `story-001-rope`.

## Age of the evidence

**At commit 01573b5, which this review judges:** no evidence is older than the code it covers. All nine stamps checked
UNCHANGED at the start of the review. The stamps were made at packing time, so I also compared commits: no stamped file
changed after 338d636; only `Autoplay.kt` and one log line in `Host.kt` did, before the wind run.

**In the working tree, since about 05:55:** uncommitted edits appeared while I was reviewing (`Panels.kt`, `Host.kt`,
`Climb.kt`, `Autoplay.kt`, new `Heading.kt`). `Panels.kt` now checks CHANGED for story 007. The headings and the menu
panel's size differ from 007/01, 007/02, 007/03, 008/02 and 008/03, so **AC-S7a needs new pictures** and AC-9 and AC-10
a new run once that work is committed. The unit tests also need a new run. The edits add a dusk run (step 27, not yet
run), which could settle `gentle` in AC-S8a and show the dusk panel.

Gaps in the stamps: story 004's omits `Party.kt`, which holds the tug; story 007's omits `Host.kt`, which draws the menu.

## Second check

2026-12-24, app code ac11086, runs r6-full, r6-wind, r6-wide, r6-dusk. Of the 5 earlier PARTLY criteria, **3 are now
COVERED and 2 stay PARTLY**. The fix for the hidden climber **does not hold** (finding A). Unit tests: 118 run, 0 failed;
no source file is newer. All nine stamps UNCHANGED; `commit.txt` says ac11086 for all four runs.

| Criterion | Verdict | Why |
|---|---|---|
| AC-1 | COVERED | r6-full + r6-wide steps 1 and 2 (0.311, 8.6 s); only the bar's words show. The new wording is fair: rule 15 already made the bar the menu, and no play rule got weaker. But rule 15 does not say "always in view", as the decision log claims. The owner should be told, since the criterion changed after it failed |
| AC-2 | COVERED | "climber 0 walked back to flag 1, the steep rope still tied" in both runs, 9.8 s after the tug; the recording agrees |
| AC-S3a | PARTLY | Unchanged: every flag in all four runs logs "0 of 2". Needs a run with a surface in reach, or the headset |
| AC-S8a | PARTLY | `gentle` now plays (r6-dusk), but `dry` does not play in any r6 run: 25 of 26 on this code. It was last logged in r4-wide, on older code. One full run still names 20. Needs one dry pinch in autoplay, and the text to allow several runs |
| AC-S8b | COVERED | Volume sent to the player: 0.003 as the warning begins, 0.28 as the blow begins, 0.35 at its end; pan -0.80 or 0.80 by side. r6-wind: menu opened in a warning, sounds paused. Hearing it: DEFERRED |
| AC-7 | COVERED | r6-full + r6-wide step 9, one slip; r6-wind step 21, held, none. The criterion does not ask that the climber be seen |
| AC-8 | COVERED | Step 10 in both; r6-wind step 22: fell after 8.0 s, out 4.0 s later. Every r6 rescue was by gaze; lifting by hand is now shown only in `WindTest.lifted4cm_*` |
| AC-9 | COVERED | Steps 13 and 14 in both; 007/03, 007/04. A real pinch on the button: DEFERRED |
| AC-10 | COVERED | Step 12 in both with the new menu panel: 7.1 and 7.5 s, daylight equal, climbers moved 0.00000 m |
| AC-15 | COVERED | The 0.5 s wait is fair: the criterion is about order, not timing. But the climber now hangs about 0.23 m from flag 2 (my calculation), so `hand1_danglingClimber_beatsRopeAndAnchor` no longer has an anchor in the hand zone: it proves "beats the rope" only. Pinching during the skid is untested |
| AC-S7a | COVERED | 007/01, 007/02, 007/03 and the dusk panel 007/05: same heading, English. The changed "START AGAIN?" and "QUIT THE GAME?" panels have no picture |

**What the fixes broke or left open**

A. **The first climber to slip is still hidden once the wind drops.** r6-full recording, player's eye: Cora is in plain view
   for about 1.4 s, then the rope swings back and flag 2's ledge covers her head and body; only the hem and boots show until
   the rescue. 006/01 is taken 0.8 s after the slip, so it misses this. It breaks the new sentence in GDD rule 11.
   *Why the test passes:* `whoeverSlips_inAnyRoom_*` asks `Party.inSight`, the function the skid itself uses. That models
   the ledge as an ellipsoid, thin at the top, while `Props.stone` draws it widest at the top rim. *To settle:* model the
   drawn rim with a margin, test against the drawn shape, and take a still 2 s after the slip.
B. **The skid moves the slipped climber to the front.** Climber 2, last on the rope, passes the leader and plants flag 3 in
   r6-full and r6-wide; in r4 it was climber 0. A slip now gains ground. The game designer should decide if that is wanted.
C. **The first rescue is further away.** In r4-full autoplay reached the climber by hand; in r6-full she was out of its reach
   and it used gaze. Check on the headset that a new player can still do it.

## Third check

2026-12-24, app code 7b9cc57, runs r7-full, r7-wind, r7-wide, r7-dusk. Open points only. Unit tests: 121 run, 0 failed, 0 skipped;
no source file is newer. All nine stamps match the files. All steps reached, no step stuck, no crash. "Frames" = cut by me from
`shots/<run>/raw.mp4`, not kept.

| Point | Verdict | Why |
|---|---|---|
| Finding A, hidden climber | COVERED for stones | r7-full (006/01, 006/06, my frames): head to boots in view from 0.2 s to the rescue at 2.6 s, the wind over from 1.3 s. r7-wide, same slip from another eye place: in view. r7-wind: five slips; no stone hides anyone, two of them watched for the whole 8 s to the fall. But see D |
| Finding B, ground gained | COVERED | `WindTest.aSlipGainsNoGround`: same rope, `ropeT` back to `slipT`. r7-full and r7-wide: flag 3 planted by climber 0 (r6: by 2); frames show climber 2 back on flag 2's ledge behind the others. The test calls `rescue` directly, for the first slip in the empty room; the log gives no rope position |
| AC-S8a | COVERED | 26 of 26 on this code: r7-full 20, r7-wind adds `bell`, `knock`, `recoil`, `tumble`, r7-dusk adds `dry`, `gentle`. 26 ready, 0 failed in all four. A line is written only when the player returned a stream; nobody has listened |
| START AGAIN?, QUIT THE GAME? | COVERED | 007/06, 007/07: poster theme, English, safe answer first. Steps 29 and 30: same run, daylight equal, climbers moved 0.00000 m. Only "Keep playing" was pressed: see E and F |
| AC-S3a | COVERED as written | Flags 1, 2 and 3 each log a count on the scan mesh (96358 triangles), and the runs play to the end. The number is 0 every time: see below |

**The sight test.** `SightTest` is independent in shape: it cuts sight lines against the quads `Props.ledge` really draws, not the
rule's outline. It is not independent in the rest: the climber's place comes from the simulation, the depths (0, 22, 45 mm) are the
same as the rule's, and it places the stones with its own copy of the view's code. It leaves out:
- everything but stones: other climbers, pegs (a plate 132 mm wide; the rule skips them too), flags, coil, ropes;
- the time while the wind blows; the second and later slips; two climbers hanging at once;
- a player who moves. `Party` keeps the eye from the start of the climb, and the test uses that same eye. r7-wide is the only other view.
Boots are hidden in 8 of 60 random rooms; GDD rule 11 now allows that. The rule was reworded after the test failed: tell the owner.

**AC-S8a's new wording** is fair: one run cannot end both at the summit and at dusk, and no sound was dropped from the list. It is
weaker, though: that reason covers only `gentle`. `dry`, `knock`, `recoil`, `tumble` and `bell` are missing from the full run because
the script does not do those things there. The owner should be told that it changed after it failed.

**AC-S3a, what stays unproven.** No r7 run tied to a real surface, so "whatever the number is" is shown in the app for 0 only.
Counts above 0 exist only in `WholeRunTest.randomRooms` (200 made-up rooms, mean 2.0 anchors). `RoomSurfaces`, which asks the real
scan, has no unit test: if it never found anything, these logs would look the same. My two earlier PARTLY verdicts asked for more
than the text does; the gap is real and belongs on the headset list.

**New faults**

D. **Two climbers who slip together hang on top of each other** (S3). r7-wind, 06:35:29, climbers 5 and 4: the skid brings both to
   nearly the same place, and pink covers green's body from about 1.5 s until both fall at 8 s; only green's head shows, and the two
   rings overlap. `Party.skid` looks at stones only. Whether a player can pick the one they mean is not shown.
E. **The quit panel promises too much** (S4). "The party will be here when you come back", but nothing in `app/` writes a save: after
   Quit the climb is lost. Change the sentence.
F. **The bar's Restart and Quit have never been carried out** in an r7 run; only the result panel's Restart was pressed. GDD rule 15
   says the bar's Restart starts at the camp. No criterion asks for it.

**Other criteria.** Nothing broken in the r7 logs: AC-1 to AC-10, AC-S7a and AC-S8b repeat their r6 results, with the menu opened in
a warning again. AC-S9b holds: 45 entities, 195 KB, means at most 0.23 ms (simulation) and 1.26 ms (writing). Every rescue in r7 was
by gaze; lifting by hand is still shown only in `WindTest`.

**Closing.** No story is held back. File D, E and F as bugs first; put a real surface, a moving head and a rescue by hand on the headset list.
