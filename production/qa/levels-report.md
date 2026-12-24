# Every expedition and Free Climb, played by the film studio's bot

Written on 2026-12-24 from the output of `BOT_ROOMS=200 BOT_SEEDS=60 ONLY="sim levels terrain figure film bots" SIM_OUT=bots bash tools/studio/simtest.sh bots.BotsTest`. The bot is `film/Bot.kt`; its three skills are described there. 200 made-up rooms a row (nothing, a wall, a table with things on it, senseless answers), the real rock of each level.

Idle: the longest stretch without a pinch or an open palm, the worst room and the median room. It also counts time in which the game offers something the bot leaves alone (a rope to hold in a gust, a climber to lift, somebody to light), which average and clumsy bots often do.

| Level | Way | Player | Done | Time, median | Shortest to longest | Idle, worst | Idle, median | Lost |
|---|---|---|---|---|---|---|---|---|
| 1 First Rope | hand | careful | 200/200 | 25 s | 25 to 26 s | 7 s (from 7 s) | 7 s | none |
| 1 First Rope | gaze | careful | 200/200 | 23 s | 23 to 23 s | 7 s (from 16 s) | 7 s | none |
| 1 First Rope | hand | average | 200/200 | 34 s | 32 to 43 s | 8 s (from 8 s) | 7 s | none |
| 1 First Rope | gaze | average | 200/200 | 30 s | 28 to 63 s | 10 s (from 24 s) | 7 s | none |
| 1 First Rope | hand | clumsy | 200/200 | 43 s | 36 to 72 s | 9 s (from 9 s) | 9 s | none |
| 1 First Rope | gaze | clumsy | 200/200 | 40 s | 32 to 93 s | 11 s (from 70 s) | 8 s | none |
| 2 The Long Way Down | hand | careful | 200/200 | 43 s | 42 to 43 s | 8 s (from 34 s) | 8 s | none |
| 2 The Long Way Down | gaze | careful | 200/200 | 34 s | 34 to 34 s | 7 s (from 6 s) | 7 s | none |
| 2 The Long Way Down | hand | average | 200/200 | 54 s | 50 to 67 s | 15 s (from 52 s) | 11 s | none |
| 2 The Long Way Down | gaze | average | 200/200 | 45 s | 41 to 72 s | 15 s (from 40 s) | 8 s | none |
| 2 The Long Way Down | hand | clumsy | 200/200 | 70 s | 58 to 111 s | 15 s (from 68 s) | 15 s | none |
| 2 The Long Way Down | gaze | clumsy | 200/200 | 58 s | 48 to 121 s | 16 s (from 67 s) | 14 s | none |
| 3 A Helping Hand | hand | careful | 200/200 | 37 s | 36 to 37 s | 7 s (from 15 s) | 7 s | none |
| 3 A Helping Hand | gaze | careful | 200/200 | 39 s | 39 to 39 s | 7 s (from 15 s) | 7 s | none |
| 3 A Helping Hand | hand | average | 200/200 | 39 s | 39 to 48 s | 7 s (from 16 s) | 7 s | none |
| 3 A Helping Hand | gaze | average | 200/200 | 42 s | 42 to 53 s | 10 s (from 17 s) | 7 s | none |
| 3 A Helping Hand | hand | clumsy | 200/200 | 48 s | 47 to 75 s | 11 s (from 64 s) | 11 s | none |
| 3 A Helping Hand | gaze | clumsy | 200/200 | 51 s | 51 to 98 s | 14 s (from 65 s) | 14 s | none |
| 4 The Windy Ridge | hand | careful | 200/200 | 77 s | 76 to 77 s | 7 s (from 0 s) | 6 s | none |
| 4 The Windy Ridge | gaze | careful | 200/200 | 63 s | 63 to 63 s | 7 s (from 56 s) | 7 s | none |
| 4 The Windy Ridge | hand | average | 200/200 | 93 s | 89 to 133 s | 17 s (from 47 s) | 12 s | none |
| 4 The Windy Ridge | gaze | average | 200/200 | 65 s | 64 to 112 s | 16 s (from 46 s) | 10 s | none |
| 4 The Windy Ridge | hand | clumsy | 200/200 | 129 s | 117 to 176 s | 21 s (from 89 s) | 19 s | none |
| 4 The Windy Ridge | gaze | clumsy | 200/200 | 121 s | 100 to 217 s | 24 s (from 58 s) | 17 s | none |
| 5 The Night Climb | hand | careful | 200/200 | 63 s | 62 to 65 s | 13 s (from 51 s) | 12 s | none |
| 5 The Night Climb | gaze | careful | 200/200 | 49 s | 48 to 51 s | 12 s (from 38 s) | 11 s | none |
| 5 The Night Climb | hand | average | 200/200 | 84 s | 74 to 127 s | 18 s (from 50 s) | 13 s | none |
| 5 The Night Climb | gaze | average | 200/200 | 68 s | 59 to 104 s | 17 s (from 48 s) | 11 s | none |
| 5 The Night Climb | hand | clumsy | 200/200 | 111 s | 87 to 166 s | 18 s (from 51 s) | 15 s | none |
| 5 The Night Climb | gaze | clumsy | 200/200 | 95 s | 71 to 177 s | 17 s (from 85 s) | 13 s | none |
| 6 The Icefall | hand | careful | 200/200 | 77 s | 76 to 78 s | 9 s (from 7 s) | 9 s | none |
| 6 The Icefall | gaze | careful | 200/200 | 71 s | 64 to 71 s | 8 s (from 63 s) | 8 s | none |
| 6 The Icefall | hand | average | 200/200 | 82 s | 80 to 101 s | 10 s (from 27 s) | 9 s | none |
| 6 The Icefall | gaze | average | 200/200 | 72 s | 65 to 94 s | 12 s (from 69 s) | 8 s | none |
| 6 The Icefall | hand | clumsy | 200/200 | 99 s | 86 to 240 s | 19 s (from 97 s) | 9 s | none |
| 6 The Icefall | gaze | clumsy | 200/200 | 82 s | 70 to 145 s | 13 s (from 104 s) | 8 s | none |
| 7 The Heavy Load | hand | careful | 200/200 | 50 s | 49 to 52 s | 7 s (from 31 s) | 7 s | none |
| 7 The Heavy Load | gaze | careful | 200/200 | 41 s | 41 to 41 s | 6 s (from 6 s) | 6 s | none |
| 7 The Heavy Load | hand | average | 200/200 | 64 s | 60 to 114 s | 10 s (from 89 s) | 8 s | none |
| 7 The Heavy Load | gaze | average | 200/200 | 51 s | 48 to 118 s | 16 s (from 84 s) | 7 s | none |
| 7 The Heavy Load | hand | clumsy | 200/200 | 96 s | 71 to 166 s | 18 s (from 73 s) | 9 s | none |
| 7 The Heavy Load | gaze | clumsy | 200/200 | 70 s | 57 to 134 s | 16 s (from 65 s) | 8 s | none |
| 8 The Seventh Climber | hand | careful | 200/200 | 78 s | 76 to 79 s | 8 s (from 33 s) | 8 s | none |
| 8 The Seventh Climber | gaze | careful | 200/200 | 60 s | 60 to 60 s | 9 s (from 51 s) | 6 s | none |
| 8 The Seventh Climber | hand | average | 200/200 | 96 s | 93 to 149 s | 19 s (from 79 s) | 14 s | none |
| 8 The Seventh Climber | gaze | average | 200/200 | 74 s | 73 to 137 s | 19 s (from 39 s) | 10 s | none |
| 8 The Seventh Climber | hand | clumsy | 200/200 | 128 s | 112 to 207 s | 32 s (from 35 s) | 25 s | none |
| 8 The Seventh Climber | gaze | clumsy | 200/200 | 125 s | 94 to 208 s | 41 s (from 33 s) | 24 s | none |

