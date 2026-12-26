// node scratchpad/v01811/lend_story/harness.js install|remove   (from the checkout root)
const fs = require('fs'), C = 'src/client/java/com/projecthero/mod/client/', N = 'LendStory', mode = process.argv[2];
const MJ = 'src/client/resources/projecthero.client.mixins.json', FM = 'src/main/resources/fabric.mod.json';
const rd = f => fs.readFileSync('scratchpad/' + f, 'utf8').replace(/\r\n/g, '\n');
const edit = (f, fn) => { let t = fs.readFileSync(f, 'utf8'); const cr = t.includes('\r\n'); t = fn(t.replace(/\r\n/g, '\n')); fs.writeFileSync(f, cr ? t.replace(/\n/g, '\r\n') : t); };
const files = { h: C + N + 'Harness.java', c: C + 'mixin/' + N + 'CamMixin.java', f: C + 'mixin/' + N + 'FrameMixin.java', k: C + 'mixin/' + N + 'CardMixin.java' };
if (mode === 'install') {
	const h = rd('v01811/lend_story/LendStoryHarness.java.txt');
	fs.writeFileSync(files.h, h.slice(h.indexOf('package ')));
	fs.writeFileSync(files.c, rd('SuitUpFilmCamMixin.v01811.java.txt').replace(/SuitUpFilm/g, N).replace(/suitUpFilm/g, 'lendStory').replace('LendStoryHarness.camPos, look = LendStoryHarness.camLook', 'null, look = null'));
	fs.writeFileSync(files.f, rd('SuitUpFilmFrameMixin.v01811.java.txt').replace(/SuitUpFilm/g, N).replace(/suitUpFilm/g, 'lendStory').replace(/\}\s*$/, `
	@Inject(method = "render", at = @At("HEAD"))
	private void projecthero$lendStoryBefore(DeltaTracker tracker, boolean renderLevel, CallbackInfo ci) {
		LendStoryHarness.before(tracker.getGameTimeDeltaPartialTick(true));
	}
}
`));
	fs.writeFileSync(files.k, rd('EraThreeFilmCardMixin.v01811.java.txt').replace(/EraThreeFilm/g, N).replace('eraThreeNoCard', 'lendStoryNoCard').replace('if (LendStoryHarness.noCard)', 'if (true)').replace(/import .*LendStoryHarness;\n/, ''));
	edit(MJ, t => t.includes(N) ? t : t.replace('"mixins": [\n', '"mixins": [\n' + ['Cam', 'Frame', 'Card'].map(k => `\t\t"${N}${k}Mixin",\n`).join('')));
	edit(FM, t => t.includes(N) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.LendStoryHarness"'));
} else {
	for (const f of Object.values(files)) fs.rmSync(f, { force: true });
	edit(MJ, t => t.replace(/\t\t"LendStory\w+",\n/g, ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.LendStoryHarness"', ''));
}
console.log(mode, 'ok');
