# 2. The Long Way Down

Sky: Noon. Time: 75 s. Ideas: Zip. Four flags. Positions in cm, mountain frame.

## The one idea
**A rope that runs downhill is a zip line.**

First 20 seconds: one short rope up to the perch. The next flag is below, on the right. There is only one thing to do: string it down. Ada looks, jumps on, and whoops past. The last one, Evan, shuts his eyes and does not brake.

## Silhouette and peaks
Two peaks with a deep saddle: a tall one on the right, a low one on the left.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| right horn | 34, 59, -10 | 30, -8 | 24 |
| left stump | -31, 27, -10 | -33, -8 | 24 |

```
 y
 45 |                                        (crown)
 30 |                  [perch F1]
 26 |                              (rib)
 22 | [hollow F3]
 10 |                                    [meadow F2]
  8 | [camp]
    +------------------------------------------------ x
     -36 -32         0             16     32   40
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -30 | 11 | 17 | Rock | start |
| perch | 15 | 32 | 23 | Rock | flag 1, top of the first zip |
| meadow | 37 | 10 | 22 | Rock | flag 2, a grassy shelf |
| rib | 5 | 33 | 3 | Rock | step up, back toward the middle |
| crown | 26 | 50 | 12 | Rock | flag 3, launch of the long zip |
| hollow | -39 | 33 | 23 | Rock | flag 4, end of the long zip |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | perch | 0.68 | camp, perch | 0.51 |  |
| 2 | meadow | 0.49 | perch, meadow | 0.31 | zip |
| 3 | crown | 0.83 | meadow, rib, crown | 0.73 | two ropes up |
| 4 | hollow | 0.84 | crown, hollow | 0.72 | the long zip, strung when they stand there |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-perch 0.92. perch-meadow zip, falls 22 over 22. meadow-rib 0.99. rib-crown 0.97. crown-hollow zip, falls 17 over 66. perch-meadow 1.22 (too steep to walk). meadow-crown 2.84 (too steep to walk).

- No wrong way is planned any more: the crown has a flag of its own, so nobody walks from the rib to the hollow and misses the ride.
- No short cut over the perch: the first zip is too steep to walk back up.

## Beats
The film's bot, careful: 43 s by hand, 34 s by gaze. Four flags instead of three, so that the hands string the long rope while the party climbs to the crown; the times below are the sketch's.

| s | What happens | Hands | |
|---|---|---|---|
| 0 | Six file out, squinting in the sun. | pull camp to perch | |
| 8 | Flag 1. The meadow flag appears below. | pull down | |
| 13 | **Zip.** Five whoops in a row. | greet | first thrill |
| 19 | Evan goes last and shoots off the end. He swings in a slow arc. | **pinch to catch him** | joke and tension |
| 24 | Flag 2. Hollow flag appears, far left. | string meadow to rib | |
| 30 | They climb. | string rib to crown | |
| 42 | Stand on the crown, all looking down. Dot hops with joy. | pull the long rope across | |
| 52 | **The long zip**, right past the player's face. Scarves fly. | hand ready | best moment |
| 58 | Evan flies again, further. | catch him (or he lands in snow and trots back) | |
| 66 | Flag 3. Cold campfire. Cora holds her hands over it anyway. | - | |

## Gaze and pinch only
String as before. To catch Evan: look at him, pinch. His arc is slow (4 s or more), so there is time (provisional).

## The find
`campfire` at `hollow`, cold, with one tin mug.
Diary: "His campfire is cold. He never even finished his tea."
