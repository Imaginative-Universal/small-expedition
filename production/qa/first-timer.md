# A first-timer's climb

Written by `bash tools/studio/film.sh first` on 2026-12-24 14:28:56, game build `game-65d993699ae5`. 16 simulated new players (8 by hand, 8 by gaze), each through all expeditions in order; 128 of 128 climbs finished within 420 s.

**A model, not people.** The player knows no page and sees only ledges in sight, the flag, the ring and colour of the rope, the cue and the cards. How fast they learn is assumed (`film/Newcomer.kt`, top). It shows where the game leaves a newcomer without an answer; how real people read a picture it cannot show.
Lost: mean time on the leg, less the time of a careful player who knows the way. Cost: seconds from the mistake until the next try or until the party got on, all players together.

## The worst three

1. **3 A Helping Hand, leg 3**: gaze 98 s lost on average, slowest 302 s, 0 of 8 gave up; hands -1 s lost.
   - 40 times: has tried everything in sight and does not know what to do. The game showed: no cue, no card.
   - 31 times: tried ledge after ledge, none was good. The game showed: no ring, no cue, no card.
   - 6 times: pulled straight to the flag, and the rope came back. The game showed: no ring, rope at its end, no cue, no card.
2. **8 The Seventh Climber, leg 4**: gaze 70 s lost on average, slowest 92 s; hands 68 s, slowest 98 s; 0 of 16 gave up.
   - 58 times: no flag to go to, and does not know what to do. The game showed: no cue, no card.
   - 6 times: pinched for a rope at a ledge and got lift (a climber). The game showed: no cue, no card.
3. **6 The Icefall, leg 3**: hands 39 s lost on average, slowest 81 s; gaze 26 s, slowest 60 s; 0 of 16 gave up.
   - 39 times: a rope pulses, to be taken back (on ice that is part of the way).

