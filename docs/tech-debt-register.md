# Tech debt register

| # | Since | What | Risk | What would settle it |
|---|---|---|---|---|
| 1 | 2026-12-24 | Leaving the app (Stage paused) does not open the menu: daylight and sound loops may run on. | A run lost while the headset is off | A headset check of what the SDK calls when the Stage loses focus |
| 2 | 2026-12-24 | Meshes of an ended climb are not closed; each Restart bakes about 30 new small ones. | Memory after many Restarts in one session | `MeshResource.close()` after the root is removed, tried over 20 Restarts (`monsters-pico` RoomMesh.kt:154 closes one) |
| 3 | 2026-12-24 | The kit copies the whole scan on the main thread, up to four times in the first seconds. | One dropped frame each | The kit's `frames:` line around `room: now from scan mesh` |
| 4 | 2026-12-24 | `Boards` in play/Grabber.kt repeats panel positions of Host.kt and TheGame.kt. | A moved panel and a missed press | One shared place for panel positions |
| 5 | 2026-12-24 | No test for "the rearmost climber slips first" when several lose their grip together. | A silent rule change | A wind test with two climbers at grip 0 |
