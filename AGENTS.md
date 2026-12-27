# Small Expedition

A mixed-reality game for PICO (Spatial SDK, Kotlin): thumb-sized mountaineers climb your real room on the ropes you
string for them by hand. Package `com.jamesashley.expedition`. Store tag: Puzzle / Casual. Features: Hand Tracking, Eye Tracking, MR.

- **The game is in `design/game-brief.md`.** It is fixed: build from it, do not rewrite it.
- What the headset has and has not been seen to do: `D:\Source\Repos\studio-experiment\capability-sheet.md`.
  Do not put the core on anything it lists as unproven without a fallback.
- A browser toy of this game's loop, with notes on what building it taught:
  `D:\Source\Repos\studio-experiment\toys\expedition\` (`index.html`, `NOTES.md`). It is a sketch of the rules,
  not code to port.

## Design rules

- Something striking in the first 30 s, the first goal done within 2 minutes, a short
  skippable intro, controls taught at the moment of use. Narration plain and concrete, no extended metaphor.
- 3D things in the real room, early. Panels support the play; they are not the play.
- Frame rate: 72 fps floor on the headset, first frame within 5 s, menu within 10 s.
- Every panel themed to the game (never default gray glass) and within reach. In-Stage attachment panels only;
  never a system window beside a Full Stage (OS 6.4 freezes it on low fps).
- Quit and Restart side by side, always reachable (the kit's button bar). A settings panel. English
  only. The kit's menu
  has no language choice and `Kit.chinese` stays false; write text in English only (`t(en, en)` or a plain string).
- Everything playable by hand tracking AND by gaze and pinch; controllers should work.
- **Eye tracking works in this kit.** The
  permission is requested with the other two; gaze falls back to head direction if it is refused; the emulator
  reports success but its gaze is fixed straight ahead. Use real gaze
  where it matters, and give autoplay a fake gaze.

## Where things are

- This repo was made by `D:\Source\Repos\fui-lab\tools\newgame\make_game.py`, with the kit taken from
  `an earlier project` (fui-lab's brought up to arcana-lab's: 11 ms loop, `ctx.face`, eye-tracking permission, pointing
  is not a fist, the Dyn upload fix; English only). The kit (`kit/`) is yours to change. List any kit fix you make in
  `D:\Source\Repos\FUI-LAB-FINDINGS.md` under this game's name so the other games can take it.
- The kit's main pieces:
  - `Host.kt`: one Stage, the scene, panels, Menu/Restart/Quit.
  - `Chapters.kt`: `Game` and `Chapter`; one chapter alive at a time, `game.go(i)`, progress saved.
  - `Save.kt`: progress and best scores.
  - `platform/HandRig.kt`: `HandPose` (curls, pinch per finger, fist, flat, palm, twist, velocity), `Stroke` (circle
    and line recognition), `FakePose`/`FakeHand` (fake hands for autoplay, `FakeHand.aim`).
  - `platform/RoomModel.kt`: `RoomSource` (scan mesh, then wall planes, then a made-up room).
  - `scene/Dyn.kt`: `DynLines`, `DynQuads`, `Motes`, rebuilt every frame.
  - `scene/BakeMesh.kt`: static coloured meshes.
  - `scene/SegFont.kt`, `scene/TextMesh.kt`: 3D text .
  - `audio/Voices.kt`: live synth. `audio/Sfx.kt`: one-shot sounds.
- The source scenes are in `D:\Source\Repos\fui-lab\apps\<scene>\` (read-only for you), each with a `NOTES.md` on
  how it works, its pose thresholds, and what was never seen on a headset. They are 1,500–2,000-line single files
  with their own panels and demo scripts: lift the mechanics (gesture reading, meshes, sounds) into chapters, don't
  drop scenes in whole.
- Clips of every scene: `D:\Source\Repos\fui-lab\shots\<scene>\<scene>.mp4`.
- None of the gesture thresholds have been tuned on real hands yet. Log pose values once a second (`pose:` lines)
  so a headset session can tune them, and tune early.

## Machine rules (shared PC, see `D:\Source\Repos\CLAUDE.md`)

- **Gradle:** foreground only, one build at a time on the whole machine. First check that no other project's Gradle
  `java.exe` is running and wait if it is. Run `tools\gradle\unsuspend.ps1` in the background during the build
  (something on this PC suspends Gradle). Use `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr` and
  `.\gradlew.bat --no-daemon --no-watch-fs "-Pkotlin.compiler.execution.strategy=in-process" :app:assembleDebug`.
- **Emulator:** shared through the lock file `D:/Source/Repos/.emu-lock`. `bash tools/emu/check_app.sh <name> <secs>`
  takes the lock, restarts the emulator, installs with the `autoplay` flag, records `shots/<name>/`, and frees the
  lock. Never clear another project's tag, even an old one: another session may still be using the emulator.
- **Headset:** at its adb address, lock folder `D:\Source\Repos\.headset-lock` with
  `owner.txt`. Ask the owner before taking headset screenshots.
- **Never commit:** keystores, `local.properties`, `.env*`, or anything showing the owner's room.
- **This repo is public.** Everything committed can be read by anyone, for good: files, every earlier version, messages.
  Commit by `bash tools/studio/commit.sh`: `jamesashley1` alone, no co-author line. Push finished work to `origin main`, at
  least on every day with commits. Never force, amend what was pushed, or change a date.
- **Pictures from the headset** go in `shots-headset/` (ignored), never in `production/qa/evidence/`.
- **Headset results** (what was seen, said, timed or measured on a headset) go in the ignored working notes, never in a public
  file or a commit message.
- Working notes (log, questions to the owner, reviews) are ignored by git and stay on this PC. No other file may quote them.
- SpatialUI (`com.pico.spatial.ui.*`) inside the kit's theme only, no Material. Public SDK APIs only; grep for a
  real use (here, in fui-lab, or `an earlier project`) before using any SDK class.
- Don't call anything working without evidence: a build, an emulator run with every autoplay step reached, a log.

## Tools in this repo
- `tools/emu/check_app.sh <name> [seconds]` takes the emulator lock, installs fresh (uninstalls this game's own
  package first, so it starts at chapter 0), records, writes `shots/<name>/` and releases the lock. It does not build,
  it waits without limit while another project holds the lock, and a zero exit does not mean the app survived: build
  first, run it as a background command, then read its log for the autoplay steps and for `FATAL EXCEPTION`.
- `tools/emu/headset_perf.sh`: frame-rate reading on the headset. Headset use needs the owner's go-ahead.
- Placeholder voice lines, if any: ComfyUI `text_to_speech`; ElevenLabs only once final, and only after asking.

The starter app (`app/`) has a title chapter and an empty first chapter; replace both. Check it builds and runs
first, to prove the setup.
