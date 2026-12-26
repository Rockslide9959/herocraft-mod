#!/bin/bash
# when_free.sh <GB> <command...>: waits (up to 15 minutes) until that much memory can still be handed out, so nobody's game is squeezed
need=$1; shift
for i in $(seq 1 90); do
  f=$(powershell -NoProfile -Command "[int]((Get-CimInstance Win32_OperatingSystem).FreeVirtualMemory/1MB)" | tr -d '\r')
  [ "$f" -ge "$need" ] && { echo "HARNESS memory free: $f GB"; exec "$@"; }
  sleep 10
done
echo "HARNESS not started: only $f GB free"; exit 9
