// node scratchpad/ironhud/make.js install|remove : pictures of Iron Man's HUD top edge (squad locator bar, call hint, the wolf's suit panel).
// Built out of HKeyCheckHarness.  Then: echo "<absolute out dir>" > run/ironhud.flag, node scratchpad/low_graphics_options.js run/options.txt, runClient, remove.
const fs = require('fs');
const f = 'src/client/java/com/projecthero/mod/client/IronHudHarness.java', mod = 'src/main/resources/fabric.mod.json';
const E = '"com.projecthero.mod.client.IronHudHarness"', C = '"com.projecthero.mod.client.ProjectHeroModClient"';
let t = fs.readFileSync(mod, 'utf8');
const add = ',' + (t.includes('\r\n') ? '\r\n' : '\n') + '\t\t\t' + E;
if (process.argv[2] === 'install') {
	let s = fs.readFileSync('scratchpad/HKeyCheckHarness.v01811.java.txt', 'utf8').replace(/\r\n/g, '\n');
	s = s.slice(s.indexOf('package ')).split('HKeyCheckHarness').join('IronHudHarness').split('hkey.flag').join('ironhud.flag').replace('480_000L', '600_000L');
	const a = s.indexOf('\tprivate static void plan() {'), b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
	s = s.slice(0, a) + fs.readFileSync('scratchpad/ironhud/plan.java.txt', 'utf8').replace(/\r\n/g, '\n') + '\n' + s.slice(b);
	s = s.replace('		var todo = AT.remove(t - 100);', '		mates(mc);\n		var todo = AT.remove(t - 100);');
	fs.writeFileSync(f, s);
	if (!t.includes(E)) t = t.replace(C, C + add);
} else { fs.rmSync(f, { force: true }); t = t.replace(add, ''); }
fs.writeFileSync(mod, t);
console.log(process.argv[2], 'done');
