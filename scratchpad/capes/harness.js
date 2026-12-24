// node scratchpad/capes/harness.js install|remove   (from the worktree root): the cape film harness for one run
const fs = require('fs');
const N = 'CapeFilmHarness', M = 'CapeFilmCamMixin', J = 'src/client/java/com/projecthero/mod/client/';
const edit = (f, fn) => { const t = fs.readFileSync(f, 'utf8'), nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); };
const mod = 'src/main/resources/fabric.mod.json', mix = 'src/client/resources/projecthero.client.mixins.json', E = '"com.projecthero.mod.client.' + N + '"', C = '"com.projecthero.mod.client.ProjectHeroModClient"';
if (process.argv[2] === 'install') {
	const s = fs.readFileSync(`scratchpad/${N}.v01811.java.txt`, 'utf8');
	fs.writeFileSync(J + N + '.java', s.slice(s.indexOf('package ')));
	fs.writeFileSync(J + 'mixin/' + M + '.java', fs.readFileSync(`scratchpad/${M}.v01811.java.txt`, 'utf8'));
	edit(mod, t => t.includes(E) ? t : t.replace(C, C + ',\n\t\t\t' + E));
	edit(mix, t => t.includes(M) ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + M + '",\n'));
} else {
	fs.rmSync(J + N + '.java', { force: true });
	fs.rmSync(J + 'mixin/' + M + '.java', { force: true });
	edit(mod, t => t.replace(',\n\t\t\t' + E, ''));
	edit(mix, t => t.replace('\t\t"' + M + '",\n', ''));
}
console.log(process.argv[2], 'done');
