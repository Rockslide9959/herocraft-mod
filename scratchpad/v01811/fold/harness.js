// v0.18.11 folding helmet harness: node scratchpad/v01811/fold/harness.js install|remove  (from the worktree root)
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2], sp = path.join(root, 'scratchpad');
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/FoldFilmHarness.java');
const M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/FoldFilmCamMixin.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json');
const FM = path.join(root, 'src/main/resources/fabric.mod.json');
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = fn(t.replace(/\r\n/g, '\n')); fs.writeFileSync(f, crlf ? t.replace(/\n/g, '\r\n') : t); }
if (mode === 'install') {
	const h = fs.readFileSync(path.join(sp, 'v01811/fold/FoldFilmHarness.java.txt'), 'utf8');
	fs.writeFileSync(H, h.slice(h.indexOf('package ')));
	fs.writeFileSync(M, fs.readFileSync(path.join(sp, 'EraThreeFilmCamMixin.v01811.java.txt'), 'utf8').replace(/EraThreeFilmCamMixin/g, 'FoldFilmCamMixin').replace(/EraThreeFilmHarness/g, 'FoldFilmHarness')
		.replace(/\t\tvar fol =[\s\S]*?\n\t\t}\r?\n(?=\t\tif \(pos)/, ''));
	edit(MJ, t => t.includes('FoldFilmCamMixin') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"FoldFilmCamMixin",\n'));
	edit(FM, t => t.includes('FoldFilmHarness') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.FoldFilmHarness"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true });
	edit(MJ, t => t.replace('\t\t"FoldFilmCamMixin",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.FoldFilmHarness"', ''));
}
console.log(mode, 'done');