## Free Climb, 60 mountains a stage

Careful and clumsy by hand, average by gaze.

| Stage | Player | Home | After dark | Time, median | Of the day, median | Of the day, most | Idle, worst |
|---|---|---|---|---|---|---|---|
| 1 | careful | 60/60 | 0 | 27 s | 0.24 | 0.33 | 10 s |
| 1 | average | 60/60 | 0 | 36 s | 0.31 | 0.64 | 14 s |
| 1 | clumsy | 60/60 | 0 | 54 s | 0.45 | 0.86 | 27 s |
| 3 | careful | 60/60 | 0 | 29 s | 0.29 | 0.40 | 11 s |
| 3 | average | 60/60 | 0 | 31 s | 0.31 | 0.52 | 13 s |
| 3 | clumsy | 60/60 | 0 | 51 s | 0.51 | 0.80 | 28 s |
| 5 | careful | 60/60 | 0 | 42 s | 0.31 | 0.46 | 12 s |
| 5 | average | 60/60 | 0 | 48 s | 0.38 | 0.57 | 15 s |
| 5 | clumsy | 60/60 | 0 | 70 s | 0.52 | 0.88 | 28 s |
| 8 | careful | 60/60 | 0 | 49 s | 0.42 | 0.58 | 12 s |
| 8 | average | 60/60 | 0 | 52 s | 0.43 | 0.64 | 15 s |
| 8 | clumsy | 59/60 | 1 | 78 s | 0.66 | 1.04 | 29 s |
