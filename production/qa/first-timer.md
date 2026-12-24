# A first-timer's climb

Written by `bash tools/studio/film.sh first` on 2026-12-24 15:39:49, game build `game-c5d517ae38b9`. 16 simulated new players (8 by hand, 8 by gaze), each through all expeditions in order; 128 of 128 climbs finished within 420 s.

**A model, not people.** The player knows no page and sees only ledges in sight, the flag, the ring and colour of the rope, the cue and the cards. How fast they learn is assumed (`film/Newcomer.kt`, top). It shows where the game leaves a newcomer without an answer; how real people read a picture it cannot show.
Lost: mean time on the leg, less the time of a careful player who knows the way. Cost: seconds from the mistake until the next try or until the party got on, all players together.

## The worst three

1. **1 First Rope, leg 2**: hands 29 s lost on average, slowest 47 s, 0 of 8 gave up; gaze 28 s lost on average, slowest 44 s, 0 of 8 gave up.
   - 16 times: pinched the pulsing rope, and nothing came of it. The game showed: hold, a rope pulses, no card.
   - 16 times: a rope is in the way and is marked. The game showed: a rope pulses, no card.
   - 15 times: tied a red rope straight to the flag. The game showed: ring lit, rope red, a rope pulses, no card.
2. **5 The Night Climb, leg 4**: hands 28 s lost on average, slowest 59 s, 0 of 8 gave up; gaze 21 s lost on average, slowest 40 s, 0 of 8 gave up.
   - 5 times: a rope is in the way and is marked. The game showed: a rope pulses, no card.
   - 1 times: let go half way. The game showed: no cue, no card.
