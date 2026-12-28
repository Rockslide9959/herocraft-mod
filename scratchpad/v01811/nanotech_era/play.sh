#!/bin/bash
# Runs a command only while the user's own Minecraft (javaw.exe, CurseForge) is closed; stops it when they open it. Exit 77 = stopped for them.
#   bash scratchpad/v01811/nanotech_era/play.sh <command...>
mc() { tasklist //FI "IMAGENAME eq javaw.exe" 2>/dev/null | grep -qi javaw; }
mc && { echo "[play] the user's Minecraft is open: not started"; exit 77; }
"$@" & job=$!
while kill -0 $job 2>/dev/null; do
  sleep 10
  if mc; then
    echo "[play] the user opened Minecraft: stopping $(date +%H:%M:%S)"
    wp=$(cat /proc/$job/winpid 2>/dev/null)
    # this checkout's own game, then our own process tree
    powershell.exe -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | ? { \$_.CommandLine -match 'ironman-nanotech-era-b2a7d3|gradle-homes.nanotech-era' } | % { Stop-Process -Id \$_.ProcessId -Force }"
    kill $job 2>/dev/null; sleep 5; [ -n "$wp" ] && taskkill //T //F //PID $wp >/dev/null 2>&1
    exit 77
  fi
done
wait $job
