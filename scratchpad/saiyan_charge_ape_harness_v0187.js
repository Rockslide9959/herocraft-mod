// v0.18.7: installs / removes the Saiyan charge-pose + Great Ape surge film harness (and its camera mixin) for one run.
//   node scratchpad/saiyan_charge_ape_harness_v0187.js install | remove [HarnessName CamMixinName]
const fs = require('fs');
const NAME = process.argv[3] || 'SaiyanChargeApeFilmHarness', MIXIN = process.argv[4] || 'SaiyanChargeApeCamMixin';
const javaPath = 'src/client/java/com/projecthero/mod/client/' + NAME + '.java';
const mixinPath = 'src/client/java/com/projecthero/mod/client/mixin/' + MIXIN + '.java';
const modJson = 'src/main/resources/fabric.mod.json', mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.' + NAME + '"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	for (const f of [javaPath, mixinPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	editJson(mixJson, t => t.replace('\t\t"' + MIXIN + '",\n', ''));
	console.log('removed');
	process.exit(0);
}
const src = fs.readFileSync('scratchpad/' + NAME + '.v0187.java.txt', 'utf8').replace(/\r\n/g, '\n');
fs.writeFileSync(javaPath, src.slice(src.indexOf('package ')));
fs.writeFileSync(mixinPath, fs.readFileSync('scratchpad/' + MIXIN + '.v0187.java.txt', 'utf8'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
editJson(mixJson, t => t.includes('"' + MIXIN + '"') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + MIXIN + '",\n'));
console.log('installed');
