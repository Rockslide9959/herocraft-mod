// v0.17.7: installs / removes the Mk IX pink-red energy film harness (scratchpad/Mk9PinkFilmHarness.v0177.java.txt) for one run.
//   node scratchpad/v0177/im_pink_harness.js install | remove
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/Mk9PinkFilmHarness.java';
const modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.Mk9PinkFilmHarness"';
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
const src = fs.readFileSync('scratchpad/Mk9PinkFilmHarness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
fs.writeFileSync(javaPath, src.replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
fs.mkdirSync('run', { recursive: true });
fs.writeFileSync('run/impink.flag', 'impink_out');
console.log('installed; run/impink.flag written');
