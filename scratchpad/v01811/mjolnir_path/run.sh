#!/bin/bash
# run.sh SEED scene,scene : one client with the harness installed; prints what it measured
echo "$1 $2" > run/mjpath.flag; node scratchpad/low_graphics_options.js run/options.txt; ./gradlew runClient > build_run.log 2>&1; grep -E "\[MJ\]|error:|Exception|\tat com.projecthero" build_run.log | head -80
