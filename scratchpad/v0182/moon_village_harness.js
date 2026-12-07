// v0.18.2: installs / removes the Moon village harness (scratchpad/MoonVillageHarness.v0182.java.txt) for one run.
//   node scratchpad/v0182/moon_village_harness.js install | remove
const fs = require('fs');
const dir = 'src/client/java/com/projecthero/mod/client/', modJson = 'src/main/resources/fabric.mod.json';
const ENTRY = '"com.projecthero.mod.client.MoonVillageHarness"', MAIN = '"com.projecthero.mod.client.ProjectHeroModClient"';
const files = ['MoonVillageHarness', 'MoonVillageFilms'];
let t = fs.readFileSync(modJson, 'utf8').replace(', ' + ENTRY, '');
if (process.argv[2] === 'remove') for (const f of files) fs.rmSync(dir + f + '.java', { force: true });
else { for (const f of files) fs.copyFileSync('scratchpad/' + f + '.v0182.java.txt', dir + f + '.java'); t = t.replace(MAIN, MAIN + ', ' + ENTRY); }
fs.writeFileSync(modJson, t);
console.log(process.argv[2]);
