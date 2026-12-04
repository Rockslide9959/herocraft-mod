// v0.17.7: installs / removes the visor-coordinates + Rebalance card still harness (scratchpad/HudCoordsHarness.v0177.java.txt).
//   node scratchpad/v0177/hud_coords_harness.js install | remove
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/HudCoordsHarness.java';
const modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.HudCoordsHarness"';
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
const src = fs.readFileSync('scratchpad/HudCoordsHarness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
fs.writeFileSync(javaPath, src.replace(/^(\/\/.*\n)+/, '').replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
console.log('installed');
