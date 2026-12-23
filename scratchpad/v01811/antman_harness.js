// v0.18.11 Ant-Man film harness: node scratchpad/v01811/antman_harness.js install|remove  (from the worktree root)
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2];
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/AntManFilmHarness.java');
const M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/AntManFilmCamMixin.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json');
const FM = path.join(root, 'src/main/resources/fabric.mod.json');
const strip = s => s.slice(s.indexOf('package '));
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n'); t = fn(t); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	fs.writeFileSync(H, strip(fs.readFileSync(path.join(root, 'scratchpad/AntManFilmHarness.v01811.java.txt'), 'utf8')));
	fs.writeFileSync(M, fs.readFileSync(path.join(root, 'scratchpad/AntManFilmCamMixin.v01811.java.txt'), 'utf8'));
	edit(MJ, t => t.includes('AntManFilmCamMixin') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"AntManFilmCamMixin",\n'));
	edit(FM, t => t.includes('AntManFilmHarness') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.AntManFilmHarness"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true });
	edit(MJ, t => t.replace('\t\t"AntManFilmCamMixin",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.AntManFilmHarness"', ''));
}
console.log(mode, 'done');
