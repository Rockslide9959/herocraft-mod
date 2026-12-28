// v0.18.11 Era IV film harness: node scratchpad/v01811/nanotech_era/harness.js install <out dir> <suit> <parts> | remove  (from the worktree root)
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2];
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/EraFourFilmHarness.java');
const M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/EraFourFilmCamMixin.java');
const M2 = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/EraFourFilmCardMixin.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json');
const FM = path.join(root, 'src/main/resources/fabric.mod.json');
const EP = path.join(root, 'src/client/java/com/projecthero/mod/client/ironman/nano/EraPainter.java'), OLD = 'return !com.projecthero.mod.client.EraFourFilmHarness.old && look.mark';
const strip = s => s.slice(s.indexOf('package '));
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n'); t = fn(t); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	if (process.argv[5]) { fs.mkdirSync(path.join(root, 'run'), { recursive: true }); fs.writeFileSync(path.join(root, 'run/era4.flag'), process.argv.slice(3, 6).join('\n')); }
	fs.writeFileSync(H, strip(fs.readFileSync(path.join(__dirname, 'EraFourFilmHarness.java.txt'), 'utf8')));
	fs.writeFileSync(M, fs.readFileSync(path.join(root, 'scratchpad/EraThreeFilmCamMixin.v01811.java.txt'), 'utf8').replace(/EraThree/g, 'EraFour').replace(/eraThree/g, 'eraFour'));
	fs.writeFileSync(M2, fs.readFileSync(path.join(root, 'scratchpad/EraThreeFilmCardMixin.v01811.java.txt'), 'utf8').replace(/EraThree/g, 'EraFour').replace(/eraThree/g, 'eraFour'));
	for (const n of ['EraFourFilmCamMixin', 'EraFourFilmCardMixin']) edit(MJ, t => t.includes(n) ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + n + '",\n'));
	edit(EP, t => t.replace('return look.mark', OLD));
	edit(FM, t => t.includes('EraFourFilmHarness') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.EraFourFilmHarness"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(path.join(root, 'run/era4.flag'), { force: true }); fs.rmSync(M, { force: true }); fs.rmSync(M2, { force: true });
	edit(MJ, t => t.replace('\t\t"EraFourFilmCamMixin",\n', '').replace('\t\t"EraFourFilmCardMixin",\n', ''));
	edit(EP, t => t.replace(OLD, 'return look.mark'));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.EraFourFilmHarness"', ''));
}
console.log(mode, 'done');
