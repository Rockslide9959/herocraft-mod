#!/bin/sh
# Waits until the user's Minecraft (javaw) and every other session's test client are closed. 50 min at most.
i=0
while [ $i -lt 300 ]; do
  n=$(powershell -NoProfile -Command "@(Get-Process javaw -ea 0).Count + @(Get-CimInstance Win32_Process -Filter \"Name like 'java%'\" | ? { \$_.CommandLine -match 'devlaunchinjector' }).Count" | tr -d '\r\n ')
  [ "$n" = "0" ] && exit 0
  sleep 10; i=$((i+1))
done
echo "still busy"; exit 1