3. **5 The Night Climb, leg 2**: hands 27 s lost on average, slowest 48 s, 0 of 8 gave up; gaze 23 s lost on average, slowest 38 s, 0 of 8 gave up.
   - 9 times: tried ledge after ledge, none was good. The game showed: no ring, rope red, no cue, no card.
   - 2 times: let go half way. The game showed: no cue, no card.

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
| 1 First Rope, leg 2, hands | 29 s | 45 s | 12 s | 47 s | 0/8 | pinched the pulsing rope, and nothing came of it | 8 | 26 s | nothing, no cue, no card |
| 5 The Night Climb, leg 4, hands | 28 s | 43 s | 11 s | 59 s | 0/8 | a rope is in the way and is marked | 3 | 4 s | a rope pulses, no card |
| 1 First Rope, leg 2, gaze | 28 s | 41 s | 11 s | 44 s | 0/8 | tied a red rope straight to the flag | 8 | 9 s | ring lit, rope red, a rope pulses, no card |
| 5 The Night Climb, leg 2, hands | 27 s | 42 s | 16 s | 48 s | 0/8 | tried ledge after ledge, none was good | 8 | 21 s | no ring, rope red, no cue, no card |
| 6 The Icefall, leg 3, gaze | 26 s | 40 s | 22 s | 112 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 20 | 28 s | a rope pulses, no card |
| 8 The Seventh Climber, leg 3, hands | 24 s | 34 s | 17 s | 80 s | 0/8 | has tried everything in sight and does not know what to do | 1 | 5 s | no cue, no card |
| 4 The Windy Ridge, leg 2, hands | 24 s | 37 s | 15 s | 59 s | 0/8 | tried ledge after ledge, none was good | 3 | 8 s | no ring, rope red, no cue, no card |
| 8 The Seventh Climber, leg 3, gaze | 23 s | 28 s | 10 s | 59 s | 0/8 | somebody falls | 1 | 1 s | ghost hand, no card |
| 5 The Night Climb, leg 2, gaze | 23 s | 34 s | 11 s | 38 s | 0/8 | let go half way | 1 | 2 s | no cue, no card |
| 3 A Helping Hand, leg 3, gaze | 23 s | 34 s | 11 s | 38 s | 0/8 | has tried everything in sight and does not know what to do | 8 | 43 s | no cue, no card |
| 4 The Windy Ridge, leg 2, gaze | 22 s | 34 s | 12 s | 45 s | 0/8 | has tried everything in sight and does not know what to do | 1 | 7 s | no cue, no card |
| 3 A Helping Hand, leg 2, hands | 22 s | 34 s | 16 s | 57 s | 0/8 | let go half way | 1 | 2 s | coil pulses, no card |
| 5 The Night Climb, leg 4, gaze | 21 s | 25 s | 8 s | 40 s | 0/8 | a rope is in the way and is marked | 2 | 3 s | a rope pulses, no card |
| 6 The Icefall, leg 3, hands | 21 s | 51 s | 30 s | 58 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 17 | 24 s | a rope pulses, no card |
| 5 The Night Climb, leg 5, gaze | 18 s | 37 s | 12 s | 40 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 2, hands | 17 s | 37 s | 19 s | 39 s | 0/8 | pulled straight to the flag, and the rope came back | 8 | 22 s | no ring, no cue, no card |
| 2 The Long Way Down, leg 3, gaze | 16 s | 25 s | 9 s | 25 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 3, hands | 15 s | 27 s | 12 s | 30 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 3, hands | 14 s | 18 s | 5 s | 32 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 2, gaze | 14 s | 26 s | 16 s | 45 s | 0/8 | tried ledge after ledge, none was good | 10 | 24 s | no ring, rope red, coil pulses, no card |
| 8 The Seventh Climber, leg 2, hands | 13 s | 35 s | 22 s | 48 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 12 s | a rope pulses, no card |
| 6 The Icefall, leg 1, hands | 13 s | 29 s | 16 s | 36 s | 0/8 | pulled straight to the flag, and the rope came back | 8 | 18 s | no ring, coil pulses, no card |
| 7 The Heavy Load, leg 5, hands | 13 s | 26 s | 13 s | 30 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 5, gaze | 12 s | 22 s | 10 s | 24 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 2, gaze | 11 s | 26 s | 15 s | 28 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 12 | 11 s | a rope pulses, no card |
| 4 The Windy Ridge, leg 6, hands | 9 s | 24 s | 15 s | 38 s | 0/8 | somebody falls | 7 | 35 s | no cue, no card |
| 7 The Heavy Load, leg 4, hands | 9 s | 14 s | 6 s | 18 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 3, gaze | 9 s | 14 s | 4 s | 14 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 1, gaze | 9 s | 18 s | 7 s | 26 s | 0/8 | dragged from ledge to ledge instead of a short pinch on one | 27 | 36 s | ghost palm, no card |
| 7 The Heavy Load, leg 4, gaze | 8 s | 13 s | 5 s | 14 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 2, gaze | 8 s | 27 s | 20 s | 37 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 10 s | a rope pulses, no card |
| 7 The Heavy Load, leg 2, gaze | 8 s | 13 s | 6 s | 18 s | 0/8 | let go half way | 2 | 5 s | no cue, no card |
| 6 The Icefall, leg 1, gaze | 7 s | 21 s | 13 s | 22 s | 0/8 | a rope pulses, to be taken back (on ice that is part of the way) | 8 | 11 s | a rope pulses, no card |
| 4 The Windy Ridge, leg 6, gaze | 7 s | 13 s | 8 s | 28 s | 0/8 | let go half way | 2 | 5 s | no cue, no card |
| 7 The Heavy Load, leg 2, hands | 7 s | 17 s | 10 s | 18 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 5, hands | 7 s | 36 s | 16 s | 42 s | 0/8 | let go half way | 1 | 3 s | no cue, no card |
| 2 The Long Way Down, leg 4, gaze | 6 s | 14 s | 8 s | 16 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 2, hands | 6 s | 10 s | 5 s | 20 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 5, hands | 6 s | 17 s | 11 s | 19 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 4, hands | 6 s | 17 s | 10 s | 18 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 4, gaze | 6 s | 10 s | 5 s | 18 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 4, hands | 5 s | 12 s | 7 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 4, gaze | 4 s | 18 s | 13 s | 18 s | 0/8 | no flag to go to, and does not know what to do | 8 | 15 s | no cue, no card |
| 2 The Long Way Down, leg 2, gaze | 4 s | 8 s | 4 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 5, gaze | 3 s | 14 s | 11 s | 16 s | 0/8 | somebody falls | 1 | 8 s | no cue, no card |
| 5 The Night Climb, leg 1, gaze | 3 s | 8 s | 5 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 1 First Rope, leg 1, hands | 3 s | 7 s | 6 s | 16 s | 0/8 | pinched the coil and let go | 5 | 8 s | coil pulses, no card |
| 8 The Seventh Climber, leg 1, gaze | 3 s | 8 s | 6 s | 17 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 3, hands | 2 s | 10 s | 9 s | 15 s | 0/8 | let go half way | 1 | 2 s | no cue, no card |
| 1 First Rope, leg 1, gaze | 2 s | 6 s | 5 s | 11 s | 0/8 | pinched the coil and let go | 5 | 9 s | coil pulses, no card |
| 8 The Seventh Climber, leg 1, hands | 2 s | 10 s | 8 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, hands | 2 s | 8 s | 6 s | 8 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 1, hands | 2 s | 9 s | 7 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 1, hands | 2 s | 7 s | 5 s | 8 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 3, gaze | 2 s | 7 s | 5 s | 7 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 1, gaze | 1 s | 7 s | 6 s | 8 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, gaze | 1 s | 7 s | 5 s | 8 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 1, gaze | 1 s | 6 s | 6 s | 11 s | 0/8 | let go half way | 1 | 3 s | coil pulses, no card |
| 2 The Long Way Down, leg 1, hands | 1 s | 8 s | 7 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 3, hands | 0 s | 8 s | 8 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 3, gaze | -0 s | 10 s | 10 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 3, hands | -1 s | 10 s | 10 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 1, hands | -1 s | 5 s | 6 s | 5 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 4, hands | -6 s | 21 s | 27 s | 22 s | 0/8 | took the palm away with somebody on it | 8 | 0 s | no cue, no card |

