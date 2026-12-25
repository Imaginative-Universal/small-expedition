# A first-timer's climb

Written by `bash tools/studio/film.sh first` on 2026-12-24 21:42:50, game build `game-3da89c056090`. 16 simulated new players (8 by hand, 8 by gaze), each through all expeditions in order; 128 of 128 climbs finished within 420 s.

**A model, not people.** The player knows no page and sees only ledges in sight, the flag, the ring and colour of the rope, the cue and the cards. How fast they learn is assumed (`film/Newcomer.kt`, top). It shows where the game leaves a newcomer without an answer; how real people read a picture it cannot show.
Lost: mean time on the leg, less the time of a careful player who knows the way. Cost: seconds from the mistake until the next try or until the party got on, all players together.

## The worst three

1. **5 The Night Climb, leg 4**: gaze 36 s lost on average, slowest 52 s, 0 of 8 gave up; hands 28 s lost on average, slowest 53 s, 0 of 8 gave up.
   - 1 times: let go half way. The game showed: no cue, no card.
2. **8 The Seventh Climber, leg 3**: gaze 24 s lost on average, slowest 36 s, 0 of 8 gave up; hands 18 s lost on average, slowest 40 s, 0 of 8 gave up.
   - 16 times: tried ledge after ledge, none was good. The game showed: ring lit, rope red, no cue, no card.
   - 2 times: has tried everything in sight and does not know what to do. The game showed: no cue, no card.
3. **5 The Night Climb, leg 2**: hands 23 s lost on average, slowest 33 s, 0 of 8 gave up; gaze 22 s lost on average, slowest 31 s, 0 of 8 gave up.
   - 1 times: let go half way. The game showed: ghost hand, no card.
   - 1 times: a rope is in the way and is marked. The game showed: a rope pulses, no card.
   - 1 times: tied a red rope straight to the flag. The game showed: ring lit, rope red, a rope pulses, no card.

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
| 5 The Night Climb, leg 4, gaze | 36 s | 49 s | 14 s | 52 s | 0/8 | let go half way | 1 | 4 s | no cue, no card |
| 5 The Night Climb, leg 4, hands | 28 s | 48 s | 19 s | 53 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 3, gaze | 24 s | 36 s | 11 s | 36 s | 0/8 | tried ledge after ledge, none was good | 8 | 43 s | ring lit, rope red, no cue, no card |
| 5 The Night Climb, leg 2, hands | 23 s | 32 s | 9 s | 33 s | 0/8 | let go half way | 1 | 1 s | ghost hand, no card |
| 5 The Night Climb, leg 2, gaze | 22 s | 29 s | 7 s | 31 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 3, hands | 18 s | 39 s | 21 s | 40 s | 0/8 | tried ledge after ledge, none was good | 8 | 27 s | ring lit, rope red, no cue, no card |
| 6 The Icefall, leg 2, hands | 17 s | 38 s | 22 s | 40 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 16 | 21 s | a rope pulses, no card |
| 1 First Rope, leg 2, gaze | 17 s | 26 s | 10 s | 31 s | 0/8 | pinched the pulsing rope, and nothing came of it | 5 | 17 s | hold, no cue, no card |
| 1 First Rope, leg 2, hands | 16 s | 29 s | 13 s | 30 s | 0/8 | pinched the pulsing rope, and nothing came of it | 7 | 26 s | nothing, no cue, no card |
| 8 The Seventh Climber, leg 2, gaze | 16 s | 29 s | 12 s | 30 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 10 s | a rope pulses, no card |
| 5 The Night Climb, leg 3, gaze | 13 s | 16 s | 3 s | 17 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 2, hands | 13 s | 29 s | 16 s | 30 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 4 The Windy Ridge, leg 4, hands | 12 s | 24 s | 11 s | 25 s | 0/8 | somebody falls | 8 | 39 s | no cue, no card |
| 6 The Icefall, leg 3, hands | 12 s | 31 s | 19 s | 33 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 10 s | a rope pulses, no card |
| 2 The Long Way Down, leg 2, hands | 11 s | 15 s | 5 s | 19 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 3, gaze | 11 s | 25 s | 15 s | 31 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 9 | 11 s | a rope pulses, no card |
| 4 The Windy Ridge, leg 4, gaze | 10 s | 22 s | 12 s | 23 s | 0/8 | somebody falls | 8 | 40 s | no cue, no card |
| 2 The Long Way Down, leg 2, gaze | 10 s | 14 s | 4 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 1, hands | 10 s | 25 s | 15 s | 26 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 10 s | a rope pulses, no card |
| 5 The Night Climb, leg 3, hands | 9 s | 13 s | 4 s | 19 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 2, gaze | 9 s | 23 s | 16 s | 33 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 11 | 15 s | a rope pulses, no card |
| 3 A Helping Hand, leg 1, gaze | 9 s | 18 s | 8 s | 26 s | 0/8 | dragged from ledge to ledge instead of a short pinch on one | 27 | 36 s | ghost palm, no card |
| 4 The Windy Ridge, leg 2, gaze | 8 s | 14 s | 6 s | 14 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 1, gaze | 8 s | 21 s | 12 s | 23 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 3 A Helping Hand, leg 2, gaze | 8 s | 24 s | 16 s | 29 s | 0/8 | pinched the coil and let go | 2 | 6 s | no cue, no card |
| 4 The Windy Ridge, leg 2, hands | 8 s | 15 s | 7 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 2, gaze | 8 s | 14 s | 6 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 2, hands | 7 s | 19 s | 11 s | 20 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 3, gaze | 7 s | 18 s | 11 s | 19 s | 0/8 | pulled straight to the flag, and the rope came back | 9 | 26 s | no ring, rope at its end, no cue, no card |
| 2 The Long Way Down, leg 4, gaze | 6 s | 14 s | 7 s | 15 s | 0/8 | let go half way | 1 | 1 s | ghost hand, no card |
| 4 The Windy Ridge, leg 3, gaze | 6 s | 11 s | 5 s | 12 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 4, hands | 6 s | 14 s | 9 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 3, gaze | 6 s | 12 s | 6 s | 12 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 3, hands | 5 s | 13 s | 8 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 3, hands | 5 s | 18 s | 10 s | 19 s | 0/8 | no flag to go to, and does not know what to do | 2 | 6 s | no cue, no card |
| 2 The Long Way Down, leg 3, hands | 4 s | 13 s | 9 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 1, hands | 3 s | 9 s | 7 s | 19 s | 0/8 | a rope is in the way and is marked | 1 | 1 s | a rope pulses, no card |
| 5 The Night Climb, leg 1, gaze | 3 s | 9 s | 5 s | 10 s | 0/8 | let go half way | 1 | 2 s | coil pulses, no card |
| 4 The Windy Ridge, leg 1, hands | 2 s | 12 s | 10 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 1, gaze | 2 s | 11 s | 8 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 1, hands | 2 s | 7 s | 6 s | 10 s | 0/8 | pinched the coil and let go | 3 | 1 s | ghost hand, no card |
| 8 The Seventh Climber, leg 1, hands | 2 s | 8 s | 6 s | 8 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 1, gaze | 2 s | 4 s | 4 s | 8 s | 0/8 | pinched the coil and let go | 5 | 8 s | coil pulses, no card |
| 8 The Seventh Climber, leg 1, gaze | 1 s | 7 s | 5 s | 7 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 3, gaze | 1 s | 10 s | 9 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 2, hands | 1 s | 16 s | 16 s | 17 s | 0/8 | pinched the coil and let go | 5 | 7 s | coil pulses, no card |
| 1 First Rope, leg 1, hands | 0 s | 7 s | 6 s | 7 s | 0/8 | nothing | 0 | 0 s | - |
| 1 First Rope, leg 1, gaze | 0 s | 5 s | 5 s | 6 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 4, hands | 0 s | 25 s | 24 s | 27 s | 0/8 | somebody falls | 8 | 34 s | no cue, no card |
| 7 The Heavy Load, leg 1, hands | -0 s | 10 s | 10 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, gaze | -1 s | 8 s | 9 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 1, hands | -1 s | 5 s | 6 s | 6 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 3, hands | -1 s | 10 s | 11 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 4, gaze | -3 s | 17 s | 20 s | 20 s | 0/8 | somebody falls | 6 | 43 s | no cue, no card |

