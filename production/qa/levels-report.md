# Every expedition and Free Climb, played by the film studio's bot

Every row was played anew on 2026-12-25, 04:41 to 05:04, by the rules lane, on the tree of 04:40: commit 588a024 with the working copy's rules for the fourth review (used and refused ropes, ring, calm, first light) and whatever `figure/` and `terrain/` had uncommitted then. The new field of expedition 2 and the notch of 6 (terrain, 04:52) are not in it. 200 made-up rooms a row in the expeditions and 200 mountains a row in Free Climb, in the real rock. The bot is `film/Bot.kt`; its three skills are described there. Output as printed: `production/qa/bots/2026-12-25-200-rooms-b.txt`; the run before these rules: `2026-12-25-200-rooms.txt`. To repeat: `BOT_ROOMS=200 BOT_SEEDS=200 ONLY="sim levels terrain figure film bots" SIM_OUT=bots bash tools/studio/simtest.sh bots.BotsTest`.

Expedition 2, levels lane: the meadow moved under the rib. Of 200 people who look and pinch with the hand in the lap (`tools/studio/first-rope.sh`, LEVELS=2 WAYS=Lap) 7 now tie the first rope to the rib, 29 before, and 2 drive a peg.

**Result: 9,600 of 9,600 climbs won in the expeditions, 4,800 of 4,800 in Free Climb. Nobody missing at a summit, nobody lost to dusk, no hands empty for more than 10 s.** These are simulated players on the PC, not people and not the headset.

- *Nothing offered*: the longest stretch in the worst room in which the game offers nothing to do. *Hands empty*: the same, also counting time in which it only shows something. *Over 10 s*: rooms where that was longer than 10 s.
- *Idle*: the longest stretch in the worst room without a pinch or an open palm, though something may be on offer that the bot leaves alone.
- *Hints*: on average, and the most in one room.

## The eight expeditions

