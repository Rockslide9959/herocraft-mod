// v0.18.8: installs / removes a Megazord film harness (and optional camera mixin) for one run.
//   node scratchpad/megazord_cam_harness_v0188.js install | remove [HarnessName [CamMixinName]]   (default MegazordCamHarness, no mixin)
const fs = require('fs');
const NAME = process.argv[3] || 'MegazordCamHarness', MIXIN = process.argv[4] || null;
const javaPath = 'src/client/java/com/projecthero/mod/client/' + NAME + '.java';
const mixinPath = MIXIN && 'src/client/java/com/projecthero/mod/client/mixin/' + MIXIN + '.java';
const modJson = 'src/main/resources/fabric.mod.json', mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.' + NAME + '"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	for (const f of [javaPath, mixinPath]) if (f && fs.existsSync(f)) fs.unlinkSync(f);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	if (MIXIN) editJson(mixJson, t => t.replace('\t\t"' + MIXIN + '",\n', ''));
	console.log('removed');
	process.exit(0);
}
const src = fs.readFileSync('scratchpad/' + NAME + '.v0188.java.txt', 'utf8').replace(/\r\n/g, '\n');
fs.writeFileSync(javaPath, src.slice(src.indexOf('package ')));
if (MIXIN) fs.writeFileSync(mixinPath, fs.readFileSync('scratchpad/' + MIXIN + '.v0188.java.txt', 'utf8'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
if (MIXIN) editJson(mixJson, t => t.includes('"' + MIXIN + '"') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + MIXIN + '",\n'));
console.log('installed');
