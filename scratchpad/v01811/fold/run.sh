#!/bin/bash
# Waits for 8 GB of free memory (up to 25 min), then runs the film client once. bash scratchpad/v01811/fold/run.sh
for i in $(seq 1 100); do
	m=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1KB)" | tr -d '\r')
	[ "$m" -ge 8192 ] && break
	sleep 15
done
[ "$m" -ge 8192 ] || { echo "no memory: $m MB"; exit 4; }
echo "free $m MB"
node scratchpad/low_graphics_options.js run/options.txt
timeout 1400 ./gradlew runClient --console=plain > "$TEMP/fold/client.log" 2>&1
echo "client exit $?"
grep "HARNESS\|FAILED\|error:" "$TEMP/fold/client.log" | head -60
