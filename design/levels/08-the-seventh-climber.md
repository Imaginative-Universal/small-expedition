# 8. The Seventh Climber

Sky: Storm. Time: 150 s. Ideas: Wind, Night, Ice, Haul, Zip, Palm. Three flags and the ride home. `haul`: top = summit, bottom = nook (the load is Hob).

## The one idea
**All of it, one after another. Then bring seven home.**

No new verb. First 20 seconds: a rope in the storm, and the sky closing in. The player already knows. That is the point.

## Silhouette and peaks
The great mountain: three heads, the tallest of all, with a torn cornice.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| the summit | -8, 78, -10 | -8, -8 | 26 |
| right head | 34, 61, -5 | 34, -3 | 22 |
| left head | -38, 48, -13 | -36, -11 | 22 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -13 | 12 | 19 | Rock | start and home, low in the middle |
| hut | 18 | 15 | 22 | Rock | flag 1 |
| ice | 29 | 27 | 10 | Ice | crossing, in the dark |
| nook | 6 | 33 | 15 | Rock | flag 2, Hob, in the middle of the view |
| ridge | 35 | 47 | 10 | Rock | the way up, on the right |
| summit | -11 | 56 | 4 | Rock | flag 3 and the pulley, over the middle; top of the line home |

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | hut | 0.42 | camp, hut | 0.32 | short, in the storm |
| 2 | nook | 0.28 | hut, ice, nook | 0.45 | ice, night |
| 3 | summit | 1.03 | nook, ridge, summit | 0.82 | wind, haul |
| 4 | camp | 0.61 | summit, camp | 0.47 | the line home; no new flag |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-hut 0.41. hut-ice 0.90. ice-nook 0.49. nook-ridge 0.77. ridge-summit 0.66. summit-camp zip, falls 44 over 15. hut-nook 1.43 (red). nook-summit 1.34 (red).

- The pulley hangs at the goal, in the middle of the view (review cycle 3): the six climb round by the ridge and stand on the summit when Hob comes up the clear wall before the player. Before, it hung at the ridge, at the right edge, and the six waited on the summit without him.
- Nook to summit straight is too steep, and so is hut to nook.
- The nook, where Hob is found, is in the middle of the view; the tent is low in the middle, with room before it for the hand and all seven at the end.
- The line home runs down in front, nearly straight, from the highest ledge to the tent, before all rock, in sight from the chair and standing (`Check`, "runs behind rock").

## Beats
The table is the first sketch, kept for its jokes; places and order are those of the tables above.

| s | What happens | Hands / eyes | |
|---|---|---|---|
| 0 | Storm. Snow blows. Music is thin: one instrument. | string | |
| 10 | Gust on the long rope. | hold, pluck | |
| 30 | Flag 1. The sky closes. Only the look lights the way. | look | |
| 38 | Ice groans in the dark. One rope's worth. | string, take back, string; eyes on them | peak |
| 62 | Light falls on a grey parka. **Hob.** He hides his broken ski behind his back. | hold the light on him | best moment |
| 68 | Ada looks at him. A long pause. Then she hugs him. Flag 2. The music fills. | greet him | heart |
| 74 | He cannot walk. He climbs into the basket, ashamed. | string nook to ridge | joke |
| 80 | Haul him up, hand over hand. Let go: he slips and waves his arms. | pull, pull | tension and joke |
| 100 | Gust with the basket half up. | hold the rope or the handle | |
| 112 | Summit. Seven. The storm stops. Dawn colour on the snow. | - | |
| 118 | Coil pulses. One rope, top to tent. It is as long as the mountain. | **pull it all the way home** | |
| 125 | **The long zip.** Seven, one after another, past the player's face. Hob last, on one ski. He does not brake. | catch him | |
| 135 | Tent. All seven look up at the player. | open the palm | |
| 140 | **Seven climbers on the palm.** Each does their own thing. Hob sits in the middle, small and sorry. Ada pats the thumb. | hold still, bring them close | the ending |

## Gaze and pinch only
All as taught. At the end, look at the tent and pinch: the carved hand comes and they climb on. If no hand comes for 10 s, the carved hand comes by itself (provisional).

## The find
`ski` (the back half) at `nook`, with Hob.
Diary: "Found Hob. Very sorry about the ski. Seven cups of tea."

## For the programmer (needed rules)
- A fourth leg whose goal is camp plants no flag (provisional).
- The palm must hold seven.
- Hob is climber 6 from flag 2. The basket carries him and the others climb.
- Night inside a Storm sky starts after flag 1, not from the start (provisional).
- Ice refreezes, as in expedition 6.
