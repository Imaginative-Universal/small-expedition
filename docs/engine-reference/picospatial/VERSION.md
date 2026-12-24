# PICO Spatial SDK: version reference

| Field | Value |
|-------|-------|
| **Engine Version** | 6.2.8 |
| **Installed at pin time** | 6.2.8 (spatialBom in gradle/libs.versions.toml) |
| **Language** | Kotlin |
| **Last verified** | 2026-12-23, read from the Gradle file |

**The truth is `gradle/libs.versions.toml`**, key `spatialBom`. Read it before giving any
SDK advice; if the table above disagrees, the Gradle file wins.

There is no API snapshot in this folder, and no `breaking-changes.md` or
`deprecated-apis.md`. Do not fill the gap from memory. To confirm that a class, method or
Gradle coordinate exists, look in this order:

1. this repo's own `app/` and `kit/` source;
2. `D:/Source/Repos/fui-lab`, then the sibling PICO repos in `D:/Source/Repos`, checking
   that they use the same `spatialBom`;
3. a build that compiles it.

None of them shows it: write `NOT SOURCEABLE — <the API> is not covered by
docs/engine-reference/picospatial/` and choose a proven way. Public APIs only.
