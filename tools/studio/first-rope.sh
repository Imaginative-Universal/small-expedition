#!/usr/bin/env bash
# Clumsy hands at their first rope on the PC (app/src/pc/.../play/FirstRope.kt), through the pinch code, Grabber and simulation that
# ship. Compiles these over the last Gradle build, so a change to them counts at once; build first if other files have changed.
#   SIM=<folder>: the simulation from there, when somebody is changing it.
#   NOLESSON=1: nothing is learned.   LEARNED=44: what the hands before this player taught, mm.   KINDER=1: with the rule for lost hands that is proposed.
#   BREAKS=0: the system's pinch never breaks off by itself.   SHUT="25 35": how near the tips come as the tracker sees them, mm
#   bash tools/studio/first-rope.sh       ROPES=100 LEVELS="1 2"   fewer      STORY="1 Fingers 17"   one, line by line
set -u; export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="$AS/jbr/bin/java"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1
W=build/first-rope; mkdir -p $W/lib $W/classes
jar() { cygpath -m "$(find $G/$1 -name "$2" 2>/dev/null | sort | tail -1)"; }
aar() { [ -s $W/lib/$1.jar ] || unzip -p "$(find $G/$2 -name "$3" | sort | tail -1)" classes.jar > $W/lib/$1.jar; }
V=$(sed -nE 's/^spatialBom *= *"([^"]+)".*/\1/p' gradle/libs.versions.toml)
for m in core sense tracking foundation; do aar $m com.pico.spatial.$m "$m-$V.aar"; done
aar compose androidx.compose.runtime/runtime-android "runtime.aar"; rm -f $W/lib/core2.jar
JU=$(jar junit/junit junit-4.13.2.jar); HA=$(jar org.hamcrest hamcrest-core-1.3.jar); CO=$(jar androidx.collection "collection-jvm-*[0-9].jar")
# A copy of the build's classes, taken only while they are whole: somebody else's Gradle empties the folder as it begins.
for m in app kit; do o=$m/build/tmp/kotlin-classes/debug; f=com/jamesashley/expedition/$([ $m = app ] && echo App.class || echo kit/Kit.class)
  if [ -s $o/$f ] && [ $o/$f -nt $W/$m/$f ]; then rm -rf $W/$m; mkdir -p $W/$m; cp -rp $o/. $W/$m/; fi
  [ -s $W/$m/$f ] || { echo "FIRST ROPE: no classes of $m; run tools/studio/build.sh first, or wait for the build that is on"; exit 1; }
done
B="$W/app;$W/kit"
L="$(ls $W/lib/*.jar | tr '\n' ';')$CO;$(cygpath -m ~/AppData/Local/Android/Sdk/platforms/android-35/android.jar);$K/kotlin-stdlib.jar;$K/kotlinx-coroutines-core-jvm.jar;$JU;$HA"
S=app/src/main/java/com/jamesashley/expedition; P=app/src/pc/java
rm -rf $W/classes; mkdir -p $W/classes
"$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name app_debug -Xfriend-paths=${B/;/,} -cp "$B;$L" -d $W/classes \
  kit/src/main/java/com/jamesashley/expedition/kit/platform/Hands.kt kit/src/main/java/com/jamesashley/expedition/kit/platform/SystemPinch.kt kit/src/main/java/com/jamesashley/expedition/kit/platform/TipLesson.kt kit/src/main/java/com/jamesashley/expedition/kit/PickTargets.kt ${SIM:-$S/sim} $S/play/Grabber.kt $S/play/CampPlacer.kt \
  $P/stubs $P/com/jamesashley/expedition/play/{FirstRope,FirstRopeTest,PalmStart}.kt || { echo "FIRST ROPE: DOES NOT COMPILE"; exit 1; }
# core.jar names a class only the headset has; nothing here calls it, so the check for it is off.
"$J" -Xmx1g -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -cp "$W/classes;$B;$L" org.junit.runner.JUnitCore com.jamesashley.expedition.play.FirstRopeTest 2>&1 | grep -vE "^\s+at (org.junit|java.base|jdk.internal)" | tee $W/result.txt
