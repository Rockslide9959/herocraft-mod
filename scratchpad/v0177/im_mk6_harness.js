// v0.17.7 Mk VI Suitcase moveset films. Builds scratchpad/IronManMk6Harness.v0177.java.txt from the all-suits flight harness
// (IronManFlightAllHarness.v0177) + im_mk6_plan.java.txt, and installs / removes it for one run.
//   node scratchpad/v0177/im_mk6_harness.js build | install | remove
//   write run/immk6.flag = "screenshots"   (frames land in run/screenshots/screenshots/m6_*)
//   node scratchpad/low_graphics_options.js run/options.txt ; ./gradlew runClient
//   node scratchpad/v0177/im_mk6_harness.js remove ; node scratchpad/v0177/im_mk6_films.js
const fs = require('fs');
const SRC = 'scratchpad/IronManMk6Harness.v0177.java.txt';
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManMk6Harness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManMk6HarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManMk6Harness"';
const MIX = '"IronManMk6HarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
const cmd = process.argv[2];
if (cmd === 'build') {
	let s = fs.readFileSync('scratchpad/IronManFlightAllHarness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const plan = fs.readFileSync('scratchpad/v0177/im_mk6_plan.java.txt', 'utf8').replace(/\r\n/g, '\n');
	s = s.split('IronManFlightAllHarness').join('IronManMk6Harness').split('imfl.flag').join('immk6.flag').split('"fa_%s_%03d"').join('"m6_%s_%03d"')
		.split('"IMFL_"').join('"IMM6_"').split('imfa-watchdog').join('imm6-watchdog');
	// Mk VI films need hostile targets: Easy, not Peaceful
	s = s.split('p.server.setDifficulty(Difficulty.PEACEFUL, true);').join('p.server.setDifficulty(Difficulty.EASY, true);');
	const a = s.indexOf('\tprivate static void plan() {');
	const b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
	s = s.slice(0, a) + plan + '\n' + s.slice(b);
	s = s.replace(/^\/\/ TEMP-HARNESS copy[\s\S]*?\n\n/, '// TEMP-HARNESS copy (v0.17.7 Mk VI Suitcase moveset films: every move, the Flight Boost, a first-person clip). Built by\n'
		+ '// scratchpad/v0177/im_mk6_harness.js build from IronManFlightAllHarness.v0177 + im_mk6_plan.java.txt.\n\n');
	fs.writeFileSync(SRC, s);
	console.log('built ' + SRC);
	process.exit(0);
}
if (cmd === 'remove') {
	for (const f of [javaPath, camPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	editJson(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
const src = fs.readFileSync(SRC, 'utf8').replace(/\r\n/g, '\n');
const parts = src.split(/\/\/ ===== .* =====\n/);
fs.writeFileSync(javaPath, parts[1].replace(/\n/g, '\r\n'));
fs.writeFileSync(camPath, parts[2].replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
editJson(mixJson, t => {
	if (t.includes(MIX)) return t;
	if (!t.includes('"client": []')) throw new Error('client mixin list not empty -- add the mixin by hand');
	return t.replace('"client": []', '"client": [' + MIX + ']');
});
console.log('installed');
