// v0.18.11 Sneak+C film harness: node scratchpad/sneakc_film_v01811.js install|remove  (from the worktree root)
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2];
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/SneakCFilmHarness.java');
const M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/SneakCFilmCamMixin.java');
const F = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/SneakCFilmFrameMixin.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json');
const FM = path.join(root, 'src/main/resources/fabric.mod.json');
const strip = s => s.slice(s.indexOf('package '));
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n'); t = fn(t); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	fs.writeFileSync(H, strip(fs.readFileSync(path.join(root, 'scratchpad/SneakCFilmHarness.v01811.java.txt'), 'utf8')));
	fs.writeFileSync(M, fs.readFileSync(path.join(root, 'scratchpad/Hb2FilmCamMixin.v01811.java.txt'), 'utf8').replace(/Hb2Film/g, 'SneakCFilm').replace(/hb2Film/g, 'sneakCFilm'));
	fs.writeFileSync(F, fs.readFileSync(path.join(root, 'scratchpad/Hb2FilmFrameMixin.v01811.java.txt'), 'utf8').replace(/Hb2Film/g, 'SneakCFilm').replace(/hb2Film/g, 'sneakCFilm'));
	edit(MJ, t => t.includes('SneakCFilmCamMixin') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"SneakCFilmCamMixin",\n\t\t"SneakCFilmFrameMixin",\n'));
	edit(FM, t => t.includes('SneakCFilmHarness') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.SneakCFilmHarness"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true }); fs.rmSync(F, { force: true });
	edit(MJ, t => t.replace('\t\t"SneakCFilmCamMixin",\n', '').replace('\t\t"SneakCFilmFrameMixin",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.SneakCFilmHarness"', ''));
}
console.log(mode, 'done');
