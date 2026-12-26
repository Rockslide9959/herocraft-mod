#!/bin/bash
# Stills of Shang-Chi's two outfits without Gradle: javac of this checkout into a scratch folder, then the game itself (closes itself).
#   S=<own scratch folder> FROM=<folder of a sibling's cp.txt and play/{run.txt,launch.cfg}> bash scratchpad/shangchi/armour.sh compile|run <out dir>
set -e
J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; W="$S/play"; mkdir -p "$W/main" run
if [ "$1" = changed ]; then # <files...> on top of the last full compile
	shift; printf -- '-cp\n"%s;%s"\n' "$(cat "$FROM/cp.txt")" "$W/main" > "$W/args.txt"
	"$J/javac" -J-Xmx1g -proc:none -nowarn -encoding UTF-8 -d "$W/main" "@$W/args.txt" "$@"; exit $?
fi
if [ "$1" = compile ]; then
	{ find src/main/java src/client/java -name '*.java'; echo scratchpad/shangchi/harness/ShangArmourHarness.java; ls scratchpad/shangchi/harness/mixin/ShangArmour*.java; } | sed 's/.*/"&"/' > "$W/files.txt"
	printf -- '-cp\n"%s"\n' "$(cat "$FROM/cp.txt")" > "$W/args.txt"
	"$J/javac" -J-Xmx2g -proc:none -nowarn -encoding UTF-8 -Xmaxerrs 60 -d "$W/main" "@$W/args.txt" "@$W/files.txt" 2>&1 | grep -v "^Note\|^warning" | head -60 || true
	for r in main client; do MSYS_NO_PATHCONV=1 robocopy "src/$r/resources" "$(cygpath -w "$W/main")" /E /MT:16 /NFL /NDL /NJH /NJS /NP > /dev/null || [ $? -lt 8 ]; done
	exit 0
fi
node - "$W" "$FROM" <<'N'
const fs = require('fs'), [W, FROM] = process.argv.slice(2), win = s => s.replace(/\//g, '\\'), PNG = require(process.cwd() + '/scratchpad/pnglib.js');
const mj = JSON.parse(fs.readFileSync('src/main/resources/fabric.mod.json', 'utf8').replace('${version}', '0.18.11'));
mj.entrypoints.client = ['com.projecthero.mod.client.ProjectHeroModClient', 'com.projecthero.mod.client.ShangArmourHarness'];
fs.writeFileSync(W + '/main/fabric.mod.json', JSON.stringify(mj));
const mx = W + '/main/projecthero.client.mixins.json', m = JSON.parse(fs.readFileSync(mx, 'utf8')), L = m.mixins && m.mixins.length ? m.mixins : m.client;
for (const n of ['ShangArmourCamMixin', 'ShangArmourSkinMixin']) if (!L.includes(n)) L.push(n);
fs.writeFileSync(mx, JSON.stringify(m));
const a = win(FROM) + '\\play\\main', b = win(W) + '\\main';
fs.writeFileSync(W + '/launch.cfg', fs.readFileSync(FROM + '/play/launch.cfg', 'utf8').split(a).join(b));
fs.writeFileSync(W + '/run.txt', fs.readFileSync(FROM + '/play/run.txt', 'utf8').split(a.replace(/\\/g, '\\\\')).join(b.replace(/\\/g, '\\\\')));
// a skin with an outer layer on every limb: blue checks on a pale body
for (const n of ['wide', 'slim']) {
	const d = Buffer.alloc(64 * 64 * 4);
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const outer = x >= 32 && y < 16 || y >= 32 && y < 48 || y >= 48 && (x < 16 || x >= 48);
		if (outer && ((x + y) & 1)) continue;
		d.set(outer ? [40, 110, 230, 255] : [240, 220, 170, 255], (y * 64 + x) * 4);
	}
	PNG.write(W + '/main/assets/projecthero/textures/harness_' + n + '.png', 64, 64, d);
}
N
node scratchpad/low_graphics_options.js run/options.txt; [ -z "$DIR" ] || { mkdir -p "$DIR"; cp run/options.txt "$DIR/options.txt"; }
D="${DIR:-run}"; mkdir -p "$2" "$D"; [ -f "$D/options.txt" ] || cp run/options.txt "$D/options.txt"
printf '%s\n%s\n' "$(cygpath -m "$(cd "$2" && pwd)")" "$3" > "$D/sharmour.flag" # $3: nothing, fit, host or join
cd "$D"; C="$(cygpath -w "$W/launch.cfg")"
"$J/java" -Xmx2500m $JV "-Dfabric.dli.config=${C// /@@0020}" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@$W/run.txt" -XX:StackShadowPages=32 -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main --username ${NAME:-ShangChi12} $JOIN > "$W/log$3.txt" 2>&1 || echo "exit $?"
rm -f sharmour.flag
grep -n "HARNESS\|Exception\|ERROR\|Mixin apply" "$W/log$3.txt" | cut -c1-200 | head -40
