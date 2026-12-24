# 6. The Icefall

Sky: Dawn (cold: pale pink sky colour on blue ice). Time: 100 s. Ideas: Ice, Zip, Palm allowed. Three flags.

## The one idea
**Ice cracks after the first boot. Take the rope behind them and use it in front.**

First 20 seconds: the coil is short. It reaches one ledge of ice and no further. They step on. The ice groans and a crack draws across it. The last one leaves camp's rope. The coil is empty, and the rope behind them is the only one there is. Pinch it, pull it off, string it on.

## Silhouette and peaks
A wide flat-topped wall with stepped blue ice blocks, like a frozen staircase.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| left block | -28, 56, -12 | -26, -10 | 24 |
| mid block | 0, 60, -14 | 0, -12 | 24 |
| right block | 28, 68, -10 | 28, -8 | 24 |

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
| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -28 | 8 | 18 | Rock | start |
| ice1 | -2 | 20 | 22 | Ice | the lesson |
| r1 | 24 | 30 | 18 | Rock | flag 1 |
| ice2 | 6 | 40 | 22 | Ice | crossing back left |
| ice3 | -22 | 40 | 20 | Ice | crossing |
| icicle | 0 | 60 | 4 | Ice | wrong way, high and fragile |
| r2 | -36 | 56 | 8 | Rock | flag 2 |
| ice4 | -12 | 58 | 20 | Ice | last run |
| ice5 | 14 | 58 | 22 | Ice | last run |
| summit | 30 | 68 | 8 | Rock | flag 3 |

## Legs
| Leg | goal | coil (m) | way | rope needed in all | ropes' worth |
|---|---|---|---|---|---|
| 1 | r1 | 0.45 | camp, ice1, r1 | 0.59 | one and a half |
| 2 | r2 | 0.55 | r1, ice2, ice3, r2 | 0.75 | two |
| 3 | summit | 0.34 | r2, ice4, ice5, summit | 0.78 | one |

Checks: camp-ice1 0.72. ice1-r1 0.64. r1-ice2 0.73. ice2-ice3 0.28. ice3-r2 1.05. r2-ice4 0.34. ice4-ice5 0.26. ice5-summit 0.69. Every straight rope that skips ice is longer than its coil.

- Wrong way: ice3 up to icicle. It looks like the high road. It costs more rope and it is one more ledge of ice.
- Short cut: r1 straight to ice3 with one rope (0.48). One fewer ledge to crack. It uses most of the coil, so take it back fast.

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
