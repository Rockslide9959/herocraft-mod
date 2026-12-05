// TEMP: hook StandsV0182Harness in (arg "on") or out ("off"; moves the harness + camera mixin to scratchpad/stands_v0182/*.java.txt).
const fs = require('fs');
const path = require('path');
const on = process.argv[2] !== 'off';
let f = 'src/client/resources/projecthero.client.mixins.json';
let t = fs.readFileSync(f, 'utf8');
const nl0 = t.includes('\r\n') ? '\r\n' : '\n';
const mix = '\t\t"StandArmPoseInvoker",' + nl0 + '\t\t"StandsV0182HarnessCameraMixin",';
if (on && !t.includes('StandsV0182HarnessCameraMixin')) t = t.replace('\t\t"StandArmPoseInvoker",', mix);
if (!on) t = t.replace(mix, '\t\t"StandArmPoseInvoker",');
JSON.parse(t);
fs.writeFileSync(f, t);
f = 'src/client/java/com/projecthero/mod/client/ProjectHeroModClient.java';
t = fs.readFileSync(f, 'utf8');
const nl = t.includes('\r\n') ? '\r\n' : '\n';
const hook = '\t\tModKeyBindings.initialize();' + nl + '\t\tStandsV0182Harness.init(); // TEMP-HARNESS';
if (on && !t.includes('StandsV0182Harness')) t = t.replace('\t\tModKeyBindings.initialize();', hook);
if (!on) t = t.replace(hook, '\t\tModKeyBindings.initialize();');
fs.writeFileSync(f, t);
if (!on) {
	for (const g of ['src/client/java/com/projecthero/mod/client/StandsV0182Harness.java', 'src/client/java/com/projecthero/mod/client/mixin/StandsV0182HarnessCameraMixin.java']) {
		if (fs.existsSync(g)) { fs.copyFileSync(g, path.join('scratchpad/stands_v0182', path.basename(g, '.java') + '.java.txt')); fs.unlinkSync(g); }
	}
}
console.log(on ? 'hooked' : 'unhooked');
