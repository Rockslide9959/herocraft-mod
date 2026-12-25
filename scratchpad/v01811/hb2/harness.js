// v0.18.11 suit-up film harness: node scratchpad/v01811/hb2/harness.js install|remove  (from the worktree root)
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2];
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/Hb2FilmHarness.java');
const M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/Hb2FilmCamMixin.java');
const F = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/Hb2FilmFrameMixin.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json');
const FM = path.join(root, 'src/main/resources/fabric.mod.json');
const strip = s => s.slice(s.indexOf('package '));
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n'); t = fn(t); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	fs.writeFileSync(H, strip(fs.readFileSync(path.join(root, 'scratchpad/Hb2FilmHarness.v01811.java.txt'), 'utf8')));
	fs.writeFileSync(M, fs.readFileSync(path.join(root, 'scratchpad/Hb2FilmCamMixin.v01811.java.txt'), 'utf8'));
	fs.writeFileSync(F, fs.readFileSync(path.join(root, 'scratchpad/Hb2FilmFrameMixin.v01811.java.txt'), 'utf8'));
	edit(MJ, t => t.includes('Hb2FilmCamMixin') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"Hb2FilmCamMixin",\n\t\t"Hb2FilmFrameMixin",\n'));
	edit(FM, t => t.includes('Hb2FilmHarness') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.Hb2FilmHarness"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true }); fs.rmSync(F, { force: true });
	edit(MJ, t => t.replace('\t\t"Hb2FilmCamMixin",\n', '').replace('\t\t"Hb2FilmFrameMixin",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.Hb2FilmHarness"', ''));
}
console.log(mode, 'done');
