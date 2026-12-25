# A first-timer's climb

Written by `bash tools/studio/film.sh first` on 2026-12-25 00:22:34, game build `game-f4c6f10b52e6`. 16 simulated new players (8 by hand, 8 by gaze), each through all expeditions in order; 128 of 128 climbs finished within 420 s.

**A model, not people.** The player knows no page and sees only ledges in sight, the flag, the ring and colour of the rope, the cue and the cards. How fast they learn is assumed (`film/Newcomer.kt`, top). It shows where the game leaves a newcomer without an answer; how real people read a picture it cannot show.
Lost: mean time on the leg, less the time of a careful player who knows the way. Cost: seconds from the mistake until the next try or until the party got on, all players together.

## The worst three

1. **8 The Seventh Climber, leg 3**: gaze 25 s lost on average, slowest 37 s, 0 of 8 gave up; hands 18 s lost on average, slowest 40 s, 0 of 8 gave up.
   - 16 times: tried ledge after ledge, none was good. The game showed: ring lit, rope red, no cue, no card.
   - 3 times: has tried everything in sight and does not know what to do. The game showed: no cue, no card.
   - 2 times: let go half way. The game showed: no cue, no card.
2. **5 The Night Climb, leg 4**: hands 23 s lost on average, slowest 47 s, 0 of 8 gave up; gaze 19 s lost on average, slowest 37 s, 0 of 8 gave up.
   - 5 times: pinched for a rope at a ledge and got lift. The game showed: no cue, no card.
3. **1 First Rope, leg 2**: gaze 17 s lost on average, slowest 31 s, 0 of 8 gave up; hands 14 s lost on average, slowest 28 s, 0 of 8 gave up.
   - 12 times: pinched the pulsing rope, and nothing came of it. The game showed: nothing, no cue, no card.
   - 14 times: tied a red rope straight to the flag. The game showed: ring lit, rope red, a rope pulses, no card.
   - 14 times: a rope is in the way and is marked. The game showed: a rope pulses, no card.

<!-- causes: kept by the next run -->
## Checked again, 2026-12-24 15:39, game-c5d517ae38b9: the two faults below are fixed

| Place | Lost before | Lost now |
|---|---|---|
| Level 3, leg 3, gaze | 98 s (slowest 302 s) | 23 s (slowest 38 s) |
| Level 8, leg 4, gaze / hands | 70 s / 68 s | 4 s / -6 s |

The pull shown at the basket is now 1.2 notches. What leads the list now is level 1, leg 2, where the red rope is the lesson itself; no place is left where newcomers stand for long without an answer.

## Why, read from single climbs (2026-12-24, game-65d993699ae5)

1. **Level 3, gaze (also leg 2, 31 s lost): the carved hand is called by accident, and then the game falls silent.** The player pulls a rope, sees that it is no good, looks back at where it began and opens the hand. That counts as the short pinch that calls the carved hand. The whole party climbs aboard. As long as somebody is on it, `carry.busy` is true, so there is no ghost hand; and `Ride` counts as "somebody is on the way", so there is no card either. Nothing says that a short pinch on another ledge sends the hand on, and nothing ends it. Seen in player 1: aboard at crown, camp and crown again, 117 to 181 s, no cue. Ways out: do not call the hand when a rope was pulled away from the ledge first; or show the ghost palm from the hand to the next ledge once it has stood loaded for some seconds.
2. **Level 8, the way home: the ghost hand leads them the long way.** No flag marks the camp, so newcomers wait 8 s for the ghost hand. It shows summit to ridge, then ridge to hut, hut to rib, rib to nook, nook to camp: five ropes. All 8 climbs that were read begin this way; one was not read to its end. The page's way is one long slide from the summit to the camp, and the coil has the rope for it. Probable reason: the hint takes the way with the least new rope. Ways out: on a leg without a flag, hint the page's way; and mark the camp as the goal.
3. **Level 6: mostly healthy.** They pull for the summit, find the ledges one by one, some by way of the icicle, and take ropes back when they pulse. No silence and nobody stuck. No change needed on this evidence.

Not in the ranking, but certain by the numbers: **the ghost hand's pull at the basket is too short.** It shows 0.20 m (`STROKE`); one notch needs 1.3 / 6 = 0.217 m. Copied exactly, the basket slips back each time. The simulated player's strokes vary by a fifth, which is why they get through.
Not evidence: that every player first pinches a pulsing rope without pulling it away. The model assumes it. What it does show is that such a pinch gets no answer from the game.
<!-- end of causes -->

## Every leg, worst first

