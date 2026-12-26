// v0.18.11 the Temple Master's skin (drawn here, 64x64 wide): an old man with a white topknot, long brows and beard, in a grey-blue robe
// with white lapels, a dark sash, bound forearms and trousers.     node scratchpad/shangchi/make_master.js [preview.png]
const PNG = require('../pnglib.js'), d = Buffer.alloc(64 * 64 * 4);
let seed = 11; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const px = (x, y, c, a = 255) => { const i = (y * 64 + x) * 4; d[i] = c[0]; d[i + 1] = c[1]; d[i + 2] = c[2]; d[i + 3] = a; };
const ramp = R => b => R[Math.max(0, Math.min(R.length - 1, Math.round(b + (rnd() - 0.5) * 0.8)))];
const robe = ramp([[38, 48, 62], [48, 61, 78], [60, 76, 95], [74, 92, 112], [92, 111, 130]]), white = ramp([[168, 164, 154], [194, 190, 180], [216, 212, 202], [234, 231, 223]]),
	hair = ramp([[176, 176, 178], [200, 200, 202], [222, 222, 223], [240, 240, 240]]), skin = ramp([[150, 104, 74], [172, 122, 88], [190, 139, 102], [204, 154, 116]]),
	dark = ramp([[24, 25, 30], [33, 34, 41], [43, 45, 53]]), wrap = ramp([[120, 104, 82], [146, 128, 102], [168, 150, 122]]), gold = ramp([[134, 96, 40], [180, 134, 60], [212, 170, 90]]);
const box = (u, v, w, h, dep, f) => [[u, v + dep, dep, h], [u + dep, v + dep, w, h], [u + dep + w, v + dep, dep, h], [u + 2 * dep + w, v + dep, w, h], [u + dep, v, w, dep], [u + dep + w, v, w, dep]]
	.forEach(([x0, y0, ww, hh], k) => { for (let y = 0; y < hh; y++) for (let x = 0; x < ww; x++) { const c = f(k, x, y, ww, hh); if (c) px(x0 + x, y0 + y, c); } });
