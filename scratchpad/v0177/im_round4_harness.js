// v0.17.7 Iron Man round 4: builds scratchpad/IronManRound4Harness.v0177.java.txt from the round 3 harness (same scaffolding:
// world, staging, cameras, router keys) with the round 4 plan (scratchpad/v0177/im_round4_plan.java.txt), then installs /
// removes it for one run.
//   node scratchpad/v0177/im_round4_harness.js build | install | remove
//   install: write run/imr4.flag = "screenshots"  (frames land in run/screenshots/r4_*), low graphics, ./gradlew runClient
//   then remove, then node scratchpad/v0177/im_round4_films.js
const fs = require('fs');
const txt = 'scratchpad/IronManRound4Harness.v0177.java.txt';
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManRound4Harness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManRound4HarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManRound4Harness"';
const MIX = '"IronManRound4HarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
const cmd = process.argv[2];
if (cmd === 'build') {
	let s = fs.readFileSync('scratchpad/IronManRound3Harness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const plan = fs.readFileSync('scratchpad/v0177/im_round4_plan.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const a = s.indexOf('\tprivate static void plan() {');
	const b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
	s = s.slice(0, a) + plan + s.slice(b);
	s = s.replace(/IronManRound3Harness/g, 'IronManRound4Harness').replace(/imr3/g, 'imr4').replace(/IMR3_/g, 'IMR4_')
		.replace(/"r3_%s_%03d"/g, '"r4_%s_%03d"');
	s = s.replace(/^\/\/ TEMP-HARNESS copy[\s\S]*?\n\n\/\/ =====/, '// TEMP-HARNESS copy (v0.17.7 Iron Man round 4 films: Mk III oil spray walking / sprint-flying + top-down trails, the\n'
		+ '// new oil look close up, the burning slick, Mk III flight with no particles, the Mk I Arm Rocket breaking blocks). Built from\n'
		+ '// IronManRound3Harness.v0177.java.txt by scratchpad/v0177/im_round4_harness.js build (plan: im_round4_plan.java.txt).\n\n// =====');
	// the flight film needs jump / sprint keys
	s = s.replace('private static boolean walk, sprint;', 'private static boolean walk, sprint, jump;');
	s = s.replace('mc.options.keySprint.setDown(sprint);', 'mc.options.keySprint.setDown(sprint);\n\t\tmc.options.keyJump.setDown(jump);');
	fs.writeFileSync(txt, s);
	console.log('built ' + txt);
	process.exit(0);
}
if (cmd === 'remove') {
	for (const f of [javaPath, camPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	editJson(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
const src = fs.readFileSync(txt, 'utf8').replace(/\r\n/g, '\n');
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
