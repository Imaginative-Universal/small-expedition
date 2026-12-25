# 6. The Icefall

Sky: Dawn (cold: pale pink sky colour on blue ice). Time: 100 s. Ideas: Ice, Zip, Palm allowed. Three flags.

## The one idea
**Ice cracks after the first boot. Take the rope behind them and use it in front.**

First 20 seconds: the coil is short. It reaches one ledge of ice and no further. They step on. The ice groans and a crack draws across it. The last one leaves camp's rope. The coil is empty, and the rope behind them is the only one there is. Pinch it, pull it off, string it on.

## Silhouette and peaks
A wide flat-topped wall with stepped blue ice blocks, like a frozen staircase.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| left block | -26, 59, -12 | -24, -10 | 24 |
| mid block | 1, 57, -13 | 1, -11 | 24 |
| right block | 21, 67, -10 | 21, -8 | 24 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -28 | 9 | 19 | Rock | start |
| ice1 | 0 | 16 | 23 | Ice | the lesson |
| r1 | 24 | 29 | 22 | Rock | flag 1 |
| ice2 | 7 | 33 | 12 | Ice | crossing back left |
| ice3 | -15 | 37 | 23 | Ice | crossing |
| r2 | -30 | 51 | 8 | Rock | flag 2 |
| ice4 | -1 | 53 | 15 | Ice | last run |
| summit | 19 | 57 | 6 | Rock | flag 3 |

## Legs
| Leg | goal | coil (m) | way | rope needed in all | ropes' worth |
|---|---|---|---|---|---|
| 1 | r1 | 0.47 | camp, ice1, r1 | 0.57 | one and a half |
| 2 | r2 | 0.41 | r1, ice2, ice3, r2 | 0.71 | two |
| 3 | summit | 0.37 | r2, ice4, summit | 0.53 | one |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-ice1 0.53. ice1-r1 0.78. r1-ice2 0.40. ice2-ice3 0.41. ice3-r2 0.87. r2-ice4 0.37. ice4-summit 0.40. also in leg 2: r1-ice3-r2, 0.66 m. too dear in leg 1: camp-r1, 0.58 m. too dear in leg 2: r1-r2, 0.62 m. too dear in leg 3: r2-summit, 0.51 m.

- The goal is 3 cm higher than it was and nearer to the middle, so that the organ pipes have room under the flag. At 28 to the side its rim would hide the feet of those who cheer.
- No wrong way any more: the icicle over the middle was one near-equal ledge too many, and the top row has one ledge of ice instead of two, so that both ends stay within 25 degrees of the middle.
- Short cut: r1 straight to ice3 with one rope. One fewer ledge to crack. It uses most of the coil, so take it back fast.

## Beats
| s | What happens | Hands | |
|---|---|---|---|
| 0 | Camp. Blue ice. Something creaks. | string camp to ice1 | |
| 8 | First boot: **groan**. All six freeze and look at their feet. | - | tension |
| 10 | Crack draws. Rope behind is free. | take it back, string to r1 | the lesson |
| 16 | They run for the rock. The ice drops away behind the last boot. | - | |
| 24 | Flag 1. Dot wants to stamp on the next ice. Bram stops her. | - | joke |
| 28 | Leg 2: a moving chain. | string, take back, string | rhythm |
| 56 | Flag 2. The coil holds one rope. | breathe | rest |
| 62 | Leg 3: one ledge of ice over the drop, one rope for two. | string, take back, string | peak |
| 80 | If an ice ledge falls with someone on it, they jump to the rope or tumble home, dust off and come again. | pluck or greet | |
| 92 | Summit. Half a ski stands in the snow. All go quiet. | - | |

## Gaze and pinch only
Take back: look at the old rope, pinch, drag, open. String: look at the coil, pinch, look ahead, open. About 3 s each.

## The find
`ski` (broken, the front half) at `summit`.
Diary: "Half of Hob's ski. We did not say much."

## For the programmer (needed rules)
- Ice falls 10 s after the first boot: groan at 0, crack at 6, fall at 10 (provisional). Six climbers pass in about 5 s.
- **A fallen ice ledge freezes back after 8 s** (provisional). Without this the level can dead end.
- The coil is the rope count here. Ice falling returns its ropes.
