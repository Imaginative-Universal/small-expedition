# Every expedition and Free Climb, played by the film studio's bot

Written on 2026-12-24, 18:56, from the output of `BOT_ROOMS=200 BOT_SEEDS=50 ONLY="sim levels terrain figure film bots" SIM_OUT=bots bash tools/studio/simtest.sh bots.BotsTest`, on the ledges, rules and rock of 18:47 and the committed figures and film code (1927988). The bot is `film/Bot.kt`; its three skills are described there. 200 made-up rooms a row, the real rock of each level.

Rows of 2, 6 and 8 replaced on 2026-12-24, 23:45: the redrawn pages (8 with the pulley at the summit, 2 with a new decision, 6 with a higher goal), 3,600 of 3,600 climbs won, on the ledges of 23:40 and the rules and rock of 22:27 (2, 6) and 22:40 (8). The other rows are of 18:47; the rules lane repeated all of them later with the same outcome (`production/qa/bots/2026-12-24-levels.txt`). My 18 rows alone: `production/qa/bots/2026-12-24-levels-2-6-8.txt`.

**Result: 9,600 of 9,600 climbs won in the expeditions, 1,200 of 1,200 in Free Climb. Nobody missing at a summit, nobody lost to dusk.** These are simulated players on the PC, not people and not the headset.

- *Nothing offered*: the longest stretch in the worst room in which the game offers nothing to do. *Hands empty*: the same, also counting time in which it only shows something. *Over 10 s*: rooms where that was longer than 10 s.
- *Idle*: the longest stretch in the worst room without a pinch or an open palm, though something may be on offer that the bot leaves alone.
- *Hints*: on average, and the most in one room.

## The eight expeditions

