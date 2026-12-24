# 2. The Long Way Down

Sky: Noon. Time: 75 s. Ideas: Zip. Four flags. Positions in cm, mountain frame.

## The one idea
**A rope that runs downhill is a zip line.**

First 20 seconds: the tent stands high on the left and the first flag flies low on the right. One rope down, and it is a slide: Ada looks, jumps on, and whoops past. Nothing else is going on.

## Silhouette and peaks
Two peaks with a deep saddle: a tall one on the right, a low one on the left.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| the summit | -3, 71, -10 | -3, -8 | 26 |
| right horn | 33, 58, -10 | 31, -8 | 22 |
| left stump, behind the tent | -33, 46, -8 | -33, -6 | 22 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -34 | 36 | 15 | Rock | start, high on the left: the first rope is a slide |
| meadow | 25 | 13 | 21 | Rock | flag 1, end of the slide |
| rib | 2 | 31 | 8 | Rock | flag 2 |
| crown | 30 | 46 | 9 | Rock | flag 3 |
| top | -3 | 59 | 4 | Rock | flag 4, the highest |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | meadow | 0.88 | camp, meadow | 0.66 | the slide |
| 2 | rib | 0.48 | meadow, rib | 0.32 |  |
| 3 | crown | 0.45 | rib, crown | 0.32 |  |
| 4 | top | 0.52 | crown, top | 0.36 |  |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-meadow zip, falls 23 over 59. meadow-rib 0.95. rib-crown 0.82. crown-top 0.72. meadow-crown 2.67 (too steep to walk). rib-top 4.44 (too steep to walk).

- One ride, at the start; from the meadow it is a climb to the highest ledge, so nobody asks why the last flag is lower than the one before.
- No short cut: meadow to crown and rib to top are too steep.

## Beats
The table is the first sketch, kept for its jokes; places and order are those of the tables above.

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
