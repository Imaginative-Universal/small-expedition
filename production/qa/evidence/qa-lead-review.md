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
