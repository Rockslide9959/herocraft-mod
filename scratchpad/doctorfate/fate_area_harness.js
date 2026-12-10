// v0.18.3: installs / removes the Fate area harness (scratchpad/doctorfate/FateAreaHarness.v0183.java.txt) for one run.
//   node scratchpad/doctorfate/fate_area_harness.js install | remove
const fs = require('fs');
const src = fs.readFileSync('scratchpad/doctorfate/FateAreaHarness.v0183.java.txt', 'utf8').replace(/\r\n/g, '\n');
const javaPath = 'src/client/java/com/projecthero/mod/client/FateAreaHarness.java';
const modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.FateAreaHarness"';
function editJson(file, fn) {
	let t = fs.readFileSync(file, 'utf8');
	const nl = t.includes('\r\n') ? '\r\n' : '\n';
	t = fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl);
	fs.writeFileSync(file, t);
}
if (process.argv[2] === 'remove') {
	if (fs.existsSync(javaPath)) fs.unlinkSync(javaPath);
	editJson(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	if (fs.existsSync('run/fate_area.flag')) fs.unlinkSync('run/fate_area.flag');
	console.log('removed');
	process.exit(0);
}
const parts = src.split(/\/\/ ===== .* =====\n/);
fs.writeFileSync(javaPath, parts[1].replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
fs.mkdirSync('run', { recursive: true });
fs.writeFileSync('run/fate_area.flag', 'on');
console.log('installed');
