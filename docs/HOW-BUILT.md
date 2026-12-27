# How Small Expedition was built

Notes on how an AI studio of role agents built the first playable slice, kept as it went. Times are local, 24 December
2026. The full record, one line per event, is `production/experiment-log.md`; decisions are in
`production/session-logs/decision-log.md`.

## Course

| Time | Step |
|---|---|
| 03:43 | Start, in the wrong folder; restarted in the repo root at 03:53, paused about 04:00, resumed 04:16 |
| 03:47 | The untouched starter app runs on the emulator |
| 03:47-04:27 | Design: concept, systems index, one system document, architecture, four decision records, nine stories. Reviewed by five roles; the system document was written three times |
| 04:29 | First line of game code: the simulation's contract (`sim/Api.kt`), then frozen |
| 04:31-04:58 | Five programmer agents side by side: simulation, view, input and autoplay, sound, panels |
| 04:51 | First build of the whole game |
| 05:09 | Code review by the lead-programmer agent: three blocking findings, fixed |
| 05:17 | First emulator run of the whole game: all steps of the full game reached |
| 05:28 | Second run: the wind start reaches its end too |
| 05:36-05:52 | Three more sessions: the menu opens in front of the mountain, the sun clears the summit flag, two more steps in the wind script |
| 05:52 | Evidence reviewed by the art-director and qa-lead agents: one criterion failed, five only partly proven, one real bug |
| 06:00 | Their findings fixed in one build; four more runs, every step of all three scripts reached |
| 06:16-06:31 | Second check: the fix for the hidden climber did not hold once the wind dropped. Rewritten against the ledges as drawn, with a test that casts rays at them |
| 06:51 | Third check: all criteria covered, three new faults. Fixed at 06:55 (122 tests); four last runs |
| 07:13 | All nine stories closed, one commit each |
| 07:17 | Second code review, asked for because nobody had read the code changed since 05:09: one blocking finding. Story 006 had been closed with a real fault |
| 07:28 | Fixed (124 tests); five more runs, one with the head 12 cm lower: every step reached |
| 07:59 | The reviewer's last gap closed, a climber in a small opening (124 tests) |
| 08:07-08:20 | Five runs for the record, and two of them failed: the game had opened "START AGAIN?" by itself just after a start. The system touches a new panel's middle now and then, and the middle of the bar is Restart |
| 08:24-08:46 | The bar takes no press in its first 2 seconds, and autoplay now tries it in every launch. Five more runs, every step reached |

## What worked

- **A fixed contract between agents.** The lead wrote the simulation's types and event list first. Five agents then
  worked at the same time without a merge conflict, and the first full build had no errors.
- **A simulation without the SDK.** The game's rules are plain Kotlin. `tools/studio/simtest.sh` compiles and tests them
  in about 15 seconds without Gradle. 1,000 random runs and hundreds of random rooms are part of the normal test run.
- **Reviews by agents who did not write the work.** The first session had marked its own decision records as accepted
  and named reviewers who were never asked. Real reviews found false SDK claims, a design that could not be won as
  written, and later three blocking faults in code that passed every test.
- **A separate review of the evidence.** The qa-lead was asked to list what had not been proven. It noticed that the
  first climber to slip hung behind a ledge, so the moment that teaches the rescue showed a ring with nobody in it. The
  tests and the autoplay steps had all missed that.
- **Fake hands below the grab code.** Autoplay moves made-up hands and a made-up gaze, and everything above that is the
  code a player uses. The menus are pressed through the panel's real buttons.
- **Two launches in one emulator session** (`ALSO=` in `tools/emu/check_app.sh`): the full game and a start at the wind.

## What did not

- The first test for the hidden climber called the same function as the fix, so it passed while the climber was still
  hidden. The second test compares with the geometry the view draws.
- The sight rule was fixed three times. Each fix was tested only from the player's starting head position, and the lead
  listed "a moving head" as untested without testing it. A reviewer worked out that a 5 cm lean brought the fault back.
- Frame gaps were blamed on Android's memory, "likely, not proven". The app's own log already named the upload call, and
  the technical-director found it there.
- One picture misled the lead. 0.8 seconds after the slip everything looked right, and at 2 seconds the climber was gone.
- Agents stop at a 20-turn limit. Two had to be told to go on.
- The first wind run was recorded for 110 seconds, but the game's day lasts 150, so its last step was never reached.
- The sun set behind the summit flag. No test checks for that. A screenshot showed it.
- The stories' file lists were written before the code and named files that were never created.
- Autoplay's own drawn hand disappears for a while in some recordings (TD-005 in the debt register).
- The lead read the other arm's notes in a shared file by mistake (05:19 in the experiment log).
- The stray touch had been in the logs since the second run (05:22). It had always hit a button that did nothing, so no
  check caught it. The run summary's "Stuck 0" hid the first failure too, because a paused game tries no step and none
  gets stuck. The summary now says when a run ends paused.

