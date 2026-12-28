#!/bin/bash
# Films The Incursion: the harness on top of this checkout's build, then the game itself (it closes by itself).
#   bash <notes>/quiet_game.sh incursion bash scratchpad/incursion/play.sh "<scene|short|fight|sky|quick>" <out dir>
set -e
here="$PWD"; W="${FILM_TMP:-$(cygpath -m "$TEMP")/incursion_film}/play"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; O="$2"
rm -rf "$W"; mkdir -p "$W/main" run "$O"
put() { for d in "$@"; do [ -d "$d" ] || continue; r=0; MSYS_NO_PATHCONV=1 robocopy "$(cygpath -w "$d")" "$(cygpath -w "$W/main")" /E /MT:16 /NFL /NDL /NJH /NJS /NP > /dev/null || r=$?; [ $r -lt 8 ] || exit $r; done; } # many small files: cp takes minutes
if [ -d "${FILM_TMP:-/none}/frozen" ]; then put "$FILM_TMP/frozen"; else put build/classes/java/main build/classes/java/client src/main/resources src/client/resources; fi # frozen: a build kept aside while the next one is being written
L="${LAUNCH:-build/launch}" # launch.cfg and argFiles/runClient of a checkout that ran the client once
node - "$W" "$L" <<'N'
const fs = require('fs'), [W, L0] = process.argv.slice(2), win = s => s.replace(/\//g, '\\'), b = win(fs.realpathSync('.'));
const mj = JSON.parse(fs.readFileSync(W + '/main/fabric.mod.json', 'utf8').replace('${version}', '0.18.11')); mj.entrypoints.client.push('com.projecthero.mod.client.IncursionFilm'); fs.writeFileSync(W + '/main/fabric.mod.json', JSON.stringify(mj));
const mx = W + '/main/projecthero.client.mixins.json', m = JSON.parse(fs.readFileSync(mx, 'utf8')), L = m.mixins || m.client; L.push('IncursionFilmCamMixin', 'IncursionFilmWindowMixin', 'IncursionFilmTimeMixin'); fs.writeFileSync(mx, JSON.stringify(m));
const cfg = fs.readFileSync(L0 + '/launch.cfg', 'utf8'); fs.writeFileSync(W + '/launch.cfg', cfg.replace(/(fabric\.classPathGroups=)[^\r\n]*/, (x, p) => p + win(W) + '\\main'));
const a = fs.readFileSync(L0 + '/runClient', 'utf8').replace(/" "/g, ' ').split(/\r?\n/), i = a.indexOf('-classpath'), cp = a[i + 1].replace(/^"|"$/g, '').replace(/\\\\/g, '\\').split(';').filter(p => !p.startsWith(b + '\\build'));
fs.writeFileSync(W + '/run.txt', '-classpath\n"' + [win(W) + '\\main', ...cp].join(';').replace(/\\/g, '\\\\') + '"\n');
fs.writeFileSync(W + '/javac.txt', '-cp\n"' + [win(W) + '\\main', ...cp].join(';').replace(/\\/g, '\\\\') + '"\n');
N
H="${HARNESS:-scratchpad/incursion/harness}"
"$J/javac" -J-Xmx700m -proc:none -nowarn -encoding UTF-8 -d "$W/main" "@$W/javac.txt" $H/*.java $H/mixin/*.java 2>&1 | { grep -v "^Note\|^warning" || true; } | tee "$W/errors.txt"
grep -q "error:" "$W/errors.txt" && exit 3
node scratchpad/low_graphics_options.js run/options.txt
printf '%s\n%s\n' "$(cygpath -m "$(cd "$O" && pwd)")" "$1" > run/incfilm.flag
cd run
C="$(cygpath -w "$W/launch.cfg")"
"$J/java" -Xmx3g ${QUIET_THREADS:+-XX:ActiveProcessorCount=$QUIET_THREADS} "-Dfabric.dli.config=${C// /@@0020}" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@$W/run.txt" -XX:StackShadowPages=32 -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main --username Builder --width 1280 --height 720 > "$W/log.txt" 2>&1 || echo "exit $?"
grep -n "HARNESS\|Exception\|/ERROR\]\|Mixin apply" "$W/log.txt" | grep -v "No data fixer" | head -120
