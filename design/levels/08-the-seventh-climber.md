# 8. The Seventh Climber

Sky: Storm. Time: 150 s. Ideas: Wind, Night, Ice, Haul, Zip, Palm. Three flags and the ride home. `haul`: top = ridge, bottom = nook (the load is Hob).

## The one idea
**All of it, one after another. Then bring seven home.**

No new verb. First 20 seconds: the long first rope, a gust, hold it. The player already knows. That is the point.

## Silhouette and peaks
The great mountain: three heads, the tallest of all, with a torn cornice.

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| body | -1, 52, -14 | -1, -10 | 38 |
| left head | -26, 62, -10 | -24, -8 | 18 |
| right head | 36, 68, -10 | 30, -8 | 22 |

```
 y
 68 |                                              [summit F3]
 58 |                        (ridge)
 50 |                                           ~cornice~
 46 |     [nook F2: Hob]
 38 |                         *ice
 30 |                                     [hut F1]
 20 |                     (rib)
  6 | (camp)  <-------- the long zip home from the summit
    +------------------------------------------------------ x
     -30  -26             -8 -6 -4        20     30  34
```

## Ledges
Final numbers, proven in the real rock on 2026-12-24; the drawing above shows the first sketch.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -30 | 6 | 20 | Rock | start and home |
| rib | -4 | 19 | 10 | Rock | calm two-rope way |
| hut | 22 | 28 | 13 | Rock | flag 1 |
| ice | -7 | 35 | 24 | Ice | crossing |
| nook | -32 | 25 | 11 | Rock | flag 2, Hob |
| ridge | 5 | 48 | 14 | Rock | pulley |
| cornice | 34 | 44 | 19 | Snow | wrong way |
| summit | 21 | 56 | 4 | Rock | flag 3, top of the zip |

## Legs
| Leg | goal | coil (m) | way | rope | mix |
|---|---|---|---|---|---|
| 1 | hut | 0.65 | camp, hut | 0.59 (or 0.59 by rib) | wind |
| 2 | nook | 0.35 | hut, ice, nook | 0.62 | ice, night |
| 3 | summit | 0.74 | nook, ridge, summit | 0.65 | haul, wind |
| 4 | camp | 1.04 | summit, camp | 0.74 | zip; no new flag |

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-hut 0.94. hut-ice 0.54. ice-nook 0.64. nook-ridge 0.99. ridge-summit 0.61. summit-camp zip, falls 50 over 53. also in leg 1: camp-rib-hut, 0.59 m. too dear in leg 2: hut-nook, 0.57 m.

- Wrong way: the cornice under the summit. It is snow. No tie.
- Short cut: leg 1, one long rope held in the gust instead of two calm ones.

## Beats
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
Diary: "Found Hob. Ski broken, cheeks red. Seven of us go home."

## For the programmer (needed rules)
- A fourth leg whose goal is camp plants no flag (provisional).
- The palm must hold seven.
- Hob is climber 6 from flag 2. The basket carries him and the others climb.
- Night inside a Storm sky starts after flag 1, not from the start (provisional).
- Ice refreezes, as in expedition 6.