| Where | Lost | Newcomer (median) | Knows the way | Slowest | Gave up | Goes wrong most | Times | Cost | The game showed |
|---|---|---|---|---|---|---|---|---|---|
| 8 The Seventh Climber, leg 3, gaze | 25 s | 36 s | 10 s | 37 s | 0/8 | tried ledge after ledge, none was good | 8 | 35 s | ring lit, rope red, no cue, no card |
| 5 The Night Climb, leg 4, hands | 23 s | 41 s | 19 s | 47 s | 0/8 | pinched for a rope at a ledge and got lift | 3 | 9 s | no cue, no card |
| 5 The Night Climb, leg 4, gaze | 19 s | 31 s | 14 s | 37 s | 0/8 | pinched for a rope at a ledge and got lift | 2 | 5 s | no cue, no card |
| 8 The Seventh Climber, leg 3, hands | 18 s | 39 s | 21 s | 40 s | 0/8 | tried ledge after ledge, none was good | 8 | 18 s | ring lit, rope red, no cue, no card |
| 1 First Rope, leg 2, gaze | 17 s | 26 s | 10 s | 31 s | 0/8 | pinched the pulsing rope, and nothing came of it | 5 | 17 s | hold, no cue, no card |
| 1 First Rope, leg 2, hands | 14 s | 27 s | 13 s | 28 s | 0/8 | pinched the pulsing rope, and nothing came of it | 7 | 19 s | nothing, no cue, no card |
| 4 The Windy Ridge, leg 4, hands | 14 s | 25 s | 11 s | 29 s | 0/8 | somebody falls | 8 | 44 s | no cue, no card |
| 2 The Long Way Down, leg 3, hands | 14 s | 25 s | 12 s | 34 s | 0/8 | tied a red rope straight to the flag | 1 | 7 s | ring lit, rope red, no cue, no card |
| 2 The Long Way Down, leg 3, gaze | 13 s | 21 s | 8 s | 29 s | 0/8 | tried ledge after ledge, none was good | 8 | 10 s | no ring, rope red, ghost hand, no card |
| 5 The Night Climb, leg 2, gaze | 13 s | 21 s | 7 s | 22 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 2, hands | 12 s | 38 s | 22 s | 39 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 12 | 16 s | a rope pulses, no card |
| 6 The Icefall, leg 2, gaze | 12 s | 32 s | 17 s | 34 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 12 | 17 s | a rope pulses, no card |
| 6 The Icefall, leg 3, hands | 11 s | 30 s | 19 s | 31 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 5 The Night Climb, leg 2, hands | 11 s | 20 s | 9 s | 21 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 2, hands | 10 s | 14 s | 4 s | 17 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 4, gaze | 10 s | 23 s | 12 s | 24 s | 0/8 | somebody falls | 8 | 40 s | no cue, no card |
| 2 The Long Way Down, leg 2, gaze | 10 s | 13 s | 4 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 3, gaze | 10 s | 24 s | 14 s | 27 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 8 The Seventh Climber, leg 2, hands | 10 s | 25 s | 15 s | 26 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 10 s | a rope pulses, no card |
| 2 The Long Way Down, leg 4, hands | 10 s | 17 s | 8 s | 21 s | 0/8 | let go half way | 1 | 0 s | ghost hand, no card |
| 6 The Icefall, leg 1, hands | 9 s | 25 s | 15 s | 26 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 2 The Long Way Down, leg 4, gaze | 9 s | 16 s | 7 s | 18 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 2, gaze | 9 s | 20 s | 12 s | 23 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 12 s | a rope pulses, no card |
| 6 The Icefall, leg 1, gaze | 9 s | 21 s | 12 s | 23 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 4 The Windy Ridge, leg 2, gaze | 8 s | 14 s | 6 s | 14 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 2, hands | 8 s | 15 s | 7 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 2, gaze | 8 s | 14 s | 6 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 2, hands | 7 s | 18 s | 11 s | 20 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 3, gaze | 6 s | 11 s | 5 s | 12 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 3, hands | 6 s | 10 s | 4 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 3, hands | 5 s | 13 s | 8 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 4, hands | 5 s | 22 s | 17 s | 26 s | 0/8 | somebody falls | 2 | 3 s | ghost hand, no card |
| 5 The Night Climb, leg 3, gaze | 5 s | 8 s | 3 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 3, hands | 5 s | 16 s | 10 s | 16 s | 0/8 | pulled straight to the flag, and the rope came back | 6 | 0 s | no ring, ghost palm, no card |
| 3 A Helping Hand, leg 2, hands | 5 s | 21 s | 16 s | 23 s | 0/8 | pinched the coil and let go | 5 | 7 s | coil pulses, no card |
| 3 A Helping Hand, leg 3, gaze | 4 s | 15 s | 11 s | 16 s | 0/8 | pulled straight to the flag, and the rope came back | 8 | 10 s | no ring, rope at its end, ghost palm, no card |
| 5 The Night Climb, leg 1, hands | 4 s | 10 s | 7 s | 12 s | 0/8 | let go half way | 1 | 1 s | ghost hand, no card |
| 3 A Helping Hand, leg 1, gaze | 4 s | 9 s | 8 s | 21 s | 0/8 | dragged from ledge to ledge instead of a short pinch on one | 19 | 8 s | ghost palm, no card |
| 4 The Windy Ridge, leg 1, hands | 2 s | 12 s | 10 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 1, gaze | 2 s | 8 s | 5 s | 10 s | 0/8 | let go half way | 1 | 2 s | coil pulses, no card |
| 4 The Windy Ridge, leg 1, gaze | 2 s | 11 s | 8 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 2, gaze | 2 s | 18 s | 16 s | 23 s | 0/8 | pinched the coil and let go | 1 | 3 s | no cue, no card |
| 2 The Long Way Down, leg 1, hands | 2 s | 7 s | 6 s | 11 s | 0/8 | pinched the coil and let go | 3 | 1 s | ghost hand, no card |
| 8 The Seventh Climber, leg 1, hands | 2 s | 7 s | 5 s | 8 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 1, gaze | 2 s | 5 s | 4 s | 8 s | 0/8 | pinched the coil and let go | 5 | 7 s | coil pulses, no card |
| 8 The Seventh Climber, leg 1, gaze | 1 s | 6 s | 5 s | 7 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 3, hands | 1 s | 12 s | 11 s | 15 s | 0/8 | let go half way | 1 | 0 s | ghost hand, no card |
| 7 The Heavy Load, leg 3, gaze | 1 s | 9 s | 9 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 4, gaze | 1 s | 19 s | 19 s | 24 s | 0/8 | somebody falls | 6 | 33 s | no cue, no card |
| 1 First Rope, leg 1, hands | 0 s | 7 s | 6 s | 7 s | 0/8 | nothing | 0 | 0 s | - |
| 1 First Rope, leg 1, gaze | 0 s | 5 s | 5 s | 6 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, hands | -0 s | 10 s | 10 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, gaze | -1 s | 8 s | 9 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 1, hands | -1 s | 5 s | 6 s | 6 s | 0/8 | nothing | 0 | 0 s | - |

