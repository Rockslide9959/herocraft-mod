// v0.18.5: installs / removes the Avatar of Order film harness (scratchpad/doctorfate/FateAvatarFilmHarness.v0185.java.txt).
//   node scratchpad/doctorfate/fate_avatar_harness_v0185.js install <out dir> | remove
const fs = require('fs');
const src = fs.readFileSync('scratchpad/doctorfate/FateAvatarFilmHarness.v0185.java.txt', 'utf8').replace(/\r\n/g, '\n');
const javaPath = 'src/client/java/com/projecthero/mod/doctorfate/FateAvatarFilmHarness.java';
const mixPath = 'src/client/java/com/projecthero/mod/client/mixin/FateAvatarHarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json';
const mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.doctorfate.FateAvatarFilmHarness"';
const MIX = '"FateAvatarHarnessCameraMixin"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	for (const f of [javaPath, mixPath, 'run/fateavatar.flag']) if (fs.existsSync(f)) fs.unlinkSync(f);
	const dir = 'src/client/java/com/projecthero/mod/doctorfate';
	if (fs.existsSync(dir) && fs.readdirSync(dir).length === 0) fs.rmdirSync(dir);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	editJson(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
const parts = src.split(/\/\/ ===== .* =====\n/);
fs.mkdirSync('src/client/java/com/projecthero/mod/doctorfate', { recursive: true });
fs.writeFileSync(javaPath, parts[1].replace(/\n/g, '\r\n'));
fs.writeFileSync(mixPath, parts[2].replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
editJson(mixJson, t => {
	if (t.includes(MIX)) return t;
	if (!t.includes('"client": []')) throw new Error('client mixin list not empty -- add the camera mixin by hand');
	return t.replace('"client": []', '"client": [' + MIX + ']');
});
fs.mkdirSync('run', { recursive: true });
fs.writeFileSync('run/fateavatar.flag', process.argv[3] || 'fateavatar_out');
console.log('installed');
