# 7. The Heavy Load

Sky: Dusk. Time: 90 s at most. Ideas: Haul; Palm allowed. Three flags. `haul`: top = lip, bottom = camp, weight 1.

## The one idea
**Fitz has hurt his foot. Haul him up, hand over hand. Let go and he slips.**

First 20 seconds: Fitz sits in a basket beside the tent, one foot in a bandage. A rope goes up from him to a pulley and comes down again to one bright handle in front of dark rock. Pull the handle down: he rises a notch, clunk. Let go and he creeps back to the notch.

## Silhouette and peaks
A sheer wall whose top leans out to the left over the basket's way (terrain lane, `Mark.Roof`).

| Peak | tip (x,y,z) | footX, footZ | radius |
|---|---|---|---|
| behind the flag | 3, 67, -10 | 3, -8 | 26 |
| apron | 26, 31, -6 | 26, -4 | 22 |

The way as the player sees it from the chair: `production/qa/evidence/m5/ways-from-the-seat.jpg`.

## Ledges
Final numbers, proven in the real rock on 2026-12-24.

| key | x | y | z | ground | for |
|---|---|---|---|---|---|
| camp | -31 | 9 | 20 | Rock | start, Fitz in his basket |
| porch | 7 | 15 | 22 | Rock | the party's way, low in the middle |
| stair | 29 | 28 | 12 | Rock | flag 1, on the right |
| lip | -18 | 41 | 12 | Rock | flag 2, straight over the camp: the party and the basket meet |
| crown | 3 | 58 | 4 | Rock | flag 3, the highest, Hob's fire |

The five ledges are one ring: the basket goes up the left side with nothing before it, the party goes round by the right, and the handle hangs in the open middle, just right of the lip and under it, about 55 cm from the seated eye.

## Legs
| Leg | goal | coil (m) | way | rope used | note |
|---|---|---|---|---|---|
| 1 | stair | 0.85 | camp, porch, stair | 0.67 | the basket can be pulled from the first second |
| 2 | lip | 0.68 | stair, lip | 0.50 | and the basket |
| 3 | crown | 0.42 | lip, crown | 0.28 | all six |

Flag 2 counts only when the party **and** the basket are up, and the way to flag 3 is not shown before: nobody goes on without Fitz (`Trek.reached`).

Checks, from the code (`levels/Pages.kt`, judged by `levels/Check.kt`; steepest slope, limit 1.11, 1.00 on a way): camp-porch 0.54. porch-stair 0.78. stair-lip 0.75. lip-crown 0.98. camp-lip 2.25 (red). stair-crown 1.37 (red). porch-lip 1.23 (too steep to walk). also in leg 1: camp-stair, 0.67 m.

- Why the basket: straight up from the camp to the lip is far too steep for a rope. Whoever can walk goes round; Fitz cannot.
- Short cut: one bold rope from the camp straight to the stair.
- The old page had nine ledges and five flags, and three strangers called it a tangle (`production/reviews/c2-merged.md`). Gone: knob, gallery, window, hearth, den, and the ride down.

## Beats
| What happens | Hands | |
|---|---|---|
| Fitz waves from the basket. The handle swings. | **pull down, stroke 1** | |
| Clunk. Let go: he slips. All gasp. | other hand takes it | tension |
| The others go round by the right while he rests on his notch. | two ropes, or one bold one | |
| Flag 1. Back across the wall to the lip. | one rope | |
| They lean over the lip and cheer each stroke. | the last strokes | rhythm |
| He tips over the lip. Flag 2. | - | payoff |
| One rope to the top. A fire ring, still warm. Flag 3. | one rope | |

Times by the film's bot: `production/qa/levels-report.md`.

## Gaze and pinch only
Look at the handle, pinch, drag down, open. Repeat. One stroke is about 10 cm of drag; six strokes lift it (provisional). Slip back is slow: 3 s per notch.

## The find
`campfire` at `crown`, still warm, with a small kettle.
Diary: "A fire, still warm. He is close. Bram filled the kettle."
