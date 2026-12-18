// v0.18.7: installs / removes scratchpad/RangersBalanceHarness.v0187.java.txt for one run.  node scratchpad/rangers_balance_harness.js install|remove
const fs = require('fs');
const javaPath = 'src/client/java/com/projecthero/mod/client/RangersBalanceHarness.java';
const modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.RangersBalanceHarness"';
function editJson(fn) { let t = fs.readFileSync(modJson, 'utf8'); const nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(modJson, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); }
if (process.argv[2] === 'remove') {
	if (fs.existsSync(javaPath)) fs.unlinkSync(javaPath);
	editJson(t => t.replace(',\n\t\t\t' + ENTRY, ''));
	console.log('removed'); process.exit(0);
}
const src = fs.readFileSync('scratchpad/RangersBalanceHarness.v0187.java.txt', 'utf8').replace(/\r\n/g, '\n').replace(/^(\/\/.*\n)+/, '');
fs.writeFileSync(javaPath, src.replace(/\n/g, '\r\n'));
editJson(t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
console.log('installed');
