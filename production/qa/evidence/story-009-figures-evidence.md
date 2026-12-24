# Evidence: Six people, one poster

**Pictures**: `production/qa/evidence/story-009-figures/` 01-six-at-the-title.png, 02-six-at-flag-1.png, 03-six-near-flag-2.png, 04-camp-rope-and-flags-at-a-glance.png; also story-004-steep/02-the-leader-tugs.png and story-007-result/05-result-at-dusk.png
**Looked at by**: art-director agent, 2026-12-24 (the same views from an earlier run, app code ac11086: AC-S9a PASS); lead session, 2026-12-24 (these pictures, app code 81132bc)
**What it shows**:
- AC-S9a: 004/02, uncropped from the player's eye: red on the rope; plum, green, rose, blue and yellow at flag 1; the orange rope, two red flags and the tent in the same view. 009/01 shows all six face on.
- Since the art-director's look the back row stands half a place aside. At flag 2 all six can now be counted (007/05); before, three hid the other three.
- AC-S9b, from the log, highest value of the four runs: at most 24 meshes of ours drawn at once (limit 60), 195 KB uploaded in one frame (limit 200), simulation 0.24 ms and mesh writing 1.15 ms on average (limits 1 and 3).
**What it does not show**:
- The six at flag 3 are about 50 px wide and cannot all be told apart there.
- Two costs AC-S9b has no limit for: the SDK's own upload call takes 10 to 12 ms a frame in these runs, up to 19 in earlier ones on the emulator, and autoplay's test hands add up to 55 KB more. Every run has single hitches; the largest in each was 321 to 506 ms (406 ms in a fifth run, r11-lean). Most are that same upload call blocking (`dyn: upload blocked`); why it blocks is not known. Breaks architecture.md's limit of no gap over 100 ms after 15 s (TD-011, TD-012).
- Frame rate, scale and colour on a headset.

## Sign-Off
| Role | Name | Date | Signature |
|------|------|------|-----------|
| Agent review | art-director agent, lead session | 2026-12-24 | [x] Reviewed |
| Owner | | | Deferred — pending owner headset review |
