# 6. The Icefall

Sky: Dawn (cold: pale pink sky colour on blue ice). Time: 100 s. Ideas: Ice, Zip, Palm allowed. Three flags.

## The one idea
**Ice cracks after the first boot. Take the rope behind them and use it in front.**

First 20 seconds: the coil is short. It reaches one ledge of ice and no further. They step on. The ice groans and a crack draws across it. The last one leaves camp's rope. The coil is empty, and the rope behind them is the only one there is. Pinch it, pull it off, string it on.

## Silhouette and peaks
A wide flat-topped wall with stepped blue ice blocks, like a frozen staircase.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| left block | -28, 55, -12 | -26, -10 | 24 |
| mid block | 2, 58, -14 | 2, -12 | 24 |
| right block | 28, 65, -9 | 28, -7 | 24 |

```
 y
 68 |                                                 [summit F3]
 60 |                              *icicle
 58 |                 *ice4                    *ice5
 56 |  [r2 F2]
 42 |           *ice3               *ice2
 30 |                                            [r1 F1]
 20 |                             *ice1
  8 | (camp)                                          * = ice
    +------------------------------------------------------- x
     -36 -28    -20   -12    -2  0    6   14    24    30
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -28 | 8 | 18 | Rock | start |
| ice1 | -2 | 19 | 23 | Ice | the lesson |
| r1 | 24 | 30 | 20 | Rock | flag 1 |
| ice2 | 4 | 38 | 21 | Ice | crossing back left |
| ice3 | -19 | 36 | 23 | Ice | crossing |
| icicle | 2 | 59 | 6 | Ice | wrong way, high and fragile |
| r2 | -38 | 53 | 12 | Rock | flag 2 |
| ice4 | -14 | 55 | 19 | Ice | last run |
| ice5 | 16 | 54 | 23 | Ice | last run |
| summit | 35 | 54 | 11 | Rock | flag 3 |

## Legs
| Leg | goal | coil (m) | way | rope needed in all | ropes' worth |
|---|---|---|---|---|---|
| 1 | r1 | 0.46 | camp, ice1, r1 | 0.58 | one and a half |
| 2 | r2 | 0.46 | r1, ice2, ice3, r2 | 0.73 | two |
| 3 | summit | 0.34 | r2, ice4, ice5, summit | 0.79 | one |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-ice1 0.68. ice1-r1 0.68. r1-ice2 0.60. ice2-ice3 0.32. ice3-r2 0.99. r2-ice4 0.33. ice4-ice5 0.34. ice5-summit 0.22. also in leg 2: r1-ice3-r2, 0.73 m. too dear in leg 1: camp-r1, 0.58 m. too dear in leg 2: r1-r2, 0.70 m. too dear in leg 3: r2-summit, 0.79 m. too dear in leg 3: r2-ice4-summit, 0.77 m. too dear in leg 3: r2-ice5-summit, 0.80 m.

- Wrong way: ice3 up to icicle. It looks like the high road. It costs more rope and it is one more ledge of ice.
- Short cut: r1 straight to ice3 with one rope (0.46). One fewer ledge to crack. It uses most of the coil, so take it back fast.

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
| 62 | Leg 3: three ice hops, one rope. | string, take back, string, take back, string | peak |
| 80 | If an ice ledge falls with someone on it, they jump to the rope or tumble home, dust off and come again. | pluck or greet | |
| 92 | Summit. Half a ski stands in the snow. All go quiet. | - | |

## Gaze and pinch only
Take back: look at the old rope, pinch, drag, open. String: look at the coil, pinch, look ahead, open. About 3 s each.

## The find
`ski` (broken, the front half) at `summit`.
Diary: "Half of Hob's ski. We did not say anything."

## For the programmer (needed rules)
- Ice falls 10 s after the first boot: groan at 0, crack at 6, fall at 10 (provisional). Six climbers pass in about 5 s.
- **A fallen ice ledge freezes back after 8 s** (provisional). Without this the level can dead end.
- The coil is the rope count here. Ice falling returns its ropes.
