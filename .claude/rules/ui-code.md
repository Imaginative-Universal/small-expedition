---
paths:
  - "src/ui/**"
  - "Assets/**/{UI,Ui,ui}/**/*.cs"
  - "Source/**/{UI,Ui,ui}/**/*.{h,cpp}"
  - "{app,kit}/src/main/java/**/ui/**/*.kt"
---

# UI Code Rules

- UI must NEVER own or directly modify game state — display only, use commands/events to request changes
- All UI text must go through the localization system — no hardcoded user-facing strings
- Support both keyboard/mouse AND gamepad input for all interactive elements
- All animations must be skippable and respect user motion/accessibility preferences
- UI sounds trigger through the audio event system, not directly
- UI must never block the game thread
- Scalable text and colorblind modes are mandatory, not optional
- Test all screens at minimum and maximum supported resolutions

## PICO Spatial SDK (Kotlin)

Where these differ from the lines above, these win:

- Input is hands, gaze-and-pinch and controllers, not keyboard, mouse or gamepad.
  Every target shows hover and pinch feedback and is large enough to pinch.
- Build panels with SpatialUI (`com.pico.spatial.ui.*`) inside `PicoTheme`. No
  Material or Material3. Every panel is themed to the game, never default grey glass,
  and stays within reach.
- Text goes through the kit's `t(en, zh)`: English and Chinese together, no string table.
- "Resolutions" means distances and head heights: check that text reads at the
  panel's real distance, seated and standing.
- No forced motion of the player's view: comfort comes before effect.
