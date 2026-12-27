#!/bin/bash
# Builds a jar with the perf (and with "film": the film) harness in it and takes the harness out again.
#   bash scratchpad/v01811/mk12_nanotech/perf/build.sh <notes folder> <session name> <jar to write> [film]
S=scratchpad/v01811/mk12_nanotech
trap 'node $S/perf/perf.js remove; [ -n "$4" ] && node $S/harness.js remove' EXIT
node $S/perf/perf.js install; [ -n "$4" ] && node $S/harness.js install x x
bash "$1/gradle_own.sh" "$2" ./gradlew remapJar --console=plain 2>&1 | grep -E "error|warning: \[|BUILD|\.java|own\]" | head -40
git checkout -- src/client/resources/projecthero.client.mixins.json src/main/resources/fabric.mod.json
mkdir -p "$(dirname "$3")"; cp "$(ls -t build/libs/*.jar | grep -v -E 'sources|dev' | head -1)" "$3" && ls -la "$3"
