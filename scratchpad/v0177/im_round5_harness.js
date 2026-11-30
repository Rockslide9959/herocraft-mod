// v0.17.7 Iron Man Mark 2/3 round + tractor struggle: builds scratchpad/IronManRound5Harness.v0177.java.txt from the round 4
// harness (same scaffolding: world, staging, cameras, router keys) with the plan in scratchpad/v0177/im_round5_plan.java.txt,
// then installs / removes it for one run.
//   node scratchpad/v0177/im_round5_harness.js build | install | remove
//   install: write run/imr5.flag = "screenshots"  (frames land in run/screenshots/screenshots/r5_*), low graphics, ./gradlew runClient
//   then remove, then node scratchpad/v0177/im_round5_films.js
const fs = require('fs');
const txt = 'scratchpad/IronManRound5Harness.v0177.java.txt';
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManRound5Harness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManRound5HarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManRound5Harness"';
const MIX = '"IronManRound5HarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
const cmd = process.argv[2];
if (cmd === 'build') {
	let s = fs.readFileSync('scratchpad/IronManRound4Harness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const plan = fs.readFileSync('scratchpad/v0177/im_round5_plan.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const a = s.indexOf('\tprivate static void plan() {');
	const b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
	s = s.slice(0, a) + plan + s.slice(b);
	s = s.replace(/IronManRound4Harness/g, 'IronManRound5Harness').replace(/imr4/g, 'imr5').replace(/IMR4_/g, 'IMR5_')
		.replace(/"r4_%s_%03d"/g, '"r5_%s_%03d"');
	s = s.replace(/private static final String\[\] KEYS = \{[\s\S]*?\};/, 'private static final String[] KEYS = { "e1mk3_tractor_beam", "e1mk2_charged_repulsor" };');
	s = s.replace(/^\/\/ TEMP-HARNESS copy[\s\S]*?\n\n\/\/ =====/, '// TEMP-HARNESS copy (v0.17.7 Iron Man Mark 2/3 round films: the Mk III V Tractor Beam, Mk III flight + the 45 b/s\n'
		+ '// Flight Boost, the Mk II two-hit Charged Repulsor). Built from IronManRound4Harness.v0177.java.txt by\n'
		+ '// scratchpad/v0177/im_round5_harness.js build (plan: im_round5_plan.java.txt).\n\n// =====');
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