## Mistakes over all levels

| What | Times | Cost | Most often on | The game showed |
|---|---|---|---|---|
| somebody falls | 24 | 121 s | level 4, leg 4, hands (8) | no cue, no card |
| a rope pulses, to be taken back (on ice that is part of the way) | 72 | 98 s | level 6, leg 2, hands (12) | a rope pulses, no card |
| tried ledge after ledge, none was good | 35 | 69 s | level 2, leg 3, hands (8) | no ring, rope red, ghost hand, no card |
| pinched the pulsing rope, and nothing came of it | 12 | 36 s | level 1, leg 2, hands (7) | nothing, no cue, no card |
| tied a red rope straight to the flag | 16 | 26 s | level 1, leg 2, hands (7) | ring lit, rope red, a rope pulses, no card |
| pulled straight to the flag, and the rope came back | 32 | 24 s | level 3, leg 3, gaze (8) | no ring, ghost hand, no card |
| pinched the coil and let go | 14 | 19 s | level 3, leg 2, hands (5) | coil pulses, no card |
| no flag to go to, and does not know what to do | 8 | 16 s | level 8, leg 4, gaze (8) | no cue, no card |
| pinched for a rope at a ledge and got lift | 5 | 14 s | level 5, leg 4, hands (3) | no cue, no card |
| let go half way | 13 | 12 s | level 4, leg 4, hands (2) | ghost hand, no card |
| a rope is in the way and is marked | 14 | 9 s | level 1, leg 2, hands (7) | a rope pulses, no card |
| dragged from ledge to ledge instead of a short pinch on one | 19 | 8 s | level 3, leg 1, gaze (19) | ghost palm, no card |
| pinched for a rope at a ledge and got nothing | 3 | 6 s | level 3, leg 1, gaze (3) | no cue, no card |
| has tried everything in sight and does not know what to do | 3 | 5 s | level 8, leg 3, hands (3) | no cue, no card |
| took the palm away with somebody on it | 8 | 0 s | level 8, leg 4, hands (8) | no cue, no card |
