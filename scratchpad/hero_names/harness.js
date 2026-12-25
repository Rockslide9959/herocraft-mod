// node scratchpad/hero_names/harness.js install|remove : the two-client check harness for one run
const fs = require('fs');
const f = 'src/client/java/com/projecthero/mod/client/HeroNamesHarness.java', mod = 'src/main/resources/fabric.mod.json';
const E = '"com.projecthero.mod.client.HeroNamesHarness"', C = '"com.projecthero.mod.client.ProjectHeroModClient"';
let t = fs.readFileSync(mod, 'utf8');
const nl = t.includes('\r\n') ? '\r\n' : '\n', add = ',' + nl + '\t\t\t' + E;
if (process.argv[2] === 'install') { const s = fs.readFileSync('scratchpad/HeroNamesFilmHarness.v01811.java.txt', 'utf8'); fs.writeFileSync(f, s.slice(s.indexOf('package '))); if (!t.includes(E)) t = t.replace(C, C + add); }
else { fs.rmSync(f, { force: true }); t = t.replace(add, ''); }
fs.writeFileSync(mod, t);
console.log(process.argv[2], 'done');
