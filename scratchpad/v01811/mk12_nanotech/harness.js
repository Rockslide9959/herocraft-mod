// node scratchpad/v01811/mk12_nanotech/harness.js install <absolute out dir> [take,take] | remove     (from the worktree root)
const fs = require('fs');
const [mode, dir, takes = ''] = process.argv.slice(2);
const C = 'src/client/java/com/projecthero/mod/client/', H = C + 'Mk12NanoFilm.java', M = C + 'mixin/Mk12NanoCamMixin.java';
function edit(f, a, b) { const t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); let u = t.replace(/\r\n/g, '\n'); if (u.includes(b) && b.includes(a)) return; u = u.replace(a, b); fs.writeFileSync(f, crlf ? u.replace(/\n/g, '\r\n') : u); }
const MJ = 'src/client/resources/projecthero.client.mixins.json', FM = 'src/main/resources/fabric.mod.json';
const m = ['"mixins": [\n', '"mixins": [\n\t\t"Mk12NanoCamMixin",\n'], e = ['"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.Mk12NanoFilm"'];
if (mode === 'install') {
	fs.copyFileSync('scratchpad/v01811/mk12_nanotech/Mk12NanoFilm.java.txt', H);
	fs.writeFileSync(M, fs.readFileSync('scratchpad/EraThreeFilmCamMixin.v01811.java.txt', 'utf8').replace(/EraThreeFilmHarness/g, 'Mk12NanoFilm').replace(/EraThreeFilmCamMixin/g, 'Mk12NanoCamMixin')
		.replace(/\t\tvar fol =[\s\S]*?\n\t\t}\r?\n(?=\t\tif \(pos == null)/, ''));
	edit(MJ, ...m); edit(FM, ...e);
	fs.mkdirSync('run', { recursive: true }); fs.writeFileSync('run/mk12nano.flag', dir + '|' + takes);
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true }); fs.rmSync('run/mk12nano.flag', { force: true });
	edit(MJ, m[1], m[0]); edit(FM, e[1], e[0]);
}
console.log(mode, 'done');
