// node scratchpad/superman_black/harness.js install|remove   (from the worktree root): the Superman suits film harness for one run.
// Films: node scratchpad/capes/films.js <out dir> <dest dir>
const fs = require('fs');
const N = 'SupesFilmHarness', MIX = ['SupesFilmCamMixin', 'SupesFilmSkinMixin', 'SupesFilmWindowMixin'], H = 'scratchpad/superman_black/harness/', J = 'src/client/java/com/projecthero/mod/client/';
const edit = (f, fn) => { const t = fs.readFileSync(f, 'utf8'), nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); };
const mod = 'src/main/resources/fabric.mod.json', mix = 'src/client/resources/projecthero.client.mixins.json', E = `"com.projecthero.mod.client.${N}"`, C = '"com.projecthero.mod.client.ProjectHeroModClient"';
if (process.argv[2] === 'install') {
	fs.copyFileSync(H + N + '.java', J + N + '.java');
	for (const m of MIX) fs.copyFileSync(H + 'mixin/' + m + '.java', J + 'mixin/' + m + '.java');
	edit(mod, t => t.includes(E) ? t : t.replace(C, C + ',\n\t\t\t' + E));
	edit(mix, t => t.includes(MIX[0]) ? t : t.replace('"mixins": [\n', '"mixins": [\n' + MIX.map(m => `\t\t"${m}",\n`).join('')));
} else {
	fs.rmSync(J + N + '.java', { force: true });
	for (const m of MIX) fs.rmSync(J + 'mixin/' + m + '.java', { force: true });
	edit(mod, t => t.replace(',\n\t\t\t' + E, ''));
	edit(mix, t => MIX.reduce((s, m) => s.replace(`\t\t"${m}",\n`, ''), t));
}
console.log(process.argv[2], 'done');
