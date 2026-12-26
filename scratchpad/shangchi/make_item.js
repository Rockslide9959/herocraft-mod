// v0.18.11 Shang-Chi: the Ten Rings' item icon (32 x 32): the five bangles of one arm, stacked and seen from a little above, the front one lit.
const path = require('path'), fs = require('fs'), PNG = require('../pnglib.js');
const R = 'src/main/resources/assets/projecthero/', N = 32, d = Buffer.alloc(N * N * 4);
const put = (x, y, c) => { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= N || y >= N) return; const i = (y * N + x) * 4; d[i] = c[0]; d[i + 1] = c[1]; d[i + 2] = c[2]; d[i + 3] = 255; };
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
const HI = [70, 140, 154], BASE = [30, 74, 90], CUT = [12, 30, 40], G = [214, 160, 76], GD = [122, 80, 34], EMBER = [255, 150, 44];
for (let k = 4; k >= 0; k--) { // from the wrist (bottom) up to the elbow; each band hangs a little below its ends, being round
	const w = 13 - k * 0.9, top = 4 + k * 5.2, cx = 15.5;
	for (let x = Math.ceil(cx - w); x <= cx + w; x++) {
		const f = (x - cx) / w, bow = Math.sqrt(1 - f * f) * 2.6, l = Math.max(0, 1 - Math.abs(f + 0.35) * 1.15), y = Math.round(top + bow);
		if (k === 0) for (let q = Math.round(top - bow * 0.9); q < y; q++) put(x, q, q === Math.round(top - bow * 0.9) ? mix(GD, G, 0.4) : CUT); // into the top one
		const e = (x * 7 + k * 5) % 6;
		put(x, y, mix(GD, G, l)); put(x, y + 1, e < 2 ? (k > 2 ? EMBER : CUT) : mix(BASE, HI, l)); put(x, y + 2, e === 0 || e === 3 ? (k > 2 ? EMBER : CUT) : mix(BASE, HI, l * 0.7)); put(x, y + 3, mix(GD, G, l * 0.7));
	}
}
PNG.write(path.join(R, 'textures/item/ten_rings.png'), N, N, d);
fs.writeFileSync(path.join(R, 'models/item/ten_rings.json'), JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/ten_rings' } }, null, 2) + '\n');
const big = 8, D = Buffer.alloc(N * big * N * big * 4); for (let y = 0; y < N * big; y++) for (let x = 0; x < N * big; x++) d.copy(D, (y * N * big + x) * 4, ((y / big | 0) * N + (x / big | 0)) * 4, ((y / big | 0) * N + (x / big | 0)) * 4 + 4);
if (process.argv[2]) PNG.write(process.argv[2], N * big, N * big, D);
