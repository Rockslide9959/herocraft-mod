// v0.18.2: node scratchpad/saiyan_aura_v2/harness.js install | remove   (from the checkout root)
// then run/saiyanlooks.flag = "stills angles films fp fpall crowd hair hairfilm",
// low_graphics_options.js, ./gradlew runClient, node scratchpad/saiyan_aura_v2/films.js
const fs = require('fs');
const H = 'scratchpad/saiyan_aura_v2/', C = 'src/client/java/com/projecthero/mod/client/';
const modJson = 'src/main/resources/fabric.mod.json', mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.SaiyanLooksHarness"', MIX = '"SaiyanLooksHarnessMixin"';
function edit(f, fn) { const t = fs.readFileSync(f, 'utf8'), nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); }
if (process.argv[2] === 'remove') {
	for (const f of [C + 'SaiyanLooksHarness.java', C + 'mixin/SaiyanLooksHarnessMixin.java']) fs.rmSync(f, { recursive: true, force: true });
	edit(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	edit(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
	console.log('removed');
	process.exit(0);
}
fs.copyFileSync(H + 'SaiyanLooksHarness.java.txt', C + 'SaiyanLooksHarness.java');
fs.copyFileSync(H + 'SaiyanLooksHarnessMixin.java.txt', C + 'mixin/SaiyanLooksHarnessMixin.java');
edit(modJson, t => t.includes(ENTRY) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
edit(mixJson, t => t.includes(MIX) ? t : t.replace('"client": []', '"client": [' + MIX + ']'));
console.log('installed');
