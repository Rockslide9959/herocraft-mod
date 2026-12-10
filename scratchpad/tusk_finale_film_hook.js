// TEMP: hook TuskFinaleFilmHarness in ("on") or out ("off"). Run from the checkout root.
const fs = require('fs');
const on = process.argv[2] !== 'off';
const H = 'src/client/java/com/projecthero/mod/client/TuskFinaleFilmHarness.java', M = 'src/client/java/com/projecthero/mod/client/mixin/TuskFinaleFilmCameraMixin.java';
let f = 'src/client/resources/projecthero.client.mixins.json', t = fs.readFileSync(f, 'utf8');
const nl = t.includes('\r\n') ? '\r\n' : '\n';
const a = '\t\t"TuskFinaleInputMixin",', b = a + nl + '\t\t"TuskFinaleFilmCameraMixin",';
if (on && !t.includes('TuskFinaleFilmCameraMixin')) t = t.replace(a, b);
if (!on) t = t.replace(b, a);
JSON.parse(t); fs.writeFileSync(f, t);
f = 'src/main/resources/fabric.mod.json'; t = fs.readFileSync(f, 'utf8');
const c = '"com.projecthero.mod.client.ProjectHeroModClient"', d = c + ', "com.projecthero.mod.client.TuskFinaleFilmHarness"';
if (on && !t.includes('TuskFinaleFilmHarness')) t = t.replace(c, d);
if (!on) t = t.replace(d, c);
JSON.parse(t); fs.writeFileSync(f, t);
if (on) {
	fs.copyFileSync('scratchpad/TuskFinaleFilmHarness.v0183.java.txt', H);
	fs.copyFileSync('scratchpad/TuskFinaleFilmCameraMixin.v0183.java.txt', M);
} else {
	for (const g of [H, M]) if (fs.existsSync(g)) fs.unlinkSync(g);
}
console.log(on ? 'hooked' : 'unhooked');
