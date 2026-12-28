// v0.18.11: the mask eyes of the three witches (black at rest), alone and in the colour of their magic: the full-bright layer while they cast.
const P = require('./pnglib.js'), T = require('path').join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/incursion/');
for (const [n, c] of [['heliodor', [255, 38, 46]], ['emerald', [60, 255, 90]], ['amethyst', [70, 120, 255]]]) {
	const i = P.read(T + n + '.png'), o = Buffer.alloc(i.W * i.H * 4); let k0 = 0;
	for (let y = 22; y <= 26; y++) for (let x = 17; x <= 30; x++) { const k = (y * i.W + x) * 4; if (i.px[k + 3] && (i.px[k] + i.px[k + 1] + i.px[k + 2]) / 3 < 34) { o.set([...c, 255], k); k0++; } }
	console.log(n, i.W, i.H, k0, 'eye pixels'); P.write(T + n + '_glow.png', i.W, i.H, o);
}
