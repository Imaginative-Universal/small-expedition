---
paths:
  - "src/gameplay/**"
  - "src/game/**"
  - "Assets/**/{Gameplay,gameplay}/**/*.cs"
  - "Source/**/{Gameplay,gameplay}/**/*.{h,cpp}"
  - "{app,kit}/src/main/java/**/{gameplay,game,chapters}/**/*.kt"
  - "app/src/main/java/com/*/*/*.kt"
---

# Gameplay Code Rules

- ALL gameplay values MUST come from external config/data files, NEVER hardcoded
- Use delta time for ALL time-dependent calculations (frame-rate independence)
- NO direct references to UI code — use events for cross-system communication
  (Godot signals, C# events, Unreal delegates)
- Every gameplay system must implement a clear interface
- State machines must have explicit transition tables with documented states
- Write unit tests for all gameplay logic — separate logic from presentation
- Document which design doc each feature implements in code comments
- No static singletons for game state — use dependency injection

## Examples

**Correct** (data-driven) — Godot:

```gdscript
var damage: float = config.get_value("combat", "base_damage", 10.0)
var speed: float = stats_resource.movement_speed * delta
```

Unity (values from a ScriptableObject):

```csharp
float damage = combatConfig.BaseDamage;
float speed = stats.MovementSpeed * Time.deltaTime;
```

Unreal (values from a data asset):

```cpp
const float Damage = CombatConfig->BaseDamage;
const float Speed = Stats->MovementSpeed * DeltaTime;
```

**Incorrect** (hardcoded):

```gdscript
var damage: float = 25.0   # VIOLATION: hardcoded gameplay value
var speed: float = 5.0      # VIOLATION: not from config, not using delta
```

## PICO Spatial SDK (Kotlin)

- "External data" is a JSON file under `app/src/main/assets/`, or one Kotlin
  `object` of named tuning values per system. No bare number in the game logic.
- Events are a `SharedFlow`/`StateFlow` or a callback passed in. The game never
  calls into `ui/`.
- Keep the rules (scoring, timing, geometry) in classes that import nothing from
  `com.pico.spatial.*`: only those can be unit-tested on the PC.
- The player acts with hands, gaze-and-pinch or controllers. Never assume a keyboard,
  mouse or gamepad.

```kotlin
val damage = CombatTuning.BASE_DAMAGE
position += tuning.moveSpeed * deltaSeconds
```
