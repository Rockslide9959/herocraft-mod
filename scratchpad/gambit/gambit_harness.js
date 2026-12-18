// v0.18.2 Gambit film client. Built from the Arthur harness (scratchpad/ArthurFilmHarness.v0182.java.txt: world, camera, frame grabs) with the
// plan below in place of Arthur's; installed for one run only.
//   node scratchpad/gambit/gambit_harness.js install ; write run/gambit.flag: "gambit_out" then (second line) the segments wanted, empty = all
//   node scratchpad/low_graphics_options.js run/options.txt ; ./gradlew runClient ; node scratchpad/gambit/gambit_film.js
//   node scratchpad/gambit/gambit_harness.js remove
// v0.18.7: install [plan file] (default gambit_plan.java.txt; the rework films use gambit_plan_v0187.java.txt)
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/GambitFilmHarness.java';
const mixPath = 'src/client/java/com/projecthero/mod/client/mixin/GambitFilmHarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json', mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.GambitFilmHarness"', MIX = '"GambitFilmHarnessCameraMixin"';
function edit(file, fn) {
	const t = fs.readFileSync(file, 'utf8'), nl = t.includes('\r\n') ? '\r\n' : '\n';
	fs.writeFileSync(file, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl));
}
if (process.argv[2] === 'remove') {
	for (const f of [javaPath, mixPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	edit(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	edit(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
const parts = fs.readFileSync('scratchpad/ArthurFilmHarness.v0182.java.txt', 'utf8').replace(/\r\n/g, '\n').split(/\/\/ ===== .* =====\n/);
let j = parts[1].replace(/import com\.projecthero\.mod\.arthur[^\n]*\n/g, '').replace(/ArthurFilmHarness/g, 'GambitFilmHarness').replace(/arthur/g, 'gambit').replace(/ARTHUR/g, 'GAMBIT');
const head = j.slice(0, j.indexOf('\tprivate static void stage('));
const tail = j.slice(j.indexOf('\tprivate static void tick('));
const mine = fs.readFileSync(process.argv[3] || 'scratchpad/gambit/gambit_plan.java.txt', 'utf8').replace(/\r\n/g, '\n');
j = head + mine + '\n' + tail;
j = j.replace('out = new File(Files.readString(flag).trim());', 'List<String> lines = Files.readAllLines(flag);\n\t\t\tout = new File(lines.get(0).trim());\n\t\t\tonly = lines.size() > 1 ? lines.get(1).trim() : "";');
fs.writeFileSync(javaPath, j);
fs.writeFileSync(mixPath, parts[2].replace(/ArthurFilmHarness/g, 'GambitFilmHarness'));
edit(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
edit(mixJson, t => {
	if (t.includes(MIX)) return t;
	if (!t.includes('"client": []')) throw new Error('client mixin list not empty');
	return t.replace('"client": []', '"client": [' + MIX + ']');
});
console.log('installed');
