// v0.17.7: installs / removes the Iron Man Mk III attache film harness (scratchpad/IronManMk3AttacheHarness.v0177.java.txt) for one run.
//   node scratchpad/v0177/im_mk3_attache_harness.js install | remove
const fs = require('fs');
const src = fs.readFileSync('scratchpad/IronManMk3AttacheHarness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
// (round 2 v0.17.7: Shift+C is held 13 ticks then released -- the fold plays by itself; FP films keep the HUD)
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManMk3AttacheHarness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManMk3AttacheHarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManMk3AttacheHarness"';
const MIX = '"IronManMk3AttacheHarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	for (const f of [javaPath, camPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	editJson(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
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
