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

- **One frozen contract.** The lead wrote the simulation's types and event list first. Five agents then worked at once
  without a merge conflict, and the first full build had no errors.
- **A simulation without the SDK.** The game's rules are plain Kotlin. `tools/studio/simtest.sh` compiles and tests them
  in about 15 seconds without Gradle; 1,000 wild runs and hundreds of random rooms are part of the normal test run.
- **Reviews by an agent that did not write the thing.** The first session had marked its own decision records as
  accepted, naming reviewers who were never asked. Real reviews found SDK claims that were false, a design that could not
  be won as written, and later three blocking faults in the code that all tests passed over.
- **A sceptical reviewer for the evidence.** The qa-lead was told to look for what was *not* proven. It saw that the first
  climber to slip hung behind a ledge, so the moment that teaches the rescue showed a ring with nobody in it. Every test
  and every autoplay step had passed over that.
- **Fake hands below the grab code.** Autoplay moves made-up hands and a made-up gaze; everything above that is the code
  a player uses. The menus are pressed through the panel's real buttons.
- **Two launches in one emulator session** (`ALSO=` in `tools/emu/check_app.sh`): the full game and a start at the wind.

## What did not

- A test that asks the rule itself proves nothing. The first test for the hidden climber called the same function as the
  fix, so it passed while the climber was still hidden. The second one compares with the geometry the view draws.
- The sight rule was fixed three times. Each fix was tested only from where the player's head was at the start, and the
  lead listed "a moving head" as untested instead of testing it. A reviewer worked out that a lean of 5 cm brought the
  fault back. An item on the "not verified" list is a reason to look, not a place to put it.
- Frame gaps were blamed on Android's memory, "likely, not proven". The app's own log already named the upload call; the
  technical-director read it there.
- A picture taken at a well chosen moment misled the lead too: 0.8 seconds after the slip all looked right, and at 2
  seconds the climber was gone.
- Agents stop at a 20-turn limit. Two had to be told to go on.
- The first wind run was recorded for 110 seconds, but the game's day lasts 150: its last step could not be reached.
- The sun set behind the summit flag. No test looks at that; a screenshot showed it.
- The stories' file lists were written before the code and named files that never came to be.
- Autoplay's own drawn hand goes missing for a while in some recordings (TD-005 in the debt register).
- The lead read the other arm's notes in a shared file by mistake (05:19 in the experiment log).
- That stray touch had been in the logs since the second run (05:22). It had always met a button that did nothing, so no check showed it. "Stuck 0" in the run summary hid the first failure too: a paused game tries no step, so none gets stuck. The summary now says when a run ends paused.

## What nobody has seen yet

- The game on a headset: real hands, real eyes, comfort, frame rate, how the camp's height feels.
- An anchor on a real surface outside the unit tests. In the emulator's bedroom every ledge hung in the air.
- The sounds. The log shows that they load and play; no one has listened to them.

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
| 15:11-16:33 | Their seven faults go to the lanes as orders. Eight mountains get outlines and colours of their own, the six stand at the tent from the first second, the summit scene comes before the card |
| 16:33, 16:46 | Whole game by hand and by gaze on that build, launch to Quit |
| 18:16 | Second improvement cycle, three new reviewers: mean 3.5 of 5 (first 3.4). Their strongest wish: begin with the best idea, the open hand |
| 18:57 | The game opens on the player's open hand, filmed on the emulator; 7.4 s of waiting between tent and mountain seen in that film |
| 19:27 | Bots of three skills, 200 rooms a row: 9,600 of 9,600 climbs won, 1,440 of 1,440 in Free Climb |
| 19:46 | The same opening again: 0.9 s of waiting, and the camp stands under the hand |

What this part taught, so far:

- **Everything that thinks is plain Kotlin and runs on the PC.** Rules, rock, levels, figures, even the photograph and the
  sound are drawn or computed without the SDK, so eight lanes could test at once while one emulator stayed with the lead.
- **A bot that uses eyes and hands like a player finds what tests do not**, and a second player finds what the first
  does not: the PC bot moved its hand straight to every ledge and won 144 of 144; the emulator's player, whose arm is
  too short for one of them, found that a rope could not be tied to a ledge one only looks at.
- **Forced mistakes find dead ends.** Tying a useless rope on purpose on every leg of every level found two that no
  ordinary run met.
- **Make the next thing while the player is looking at this one.** A mountain takes about 2.5 s to build on the emulator;
  it is built out of sight, 60 m below the floor, while the party cheers.
- **A script that waits for a log line breaks when the line is reworded.** The survey stood still for ten minutes that way.
- **Check that a build succeeded before copying its APK.** Once the old app was copied under the new name.
- **Model the person, not only the player.** Bots that know the way won everything while the owner could not tie the
  first rope. Hands with shaky, short or broken-off pinches, a thousand of them, found that a look one degree beside the
  first ring hit nothing at all, which had swallowed 42 % of first pinches.
- **Break it on purpose.** A flag file makes every other mountain fail to build. Nobody would have waited for that to
  happen by itself, and before the review it froze the game.
- **A PC that builds, tests and films at once starves the emulator.** All PC tools now run on two cores at low priority;
  before that the game ran at 13 to 17 loops a second and the pictures were no use for judging movement.
- **Let strangers say what is wrong, not what to do.** All three named the same tiny reward and the same four mountains
  in one shape, neither of which any test, bot or lane had mentioned in four hours. Orders went out as faults and a wish.
- **Judge a landscape in black.** A sheet of eight plain silhouettes settled in one look what coloured pictures had hidden.
- **A figure measured once sinks unseen.** The first-rope model gave 97.3 % for a pinch in the lap at 14:52 and 88.8 %
  at 16:05, after changes in between that all passed their tests. It was found only because a lane ran it again.
- **Place the camera where the player sits.** The first review film stood two metres from the bed; half its faults were
  the camera's.
- **Work while the player's eyes are elsewhere, and measure the wait in a film.** Every test was green while the player
  would have looked at an empty bed for seven seconds. Splitting the view into "what does not depend on the place" and
  "the edge of this table" took the wait to under one.
- **A fake player can chase its own tail.** Its hand followed the outline, and the outline followed the hand. The film
  showed a mountain walking off to the right, the log a perfect success.
- **A check that cannot fail is worse than none.** The script for the first rope ended with "success" whatever its
  numbers said; it was found when somebody split it into parts and killed one on purpose.
- **Mending one wish can break another.** "The flag must be the highest point" was met by cutting off the peaks, and the
  first mountain became a stump. Numbers were all green; one look at the sheet before and after was enough.
- **Ask what happens without the sensor.** Without eye tracking the fifth expedition could not be finished by any bot,
  since the ray of the face points above the ray of the eyes.