| Level | Player | Way | Won | Time, median | Time, worst | Nothing offered | Hands empty | Over 10 s | Idle | Hints | Missing at the top |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 First Rope | careful | hands | 200/200 | 22 s | 23 s | 5.8 s | 5.8 s | 0 | 5 s | 1.0 (1) | 0 |
| 1 First Rope | careful | gaze | 200/200 | 19 s | 19 s | 6.0 s | 6.0 s | 0 | 5 s | 1.0 (1) | 0 |
| 1 First Rope | average | hands | 200/200 | 32 s | 32 s | 5.3 s | 5.3 s | 0 | 6 s | 3.0 (3) | 0 |
| 1 First Rope | average | gaze | 200/200 | 28 s | 42 s | 6.2 s | 6.2 s | 0 | 10 s | 3.1 (5) | 0 |
| 1 First Rope | clumsy | hands | 200/200 | 36 s | 40 s | 4.8 s | 4.8 s | 0 | 8 s | 3.0 (3) | 0 |
| 1 First Rope | clumsy | gaze | 200/200 | 37 s | 84 s | 6.2 s | 6.2 s | 0 | 11 s | 3.3 (6) | 0 |
| 2 The Long Way Down | careful | hands | 200/200 | 33 s | 35 s | 4.1 s | 4.1 s | 0 | 4 s | 0.0 (0) | 0 |
| 2 The Long Way Down | careful | gaze | 200/200 | 28 s | 28 s | 4.5 s | 4.5 s | 0 | 4 s | 0.0 (0) | 0 |
| 2 The Long Way Down | average | hands | 200/200 | 45 s | 55 s | 5.0 s | 5.0 s | 0 | 10 s | 0.0 (1) | 0 |
| 2 The Long Way Down | average | gaze | 200/200 | 41 s | 58 s | 6.4 s | 6.4 s | 0 | 11 s | 0.3 (3) | 0 |
| 2 The Long Way Down | clumsy | hands | 200/200 | 55 s | 70 s | 6.0 s | 6.0 s | 0 | 9 s | 0.5 (3) | 0 |
| 2 The Long Way Down | clumsy | gaze | 200/200 | 50 s | 121 s | 6.0 s | 6.0 s | 0 | 11 s | 0.9 (7) | 0 |
| 3 A Helping Hand | careful | hands | 200/200 | 36 s | 36 s | 4.4 s | 4.4 s | 0 | 6 s | 2.0 (2) | 0 |
| 3 A Helping Hand | careful | gaze | 200/200 | 39 s | 39 s | 4.6 s | 4.6 s | 0 | 7 s | 2.0 (2) | 0 |
| 3 A Helping Hand | average | hands | 200/200 | 39 s | 39 s | 4.4 s | 4.4 s | 0 | 6 s | 2.0 (2) | 0 |
| 3 A Helping Hand | average | gaze | 200/200 | 42 s | 48 s | 4.6 s | 4.6 s | 0 | 6 s | 2.1 (3) | 0 |
| 3 A Helping Hand | clumsy | hands | 200/200 | 47 s | 48 s | 4.0 s | 4.0 s | 0 | 11 s | 3.0 (3) | 0 |
| 3 A Helping Hand | clumsy | gaze | 200/200 | 51 s | 72 s | 4.6 s | 4.6 s | 0 | 14 s | 1.5 (3) | 0 |
| 4 The Windy Ridge | careful | hands | 200/200 | 39 s | 40 s | 4.6 s | 4.6 s | 0 | 5 s | 0.0 (0) | 0 |
| 4 The Windy Ridge | careful | gaze | 200/200 | 36 s | 36 s | 6.5 s | 6.5 s | 0 | 6 s | 0.0 (0) | 0 |
| 4 The Windy Ridge | average | hands | 200/200 | 51 s | 54 s | 6.6 s | 6.6 s | 0 | 11 s | 0.6 (1) | 0 |
| 4 The Windy Ridge | average | gaze | 200/200 | 43 s | 65 s | 6.5 s | 6.5 s | 0 | 10 s | 0.3 (2) | 0 |
| 4 The Windy Ridge | clumsy | hands | 200/200 | 87 s | 91 s | 6.6 s | 6.6 s | 0 | 26 s | 2.3 (3) | 0 |
| 4 The Windy Ridge | clumsy | gaze | 200/200 | 66 s | 136 s | 6.5 s | 6.5 s | 0 | 25 s | 2.2 (7) | 0 |
| 5 The Night Climb | careful | hands | 200/200 | 43 s | 44 s | 1.3 s | 7.1 s | 0 | 7 s | 0.0 (0) | 0 |
| 5 The Night Climb | careful | gaze | 200/200 | 34 s | 34 s | 1.3 s | 5.9 s | 0 | 5 s | 0.0 (0) | 0 |
| 5 The Night Climb | average | hands | 200/200 | 55 s | 58 s | 1.3 s | 6.4 s | 0 | 13 s | 1.1 (2) | 0 |
| 5 The Night Climb | average | gaze | 200/200 | 46 s | 61 s | 1.3 s | 7.2 s | 0 | 14 s | 1.6 (4) | 0 |
| 5 The Night Climb | clumsy | hands | 200/200 | 65 s | 70 s | 1.3 s | 7.8 s | 0 | 13 s | 1.2 (2) | 0 |
| 5 The Night Climb | clumsy | gaze | 200/200 | 59 s | 101 s | 1.2 s | 7.5 s | 0 | 15 s | 1.9 (6) | 0 |
| 6 The Icefall | careful | hands | 200/200 | 60 s | 61 s | 5.1 s | 5.1 s | 0 | 7 s | 0.0 (1) | 0 |
| 6 The Icefall | careful | gaze | 200/200 | 47 s | 47 s | 5.3 s | 5.3 s | 0 | 6 s | 0.0 (0) | 0 |
| 6 The Icefall | average | hands | 200/200 | 62 s | 63 s | 5.1 s | 5.1 s | 0 | 7 s | 0.1 (1) | 0 |
| 6 The Icefall | average | gaze | 200/200 | 50 s | 81 s | 5.3 s | 5.3 s | 0 | 20 s | 0.4 (3) | 0 |
| 6 The Icefall | clumsy | hands | 200/200 | 66 s | 72 s | 5.1 s | 5.1 s | 0 | 8 s | 0.2 (4) | 0 |
| 6 The Icefall | clumsy | gaze | 200/200 | 58 s | 134 s | 5.4 s | 5.4 s | 0 | 18 s | 1.3 (6) | 0 |
| 7 The Heavy Load | careful | hands | 200/200 | 35 s | 37 s | 6.4 s | 6.4 s | 0 | 6 s | 1.1 (2) | 0 |
| 7 The Heavy Load | careful | gaze | 200/200 | 27 s | 27 s | 6.6 s | 6.6 s | 0 | 6 s | 1.0 (1) | 0 |
| 7 The Heavy Load | average | hands | 200/200 | 38 s | 39 s | 6.4 s | 6.4 s | 0 | 6 s | 1.5 (2) | 0 |
| 7 The Heavy Load | average | gaze | 200/200 | 31 s | 66 s | 6.6 s | 6.6 s | 0 | 15 s | 1.2 (3) | 0 |
| 7 The Heavy Load | clumsy | hands | 200/200 | 43 s | 48 s | 6.4 s | 6.4 s | 0 | 7 s | 1.0 (2) | 0 |
| 7 The Heavy Load | clumsy | gaze | 200/200 | 40 s | 93 s | 6.6 s | 6.6 s | 0 | 15 s | 2.5 (9) | 0 |
| 8 The Seventh Climber | careful | hands | 200/200 | 61 s | 64 s | 5.1 s | 5.1 s | 0 | 7 s | 3.0 (3) | 0 |
| 8 The Seventh Climber | careful | gaze | 200/200 | 50 s | 50 s | 5.1 s | 5.1 s | 0 | 6 s | 3.0 (3) | 0 |
| 8 The Seventh Climber | average | hands | 200/200 | 77 s | 80 s | 5.2 s | 5.2 s | 0 | 11 s | 4.0 (4) | 0 |
| 8 The Seventh Climber | average | gaze | 200/200 | 60 s | 90 s | 5.1 s | 5.1 s | 0 | 19 s | 3.2 (6) | 0 |
| 8 The Seventh Climber | clumsy | hands | 200/200 | 88 s | 95 s | 5.2 s | 5.2 s | 0 | 12 s | 4.6 (7) | 0 |
| 8 The Seventh Climber | clumsy | gaze | 200/200 | 74 s | 152 s | 6.9 s | 6.9 s | 0 | 22 s | 4.4 (12) | 0 |

