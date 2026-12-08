// v0.18.2: installs / removes the flight speeds harness (scratchpad/FlightSpeedsHarness.v0182.java.txt).
//   node scratchpad/flight_speeds_v0182.js install | remove
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/flight/FlightSpeedsHarness.java';
const modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.flight.FlightSpeedsHarness"';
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
const src = fs.readFileSync('scratchpad/FlightSpeedsHarness.v0182.java.txt', 'utf8').replace(/\r\n/g, '\n');
fs.writeFileSync(javaPath, src.replace(/^(\/\/.*\n)+/, '').replace(/\n/g, '\r\n'));
editJson(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"',
	'"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
console.log('installed');
