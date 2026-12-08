// v0.18.2: node scratchpad/saiyan_aura_v2/harness.js install [hair] | remove   (from the checkout root)
// install also takes "hair" to test-fit the preview hair (scratchpad/saiyan_hair_v2). Then run/saiyanlooks.flag = "stills angles films fp fpall crowd",
// low_graphics_options.js, ./gradlew runClient, node scratchpad/saiyan_aura_v2/films.js
const fs = require('fs');
const H = 'scratchpad/saiyan_aura_v2/', C = 'src/client/java/com/projecthero/mod/client/';
const modJson = 'src/main/resources/fabric.mod.json', mixJson = 'src/client/resources/projecthero.client.mixins.json', layer = C + 'saiyan/SaiyanLayer.java';
const ENTRY = '"com.projecthero.mod.client.SaiyanLooksHarness"', MIX = '"SaiyanLooksHarnessMixin"', hairDir = 'src/main/resources/assets/projecthero/saiyan_hair';
const LINE = '\t\tSaiyanTailRenderer.render(', HAIR = '\t\tcom.projecthero.mod.client.saiyan.hair.SaiyanHairRenderer.render(pose, buffers, light, player, getParentModel(), partialTick, ageInTicks); // TEMP-HARNESS';
function edit(f, fn) { const t = fs.readFileSync(f, 'utf8'), nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); }
if (process.argv[2] === 'remove') {
	for (const f of [C + 'SaiyanLooksHarness.java', C + 'mixin/SaiyanLooksHarnessMixin.java', C + 'saiyan/hair', hairDir]) fs.rmSync(f, { recursive: true, force: true });
	edit(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	edit(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	edit(layer, t => t.replace(HAIR + '\n', ''));
	console.log('removed');
	process.exit(0);
}
fs.copyFileSync(H + 'SaiyanLooksHarness.java.txt', C + 'SaiyanLooksHarness.java');
fs.copyFileSync(H + 'SaiyanLooksHarnessMixin.java.txt', C + 'mixin/SaiyanLooksHarnessMixin.java');
edit(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
edit(mixJson, t => t.includes(MIX) ? t : t.replace('"client": []', '"client": [' + MIX + ']'));
if (process.argv[3] === 'hair') {
	fs.mkdirSync(C + 'saiyan/hair', { recursive: true });
	fs.copyFileSync('scratchpad/saiyan_hair_v2/SaiyanHairRenderer.java.txt', C + 'saiyan/hair/SaiyanHairRenderer.java');
	fs.cpSync('scratchpad/saiyan_hair_v2/models', hairDir, { recursive: true });
	edit(layer, t => t.includes('TEMP-HARNESS') ? t : t.replace(LINE, () => HAIR + '\n' + LINE));
}
console.log('installed');
