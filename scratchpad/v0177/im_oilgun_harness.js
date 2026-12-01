// v0.17.7: installs / removes the oil-ignition + Mk 7 miniguns film harness (scratchpad/OilMinigunFilmHarness.v0177.java.txt) for one run.
//   node scratchpad/v0177/im_oilgun_harness.js install | remove
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/OilMinigunFilmHarness.java';
const modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.OilMinigunFilmHarness"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	if (fs.existsSync(javaPath)) fs.unlinkSync(javaPath);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	console.log('removed');
	process.exit(0);
}
const src = fs.readFileSync('scratchpad/OilMinigunFilmHarness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
fs.writeFileSync(javaPath, src.replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
fs.mkdirSync('run', { recursive: true });
fs.writeFileSync('run/imoilgun.flag', 'imoilgun_out');
console.log('installed; run/imoilgun.flag written');