| Level | Player | Way | Won | Time, median | Time, worst | Nothing offered | Hands empty | Over 10 s | Idle | Hints | Missing at the top |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 First Rope | careful | hands | 200/200 | 22 s | 23 s | 5.8 s | 5.8 s | 0 | 5 s | 1.0 (1) | 0 |
| 1 First Rope | careful | gaze | 200/200 | 19 s | 19 s | 6.0 s | 6.0 s | 0 | 5 s | 1.0 (1) | 0 |
| 1 First Rope | average | hands | 200/200 | 31 s | 31 s | 5.3 s | 5.3 s | 0 | 6 s | 1.0 (1) | 0 |
| 1 First Rope | average | gaze | 200/200 | 27 s | 61 s | 6.2 s | 6.2 s | 0 | 10 s | 1.1 (3) | 0 |
| 1 First Rope | clumsy | hands | 200/200 | 35 s | 39 s | 4.8 s | 4.8 s | 0 | 7 s | 1.0 (1) | 0 |
| 1 First Rope | clumsy | gaze | 200/200 | 36 s | 91 s | 6.2 s | 6.2 s | 0 | 11 s | 1.2 (3) | 0 |
| 2 The Long Way Down | careful | hands | 200/200 | 34 s | 35 s | 3.3 s | 3.3 s | 0 | 4 s | 0.0 (0) | 0 |
| 2 The Long Way Down | careful | gaze | 200/200 | 27 s | 27 s | 3.8 s | 3.8 s | 0 | 4 s | 0.0 (0) | 0 |
| 2 The Long Way Down | average | hands | 200/200 | 49 s | 52 s | 6.0 s | 6.0 s | 0 | 10 s | 1.0 (1) | 0 |
| 2 The Long Way Down | average | gaze | 200/200 | 38 s | 62 s | 6.0 s | 6.0 s | 0 | 10 s | 0.4 (5) | 0 |
| 2 The Long Way Down | clumsy | hands | 200/200 | 55 s | 60 s | 7.3 s | 7.3 s | 0 | 9 s | 0.0 (0) | 0 |
| 2 The Long Way Down | clumsy | gaze | 200/200 | 54 s | 116 s | 6.3 s | 6.3 s | 0 | 11 s | 2.5 (12) | 0 |
| 3 A Helping Hand | careful | hands | 200/200 | 36 s | 36 s | 4.4 s | 4.4 s | 0 | 6 s | 1.0 (1) | 0 |
| 3 A Helping Hand | careful | gaze | 200/200 | 39 s | 39 s | 4.6 s | 4.6 s | 0 | 7 s | 1.0 (1) | 0 |
| 3 A Helping Hand | average | hands | 200/200 | 39 s | 39 s | 4.4 s | 4.4 s | 0 | 6 s | 1.0 (1) | 0 |
| 3 A Helping Hand | average | gaze | 200/200 | 42 s | 53 s | 4.6 s | 4.6 s | 0 | 10 s | 1.0 (1) | 0 |
| 3 A Helping Hand | clumsy | hands | 200/200 | 47 s | 48 s | 4.0 s | 4.0 s | 0 | 11 s | 1.0 (1) | 0 |
| 3 A Helping Hand | clumsy | gaze | 200/200 | 51 s | 80 s | 4.6 s | 4.6 s | 0 | 14 s | 1.0 (2) | 0 |
| 4 The Windy Ridge | careful | hands | 200/200 | 41 s | 41 s | 4.3 s | 4.3 s | 0 | 9 s | 0.0 (0) | 0 |
| 4 The Windy Ridge | careful | gaze | 200/200 | 36 s | 36 s | 6.5 s | 6.5 s | 0 | 6 s | 0.0 (0) | 0 |
| 4 The Windy Ridge | average | hands | 200/200 | 48 s | 49 s | 6.6 s | 6.6 s | 0 | 10 s | 0.0 (0) | 0 |
| 4 The Windy Ridge | average | gaze | 200/200 | 42 s | 72 s | 6.5 s | 6.5 s | 0 | 10 s | 0.1 (1) | 0 |
| 4 The Windy Ridge | clumsy | hands | 200/200 | 87 s | 91 s | 6.6 s | 6.6 s | 0 | 26 s | 3.1 (4) | 0 |
| 4 The Windy Ridge | clumsy | gaze | 200/200 | 73 s | 149 s | 6.5 s | 6.5 s | 0 | 25 s | 1.5 (5) | 0 |
| 5 The Night Climb | careful | hands | 200/200 | 43 s | 44 s | 1.3 s | 7.1 s | 0 | 7 s | 0.0 (0) | 0 |
| 5 The Night Climb | careful | gaze | 200/200 | 35 s | 35 s | 1.3 s | 6.1 s | 0 | 6 s | 0.0 (0) | 0 |
| 5 The Night Climb | average | hands | 200/200 | 58 s | 60 s | 1.3 s | 8.6 s | 0 | 11 s | 0.0 (1) | 0 |
| 5 The Night Climb | average | gaze | 200/200 | 48 s | 72 s | 1.3 s | 7.9 s | 0 | 14 s | 0.0 (1) | 0 |
| 5 The Night Climb | clumsy | hands | 200/200 | 67 s | 73 s | 1.3 s | 8.8 s | 0 | 12 s | 0.1 (1) | 0 |
| 5 The Night Climb | clumsy | gaze | 200/200 | 66 s | 155 s | 1.2 s | 8.0 s | 0 | 15 s | 0.0 (1) | 0 |
| 6 The Icefall | careful | hands | 200/200 | 60 s | 61 s | 6.3 s | 6.3 s | 0 | 7 s | 0.0 (1) | 0 |
| 6 The Icefall | careful | gaze | 200/200 | 47 s | 47 s | 6.4 s | 6.4 s | 0 | 6 s | 0.0 (0) | 0 |
| 6 The Icefall | average | hands | 200/200 | 62 s | 63 s | 6.3 s | 6.3 s | 0 | 7 s | 0.1 (1) | 0 |
| 6 The Icefall | average | gaze | 200/200 | 50 s | 81 s | 8.0 s | 8.0 s | 0 | 20 s | 0.3 (3) | 0 |
| 6 The Icefall | clumsy | hands | 200/200 | 66 s | 72 s | 6.3 s | 6.3 s | 0 | 8 s | 0.2 (4) | 0 |
| 6 The Icefall | clumsy | gaze | 200/200 | 63 s | 130 s | 7.9 s | 7.9 s | 0 | 20 s | 1.1 (9) | 0 |
| 7 The Heavy Load | careful | hands | 200/200 | 36 s | 37 s | 6.4 s | 6.4 s | 0 | 6 s | 1.0 (1) | 0 |
| 7 The Heavy Load | careful | gaze | 200/200 | 27 s | 30 s | 6.6 s | 6.6 s | 0 | 6 s | 1.0 (1) | 0 |
| 7 The Heavy Load | average | hands | 200/200 | 38 s | 39 s | 6.4 s | 6.4 s | 0 | 6 s | 1.0 (1) | 0 |
| 7 The Heavy Load | average | gaze | 200/200 | 31 s | 64 s | 6.6 s | 6.6 s | 0 | 10 s | 1.1 (2) | 0 |
| 7 The Heavy Load | clumsy | hands | 200/200 | 43 s | 48 s | 6.4 s | 6.4 s | 0 | 7 s | 1.0 (1) | 0 |
| 7 The Heavy Load | clumsy | gaze | 200/200 | 40 s | 110 s | 6.6 s | 6.6 s | 0 | 11 s | 1.2 (2) | 0 |
| 8 The Seventh Climber | careful | hands | 200/200 | 61 s | 65 s | 5.1 s | 6.2 s | 0 | 7 s | 4.1 (5) | 0 |
| 8 The Seventh Climber | careful | gaze | 200/200 | 50 s | 50 s | 5.1 s | 6.5 s | 0 | 6 s | 5.0 (5) | 0 |
| 8 The Seventh Climber | average | hands | 200/200 | 79 s | 89 s | 5.2 s | 6.2 s | 0 | 11 s | 4.8 (6) | 0 |
| 8 The Seventh Climber | average | gaze | 200/200 | 61 s | 89 s | 5.1 s | 6.4 s | 0 | 19 s | 4.3 (7) | 0 |
| 8 The Seventh Climber | clumsy | hands | 200/200 | 89 s | 104 s | 5.2 s | 6.2 s | 0 | 27 s | 4.8 (7) | 0 |
| 8 The Seventh Climber | clumsy | gaze | 200/200 | 74 s | 174 s | 6.9 s | 7.5 s | 0 | 28 s | 4.8 (14) | 0 |