const sh = k => k === 0 || k === 2 ? -0.5 : k === 3 ? -0.3 : 0; // faces: 0 right 1 front 2 left 3 back 4 top 5 bottom
// head
box(0, 0, 8, 8, 8, (k, x, y) => {
	if (k === 4) return hair(1.6 + (x % 3 === 0 ? -0.6 : 0.3));
	if (k === 5) return skin(0.6);
	if (k === 3) return hair(y < 6 ? 1.6 + (x % 2 ? 0.4 : -0.3) : 0.8);
	if (k !== 1) { const back = k === 0 ? x < 4 : x > 3; return y < 2 || back && y < 6 ? hair(1.4 + (y % 2 ? 0.3 : -0.3)) : y > 5 && !back ? hair(2) : skin(1.4); }
	if (y === 0) return hair(1.8);
	if (y === 1) return x === 0 || x === 7 ? hair(1.5) : skin(2.6);
	if (y === 3) return x === 0 || x === 7 ? skin(1.2) : x < 3 || x > 4 ? hair(2.6) : skin(1.7); // brows
	if (y === 4) return x === 1 || x === 6 ? [232, 230, 224] : x === 2 || x === 5 ? [44, 30, 22] : x === 3 || x === 4 ? skin(2.2) : skin(1.2);
	if (y === 5) return x === 3 || x === 4 ? skin(1.9) : skin(1.6);
	if (y === 6) return x > 0 && x < 7 ? hair(2.4) : skin(1);
	if (y === 7) return x === 3 || x === 4 ? [128, 74, 60] : hair(2.2);
	return skin(2.4);
});
// hat layer: the topknot's band, the brows and the beard standing out
box(32, 0, 8, 8, 8, (k, x, y) => {
	if (k === 4) return x > 1 && x < 6 && y > 1 && y < 6 ? (x === 2 || x === 5 || y === 2 || y === 5 ? gold(1) : hair(2.6)) : null;
	if (k === 5) return y > 4 || y < 1 ? null : x > 1 && x < 6 ? hair(1.4) : null;
	if (k === 1) return y === 3 && (x === 1 || x === 6) ? hair(3) : y === 4 && (x === 0 || x === 7) ? hair(2.6) : y >= 6 && x > 0 && x < 7 ? (y === 6 && (x === 3 || x === 4) ? hair(3) : y === 7 ? hair(2.4) : hair(2)) : null;
	if (k === 3) return y > 3 && x > 1 && x < 6 ? hair(1.7) : null;
	return null;
});
// body: crossed lapels, sash with a gold clasp; back with a round crest
box(16, 16, 8, 12, 4, (k, x, y) => {
	if (k > 3) return robe(1);
	if (y === 8 || y === 9) return k === 1 && (x === 3 || x === 4) ? gold(1.4) : dark(1 + sh(k));
	if (k === 1) {
		if (y < 2 && x > 2 && x < 5) return y === 0 ? skin(1.8) : white(2);
		const l = x - (1 + y * 0.72), r = (6 - y * 0.72) - x;
		if (y < 8 && (Math.abs(l) < 0.7 || y < 5 && Math.abs(r) < 0.7)) return white(2.2);
		return robe(2.3 - (y > 9 ? 0.6 : 0));
	}
	if (k === 3) { const r = Math.hypot(x - 3.5, y - 3.5); return r < 2.6 && r > 1.6 ? gold(1) : r <= 1.6 ? (x > 3 ? white(1.6) : dark(1)) : robe(2 + sh(k)); }
	return robe(1.9 + sh(k) + (x === 1 ? 0.5 : 0));
});
box(16, 32, 8, 12, 4, (k, x, y) => k > 3 ? null : y === 0 && k === 3 ? white(1.6) : y === 10 ? robe(1) : y === 11 ? white(1) : k === 1 && x === 5 && y > 8 ? dark(1.6) : k === 1 && x === 5 && y === 8 ? gold(1) : null);
// arms: wide sleeves to the elbow, wrapped forearms, bare hands
const arm = (u, v) => box(u, v, 4, 12, 4, (k, x, y) => k === 5 ? skin(1.6) : k === 4 ? robe(2.6) : y < 5 ? robe(2.2 + sh(k) + (x === 1 ? 0.4 : 0)) : y === 5 ? white(1.8) : y < 10 ? wrap((y + x) % 3 === 0 ? 0 : 1.6 + sh(k)) : skin(1.8 + sh(k)));
arm(40, 16); arm(32, 48);
const sleeve = (u, v) => box(u, v, 4, 12, 4, (k, x, y) => k > 3 ? null : y === 4 ? robe(3) : y === 5 ? white(2.4) : y < 1 ? robe(3) : null);
sleeve(40, 32); sleeve(48, 48);
// legs: loose dark trousers, white bindings, cloth shoes
const leg = (u, v) => box(u, v, 4, 12, 4, (k, x, y) => k === 4 ? dark(1) : k === 5 ? dark(0) : y < 7 ? dark(1.5 + sh(k) + (x === 1 ? 0.5 : 0)) : y < 10 ? (y === 8 ? white(0.6) : white(1.7 + sh(k))) : y === 11 ? [196, 190, 176] : dark(0.4));
leg(0, 16); leg(16, 48);
const skirt = (u, v) => box(u, v, 4, 12, 4, (k, x, y) => k > 3 ? null : y < 4 ? robe(1.8 + sh(k) + (x === 2 ? 0.4 : 0)) : y === 4 ? white(1.2) : null);
skirt(0, 32); skirt(0, 48);
PNG.write('src/main/resources/assets/projecthero/textures/entity/shangchi/temple_master.png', 64, 64, d);
if (process.argv[2]) { // flat front and back, 12 times as big
	const W = 40 * 12, H = 34 * 12, o = Buffer.alloc(W * H * 4, 0); for (let i = 0; i < W * H; i++) { o[i * 4] = 120; o[i * 4 + 1] = 150; o[i * 4 + 2] = 120; o[i * 4 + 3] = 255; }
	const part = (sx, sy, w, h, ox, oy) => { for (let y = 0; y < h * 12; y++) for (let x = 0; x < w * 12; x++) { const i = ((sy + (y / 12 | 0)) * 64 + sx + (x / 12 | 0)) * 4; if (!d[i + 3]) continue; const j = ((oy * 12 + y) * W + ox * 12 + x) * 4; d.copy(o, j, i, i + 4); } };
	for (const [ox, f] of [[2, 1], [22, 3]]) {
		const F = (u, v, w, dep) => f === 1 ? u + dep : u + 2 * dep + w;
		for (const [u, v, w, h, dep, x, y] of [[0, 0, 8, 8, 8, 4, 1], [32, 0, 8, 8, 8, 4, 1], [16, 16, 8, 12, 4, 4, 9], [16, 32, 8, 12, 4, 4, 9], [40, 16, 4, 12, 4, 0, 9], [40, 32, 4, 12, 4, 0, 9], [32, 48, 4, 12, 4, 12, 9], [48, 48, 4, 12, 4, 12, 9],
			[0, 16, 4, 12, 4, 4, 21], [0, 32, 4, 12, 4, 4, 21], [16, 48, 4, 12, 4, 8, 21], [0, 48, 4, 12, 4, 8, 21]]) part(F(u, v, w, dep), v + dep, w, h, ox + x, y);
	}
	PNG.write(process.argv[2], W, H, o);
}
console.log('ok');