## What nobody has seen yet

State of 25 December, 09:15. The owner has played one version on the headset (full-19, expeditions 1 to 3). The log of
that play shows no crash, no freeze, and 84 updates a second. Nobody has seen these on the headset yet:

- Expeditions 4 to 8, Free Climb, and the end of the story.
- Everything built after that version: the look around the room, the new reading of the open palm, the see-through guide
  hand, and the redrawn expeditions 2, 6, and 8.
- Climbing from one piece of furniture to the next. On the emulator it works in a test build from 04:11: a rope from the bed to
  the cabinet, six riders, and expedition 2 climbed on the cabinet. In versions full-23 and full-24 it never came, because the search
  for the next place waited behind the room scan and was cut off.
- Frame rate and warmth after 20 minutes, above all in the storm on 8.
- The freeze of 5 to 40 seconds that the emulator showed at times. The one headset play did not have it, and eight launches on the
  emulator on 25 December did not show it either. The cause is unknown.

Known faults: over low furniture the mountain floats at hand height (a rock base is drawn but not connected), its height does
not adjust when the player walks over, and snow spikes show while a mountain sinks at the edge of a table.

The whole game was played on the emulator with version full-24, once by simulated hands and once by look and pinch only. Forty
restarts in a row raised the memory of the game from 307 to 325 MB.

The owner has listened to two of the sounds and liked them.

## Kit changes other games could take

For `D:/Source/Repos/FUI-LAB-FINDINGS.md`. Not copied there yet: the other arm of the experiment can read that file.

- `platform/Hands.kt`: a pinch survives a short tracking dropout, with separate distances for closing and opening.
- `kit/Host.kt`: `ctx.fakeLook` (a made-up gaze next to the made-up hands), `ctx.quit`; `Chapter.paused()` in
  `Chapters.kt` tells a chapter that the menu is open, so its loops can fall silent.
- `kit/Press.kt`, and a menu that asks before Restart and Quit: taken from an earlier project.
- `audio/Sfx.kt`: `loaded(id)`, so a sound that failed to load is seen in the log and not only missed by ear.
- `scene/Solids.kt`: boxes, tubes, lathes and ropes as opaque flat-shaded quads in one dynamic mesh. Two such meshes, one
  for what moves and one for what stands still, are never uploaded in the same frame.

## The full game (from 24 December, 10:58)

| Time | Step |
|---|---|
| 10:58 | The owner played the slice: 26 seconds at the camp and not one grab in the log. The full game starts from that |
| 11:00-12:00 | Brief, one architecture page with file owners, then eight agents side by side: rules, terrain, levels, look, figures, room and hands, cards, sound. A second Claude session films every level with a bot on the PC |
| 12:08 | Expedition 1 on the new mountain, launch to Quit, by fake hands |
| 13:07 | Expeditions 1 to 4 in one run on the emulator |
| 13:33 | Expedition 8 plays: night, storm, morning, seven home on the carved hand |
| 13:46 | M1 closed: the mountain rises from the bed in the emulator's room, four standing places |
| 13:50-14:20 | M2 and M3 closed: all eight expeditions and a Free Climb in one run, once by hand, once by gaze and pinch only |
| 14:20-14:45 | A lead programmer who had written none of it read the code: three blocking faults and seven more, eight of the ten fixed the same hour |
| 14:41 | 40 restarts on the emulator: 294 MB at the first, 274 MB at the last |
| 14:52 | First ropes of 1000 simulated people through the real pinch code: 99.6 % of those using their fingers tie one within two tries |
| 15:01 | Whole game by hand on the build with the review's fixes; a mountain made to fail gives the tent back instead of freezing |
| 15:04 | First improvement cycle: a new player, a critic and an art director, all fresh, look at the pictures only |
| 15:11-16:33 | Their seven faults go to the lanes as orders. Eight mountains get outlines and colors of their own, the six stand at the tent from the first second, the summit scene comes before the card |
| 16:33, 16:46 | Whole game by hand and by gaze on that build, launch to Quit |
| 18:16 | Second improvement cycle, three new reviewers: mean 3.5 of 5 (first 3.4). They most wanted the game to begin with its best idea, the open hand |
| 18:57 | The game opens on the player's open hand, filmed on the emulator; 7.4 s of waiting between tent and mountain seen in that film |
| 19:27 | Bots of three skills, 200 rooms a row: 9,600 of 9,600 climbs won, 1,440 of 1,440 in Free Climb |
| 19:46 | The same opening again: 0.9 s of waiting, and the camp stands under the hand |

Lessons so far:

- **Most of the game runs on the PC.** Rules, rock, levels, figures, sound, and the summit photograph are computed in
  plain Kotlin without the SDK, so eight lanes could test at once while the lead used the one emulator.
- **Two different bots found different faults.** The PC bot moved its hand straight to every ledge and won 144 of 144.
  The emulator's player has a shorter arm, and it found a ledge that could be looked at but not tied to.
- **Forced mistakes found dead ends.** Tying a useless rope on every leg of every level turned up two dead ends that
  ordinary runs never reached.
- **The next mountain is built during the summit scene.** It takes about 2.5 s to build on the emulator, so it is built
  60 m below the floor while the party cheers.
- **Scripts broke when log lines were reworded.** The survey script waited ten minutes for a line that had changed.
- **An old APK was once copied under a new name** because nobody checked that the build had succeeded.
- **The bots knew the way, and the owner did not.** Bots won everything while the owner could not tie the first rope. A
  thousand simulated hands with shaky, short, or broken-off pinches showed that looking one degree beside the first ring
  hit nothing at all. That had swallowed 42 % of first pinches.
- **A flag file makes every other mountain fail to build.** Before the review, that failure froze the game.
- **Building, testing, and filming at once starves the emulator.** The game ran at 13 to 17 loops a second and the
  pictures were useless for judging movement. All PC tools now run on two cores at low priority.
- **Fresh reviewers saw what the team had missed.** All three named the same tiny reward and the same four look-alike
  mountains. No test, bot, or lane had mentioned either one in four hours.
- **Black silhouettes made the mountains easy to compare.** A sheet of eight showed the similarity that color had hidden.
- **Old measurements went stale.** The first-rope model gave 97.3 % for a pinch in the lap at 14:52 and 88.8 % at 16:05,
  after changes that all passed their tests. It was found only because a lane ran it again.
- **The first review film was shot from the wrong place.** The camera stood two meters from the bed, and half the faults
  in that review came from the camera.
- **Tests did not measure waiting.** They were all green while the player would have looked at an empty bed for seven
  seconds. Building everything that does not depend on the table's edge ahead of time cut the wait to under one second.
- **The fake player once followed its own outline.** Its hand followed the outline and the outline followed the hand.
  The film showed a mountain walking off to the right while the log reported success.
- **The first-rope script always reported success**, whatever its numbers said. That came out when somebody split it into
  parts and killed one on purpose.
- **One fix damaged something else.** To make the flag the highest point, the peaks were cut off and the first mountain
  became a stump. The numbers were fine. Comparing the pictures before and after showed it.
- **The owner got stuck where every bot had won.** On the first full headset play, expeditions 1 and 2 took 37 and 75 seconds.
  On 3 the owner tried for 45 seconds and quit. The hint showed a pinch where the game wanted an open palm, and the one real
  palm in the log read 0.27 where 0.45 was needed. The bots had perfect hands and did not look at the hint. Since then
  simulated players copy the hint, and simulated hands are stiff, tilted, and shaky. The new reading has not met a real hand yet.
- **Our own tests slowed the PC down, and another program got the blame.** Twelve Java jobs ran at once and each took about
  ten times as long. A queue of four fixed it.
- **A list of proven mountains was out of date within half an hour.** Free Climb keeps 32 of them for emergencies. Another
  lane widened a ledge, and one of the 32 no longer passed. The full test run before the next build found it.
- **The game was tested without eye tracking.** No bot could finish the fifth expedition that way, because the ray of the
  face points above the ray of the eyes.
- **Twelve new gestures passed their tests and showed the wrong poses.** Gestures and states shared one number, and the new ones ran
  past its end. Only the drawn sheets showed Cora sitting down where she should have thrown. There is a test for it now.
- **The end of a story was in the smallest print on the card.** A design review of the cards found it under a joke about pancakes.
  Every line had fitted its box, which was all the test asked.
- **The recorded music came from Gemini Lyria, with prompts written by the agent and tracks made by the owner.** A script found where each track
  repeats itself and cut the loops there. The first version faded one track out before the next came in. The owner asked for a cross-fade.
- **The recorded music was in the game and the owner did not hear it.** The log showed every track playing without a gap. They were set 5 dB
  under the wind, the title and the summits still had the old band, and one prompt had asked for the old band's own sound. The log could
  say that a track played, but not that anybody noticed it.
- **A story can be played without being noticed.** All four scenes, the choice and the ending worked, but nothing on screen said that it was a
  story or that there was a choice. It now has a name, and so have the two ledges.
- **One fix got in the way of another.** The rope's raised end had been made easier to take, and that rule did not know about the red ball of
  the haul close by. The bots never saw it, because they pinch at the exact spot. Now whichever is nearer to the fingers is taken.
