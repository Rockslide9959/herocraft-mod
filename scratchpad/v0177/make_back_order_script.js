// Builds scratchpad/v0177/gen_maxsteel_back_order.js from gen_maxsteel_spike_scuba.js (same pipeline): order maps only, all 8 forms,
// the build starting in the middle of the back, head last.
const fs = require('fs');
let s = fs.readFileSync('scratchpad/v0177/gen_maxsteel_spike_scuba.js', 'utf8').replace(/\r\n/g, '\n');
const must = (a, b) => {
	if (!s.includes(a)) throw new Error('not found: ' + a.slice(0, 60));
	s = s.replace(a, () => b);
};
must('const CORE = [0, 19, -2.5];', [
	'// v0.17.7 (user: "the suitup needs to start from his back and spread outwards"): the build starts in the middle of the back',
	'// (geo front = -z, so the back is +z), runs out over the torso, then arms / legs, hands / feet, and the head last.',
	'const CORE = [0, 18, 2.2];',
	'const HEAD_LAG = 0.3;'].join('\n'));
must('	const isExtra = (b) => !BASE_BONES.some((bb) => bb.name === b.name);',
	'	const isExtra = (b) => !BASE_BONES.some((bb) => bb.name === b.name);\n'
	+ '	const isHead = (b) => { for (let x = b, n = 0; x && n < 8; x = byName[x.parent], n++) if (/head/i.test(x.name)) return true; return false; };');
must('samples.push([f.u + fx, f.v + fy, dist, layer]);', 'samples.push([f.u + fx, f.v + fy, dist, layer, isHead(b)]);');
must('	for (const [x, y, dist, layer] of samples) {', '	for (const [x, y, dist, layer, head] of samples) {');
must('const t = (dist / maxD) * 0.8 + layer * 0.06 + (jitter() - 0.5) * 0.1;',
	'const t = (dist / maxD) * 0.75 + layer * 0.05 + (head ? HEAD_LAG : 0) + (jitter() - 0.5) * 0.06;');
must("for (const [set, mode] of [['max_steel_spike', 'spike'], ['max_steel_scuba', 'scuba']]) {",
	"for (const [set, mode] of [['max_steel', 'base'], ['max_steel_strength', 'strength'], ['max_steel_speed', 'speed'], ['max_steel_flight', 'flight'],\n"
	+ "\t['max_steel_stealth', 'stealth'], ['max_steel_cannon', 'cannon'], ['max_steel_spike', 'spike'], ['max_steel_scuba', 'scuba']]) {");
// keep textures and geo: write only the order map, and only when the shipped geo is what this pipeline builds (UVs must line up)
s = s.replace(/\tpng\.write\(path\.join\(ROOT, 'textures', 'armor', set \+ '\.png'\), img\);\n/, [
	"\tconst shipped = JSON.parse(fs.readFileSync(path.join(ROOT, 'geo', set + '.geo.json'), 'utf8'));",
	"\tif (JSON.stringify(shipped['minecraft:geometry'][0].bones) !== JSON.stringify(geo['minecraft:geometry'][0].bones)) {",
	"\t\tout.push(set + ' SKIPPED (geo differs)');",
	'\t\tcontinue;',
	'\t}',
	''].join('\n'));
s = s.replace(/\tfs\.writeFileSync\(path\.join\(ROOT, 'geo', set \+ '\.geo\.json'\)[^\n]*\n/, '');
s = s.replace(/^\/\/ v0\.17\.7 Max Steel revamp: builds ONLY[^\n]*\n[^\n]*\n/,
	'// v0.17.7: rewrites the order maps (textures/armor/max_steel_order/*.png) of all 8 Max Steel forms so the suit forms from the\n'
	+ '// middle of the back outward, head last. Textures and geo untouched. node scratchpad/v0177/gen_maxsteel_back_order.js\n');
if (/png\.write\(path\.join\(ROOT, 'textures', 'armor', set/.test(s) || /ROOT, 'geo', set \+ '\.geo\.json'\), JSON/.test(s)) throw new Error('texture/geo write left in');
fs.writeFileSync('scratchpad/v0177/gen_maxsteel_back_order.js', s);
console.log('written');
