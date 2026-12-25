#!/bin/bash
# live.sh open                      one film client that stays open (run it in the background; close it with: live.sh close)
# live.sh shoot <regex> <out> [src.java,...] [texture,...]   compiles just those files, swaps them in, reads those textures again, films
#   (method bodies only: new methods, fields or lambdas need a fresh client)
# live.sh close                     ends the client and takes the harness out of src again
set -u
case $1 in
open)
	[ "$(powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"Name like 'java%'\" | ? { \$_.CommandLine -match 'herocraft test' }).Count" | tr -d '\r')" = 0 ] || { echo "the user is playing"; exit 5; }
	node scratchpad/capes/harness.js install; touch run/capefilm.live; printf '%s\n%s\n' "$3" "$2" > run/capefilm.flag
	node scratchpad/low_graphics_options.js run/options.txt
	./gradlew --init-script scratchpad/capes/live.gradle runClient > run/film.log 2>&1 ;;
shoot)
	n=$(grep -ac "HARNESS\] done" run/film.log)
	if [ -n "${4:-}" ]; then
		L="$(cygpath -m "$(mktemp -d)")"; IFS=, read -ra F <<< "$4"
		{ echo "-nowarn"; echo "-proc:none"; echo "--release 21"; echo "-d \"$L\""; echo "-cp \"$(tr '\\' '/' < run/live.cp)\""; } > "$L/args"
		javac "@$L/args" "${F[@]}" 2>&1 | grep -A3 "error" && exit 1
		(cd "$L" && find . -name '*.class' | while read -r c; do k=${c#./}; k=${k%.class}; echo "redefine ${k//\//.} $L/${c#./}"; done; ) > "$L/cmds"
		{ sleep 1; cat "$L/cmds"; sleep 1; echo quit; } | jdb -connect com.sun.jdi.SocketAttach:hostname=127.0.0.1,port=5017 2>&1 | grep -i "error\|not \|unsupported" | head -5
	fi
	for t in $(echo "${5:-}" | tr , ' '); do cp src/main/resources/assets/projecthero/$t build/resources/main/assets/projecthero/$t; done
	rm -f run/capefilm.tmp; printf '%s\n%s\n%s\n' "$3" "$2" "${5:-}" > run/capefilm.tmp; mv run/capefilm.tmp run/capefilm.flag
	for i in $(seq 220); do [ "$(grep -ac "HARNESS\] done" run/film.log)" -gt "$n" ] && { sleep 1; echo filmed; exit 0; }; sleep 0.5; done; echo "no answer"; exit 1 ;;
close)
	rm -f run/capefilm.live; sleep 4; node scratchpad/capes/harness.js remove ;;
esac
