// node scratchpad/stands_v0182/tusk_models/build.js <previewDir> [act1|act2|act3|act4|cup]
// Writes assets/projecthero/stand_mesh/*.mesh + textures/entity/stand/*.png and a front / three-quarter / side / back preview.
const L = require('./lib.js'), fs = require('fs');
const out = process.argv[2], only = process.argv[3], A = process.env.OUT || 'src/main/resources/assets/projecthero/';
fs.mkdirSync(A + 'stand_mesh', { recursive: true });
const H = { act1: [-7, 39.5], act2: [-6, 39], act3: [-1.5, 55.5], act4: [-0.5, 29], cup: [-3, 4] };
for (const k of Object.keys(H)) {
	if (only && only !== k) continue;
	const m = require('./' + (/act[123]/.test(k) ? k + '_blocky' : k) + '.js')(), [lo, hi] = H[k], s = 640 / (hi - lo), y = 670 + lo * s, name = k === 'cup' ? 'tea_cup' : 'tusk_' + k;
	L.preview(out + '/' + k + '.png', 1960, 700, [{ m, yaw: 0, x: 320, y, s }, { m, yaw: 35, x: 850, y, s, pitch: 8 }, { m, yaw: 90, x: 1270, y, s }, { m, yaw: 180, x: 1650, y, s }], (hi - lo) * 0.0034);
	m.write(A + 'stand_mesh/' + name + '.mesh', A + 'textures/entity/stand/' + name + '.png');
	console.log(k, 'quads', m.count(), 'bones', m.bones.length, 'atlas rows', m.used, '/', m.tex);
}
