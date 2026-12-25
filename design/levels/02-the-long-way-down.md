# 2. The Long Way Down

Sky: Noon. Time: 75 s. Ideas: Zip. Four flags. Positions in cm, mountain frame.

## The one idea
**A rope that runs downhill is a zip line.** And, once: **what you cannot climb to, you can reach from above.**

First 20 seconds: the tent stands high on the left and the first flag flies low in the middle, right under the rib. One rope down, and it is a slide: Ada looks, jumps on, and whoops past. Nothing else is going on.

The decision, at the rib: flag 3 waves right over their heads. The straight rope turns red and springs back; expedition 1 taught that. The only ledge left is higher than the flag. Climb past it, then slide down to it.

## Silhouette and peaks
Two blocks with a gorge between them: the tent and the crown on the left one, the rib, the nest and the top on the right one. The second slide crosses the gorge.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| behind the top | 15, 71, -10 | 15, -8 | 26 |
| behind the crown | -31, 58, -7 | -31, -5 | 22 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-25.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -36 | 31 | 12 | Rock | start, high on the left: the first rope is a slide |
| meadow | 10 | 15 | 24 | Rock | flag 1, end of the slide; under the rib and not beyond it, or a head without eye tracking aims at the rib |
| rib | 11 | 27 | 7 | Rock | flag 2, close under flag 3 |
| nest | -4 | 44 | 5 | Rock | flag 3: too steep from the rib, reached from above |
| crown | -30 | 51 | 8 | Rock | the way there: higher than the flag |
| top | 15 | 58 | 4 | Rock | flag 4, the highest |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | meadow | 0.88 | camp, meadow | 0.52 | the slide |
| 2 | rib | 0.41 | meadow, rib | 0.21 |  |
| 3 | nest | 0.82 | rib, crown, nest | 0.76 | up past the flag, then down to it |
| 4 | top | 0.46 | nest, top | 0.24 |  |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-meadow zip, falls 16 over 48. meadow-rib 0.87. rib-crown 1.00. crown-nest zip, falls 7 over 26. nest-top 0.93. rib-nest 1.27 (red). meadow-nest 1.46 (cannot be walked back). rib-top 6.25 (cannot be walked back). too dear in leg 3: rib-camp-nest, 0.85 m.

- Wrong way: rib to nest, straight up. Red.
- Back by the tent and across to the nest costs more rope than the coil has.
- The last flag is the highest: nobody asks why it is lower than the one before.

## Beats
| What happens | Hands | |
|---|---|---|
| Six file out, squinting in the sun. | one rope down | |
| **Zip.** Whoops in a row. Evan goes last and shoots off the end. Flag 1. | greet, or catch him | first thrill |
| Up to the rib. Flag 2. | one rope | |
| Flag 3 waves right above. All look up. | straight up: red, it springs back | the question |
| The crown, over there, higher than the flag. | one rope up, past it | the thought |
| **Zip**, over the gorge, down to the flag. Flag 3. | one rope down | the answer |
| The top. A cold campfire. Cora holds her hands over it anyway. Flag 4. | one rope | |

Times by the film's bot: `production/qa/levels-report.md`.

## Gaze and pinch only
String as before. To catch Evan: look at him, pinch. His arc is slow (4 s or more), so there is time (provisional).

## The find
`campfire` at `top`, cold, with one tin mug.
Diary: "His campfire is cold. He never even finished his tea."
