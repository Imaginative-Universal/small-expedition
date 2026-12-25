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
- **See-through:** one mesh at any time, the shadow at the foot: ten sheets in one draw call, their area 1.3 to 2.6 pictures of 60 degrees, much of it behind the rock. On 8 it is 1.3. The storm is opaque, so storm and shadow add no blending to each other.
- **Lighter setting** (`Thrift`), two steps, each after 3 s under 68 frames a second, each logged as `thrift: step n of 2`. Step 1: half the storm's streaks and chips, less loose snow, no trees behind the middle, one sheet of lantern light at half the rate, and two sheets of shadow for ten (as dark at the rock, one visible edge): about a fifth of its blending. Step 2: no shadow, so nothing see-through is left. Step 1 takes about 1% of the triangles and no draw call; step 2 one draw call. The two-sheet mesh is one more static mesh for each sky, made after the rise and hidden until needed.
- **Camp while it waits:** three more static meshes (`Swell`), drawn only between the set-down and the rise, before the mountain's own.
- **Light on the find:** 39 quads in the moving mesh for 2.8 s, and one colour set on each of six materials a frame while it comes and goes.
