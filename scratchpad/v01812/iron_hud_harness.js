// v0.18.12 Iron Man HUD film harness: node scratchpad/v01812/iron_hud_harness.js install|remove  (from the worktree root)
// Before runClient write run/ironhud.flag = "<absolute out dir>\n<parts: hud,sizes,flaps,list>"; it runs, closes itself, and halts after 6 minutes.
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2], N = 'IronHudFilmHarness', C = 'IronHudFilmCamMixin';
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/' + N + '.java'), M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/' + C + '.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json'), FM = path.join(root, 'src/main/resources/fabric.mod.json');
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = fn(t.replace(/\r\n/g, '\n')); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	const read = f => fs.readFileSync(path.join(root, 'scratchpad', f), 'utf8').replace(/\r\n/g, '\n'), era = read('EraThreeFilmHarness.v01811.java.txt'), squad = read('SquadSuitFilmHarness.v01812.java.txt');
	const take = (src, name) => { const i = src.search(new RegExp('\\n\\tprivate static [^\\n(]*\\b' + name + '\\(')); const e = src.indexOf('\n\t}\n', i); if (i < 0) throw name; return src.slice(i, e + 4); };
	const plan = read('IronHudFilmHarness.v01812.java.txt');
	const kit = (['server', 'shot', 'at', 'record', 'b', 'cam', 'press', 'createWorld'].map(n => take(era, n)).join('\n') + ['size', 'tick'].map(n => take(squad, n)).join('\n') + take(era, 'mockPlayer').replace('mockPlayer(MinecraftServer srv, ServerLevel level)', 'mockPlayer(MinecraftServer srv, ServerLevel level, String name)').replace('"SquadMate"', 'name')).replace(/EraThreeFilmHarness|SquadSuitFilmHarness/g, N).replace('sendOnly ? WorldPresets.NORMAL : WorldPresets.FLAT', 'WorldPresets.FLAT');
	fs.writeFileSync(H, era.slice(era.indexOf('package '), era.indexOf('/** TEMP-HARNESS (not shipped)')) + plan.slice(plan.indexOf('public final class')).replace('\t// KIT\n', () => kit));
	fs.writeFileSync(M, read('EraThreeFilmCamMixin.v01811.java.txt').replace(/EraThreeFilmCamMixin/g, C).replace(/EraThreeFilmHarness/g, N).replace(/eraThreeFilmCam/g, 'ironHudFilmCam'));
	edit(MJ, t => t.includes(C) ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + C + '",\n'));
	edit(FM, t => t.includes(N) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.' + N + '"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true });
	edit(MJ, t => t.replace('\t\t"' + C + '",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.' + N + '"', ''));
}
console.log(mode, 'done');