## Mistakes over all levels

| What | Times | Cost | Most often on | The game showed |
|---|---|---|---|---|
| a rope pulses, to be taken back (on ice that is part of the way) | 96 | 119 s | level 6, leg 3, gaze (20) | a rope pulses, no card |
| tried ledge after ledge, none was good | 46 | 103 s | level 3, leg 2, gaze (10) | no ring, rope red, no cue, no card |
| has tried everything in sight and does not know what to do | 14 | 75 s | level 3, leg 3, gaze (8) | no cue, no card |
| pulled straight to the flag, and the rope came back | 24 | 63 s | level 6, leg 1, hands (8) | no ring, coil pulses, no card |
| let go half way | 24 | 59 s | level 8, leg 2, hands (2) | no cue, no card |
| somebody falls | 13 | 58 s | level 4, leg 6, hands (7) | no cue, no card |
| dragged from ledge to ledge instead of a short pinch on one | 27 | 36 s | level 3, leg 1, gaze (27) | ghost palm, no card |
| pulled to a ledge, and the rope came back | 8 | 28 s | level 3, leg 3, gaze (6) | no ring, no cue, no card |
| pinched the pulsing rope, and nothing came of it | 16 | 26 s | level 1, leg 2, hands (8) | hold, a rope pulses, no card |
| a rope is in the way and is marked | 21 | 17 s | level 1, leg 2, hands (8) | a rope pulses, no card |
| pinched the coil and let go | 10 | 17 s | level 1, leg 1, hands (5) | coil pulses, no card |
| no flag to go to, and does not know what to do | 8 | 15 s | level 8, leg 4, gaze (8) | no cue, no card |
| tied a red rope straight to the flag | 15 | 10 s | level 1, leg 2, gaze (8) | ring lit, rope red, a rope pulses, no card |
| pinched for a rope at a ledge and got nothing | 1 | 5 s | level 8, leg 3, hands (1) | no cue, no card |
| pulled at the pulsing rope, and it stayed | 1 | 1 s | level 6, leg 2, hands (1) | pull, a rope pulses, no card |
| took the palm away with somebody on it | 8 | 0 s | level 8, leg 4, hands (8) | no cue, no card |
| the ice falls with somebody on it | 4 | 0 s | level 6, leg 3, hands (1) | no cue, no card |
| moved the palm before anybody had stepped on | 3 | 0 s | level 3, leg 2, hands (3) | ghost palm, no card |
