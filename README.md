# Small Expedition

A mixed-reality game for PICO, built with the PICO Spatial SDK (Kotlin) for the PICO Space Program Developer
Competition 2027.

## Build and run

Requirements: Android Studio (its JBR as `JAVA_HOME`), Android SDK 35, a PICO headset on OS 6.x or the PICO emulator.

```
./gradlew :app:assembleDebug
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
```

On first launch the app asks for hand tracking and spatial data (room understanding); allow both.

## Controls

See the in-game prompts. Everything works with hands, and with gaze and pinch.
