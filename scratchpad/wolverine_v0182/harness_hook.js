// TEMP: hooks WolverineHarness in, or out with "off". node scratchpad/wolverine_v0182/harness_hook.js [off]; then low_graphics_options.js,
// touch run/wolverineshots.flag (its text = which scenes, empty = all), ./gradlew runClient, sh scratchpad/wolverine_v0182/films.sh
const fs = require('fs'), off = process.argv[2] === 'off', S = 'scratchpad/', c = 'src/client/java/com/projecthero/mod/client/';
const ren = s => s.replace(/AdamWarlockHarness/g, 'WolverineHarness').replace(/awHarness/g, 'wolvHarness');
const J = 'src/client/resources/projecthero.client.mixins.json', M = c + 'ProjectHeroModClient.java';
const mix = ['WolverineHarnessCamMixin', 'WolverineHarnessSkinMixin'];
let t = fs.readFileSync(J, 'utf8'), k = fs.readFileSync(M, 'utf8');
t = t.replace(/\s*"WolverineHarness\w+",/g, ''); k = k.replace(/ WolverineHarness\.init\(\); \/\/ TEMP-HARNESS/, '');
if (off) for (const f of [c + 'WolverineHarness.java', ...mix.map(m => c + 'mixin/' + m + '.java')]) fs.rmSync(f, { force: true });
else {
	t = t.replace('"AlienXHallCameraMixin",', '"AlienXHallCameraMixin",' + mix.map(m => '\n\t\t"' + m + '",').join('')); k = k.replace('ModKeyBindings.initialize();', 'ModKeyBindings.initialize(); WolverineHarness.init(); // TEMP-HARNESS');
	const parts = ren(fs.readFileSync(S + 'adam_warlock/AdamWarlockHarnessMixins.v0182.java.txt', 'utf8')).split(/^=== (\S+)\r?\n/m);
	for (let i = 1; i < parts.length; i += 2) fs.writeFileSync(c + 'mixin/' + parts[i], parts[i + 1]);
	let h = ren(fs.readFileSync(S + 'adam_warlock/AdamWarlockHarness.v0182.java.txt', 'utf8').replace(/\r\n/g, '\n')).replace(/adamwarlockshots/g, 'wolverineshots').replace(/aw_/g, 'wv_').replace(/import com\.projecthero\.mod\.adamwarlock.*\n/g, '').replace('480_000L', '900_000L');
	h = h.slice(0, h.indexOf('	private static final double SPACING')) + fs.readFileSync(S + 'wolverine_v0182/script.java.txt', 'utf8') + '}\n';
	h = h.replace('if (recording != null) {', 'extra(mc);\n\t\t\tif (recording != null && (inWorldTicks - t0) % recStep == 0) {');
	fs.writeFileSync(c + 'WolverineHarness.java', h);
}
fs.writeFileSync(J, t); fs.writeFileSync(M, k); console.log(off ? 'out' : 'in');
