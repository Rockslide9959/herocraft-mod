#!/bin/bash
# One self-driving client with the named jobs, from the worktree root. It stops by itself when the user's own game opens.
#   bash scratchpad/v01812/hb_classic/film.sh <out dir> "<sub:frames a tick:ticks a second or ->" <job> [job...]      jobs: see HulkbusterClassicHarness
out="$1"; sub="$2"; shift 2; mkdir -p "$out" run
busy=$(tasklist 2>/dev/null | grep -ciE '^(javaw|Warframe)'); [ "$busy" != 0 ] && { echo "[film] the user's game is open: not started"; exit 77; }
node scratchpad/v01812/hb_classic/harness.js install || exit 1
node scratchpad/low_graphics_options.js run/options.txt
{ echo "$out"; [ "$sub" != - ] && echo "$sub"; printf '%s\n' "$@"; } > run/hb1film.flag
here=$(basename "$PWD")
./gradlew --offline --priority low runClient > "$out/game.log" 2>&1 & job=$!
while kill -0 $job 2>/dev/null; do
  sleep 8
  if tasklist 2>/dev/null | grep -qiE '^(javaw|Warframe)'; then
    echo "[film] the user opened a game: stopping"
    powershell.exe -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | ? { \$_.CommandLine -match '$here' } | % { Stop-Process -Id \$_.ProcessId -Force }"
    kill $job 2>/dev/null; break
  fi
done
wait $job; code=$?
rm -f run/hb1film.flag; node scratchpad/v01812/hb_classic/harness.js remove
grep -E "error:|FAILED|\[HARNESS\]|Exception|BUILD" "$out/game.log" | grep -v "shot " | tail -60; echo "exit $code"
