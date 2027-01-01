// v0.18.12 squad suits film harness: node scratchpad/v01812/squad_suits_harness.js install|remove  (from the worktree root)
// Before runClient write run/squadsuits.flag = "<absolute out dir>\n<parts: in,send,menu>"; it runs, closes itself, and halts after 6 minutes.
// The class is the Era III harness' helpers (world, camera, recording, stand-in squad mate) with its own plan.
const fs = require('fs'), path = require('path');
const root = process.cwd(), mode = process.argv[2], N = 'SquadSuitFilmHarness', C = 'SquadSuitFilmCamMixin';
const H = path.join(root, 'src/client/java/com/projecthero/mod/client/' + N + '.java'), M = path.join(root, 'src/client/java/com/projecthero/mod/client/mixin/' + C + '.java');
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json'), FM = path.join(root, 'src/main/resources/fabric.mod.json');
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = fn(t.replace(/\r\n/g, '\n')); if (crlf) t = t.replace(/\n/g, '\r\n'); fs.writeFileSync(f, t); }
if (mode === 'install') {
	const era = fs.readFileSync(path.join(root, 'scratchpad/EraThreeFilmHarness.v01811.java.txt'), 'utf8').replace(/\r\n/g, '\n');
	const take = name => { const i = era.search(new RegExp('\\n\\tprivate static [^\\n(]*\\b' + name + '\\(')); const e = era.indexOf('\n\t}\n', i); if (i < 0) throw name; return era.slice(i, e + 4); };
	const imports = era.slice(era.indexOf('package '), era.indexOf('/** TEMP-HARNESS (not shipped)'));
	const plan = fs.readFileSync(path.join(root, 'scratchpad/SquadSuitFilmHarness.v01812.java.txt'), 'utf8').replace(/\r\n/g, '\n');
	const kit = ['server', 'shot', 'at', 'record', 'b', 'cam', 'home', 'press', 'mockPlayer', 'createWorld'].map(take).join('\n').replace(/EraThreeFilmHarness/g, N)
		.replace('sendOnly ? WorldPresets.NORMAL : WorldPresets.FLAT', 'WorldPresets.FLAT').replace('private static ServerPlayer mockPlayer(MinecraftServer srv, ServerLevel level)', 'private static ServerPlayer mockPlayer(MinecraftServer srv, ServerLevel level, String name)').replace('"SquadMate"', 'name');
	fs.writeFileSync(H, imports + plan.slice(plan.indexOf('public final class')).replace('\t// KIT\n', () => kit));
	fs.writeFileSync(M, fs.readFileSync(path.join(root, 'scratchpad/EraThreeFilmCamMixin.v01811.java.txt'), 'utf8').replace(/EraThreeFilmCamMixin/g, C).replace(/EraThreeFilmHarness/g, N).replace(/eraThreeFilmCam/g, 'squadSuitFilmCam'));
	edit(MJ, t => t.includes(C) ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + C + '",\n'));
	edit(FM, t => t.includes(N) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.' + N + '"'));
} else {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true });
	edit(MJ, t => t.replace('\t\t"' + C + '",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.' + N + '"', ''));
}
console.log(mode, 'done');
