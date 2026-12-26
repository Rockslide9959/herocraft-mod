# go.sh <frames root> <jobs...> : e.g. go.sh C:/tmp/a front:side-mark_11,fp-mark_11 behind:side-mark_11
O="$1"; shift
free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)"); echo "free $free GB"; [ "$free" -ge 6 ] || { echo "too little memory"; exit 9; }
{ echo "$O"; echo "sub:3:6"; for j in "$@"; do echo "call:$j"; done; } > run/callfilm.flag
node scratchpad/low_graphics_options.js run/options.txt
./gradlew compileGametestJava runClient --console=plain > "$O.log" 2>&1; echo "exit $?"; rm -f run/callfilm.flag
grep -E "HARNESS|PROBE|error:|FAILED" "$O.log" | grep -v "missed" | cut -c1-260
