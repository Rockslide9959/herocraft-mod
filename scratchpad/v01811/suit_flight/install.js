// v0.18.11: installs / removes a suit-flight harness for one run (from the checkout root).
//   node scratchpad/v01811/suit_flight/install.js <file in this folder> | remove
const fs = require('fs'), path = require('path');
const dir = 'scratchpad/v01811/suit_flight/';
const javaPath = 'src/client/java/com/projecthero/mod/client/SuitFlightHarness.java';
const camPath = 'src/client/java/com/projecthero/mod/client/mixin/SuitFlightHarnessCameraMixin.java';
const modJson = 'src/main/resources/fabric.mod.json', mixJson = 'src/client/resources/projecthero.client.mixins.json';
const ENTRY = '"com.projecthero.mod.client.SuitFlightHarness"', MIX = '"SuitFlightHarnessCameraMixin"';
const edit = (f, fn) => { let t = fs.readFileSync(f, 'utf8'); const nl = t.includes('\r\n') ? '\r\n' : '\n'; fs.writeFileSync(f, fn(t.replace(/\r\n/g, '\n')).replace(/\n/g, nl)); };
const cam = fs.readFileSync('scratchpad/MicroRepeaterPoseHarness.v01811.java.txt', 'utf8').replace(/\r\n/g, '\n').split(/\/\/ ===== .* =====\n/)[2].replace(/MicroRepeaterPoseHarness/g, 'SuitFlightHarness').replace(/mrepCam/g, 'sfCam');
const remove = () => {
	for (const f of [javaPath, camPath]) if (fs.existsSync(f)) fs.unlinkSync(f);
	edit(modJson, t => t.replace(',\n\t\t\t' + ENTRY, ''));
	edit(mixJson, t => t.replace('"client": [' + MIX + ']', '"client": []'));
};
remove();
if (process.argv[2] === 'remove') { console.log('removed'); process.exit(0); }
fs.copyFileSync(dir + process.argv[2], javaPath);
const hook = 'double[] a = com.projecthero.mod.client.SuitFlightHarness.camAbs;';
fs.writeFileSync(camPath, fs.readFileSync(javaPath, 'utf8').includes('static void frame(') ? cam.replace(hook, () => 'com.projecthero.mod.client.SuitFlightHarness.frame(partial);\n\t\t' + hook) : cam);
edit(modJson, t => t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t' + ENTRY));
edit(mixJson, t => { if (!t.includes('"client": []')) throw new Error('client mixin list not empty'); return t.replace('"client": []', '"client": [' + MIX + ']'); });
console.log('installed ' + process.argv[2]);
