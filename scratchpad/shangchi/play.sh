#!/bin/bash
# Films Shang-Chi without Gradle: javac of this branch's changed files on top of an already built checkout, then the game itself.
#   bash scratchpad/shangchi/play.sh "<clip regex>" <out dir>      (from the checkout root; needs 8 GB free; the client closes itself)
# BASE = a checkout with build/classes, build/resources and build/loom-cache/argFiles (this one, once it has been built).
set -e
here="$PWD"; BASE="${BASE:-$here}"; ROOT="C:/Users/ethan/Documents/Project Hero/Superhero Mod"
S=C:/Users/ethan/AppData/Local/Temp/claude/s/411034910411/scratchpad; W="$S/play"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"
mkdir -p "$W/main" "$here/run" "$2"
if [ ! -f "$W/base.ok" ]; then cp -r "$BASE/build/classes/java/main/." "$BASE/build/classes/java/client/." "$W/main/"; cp -r "$BASE/build/resources/main/." "$BASE/build/resources/client/." "$W/main/"; touch "$W/base.ok"; fi
FILES=$( { git diff --diff-filter=d --name-only ${FROM:-HEAD}; git ls-files -o --exclude-standard; } | grep '^src/.*\.java$' | grep -v gametest | sort -u)
for f in $FILES scratchpad/shangchi/harness/ShangFilmHarness.java scratchpad/shangchi/harness/mixin/ShangFilmCamMixin.java; do [ -f "$f" ] && echo "$f"; done > "$W/files.txt"
printf -- '-cp\n"%s;%s"\n' "$(cat $S/cp.txt)" "$W/main" > "$W/args.txt"
"$J/javac" -J-Xmx700m -proc:none -nowarn -encoding UTF-8 -Xmaxerrs 100 -d "$W/main" "@$W/args.txt" "@$W/files.txt" 2>&1 | { grep -v "^Note\|^warning" || true; } | head -60 | tee "$W/errors.txt"
grep -q "error:" "$W/errors.txt" && exit 3
{ git diff --diff-filter=d --name-only ${FROM:-HEAD}; git ls-files -o --exclude-standard; } | grep '^src/\(main\|client\)/resources/' | while read -r f; do [ -f "$f" ] || continue; d="$W/main/${f#src/*/resources/}"; mkdir -p "$(dirname "$d")"; cp "$f" "$d"; done
node - "$W" "$BASE" "$ROOT" "$here" <<'N'
const fs = require('fs'), [W, BASE, ROOT, here] = process.argv.slice(2), win = s => s.replace(/\//g, '\\');
const mj = JSON.parse(fs.readFileSync(W + '/main/fabric.mod.json', 'utf8').replace('${version}', '0.18.11')); mj.version = '0.18.11';
mj.entrypoints.client = ['com.projecthero.mod.client.ProjectHeroModClient', 'com.projecthero.mod.client.ShangFilmHarness'];
fs.writeFileSync(W + '/main/fabric.mod.json', JSON.stringify(mj));
const mx = W + '/main/projecthero.client.mixins.json', m = JSON.parse(fs.readFileSync(mx, 'utf8')), L = m.mixins || m.client;
if (!L.includes('ShangFilmCamMixin')) L.push('ShangFilmCamMixin');
fs.writeFileSync(mx, JSON.stringify(m));
if (!fs.existsSync(BASE + '/build/loom-cache/argFiles/runClient')) process.exit(0); // (the last run's launch.cfg and run.txt still fit)
const home = s => s.replace(/C:\\Users\\ethan\\AppData\\Local\\Temp\\claude\\gradle-homes\\[^\\]+\\/g, 'C:\\Users\\ethan\\.gradle\\');
const cfg = home(fs.readFileSync(BASE + '/.gradle/loom-cache/launch.cfg', 'utf8')), b = win(fs.realpathSync(BASE));
fs.writeFileSync(W + '/launch.cfg', cfg.split(b + '\\.gradle').join(win(ROOT) + '\\.gradle').replace(/(fabric\.classPathGroups=)[^\r\n]*?;;(?=[A-Z]:[^\r\n]*?gametest)/, (x, p) => p + win(W) + '\\main;;'));
let a = home(fs.readFileSync(BASE + '/build/loom-cache/argFiles/runClient', 'utf8')).replace(/" "/g, ' ').split(/\r?\n/), i = a.indexOf('-classpath');
const cp = a[i + 1].split(';').filter(p => !p.startsWith(b + '\\build')).map(p => p.split(b + '\\.gradle').join(win(ROOT) + '\\.gradle'));
fs.writeFileSync(W + '/run.txt', '-classpath\n"' + [win(W) + '\\main', ...cp].join(';').replace(/\\/g, '\\\\') + '"\n');
const miss = cp.filter(p => !fs.existsSync(p)); if (miss.length) console.log('missing', miss);
N
node scratchpad/low_graphics_options.js run/options.txt
printf '%s\n%s\n' "$(cygpath -m "$(cd "$2" && pwd)")" "$1" > run/shfilm.flag
cd run
C="$(cygpath -w "$W/launch.cfg")"
"$J/java" -Xmx3g "-Dfabric.dli.config=${C// /@@0020}" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@$W/run.txt" -XX:StackShadowPages=32 -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main --username ShangChi11 > "$W/log.txt" 2>&1 || echo "exit $?"
grep -n "HARNESS\|Exception\|ERROR\|Mixin apply" "$W/log.txt" | head -${LINES_OUT:-40}