<!-- causes: kept by the next run -->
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
| 3 A Helping Hand, leg 3, gaze | 98 s | 92 s | 11 s | 302 s | 0/8 | has tried everything in sight and does not know what to do | 40 | 493 s | no cue, no card |
| 8 The Seventh Climber, leg 4, gaze | 70 s | 92 s | 18 s | 92 s | 0/8 | no flag to go to, and does not know what to do | 27 | 105 s | no cue, no card |
| 8 The Seventh Climber, leg 4, hands | 68 s | 89 s | 22 s | 98 s | 0/8 | no flag to go to, and does not know what to do | 31 | 127 s | no cue, no card |
| 6 The Icefall, leg 3, hands | 39 s | 75 s | 35 s | 81 s | 0/8 | a rope is in the way and is marked | 18 | 32 s | a rope pulses, no card |
| 8 The Seventh Climber, leg 2, hands | 33 s | 38 s | 23 s | 103 s | 0/8 | a rope is in the way and is marked | 13 | 19 s | a rope pulses, no card |
| 3 A Helping Hand, leg 2, gaze | 31 s | 29 s | 17 s | 89 s | 0/8 | has tried everything in sight and does not know what to do | 8 | 68 s | no cue, no card |
| 1 First Rope, leg 2, hands | 31 s | 49 s | 14 s | 51 s | 0/8 | pinched the pulsing rope, and nothing came of it | 8 | 26 s | nothing, no cue, no card |
| 1 First Rope, leg 2, gaze | 30 s | 45 s | 12 s | 48 s | 0/8 | tied a red rope straight to the flag | 8 | 9 s | ring lit, rope red, a rope pulses, no card |
| 5 The Night Climb, leg 2, gaze | 28 s | 40 s | 12 s | 48 s | 0/8 | tried ledge after ledge, none was good | 2 | 5 s | ring lit, rope red, no cue, no card |
| 5 The Night Climb, leg 4, gaze | 26 s | 36 s | 9 s | 70 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 3, gaze | 26 s | 57 s | 27 s | 60 s | 0/8 | a rope is in the way and is marked | 21 | 28 s | a rope pulses, no card |
| 5 The Night Climb, leg 2, hands | 26 s | 43 s | 17 s | 49 s | 0/8 | tried ledge after ledge, none was good | 6 | 15 s | no ring, rope red, no cue, no card |
| 5 The Night Climb, leg 4, hands | 24 s | 29 s | 12 s | 56 s | 0/8 | let go half way | 2 | 6 s | no cue, no card |
| 4 The Windy Ridge, leg 4, gaze | 23 s | 31 s | 5 s | 34 s | 0/8 | pinched for a rope at a ledge and got lift | 4 | 31 s | no cue, no card |
| 4 The Windy Ridge, leg 2, hands | 23 s | 37 s | 14 s | 38 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 2, gaze | 21 s | 33 s | 11 s | 33 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 2, hands | 20 s | 34 s | 16 s | 45 s | 0/8 | let go half way | 1 | 2 s | coil pulses, no card |
| 5 The Night Climb, leg 5, gaze | 19 s | 51 s | 14 s | 53 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 2, gaze | 19 s | 40 s | 20 s | 49 s | 0/8 | somebody falls | 2 | 11 s | no cue, no card |
| 6 The Icefall, leg 2, hands | 18 s | 38 s | 19 s | 42 s | 0/8 | pulled straight to the flag, and the rope came back | 6 | 16 s | no ring, no cue, no card |
| 2 The Long Way Down, leg 3, hands | 18 s | 28 s | 11 s | 33 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 3, hands | 17 s | 39 s | 22 s | 41 s | 0/8 | pinched for a rope at a ledge and got lift | 1 | 3 s | no cue, no card |
| 2 The Long Way Down, leg 3, gaze | 17 s | 25 s | 9 s | 26 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 4, hands | 16 s | 26 s | 8 s | 36 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 3, gaze | 15 s | 31 s | 15 s | 32 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 5, hands | 15 s | 40 s | 18 s | 41 s | 0/8 | no flag to go to, and does not know what to do | 1 | 0 s | no cue, no card |
| 4 The Windy Ridge, leg 5, hands | 14 s | 23 s | 7 s | 24 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 1, hands | 13 s | 32 s | 19 s | 39 s | 0/8 | pulled straight to the flag, and the rope came back | 8 | 18 s | no ring, coil pulses, no card |
| 6 The Icefall, leg 2, gaze | 13 s | 29 s | 17 s | 32 s | 0/8 | a rope is in the way and is marked | 15 | 12 s | a rope pulses, no card |
| 7 The Heavy Load, leg 5, hands | 13 s | 23 s | 9 s | 24 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 2, hands | 11 s | 21 s | 10 s | 23 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 5, gaze | 11 s | 19 s | 8 s | 19 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 4, hands | 9 s | 21 s | 12 s | 23 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 1, gaze | 9 s | 18 s | 7 s | 26 s | 0/8 | dragged from ledge to ledge instead of a short pinch on one | 27 | 36 s | ghost palm, no card |
| 7 The Heavy Load, leg 3, gaze | 9 s | 19 s | 10 s | 21 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 2, gaze | 9 s | 15 s | 6 s | 19 s | 0/8 | let go half way | 1 | 3 s | no cue, no card |
| 4 The Windy Ridge, leg 6, gaze | 9 s | 24 s | 15 s | 36 s | 0/8 | somebody falls | 6 | 29 s | no cue, no card |
| 7 The Heavy Load, leg 3, hands | 8 s | 22 s | 14 s | 24 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 3, hands | 8 s | 13 s | 5 s | 14 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 6, hands | 8 s | 42 s | 27 s | 48 s | 0/8 | somebody falls | 8 | 75 s | no cue, no card |
| 5 The Night Climb, leg 3, gaze | 8 s | 12 s | 4 s | 12 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 4, gaze | 8 s | 19 s | 11 s | 22 s | 0/8 | nothing | 0 | 0 s | - |
| 6 The Icefall, leg 1, gaze | 8 s | 24 s | 16 s | 26 s | 0/8 | a rope is in the way and is marked | 8 | 11 s | a rope pulses, no card |
| 7 The Heavy Load, leg 4, gaze | 7 s | 12 s | 5 s | 14 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 2, hands | 7 s | 12 s | 6 s | 21 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 4, hands | 7 s | 14 s | 7 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 5, gaze | 7 s | 14 s | 11 s | 47 s | 0/8 | somebody falls | 1 | 4 s | no cue, no card |
| 4 The Windy Ridge, leg 3, hands | 6 s | 14 s | 8 s | 15 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 2, gaze | 5 s | 10 s | 5 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 1, gaze | 4 s | 11 s | 8 s | 18 s | 0/8 | nothing | 0 | 0 s | - |
| 1 First Rope, leg 1, hands | 3 s | 9 s | 8 s | 18 s | 0/8 | pinched the coil and let go | 5 | 8 s | coil pulses, no card |
| 4 The Windy Ridge, leg 3, gaze | 3 s | 13 s | 9 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, hands | 3 s | 10 s | 8 s | 17 s | 0/8 | nothing | 0 | 0 s | - |
| 4 The Windy Ridge, leg 1, gaze | 3 s | 10 s | 7 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 8 The Seventh Climber, leg 1, hands | 2 s | 12 s | 9 s | 13 s | 0/8 | nothing | 0 | 0 s | - |
| 7 The Heavy Load, leg 1, gaze | 2 s | 9 s | 7 s | 13 s | 0/8 | let go half way | 1 | 3 s | coil pulses, no card |
| 1 First Rope, leg 1, gaze | 2 s | 7 s | 7 s | 12 s | 0/8 | pinched the coil and let go | 5 | 9 s | coil pulses, no card |
| 4 The Windy Ridge, leg 1, hands | 2 s | 11 s | 9 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 1, gaze | 2 s | 9 s | 6 s | 9 s | 0/8 | nothing | 0 | 0 s | - |
| 5 The Night Climb, leg 1, hands | 2 s | 9 s | 7 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 2 The Long Way Down, leg 1, gaze | 1 s | 8 s | 8 s | 12 s | 0/8 | let go half way | 1 | 3 s | coil pulses, no card |
| 2 The Long Way Down, leg 1, hands | 1 s | 10 s | 9 s | 11 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 3, hands | -1 s | 10 s | 10 s | 10 s | 0/8 | nothing | 0 | 0 s | - |
| 3 A Helping Hand, leg 1, hands | -1 s | 5 s | 6 s | 5 s | 0/8 | nothing | 0 | 0 s | - |