## Free Climb

200 mountains at each of stages 1, 3, 5 and 8 (800 in all), each by all six players. *Day used*: share of the daylight.

| Stage | Player | Way | Won | Time, median | Time, worst | Nothing offered | Hands empty | Over 10 s | Idle | Hints | Missing at the top | Lost to dusk | Day used, median | Day used, most |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | careful | hands | 200/200 | 39 s | 50 s | 6.0 s | 7.1 s | 0 | 8 s | 0.3 (2) | 0 | 0 | 0.22 | 0.30 |
| 1 | careful | gaze | 200/200 | 31 s | 48 s | 6.4 s | 6.4 s | 0 | 8 s | 0.3 (1) | 0 | 0 | 0.18 | 0.27 |
| 1 | average | hands | 200/200 | 46 s | 78 s | 6.4 s | 6.9 s | 0 | 13 s | 1.7 (5) | 0 | 0 | 0.28 | 0.43 |
| 1 | average | gaze | 200/200 | 41 s | 73 s | 6.3 s | 6.6 s | 0 | 11 s | 1.8 (5) | 0 | 0 | 0.25 | 0.40 |
| 1 | clumsy | hands | 200/200 | 54 s | 99 s | 6.1 s | 6.8 s | 0 | 26 s | 2.6 (7) | 0 | 0 | 0.32 | 0.56 |
| 1 | clumsy | gaze | 200/200 | 56 s | 117 s | 7.6 s | 7.6 s | 0 | 25 s | 2.9 (8) | 0 | 0 | 0.33 | 0.71 |
| 3 | careful | hands | 200/200 | 48 s | 63 s | 6.1 s | 7.8 s | 0 | 10 s | 0.9 (3) | 0 | 0 | 0.27 | 0.35 |
| 3 | careful | gaze | 200/200 | 40 s | 54 s | 6.3 s | 6.8 s | 0 | 9 s | 0.8 (3) | 0 | 0 | 0.23 | 0.29 |
| 3 | average | hands | 200/200 | 56 s | 83 s | 6.1 s | 8.0 s | 0 | 13 s | 2.3 (7) | 0 | 0 | 0.32 | 0.46 |
| 3 | average | gaze | 200/200 | 50 s | 74 s | 6.2 s | 6.8 s | 0 | 10 s | 2.2 (6) | 0 | 0 | 0.28 | 0.41 |
| 3 | clumsy | hands | 200/200 | 66 s | 115 s | 6.4 s | 7.8 s | 0 | 27 s | 3.4 (10) | 0 | 0 | 0.37 | 0.59 |
| 3 | clumsy | gaze | 200/200 | 69 s | 116 s | 7.4 s | 7.4 s | 0 | 25 s | 3.7 (13) | 0 | 0 | 0.39 | 0.63 |
| 5 | careful | hands | 200/200 | 53 s | 73 s | 6.2 s | 7.6 s | 0 | 9 s | 1.6 (5) | 0 | 0 | 0.30 | 0.40 |
| 5 | careful | gaze | 200/200 | 43 s | 62 s | 6.4 s | 6.7 s | 0 | 9 s | 1.3 (4) | 0 | 0 | 0.25 | 0.35 |
| 5 | average | hands | 200/200 | 62 s | 88 s | 6.6 s | 7.6 s | 0 | 13 s | 3.0 (8) | 0 | 0 | 0.36 | 0.50 |
| 5 | average | gaze | 200/200 | 52 s | 86 s | 6.3 s | 6.7 s | 0 | 16 s | 2.7 (7) | 0 | 0 | 0.31 | 0.48 |
| 5 | clumsy | hands | 200/200 | 71 s | 142 s | 6.6 s | 7.5 s | 0 | 33 s | 4.5 (12) | 0 | 0 | 0.41 | 0.77 |
| 5 | clumsy | gaze | 200/200 | 77 s | 141 s | 7.4 s | 8.3 s | 0 | 37 s | 4.5 (13) | 0 | 0 | 0.45 | 0.78 |
| 8 | careful | hands | 200/200 | 55 s | 79 s | 6.0 s | 7.4 s | 0 | 10 s | 1.9 (6) | 0 | 0 | 0.31 | 0.40 |
| 8 | careful | gaze | 200/200 | 44 s | 60 s | 6.4 s | 6.6 s | 0 | 8 s | 1.5 (3) | 0 | 0 | 0.25 | 0.33 |
| 8 | average | hands | 200/200 | 65 s | 95 s | 6.2 s | 7.3 s | 0 | 13 s | 3.1 (8) | 0 | 0 | 0.38 | 0.52 |
| 8 | average | gaze | 200/200 | 55 s | 80 s | 6.8 s | 6.8 s | 0 | 15 s | 2.7 (6) | 0 | 0 | 0.32 | 0.45 |
| 8 | clumsy | hands | 200/200 | 81 s | 137 s | 8.5 s | 8.5 s | 0 | 37 s | 4.9 (14) | 0 | 0 | 0.47 | 0.68 |
| 8 | clumsy | gaze | 200/200 | 79 s | 150 s | 7.9 s | 7.9 s | 0 | 36 s | 4.8 (14) | 0 | 0 | 0.46 | 0.88 |

The closest call used 88 percent of the day: one clumsy player by gaze at stage 8, 150 s.

In none of the 4,800 climbs were the hands empty for more than 10 s: at most 8.5 s, and 8.5 s with nothing at all on offer.

40 rows of ten mountains, as the game makes them (`levels.FreeLong`, 2026-12-25 00:48): none of the 400 hides a rope or a climber behind its rock, none had to be a proven one. In 100 rows of ten the two most alike differ by 40 mm a ledge on average, the middle row by 82 mm; 2 of 1,000 mountains were refused as too like one before.

What it takes to think up one of these 400, processor time on this PC, before the limits and after them the same: median 62 ms, 95 % within 203 ms, 375 ms at most; throws: median 18, 95 % within 68, 93 at most (limit 100). By the clock, with other work beside it, single mountains took up to 6.5 s here; the game takes a proven one after 3 s when somebody waits.
