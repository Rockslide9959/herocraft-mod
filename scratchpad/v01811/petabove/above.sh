#!/bin/bash
# from the repo root: [PET=horse SIT=1 RIDE=1] bash scratchpad/v01811/petabove/above.sh <build dir> <args of AbovePreview after the furs...>  (NOBUILD=1: as built). No Gradle, no client.
B="$1"; shift; mkdir -p "$B/src" "$B/out"; D=scratchpad/v01811/petabove; C=src/client/java/com/projecthero/mod/client/ironman; E=src/main/java/com/projecthero/mod/ironman; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; G=~/.gradle/caches
LIB="$(git rev-parse --git-common-dir)/../.gradle/loom-cache/minecraftMaven/net/minecraft"
[ -f "$B/mc.jar" ] || cp "$(ls "$LIB"/minecraft-clientOnly*/*/*loom*.jar | head -1)" "$B/mc.jar"; [ -f "$B/com.jar" ] || cp "$(ls "$LIB"/minecraft-common*/*/*loom*.jar | grep -v sources | head -1)" "$B/com.jar"
[ -f "$B/joml.jar" ] || cp $G/modules-2/files-2.1/org.joml/joml/1.10.5/*/joml-1.10.5.jar "$B/joml.jar"; [ -f "$B/gson.jar" ] || cp $G/modules-2/files-2.1/com.google.code.gson/gson/2.10.1/*/gson-2.10.1.jar "$B/gson.jar"
CP=""; for j in mc com joml gson; do CP="$CP$(cygpath -m "$B/$j.jar");"; done
if [ -z "$NOBUILD" ]; then cp $D/AbovePreview.java.txt "$B/src/AbovePreview.java"; node scratchpad/v01811/dogclimb/stubs.js "$B/src"
"$J/javac" -nowarn -proc:none -encoding UTF-8 -d "$B/out" -cp "$CP" "$B/src/"{AbovePreview,PetBody,PetArmorLayer}.java $C/{PetAboveRig,PetFur,WolfArmorPlates,IronManBoxes,PetArmorPlates}.java $E/entity/{PetAbove,PetPlates}.java $E/suit/MicroRepeaterSchedule.java 2>&1 | grep -v "^warning\|class file\|reason:" | head -40; fi
[ -d "$B/furs" ] || (cd "$B" && "$J/jar" xf $(cygpath -m $G/fabric-loom/1.21.1/minecraft-client.jar) assets/minecraft/textures/entity && mv assets/minecraft/textures/entity furs && rm -rf assets)
"$J/java" $JOPT -Dpet=${PET:-wolf} ${SIT:+-Dsit=1} ${RIDE:+-Dride=1} -Dmodels="$(cygpath -m "$B/src/models.json")" -Djava.awt.headless=true -Djava.util.concurrent.ForkJoinPool.common.parallelism=${THREADS:-8} -cp "$(cygpath -m "$B/out");$CP" com.projecthero.mod.client.ironman.AbovePreview ${SUIT:-mark_11} "$(cygpath -m "$B/furs")" "$@"
