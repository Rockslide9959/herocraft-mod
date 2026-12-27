#!/bin/bash
# quiet_pair.sh <log folder>: the speed numbers that count, new City then today's City, with the modpack's mods. Every game goes through quiet_game.sh, at full threads.
# Stops at once, without numbers, if a game from the CurseForge folder is open; notes it when one opens on the way.
S="$1"; B=scratchpad/v01811/bigcity; export PRIO=normal QUIET_THREADS=0
theirs(){ powershell -NoProfile -c "@(Get-CimInstance Win32_Process -Filter \"Name='javaw.exe'\" | Where-Object { \$_.CommandLine -match 'Instances' }).Count" | tr -d '\r'; }
one(){ [ "$(theirs)" = 0 ] || { echo "$1: NOT RUN, the user's game is open"; return; }
  rm -f $S/$1.bad; ( while sleep 20; do [ "$(theirs)" = 0 ] || echo "opened $(date +%T)" >> $S/$1.bad; done ) & w=$!
  BIG=$2 bash $B/pack.sh $S/$1.log $3 $4 | grep "perf\|exit\|free"; kill $w
  [ -f $S/$1.bad ] && echo "$1: THROW AWAY, the user's game opened: $(head -1 $S/$1.bad)" || echo "$1: nothing of the user's was open"; }
one q_new true 1 "perf"; one q_old false 7 "oldfull perf"
