#!/bin/bash
# Films the Power Dampener without Gradle: javac of the harness on top of already compiled classes, then the game itself. Closes itself.
#   BASE=<a built checkout, read only> S=<scratch dir with cp.txt and play/main> bash scratchpad/power_dampener/play.sh "<clip regex>" <out dir>
set -e
here="$PWD"; ROOT="C:/Users/ethan/Documents/Project Hero/Superhero Mod"; W="$S/play"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"
mkdir -p run "$2"; rm -rf "$W/film"; mkdir -p "$W/film"
cp -r src/main/resources/. src/client/resources/. "$W/main/"
printf -- '-cp\n"%s;%s"\n' "$W/main" "$(cat $S/cp.txt)" > "$W/hargs.txt"
"$J/javac" -J-Xmx700m -proc:none -nowarn -encoding UTF-8 -d "$W/film" "@$W/hargs.txt" scratchpad/power_dampener/harness/*.java 2>&1 | { grep -v "^Note\|^warning" || true; }
cp -r "$W/film/." "$W/main/"
node - "$W" "$BASE" "$ROOT" <<'N'
const fs = require('fs'), [W, BASE, ROOT] = process.argv.slice(2), win = s => s.replace(/\//g, '\\');
const mj = JSON.parse(fs.readFileSync(W + '/main/fabric.mod.json', 'utf8')); mj.version = '0.18.11';
mj.entrypoints.client = ['com.projecthero.mod.client.ProjectHeroModClient', 'com.projecthero.mod.client.DampenerFilmHarness'];
fs.writeFileSync(W + '/main/fabric.mod.json', JSON.stringify(mj));
const mx = W + '/main/projecthero.client.mixins.json', m = JSON.parse(fs.readFileSync(mx, 'utf8')); (m.mixins || m.client).push('DampenerFilmCamMixin'); fs.writeFileSync(mx, JSON.stringify(m));
if (fs.existsSync(W + '/launch.cfg') && fs.existsSync(W + '/run.txt')) { console.log('launch files kept'); process.exit(0); }
const home = s => s.replace(/C:\\Users\\ethan\\AppData\\Local\\Temp\\claude\\gradle-homes\\[^\\]+\\/g, 'C:\\Users\\ethan\\.gradle\\');
const cfg = home(fs.readFileSync(BASE + '/.gradle/loom-cache/launch.cfg', 'utf8')), b = win(fs.realpathSync(BASE));
fs.writeFileSync(W + '/launch.cfg', cfg.split(b + '\\.gradle').join(win(ROOT) + '\\.gradle').replace(/(fabric\.classPathGroups=)[^\r\n]*?;;(?=[A-Z]:[^\r\n]*?gametest)/, (x, p) => p + win(W) + '\\main;;'));
const a = home(fs.readFileSync(BASE + '/build/loom-cache/argFiles/runClient', 'utf8')).replace(/" "/g, ' ').split(/\r?\n/), i = a.indexOf('-classpath');
const cp = a[i + 1].replace(/"/g, '').split(';').map(p => p.replace(/\\\\/g, '\\')).filter(p => !p.startsWith(b + '\\build')).map(p => p.split(b + '\\.gradle').join(win(ROOT) + '\\.gradle'));
fs.writeFileSync(W + '/run.txt', '-classpath\n"' + [win(W) + '\\main', ...cp].join(';').replace(/\\/g, '\\\\') + '"\n');
console.log('missing', cp.filter(p => !fs.existsSync(p)).length, 'of', cp.length);
N
node scratchpad/low_graphics_options.js run/options.txt
printf '%s\n%s\n' "$(cygpath -m "$(cd "$2" && pwd)")" "$1" > run/dampener.flag
cd run; C="$(cygpath -w "$W/launch.cfg")"
"$J/java" -Xmx3g "-Dfabric.dli.config=${C// /@@0020}" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@$W/run.txt" -XX:StackShadowPages=32 -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main --username Dampener11 > "$W/log.txt" 2>&1 || echo "exit $?"
grep -v "data fixer" "$W/log.txt" | grep -n "HARNESS\|Exception\|ERROR\|Mixin apply" | head -60
