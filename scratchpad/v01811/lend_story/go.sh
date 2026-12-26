# go.sh <out dir> <friend:parts friend:whole dog:parts dog:whole>   one client, all takes; run it through the shared gradle_own.sh
O="$1"; shift; mkdir -p run
{ echo "$O"; for j in "$@"; do echo "$j"; done; } > run/lendstory.flag
node scratchpad/low_graphics_options.js run/options.txt
./gradlew runClient --console=plain > "$O/run.log" 2>&1; echo "client exit $?"
rm -f run/lendstory.flag