## Mistakes over all levels

| What | Times | Cost | Most often on | The game showed |
|---|---|---|---|---|
| has tried everything in sight and does not know what to do | 48 | 561 s | level 3, leg 3, gaze (40) | no cue, no card |
| no flag to go to, and does not know what to do | 61 | 234 s | level 8, leg 4, hands (31) | no cue, no card |
| tried ledge after ledge, none was good | 64 | 154 s | level 3, leg 3, gaze (31) | no ring, no cue, no card |
| a rope is in the way and is marked | 135 | 145 s | level 6, leg 3, gaze (21) | a rope pulses, no card |
| somebody falls | 18 | 120 s | level 4, leg 6, hands (8) | no cue, no card |
| pinched for a rope at a ledge and got lift | 12 | 80 s | level 8, leg 4, gaze (6) | no cue, no card |
| let go half way | 23 | 59 s | level 3, leg 2, gaze (5) | no cue, no card |
| pulled straight to the flag, and the rope came back | 23 | 57 s | level 6, leg 1, hands (8) | no ring, no cue, no card |
| dragged from ledge to ledge instead of a short pinch on one | 27 | 36 s | level 3, leg 1, gaze (27) | ghost palm, no card |
| pulled to a ledge, and the rope came back | 9 | 34 s | level 3, leg 3, gaze (5) | no ring, no cue, no card |
| pinched the pulsing rope, and nothing came of it | 16 | 26 s | level 1, leg 2, hands (8) | hold, a rope pulses, no card |
| pinched the coil and let go | 10 | 17 s | level 1, leg 1, hands (5) | coil pulses, no card |
| tied a red rope straight to the flag | 15 | 10 s | level 1, leg 2, gaze (8) | ring lit, rope red, a rope pulses, no card |
| pinched for a rope at a ledge and got nothing | 1 | 4 s | level 8, leg 2, hands (1) | no cue, no card |
| pulled at the pulsing rope, and it stayed | 4 | 2 s | level 8, leg 4, hands (4) | hold, a rope pulses, no card |
| the ice falls with somebody on it | 1 | 0 s | level 8, leg 2, hands (1) | ghost hand, no card |
| took the palm away with somebody on it | 2 | 0 s | level 8, leg 4, hands (2) | no cue, no card |
| moved the palm before anybody had stepped on | 2 | 0 s | level 3, leg 2, hands (2) | ghost palm, no card |
| the carved hand did not set them down | 3 | 0 s | level 8, leg 4, gaze (3) | no cue, no card |