## Mistakes over all levels

| What | Times | Cost | Most often on | The game showed |
|---|---|---|---|---|
| somebody falls | 30 | 156 s | level 4, leg 4, hands (8) | no cue, no card |
| a rope pulses, to be taken back (on ice that is part of the way) | 76 | 101 s | level 6, leg 2, hands (16) | a rope pulses, no card |
| tried ledge after ledge, none was good | 19 | 73 s | level 8, leg 3, hands (8) | ring lit, rope red, no cue, no card |
| pinched the pulsing rope, and nothing came of it | 12 | 43 s | level 1, leg 2, hands (7) | nothing, no cue, no card |
| pulled straight to the flag, and the rope came back | 30 | 39 s | level 3, leg 3, gaze (9) | no ring, ghost hand, no card |
| dragged from ledge to ledge instead of a short pinch on one | 27 | 36 s | level 3, leg 1, gaze (27) | ghost palm, no card |
| pinched the coil and let go | 15 | 22 s | level 3, leg 2, hands (5) | coil pulses, no card |
| no flag to go to, and does not know what to do | 10 | 20 s | level 8, leg 4, gaze (8) | no cue, no card |
| tied a red rope straight to the flag | 16 | 16 s | level 1, leg 2, hands (7) | ring lit, rope red, a rope pulses, no card |
| let go half way | 9 | 12 s | level 5, leg 2, hands (1) | ghost hand, no card |
| a rope is in the way and is marked | 16 | 11 s | level 1, leg 2, hands (7) | a rope pulses, no card |
| has tried everything in sight and does not know what to do | 2 | 3 s | level 8, leg 3, hands (1) | no cue, no card |
| pulled to a ledge, and the rope came back | 2 | 3 s | level 3, leg 3, gaze (1) | no ring, ghost palm, no card |
| took the palm away with somebody on it | 8 | 0 s | level 8, leg 4, hands (8) | no cue, no card |
