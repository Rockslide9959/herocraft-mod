#!/bin/bash
# Films The Incursion: the harness on top of this checkout's build, then the game itself (it closes by itself).
#   bash <notes>/quiet_game.sh incursion bash scratchpad/incursion/duo.sh "" <out dir>   (two real players) "<scene|short|fight|sky|quick>" <out dir>
set -e
here="$PWD"; W="${FILM_TMP:-$(cygpath -m "$TEMP")/incursion_film}/play"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; O="$2"
rm -rf "$W"; mkdir -p "$W/main" run "$O"
if [ -d "${FILM_TMP:-/none}/frozen" ]; then cp -r "$FILM_TMP/frozen/." "$W/main/"; else cp -r build/classes/java/main/. build/classes/java/client/. src/main/resources/. src/client/resources/. "$W/main/"; fi # frozen: a build kept aside while the next one is being written
L="${LAUNCH:-build/launch}" # launch.cfg and argFiles/runClient of a checkout that ran the client once
node - "$W" "$L" <<'N'
const fs = require('fs'), [W, L0] = process.argv.slice(2), win = s => s.replace(/\//g, '\\'), b = win(fs.realpathSync('.'));
const mj = JSON.parse(fs.readFileSync(W + '/main/fabric.mod.json', 'utf8').replace('${version}', '0.18.11')); mj.entrypoints.client.push('com.projecthero.mod.client.IncursionFilm'); fs.writeFileSync(W + '/main/fabric.mod.json', JSON.stringify(mj));
const mx = W + '/main/projecthero.client.mixins.json', m = JSON.parse(fs.readFileSync(mx, 'utf8')), L = m.mixins || m.client; L.push('IncursionFilmCamMixin', 'IncursionFilmWindowMixin'); fs.writeFileSync(mx, JSON.stringify(m));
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
printf '%s\n%s\n' "$(cygpath -m "$(cd "$O" && pwd)")" duohost > run/incfilm.flag
R2="$W/run2"; mkdir -p "$R2"; cp run/options.txt "$R2/"; printf '%s\n%s\n' "$(cygpath -m "$(cd "$O" && pwd)")" duoguest > "$R2/incfilm.flag"
C="$(cygpath -w "$W/launch.cfg")"
start() { "$J/java" -Xmx$3 ${QUIET_THREADS:+-XX:ActiveProcessorCount=$QUIET_THREADS} "-Dfabric.dli.config=${C// /@@0020}" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@$W/run.txt" -XX:StackShadowPages=32 -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main --username $1 --width 854 --height 480 > "$W/$2" 2>&1 || echo "$1 exit $?"; }
(cd run && start Builder log.txt 3g) & (cd "$R2" && sleep 60 && start Visitor guest.txt 2g) & wait
cp "$W/guest.txt" "$O/guest.txt"
