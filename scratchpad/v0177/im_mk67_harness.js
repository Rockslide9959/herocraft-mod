// v0.17.7 Iron Man Mark 6 / Mark 7 round: builds scratchpad/IronManMk67Harness.v0177.java.txt from the round 4 harness (same
// scaffolding: world, staging, cameras, router keys) with the plan in scratchpad/v0177/im_mk67_plan.java.txt, then installs /
// removes it for one run.
//   node scratchpad/v0177/im_mk67_harness.js build | install | remove
//   install: write run/imr67.flag = "screenshots"  (frames land in run/screenshots/screenshots/r67_*), low graphics, ./gradlew runClient
//   then remove, then node scratchpad/v0177/im_mk67_films.js
const fs = require('fs');
const txt = 'scratchpad/IronManMk67Harness.v0177.java.txt';
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManMk67Harness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManMk67HarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManMk67Harness"';
const MIX = '"IronManMk67HarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
function must(s, a) {
	if (!s.includes(a)) throw new Error('missing: ' + a);
}
const cmd = process.argv[2];
if (cmd === 'build') {
	let s = fs.readFileSync('scratchpad/IronManRound4Harness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const plan = fs.readFileSync('scratchpad/v0177/im_mk67_plan.java.txt', 'utf8').replace(/\r\n/g, '\n');
	const a = s.indexOf('\tprivate static void plan() {');
	const b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
	s = s.slice(0, a) + plan + s.slice(b);
	s = s.replace(/IronManRound4Harness/g, 'IronManMk67Harness').replace(/imr4/g, 'imr67').replace(/IMR4_/g, 'IMR67_')
		.replace(/"r4_%s_%03d"/g, '"r67_%s_%03d"');
	s = s.replace(/private static final String\[\] KEYS = \{[\s\S]*?\};/, 'private static final String[] KEYS = { "e2mk6_repulsor", "e2mk6_repulsor_vault", '
		+ '"e2mk6_unibeam_overheat", "e2mk6_jet_boost", "e2mk7_pulse_bolt", "e2mk7_repulsor", "e2mk7_reactor_overload" };');
	must(s, '\t\tp.setHealth(p.getMaxHealth());\n');
	s = s.replace('\t\tp.setHealth(p.getMaxHealth());\n', '\t\tp.setHealth(p.getMaxHealth());\n'
		+ '\t\tp.getInventory().items.replaceAll(st -> ItemStack.EMPTY); // the hand only (clearContent takes the suit off too)\n');
	must(s, '\t\tface(mc);\n');
	s = s.replace('\t\tface(mc);\n', '\t\tface(mc);\n\t\tkeys(mc);\n');
	s = s.replace(/^\/\/ TEMP-HARNESS copy[\s\S]*?\n\n\/\/ =====/, '// TEMP-HARNESS copy (v0.17.7 Iron Man Mark 6 / Mark 7 round films: the Mk VI Pentagon Armor look, its Shift+hold C\n'
		+ '// picker -> attache fold / Sentry Mode, the Repulsor Vault, the Unibeam overheat; the Mk VII Pulse Bolt VFX + homing and its\n'
		+ '// Shift+hold C Sentry Mode). Built from IronManRound4Harness.v0177.java.txt by scratchpad/v0177/im_mk67_harness.js build\n'
		+ '// (plan: im_mk67_plan.java.txt).\n\n// =====');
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
