# Phase 6: Parse check and capture on Unity, Unreal and PicoSpatial

Read only when the engine is Unity, Unreal or PicoSpatial. Report the command, its exit code
and any error lines. No executable: `parse NOT VERIFIED — engine binary not
available`.

## Unity

**Parse check:** the `commands.smoke` command (`-batchmode -quit -projectPath .
-logFile -`). Exit 1 with `error CS…` lines means a script does not compile.

**Capture** needs `Assets/Scripts/ScreenshotOnArg.cs`, given word for word in
`run-and-observe.md` (named in `SKILL.md`, Phase 6). When the project has none
(look for `Assets/**/ScreenshotOnArg.cs`), ask "May I write
`Assets/Scripts/ScreenshotOnArg.cs`?" and write it exactly as given before
launching. Declined: nothing can capture, so report
`Run result: NOT VERIFIED — ScreenshotOnArg.cs not written`.

## Unreal

**Parse check:** build the editor target. A compile error fails it (`Result:
Failed`, non-zero exit).

- Windows: `"<UE root>/Engine/Binaries/DotNET/UnrealBuildTool/UnrealBuildTool.exe" <Project>Editor Win64 Development -Project="<absolute path>/<Project>.uproject"`
- Linux: `"<UE root>/Engine/Build/BatchFiles/Linux/Build.sh" <Project>Editor Linux Development -Project=…`
- macOS: `"<UE root>/Engine/Build/BatchFiles/Mac/Build.sh" <Project>Editor Mac Development -Project=…`

The commands are from Epic's documentation, as recorded in
`docs/engine-reference/unreal/current-best-practices.md` ("Command Line").

**Capture:** launch straight into the map the story touched, as
`run-and-observe.md` gives it.

## PicoSpatial

**Parse check:** the `commands.build` command (`:app:assembleDebug`), after checking
that no other Gradle build is running. Exit 0 with `BUILD SUCCESSFUL` passes; an
`e: file:///…` line names what does not compile. Foreground, one at a time, longest
timeout. No CPU use for a minute: it is stuck, so stop this build and say so.

**Unit tests,** when the story has them: `bash .claude/scripts/test-run.sh
PicoSpatial`. Read its `rule` row: only `picospatial:pass` is a pass. `gradle-busy`,
`no-tests`, `zero-tests` and `stale-results` mean nothing was verified.

**Capture:** after the build, `bash tools/emu/check_app.sh <story-slug> <secs>` as a
background command. Wait for its completion notice, read `logcat.txt` for the autoplay
steps and `FATAL EXCEPTION` (exit 0 proves neither), then copy the
pictures into the evidence folder and look at them, as `run-and-observe.md`
("PicoSpatial") gives it.
