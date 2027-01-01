#!/bin/bash
# One self-driving client with the named parts: bash scratchpad/v01812/targeting/film.sh <out dir> <parts>   (from the worktree root)
mkdir -p "$1"
H=scratchpad/v01812/targeting
node $H/harness.js install "$1" "$2" || exit 1
node scratchpad/low_graphics_options.js run/options.txt
bash $H/play.sh ./gradlew --offline --priority low runClient > "$1/game_$(echo $2 | tr , _).log" 2>&1; code=$?
node $H/harness.js remove
grep -E "error:|FAILED|\[HARNESS\]|\[play\]|BUILD" "$1/game_$(echo $2 | tr , _).log" | grep -v "shot " | tail -40
echo "exit $code"
