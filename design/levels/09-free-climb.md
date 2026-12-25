# 9. Free Climb

`Levels.free(seed, stage)`: id 0. Endless mountains. A row climbed from its first mountain on gives the same mountains, unless the time below runs out.

## The run
- A run is a chain of mountains: stage 1, 2, 3 and on. Each has four or five flags and is worth 45 to 90 s for an average player.
- **Height** = the sum of the flag heights (above the foot) reached in the run.
- Each mountain has a daylight clock (`day`). Summit before dusk: the next mountain. Dusk first: the run ends. Nobody is hurt (provisional).
- The best height is kept and shown on the journal and the result card, with "mountains climbed". It survives leaving the app (provisional).

## Building one mountain
Do not scatter ledges at random. Chain tested pieces.

| Piece | Shape (rise, run in cm) | Idea |
|---|---|---|
| Hop | 8 to 16, 20 to 30 | none |
| Stepping stone | two hops; direct rope red | droop |
| Zip | drop 12 to 25, run 30 to 70 | Zip |
| Lift | rise 33 to 42, or a ride of 40 to 55 over open air; the coil is a stub | Palm |
| Long bridge | rise 0 to 10, run 46 to 55 | Wind |
| Dark search | a stepping stone set back at z -5 to 5 | Night |
| Ice stair | two or three ice hops, coil for one and a half | Ice |
| Hoist | haul, camp side to first flag | Haul |

Steps:
1. Start at camp on one side. Each piece goes toward the other side and turns back near the edge of the view. So the way winds.
2. Stay in view from the seat: flags within 25 degrees of the middle, every ledge of a way within 30, nothing more than 30 degrees under the eye. Ledges 20 cm and 11 degrees apart.
3. No rope of the way crosses another in the picture, seated or standing, and none runs behind rock or a ledge.
4. The way climbs, with at most one leg down. **The last flag is on the highest ledge**, with its own peak 12 cm above it close behind. Decoys stay 10 cm lower.
5. Every leg: coil = sum of the way's ropes, times the slack below; more where somebody led astray would lack rope for the way on.
6. A leg that finds no room is thrown again, then the one before it. After 30 throws one idea is left out, after 60 a second and one flag. After 120 an expedition (2, 4 or 7; by night 5), mirrored.

## Getting harder
| Stage | Ideas | Flags | Coil slack | Day, times a slow reckoning |
|---|---|---|---|---|
| 1 to 2 | one | 4 | 1.35 | 1.5 |
| 3 to 4 | two | 5 | 1.25 | 1.35 |
| 5 to 7 | three | 5 | 1.18 | 1.25 |
| 8 and up | four | 5 | 1.10 | 1.25 |

## Rules for mixing
- Never Ice with Haul in one leg.
- Night and Ice together only from stage 8.
- Palm lifts go in their own leg, with a coil too short for a peg.
- At most one Haul on a mountain.
- Each mountain shows its ideas on the card before it rises: small pictures, no words.
- No idea appears in Free Climb before the player has reached its expedition (provisional).

## Look
Sky by row and stage (`Skies` in `levels/Free.kt`): never the same twice running; one night among the first three mountains of a row, then one in every four; from stage 8 storms too. Night always comes with the lantern idea, and the lantern never without night. Peaks: up to three, each 12 cm above the highest ledge of its side and 14 cm behind it.

## As built (`levels/Free.kt`)
- Judged by the same checker as the eight (`levels/Check.kt`); the numbers of the last long run are in `production/qa/levels-report.md`. Twelve mountains with their ways: `production/qa/evidence/m5/free-climb-ways.jpg` (rides by hand are drawn as ropes there).
- No mountain is like one of the nine before it in the row: its ledges lie at least 35 mm from theirs on average, the one mirrored or not (`Free.UNLIKE`, `Free.BACK`). A throw that comes nearer is refused like one with a hidden rope.
- The search has limits (`Patience` in `levels/Free.kt`): 100 throws, 3 s when somebody waits, 15 s when it runs quietly during the climb before. Then one of 32 proven mountains is taken (`levels/Proven.kt`: five by day and three by night for each step of difficulty, chosen by the same rule of 35 mm). Each was checked in its finished rock and won by all six simulated players. `bots/Prove.kt` finds them anew; run it when the maker or the rock changes.
- Each mountain's time, throws and whether it was a proven one is told in one line that begins with "free climb: row" (`Levels.log`).
- One piece per leg: the haul first, the zip never last. **Not built:** a short cut from stage 3.
- A `Level` cannot say the gap between gusts or how long ice holds: whoever starts the run must set those in `Tuning` by stage.
