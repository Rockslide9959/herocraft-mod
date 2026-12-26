#!/bin/bash
# quiet.sh <command...>: runs it with both build slots, taken together, only once nobody builds or waits. Never holds one while waiting for the other.
N=/c/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997
a=$N/gradle_slot_1.taken; b=$N/gradle_slot_2.taken; calm=0
while :; do
  if [ -z "$(find $N/gradle_queue -type f -newermt '-30 seconds')" ] && [ ! -d $a ] && [ ! -d $b ]; then calm=$((calm+1)); else calm=0; fi
  if [ $calm -ge 5 ] && mkdir $a 2>/dev/null; then
    if mkdir $b 2>/dev/null; then break; fi
    rmdir $a; calm=0
  fi
  sleep 3
done
for s in $a $b; do echo "city-generator $(date +%H:%M:%S) quiet speed run" > $s/owner; done
export GRADLE_USER_HOME="$(cygpath -m /c/Users/ethan/AppData/Local/Temp/claude/gradle-homes/city-generator)"
trap './gradlew --stop >/dev/null 2>&1; for s in $a $b; do rm -f $s/owner; rmdir $s; done' EXIT
echo "[quiet] starts $(date +%H:%M:%S)"; "$@"; echo "[quiet] done $(date +%H:%M:%S)"
