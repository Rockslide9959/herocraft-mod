// v0.17.7: installs / removes the Iron Man dive-pose / alternating-repulsor film harness (scratchpad/IronManDiveHandsHarness.v0177.java.txt) for one run.
//   node scratchpad/v0177/im_dive_hands_harness.js install [--before] | remove
const fs = require('fs');
const src = fs.readFileSync('scratchpad/IronManDiveHandsHarness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
const javaPath = 'src/client/java/com/projecthero/mod/client/IronManDiveHandsHarness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/IronManDiveHandsHarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.IronManDiveHandsHarness"';
const MIX = '"IronManDiveHandsHarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
// --before: film the dive as it was (the path lean switched off in the flight model); remove restores it
const FLIGHT = 'src/client/java/com/projecthero/mod/client/ironman/IronManMk3Flight.java';
const ON = 'float pathT = active && !s.air ? Mk3FlightLook.pathWeight(horizontal, dy) : 0f;';
const OFF = 'float pathT = 0f; // HARNESS-BEFORE';
function swap(a, b) { const t = fs.readFileSync(FLIGHT, 'utf8'); if (t.includes(a)) fs.writeFileSync(FLIGHT, t.replace(a, b)); }
if (process.argv[2] === 'remove') {
	swap(OFF, ON);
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
if (process.argv.includes('--before')) swap(ON, OFF); else swap(OFF, ON);
console.log('installed' + (process.argv.includes('--before') ? ' (before)' : ''));
