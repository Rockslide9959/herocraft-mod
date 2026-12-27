# go.sh <outname> <jobs...>
S="C:/Users/ethan/AppData/Local/Temp/claude/s/921643581173/scratchpad"; O="$S/$1"; shift
free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)"); echo "free $free GB"; [ "$free" -ge 8 ] || { echo "too little memory"; exit 9; }
{ echo "$O"; echo "${SUB:-sub:3:6}"; for j in "$@"; do echo "$j"; done; } > run/callfilm.flag
node scratchpad/low_graphics_options.js run/options.txt
bash "C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997/gradle_own.sh" suit-calls ./gradlew runClient --console=plain > "$O.log" 2>&1; echo "exit $?"; rm -f run/callfilm.flag
grep "HARNESS" "$O.log" | grep -v "missed" | cut -c1-260; grep -c missed "$O.log"
