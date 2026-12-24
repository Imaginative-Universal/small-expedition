---
paths:
  - "src/ai/**"
  - "Assets/**/{AI,Ai,ai}/**/*.cs"
  - "Source/**/{AI,Ai,ai}/**/*.{h,cpp}"
  - "{app,kit}/src/main/java/**/ai/**/*.kt"
---

# AI Code Rules

- AI update budget: 2ms per frame maximum — profile to verify
- All AI parameters must be tunable from data files (behavior tree weights, perception ranges, timers)
- AI must be debuggable: implement visualization hooks for all AI state (paths, perception cones, decision trees)
- AI should telegraph intentions — players need time to read and react
- Prefer utility-based or behavior tree approaches over hard-coded if/else chains
- Group AI must support formation, flanking, and role assignment from data
- All AI state machines must log transitions for debugging
- Never trust AI input from the network without validation
- PICO (Kotlin): the frame is 13.9 ms at 72 fps, so 2 ms is a ceiling, not a target;
  measure it on the headset only. "Data files" and testable classes: see the PICO
  section of `gameplay-code.md`. Skip the network and group-AI lines in a game with neither.
