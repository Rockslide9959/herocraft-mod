// v0.18.11: installs / removes the Mk I-V Sneak+C film harness for one run.   node scratchpad/v01811/sneakc_era1_harness.js install | remove
const fs = require('fs');
const J = 'src/client/java/com/projecthero/mod/client/SneakCEraOneHarness.java';
const M = 'src/client/java/com/projecthero/mod/client/mixin/SneakCEraOneHarnessCamMixin.java';
const edit = (f, fn) => { const t = fs.readFileSync(f, 'utf8'), nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); };
const E = ',\n\t\t\t"com.projecthero.mod.client.SneakCEraOneHarness"', X = '\n\t\t"SneakCEraOneHarnessCamMixin",', AFTER = '"SneakCEraOneBodyMixin",';
const MAIN = '"com.projecthero.mod.client.ProjectHeroModClient"';
edit('src/main/resources/fabric.mod.json', t => t.split(E).join(''));
edit('src/client/resources/projecthero.client.mixins.json', t => t.split(X).join(''));
for (const f of [J, M]) if (fs.existsSync(f)) fs.unlinkSync(f);
if (process.argv[2] === 'install') {
	const parts = fs.readFileSync('scratchpad/v01811/SneakCEraOneHarness.java.txt', 'utf8').replace(/\r\n/g, '\n').split(/\/\/ ===== .* =====\n/);
	fs.writeFileSync(J, parts[1]);
	fs.writeFileSync(M, parts[2]);
	edit('src/main/resources/fabric.mod.json', t => { if (!t.includes(MAIN)) throw 'entry'; return t.replace(MAIN, MAIN + E); });
	edit('src/client/resources/projecthero.client.mixins.json', t => { if (!t.includes(AFTER)) throw 'mixin'; return t.replace(AFTER, AFTER + X); });
}
console.log(process.argv[2] === 'install' ? 'installed' : 'removed');