## Free Climb

50 mountains at each of stages 1, 3, 5 and 8 (200 in all), each by all six players. *Day used*: share of the daylight.

| Stage | Player | Way | Won | Time, median | Time, worst | Nothing offered | Hands empty | Over 10 s | Idle | Hints | Missing at the top | Lost to dusk | Day used, median | Day used, most |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | careful | hands | 50/50 | 39 s | 51 s | 7.1 s | 7.2 s | 0 | 8 s | 0.3 (1) | 0 | 0 | 0.22 | 0.31 |
| 1 | careful | gaze | 50/50 | 31 s | 39 s | 7.1 s | 7.1 s | 0 | 8 s | 0.3 (1) | 0 | 0 | 0.18 | 0.23 |
| 1 | average | hands | 50/50 | 45 s | 70 s | 7.1 s | 7.2 s | 0 | 12 s | 0.3 (2) | 0 | 0 | 0.28 | 0.39 |
| 1 | average | gaze | 50/50 | 40 s | 94 s | 7.1 s | 7.1 s | 0 | 16 s | 0.3 (2) | 0 | 0 | 0.24 | 0.52 |
| 1 | clumsy | hands | 50/50 | 53 s | 77 s | 7.2 s | 7.2 s | 0 | 25 s | 0.5 (2) | 0 | 0 | 0.32 | 0.47 |
| 1 | clumsy | gaze | 50/50 | 61 s | 110 s | 7.1 s | 7.1 s | 0 | 25 s | 0.6 (4) | 0 | 0 | 0.35 | 0.68 |
| 3 | careful | hands | 50/50 | 48 s | 66 s | 7.1 s | 8.1 s | 0 | 9 s | 0.6 (2) | 0 | 0 | 0.27 | 0.33 |
| 3 | careful | gaze | 50/50 | 41 s | 52 s | 7.0 s | 7.0 s | 0 | 8 s | 0.6 (2) | 0 | 0 | 0.23 | 0.28 |
| 3 | average | hands | 50/50 | 57 s | 88 s | 6.7 s | 7.3 s | 0 | 12 s | 0.8 (3) | 0 | 0 | 0.32 | 0.42 |
| 3 | average | gaze | 50/50 | 51 s | 77 s | 7.1 s | 7.1 s | 0 | 10 s | 0.6 (2) | 0 | 0 | 0.29 | 0.37 |
| 3 | clumsy | hands | 50/50 | 66 s | 125 s | 6.7 s | 7.3 s | 0 | 26 s | 1.4 (6) | 0 | 0 | 0.37 | 0.64 |
| 3 | clumsy | gaze | 50/50 | 76 s | 114 s | 7.8 s | 7.8 s | 0 | 25 s | 1.2 (4) | 0 | 0 | 0.43 | 0.65 |
| 5 | careful | hands | 50/50 | 54 s | 70 s | 6.7 s | 8.2 s | 0 | 9 s | 1.6 (4) | 0 | 0 | 0.31 | 0.39 |
| 5 | careful | gaze | 50/50 | 45 s | 53 s | 7.2 s | 7.2 s | 0 | 9 s | 1.3 (3) | 0 | 0 | 0.25 | 0.32 |
| 5 | average | hands | 50/50 | 63 s | 81 s | 6.6 s | 7.0 s | 0 | 12 s | 1.7 (5) | 0 | 0 | 0.36 | 0.45 |
| 5 | average | gaze | 50/50 | 54 s | 84 s | 8.0 s | 8.0 s | 0 | 17 s | 1.3 (3) | 0 | 0 | 0.32 | 0.47 |
| 5 | clumsy | hands | 50/50 | 70 s | 111 s | 7.4 s | 7.4 s | 0 | 27 s | 2.2 (5) | 0 | 0 | 0.42 | 0.62 |
| 5 | clumsy | gaze | 50/50 | 85 s | 178 s | 7.6 s | 8.5 s | 0 | 36 s | 2.2 (6) | 0 | 0 | 0.50 | 0.94 |
| 8 | careful | hands | 50/50 | 58 s | 77 s | 7.1 s | 8.8 s | 0 | 9 s | 1.5 (5) | 0 | 0 | 0.33 | 0.39 |
| 8 | careful | gaze | 50/50 | 46 s | 58 s | 7.2 s | 7.5 s | 0 | 8 s | 1.4 (3) | 0 | 0 | 0.26 | 0.33 |
| 8 | average | hands | 50/50 | 68 s | 90 s | 7.1 s | 7.8 s | 0 | 11 s | 1.8 (3) | 0 | 0 | 0.38 | 0.46 |
| 8 | average | gaze | 50/50 | 58 s | 100 s | 7.2 s | 7.9 s | 0 | 13 s | 1.4 (5) | 0 | 0 | 0.32 | 0.48 |
| 8 | clumsy | hands | 50/50 | 81 s | 133 s | 6.4 s | 9.7 s | 0 | 27 s | 2.6 (5) | 0 | 0 | 0.47 | 0.67 |
| 8 | clumsy | gaze | 50/50 | 90 s | 192 s | 9.1 s | 9.1 s | 0 | 32 s | 2.5 (6) | 0 | 0 | 0.51 | 0.97 |

The closest call used 97 percent of the day: one clumsy player by gaze.

2,000 seeds, stages 1 to 10 (`levels.FreeLong`, 18:41): no stand-in; every mountain ends on its highest ledge, 8 to 15 cm under the eye it is fitted to, no two ropes cross. In 100 rows of ten the two most alike differ by 35 mm a ledge on average, the middle row by 85 mm. In the finished, facetted rock 40 mountains were looked through for ropes behind rock; the test allows 2 with such a rope and passes. Thinking up one mountain takes 125 ms on average on this PC, 670 ms at most, with other work running beside it.
