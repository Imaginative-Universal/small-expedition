# What the mountain's view costs a frame

Look lane, 2026-12-24. Counted on the PC with stand-ins for the SDK, a careful bot climbing each level. **Nothing here is a frame rate: the headset has not been measured with the full game.**
Tools: `app/src/pc/java/.../view/` `Garbage.kt`, `Shots.kt - load`, `Count.kt`. Budgets: 60 draw calls (architecture.md), 600 KB a frame and 2 ms of our own time (full-game.md). No triangle budget is written anywhere.

| Level | Objects made, bytes a frame: before / now | of that the party (`Cast.step`) | Upload, KB at most: before / now | mean now | Meshes drawn, most (budget 60) | Triangles, most | of them moving |
|---|---|---|---|---|---|---|---|
| 1 | 2491 / 1469 | 1039 | 307 / 198 | 136 | 43 | 23,161 | 5,832 |
| 2 | 2587 / 1198 | 971 | 306 / 196 | 140 | 37 | 23,658 | 6,733 |
| 3 | 2673 / 1331 | 1087 | 298 / 189 | 139 | 39 | 22,898 | 5,337 |
| 4 | 2726 / 1215 | 985 | 302 / 195 | 155 | 44 | 25,122 | 7,178 |
| 5 | 2856 / 1399 | 957 | 430 / 245 | 170 | 40 | 26,223 | 7,859 |
| 6 | 2929 / 1329 | 986 | 303 / 193 | 142 | 38 | 24,811 | 4,985 |
| 7 | 3967 / 2157 | 1755 | 301 / 196 | 148 | 46 | 26,023 | 6,595 |
| 8 | 5853 / 2677 | 2154 | 446 / 260 | 186 | 48 | 26,618 | 7,199 |

Worst frame of 8, KB: figures 156, line between two skies 64, ropes with storm 39.

- **How:** ropes, storm, signs, hands and lantern light are sent in the figures' format, 64 bytes a quad and not 176 (`Slim.kt`). Colours differ by at most 6 of 255, in the darkest paints. The line between two skies goes every second frame; a lantern at rest is not sent.
- **See-through:** two meshes at most: the long shadow (one sheet, by day, on a real table; off from step 1 of the lighter setting) and the shadow at the foot: ten sheets in one draw call, both together 1.4 (level 8) to 2.4 (level 1) pictures of 60 degrees, much of it behind the rock. The storm is opaque, so storm and shadow add no blending to each other.
- **Lighter setting** (`Thrift`), two steps, each after 3 s under 68 frames a second, each logged as `thrift: step n of 2`. Step 1: half the storm's streaks and chips, less loose snow, no trees behind the middle, one sheet of lantern light at half the rate, and two sheets of shadow for ten (as dark at the rock, one visible edge): about a fifth of its blending. Step 2: no shadow, so nothing see-through is left. Step 1 takes about 1% of the triangles and no draw call; step 2 one draw call. The two-sheet mesh is one more static mesh for each sky, made after the rise and hidden until needed.
- **Camp while it waits:** three more static meshes (`Swell`), drawn only between the set-down and the rise, before the mountain's own.
- **Light on the find:** 39 quads in the moving mesh for 2.8 s, and one colour set on each of six materials a frame while it comes and goes.
- **On the player's table** (`Litter`, `Umbra`), counted on 1, 3, 4 and 8: at most 49 of 60 meshes (one more, the long shadow); wind-blown snow and ice chips at most 280 quads in the moving mesh, 0.02 ms of our own time on the PC; the long shadow is written four times a second while it changes, in at most four frames each. Highest upload seen with them: 284 KB a frame (8). Table edge and shadow outlines are reckoned away from the main thread.

## Uploads by turns (2026-12-24, second pass)

Counted on the PC, the same careful climb with the old and the new version (`Shots.kt - load`). KB as given to the SDK; autoplay's test hands are not in it.

| Level | Uploads a frame: before / now / lighter setting | Mean KB a frame: before / now / lighter | Most KB in a frame: before / now / lighter | Frames with the climbers' mesh now | with the live mesh now |
|---|---|---|---|---|---|
| 1 | 2.23 / 1.48 / 1.05 | 141 / 93 / 70 | 193 / 178 / 156 | 64% | 58% |
| 2 | 1.99 / 1.31 / 1.19 | 141 / 98 / 82 | 197 / 219 / 163 | 69% | 58% |
| 3 | 1.99 / 1.21 / 1.10 | 139 / 95 / 81 | 189 / 170 / 170 | 68% | 51% |
| 4 | 1.99 / 1.39 / 1.25 | 160 / 108 / 89 | 194 / 191 / 191 | 64% | 71% |
| 5 | 2.54 / 1.62 / 1.49 | 171 / 113 / 94 | 256 / 240 / 191 | 66% | 58% |
| 6 | 2.14 / 1.46 / 1.09 | 148 / 108 / 74 | 194 / 185 / 165 | 73% | 59% |
| 7 | 1.99 / 1.35 / 1.19 | 150 / 101 / 80 | 198 / 199 / 176 | 66% | 64% |
| 8 | 2.21 / 1.65 / 1.48 | 193 / 138 / 115 | 282 / 274 / 231 | 67% | 79% |

- **Which mesh:** the climbers are 122 to 145 of the 139 to 193 KB, sent in 99% of the frames before; the live mesh (pennants, signs, wind, moving ropes) 11 to 38 KB in 94 to 99%; still ropes in 1 to 6%; lantern pool in 55% (level 5); long shadow in 24% (level 1), 25 KB each.
- **How:** climbers in the odd frames, all else in the even ones (`PeakView.send`). Climbers go in every frame while a body crosses more than 3 headset pixels a frame (`Stir`; 8 in the lighter setting; 20 pixels to a degree is reckoned, not measured), the live mesh while a rope is pulled or shakes, in a gust, a storm, falling ice or a held haul (`PeakLive.quick`).
- **Picture:** not identical. `Alike.kt`, 311 frames of 1, 4, 5 and 8 at 20 pixels to a degree: 101 alike to the pixel, on average 0.22 to 0.36% of the pixels differ, a seventh to two fifths of what changes from one frame to the next anyway. The worst frames of 4, 5 and 8 were looked at: parts of the picture are one frame old (lantern light, wind plumes).
- **What the time is:** on the emulator the upload call takes 13 to 23 ms a frame whether the worst frame has 159 or 300 KB (g16), so there it is probably mostly waiting. On the headset the slice took 0.30 ms a frame for 150 to 195 KB (TD-012); the full game is not measured there.
- **Blocks:** cap 1150 (1000 in g16) is the live mesh, 1000 also the still ropes, 400 autoplay's hands, which no player has, 800 the pool, 520 the snow between two mountains. g16 20:29:29, 207 ms: the live mesh (no rope was still), while the emulator's compositor wrote nothing for 197 ms. g16 20:34:12 to 20:34:26: uploads refused after 500 ms each, one mesh after another; each mesh paused only for itself. Now one that waited stops all, 200 ms and up to 800 when refused again (`Hold`). Not yet seen to help on a device.
- **Log every 10 s:** `peak: sent in N frames: ...` by mesh, and `peak: long shadow ...`.
