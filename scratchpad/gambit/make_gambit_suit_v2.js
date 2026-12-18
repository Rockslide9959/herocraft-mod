// v0.18.7 Gambit suit v2 textures, from the user's pick on PlanetMinecraft (borrowed, ships publicly):
//   "Gambit | MCU" by outofspace2   https://www.planetminecraft.com/skin/gambit-mcu/  (download/file/19459705, a 64x64 wide skin)
// Run from the repo root:   node scratchpad/gambit/make_gambit_suit_v2.js   (reads scratchpad/gambit/gambit_mcu_pmc.png)
// Writes:
//   textures/entity/gambit/suit_wide.png  the skin as a layer over the wearer's OWN skin (QuirkCostume): no head at all (face, ears,
//                                         eyes, hair and the cowl are gone; the cowl is GambitSuitLayer's own shell), the bare knuckle
//                                         pixels cleared, and the coat skirt painted on the thighs repainted as trousers (the 3D skirt
//                                         of GambitSuitLayer hangs there now; a painted one would ride up the leg with every step)
//   textures/entity/gambit/suit_slim.png  the same with 3-pixel arms (an inner arm column dropped) for slim players
//   textures/entity/gambit/coat.png       128x128 = a 64-unit layout at two texels per model pixel: the flowing skirt panels and the
//                                         cowl / collar / lapel / cuff boxes of GambitSuitLayer (UNITS below must match its texOffs)
// and x8 previews into scratchpad/gambit/.
'use strict';
const path = require('path');
const PNG = require('../pnglib.js');

const ROOT = path.join(__dirname, '..', '..');
const OUT = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/gambit');
const src = PNG.read(path.join(__dirname, 'gambit_mcu_pmc.png'));
if (src.W !== 64 || src.H !== 64) throw new Error('expected a 64x64 skin');

const hex = (px, i) => [0, 1, 2].map(c => px[i * 4 + c].toString(16).padStart(2, '0')).join('');
const rgb = h => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16), 255];
const BROWN = new Set(['4c1e1e', '70312c', '3a1719', '93493a', 'ad5741']);
const NAVY = new Set(['10121c', '191c2c', '22263c', '2b304c']);
const SKIN = new Set(['f4aa88', 'f4aa87', 'f4aa86', 'facaac', 'e47d7a', 'e47c7a', 'ffffff']);

class Img {
	constructor(w, h, d) { this.w = w; this.h = h; this.d = d || Buffer.alloc(w * h * 4); }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3]; }
	key(x, y) { return this.get(x, y)[3] ? hex(this.d, y * this.w + x) : null; }
	clear(x0, y0, w, h) { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) this.set(x, y, [0, 0, 0, 0]); }
	save(f) { PNG.write(f, this.w, this.h, this.d); }
	preview(f, k) {
		const o = new Img(this.w * k, this.h * k);
		for (let y = 0; y < o.h; y++) for (let x = 0; x < o.w; x++) {
			const c = this.get(x / k | 0, y / k | 0), ch = ((x / k | 0) + (y / k | 0)) % 2 ? 200 : 150;
			o.set(x, y, c[3] ? [c[0], c[1], c[2], 255] : [ch, ch, ch, 255]);
		}
		o.save(f);
	}
}

const skin = new Img(64, 64, Buffer.from(src.px));

// ---------------------------------------------------------------- the cowl, kept for GambitSuitLayer's shell
// hat texel over base texel; navy only (the brown is his hair, the rest his face)
const cowl = new Img(32, 16);
for (let y = 0; y < 16; y++) for (let x = 0; x < 32; x++) {
	const hat = skin.key(x + 32, y), base = skin.key(x, y);
	const k = hat && NAVY.has(hat) ? hat : base && NAVY.has(base) ? base : null;
	if (k) cowl.set(x, y, rgb(k));
}
// the cowl's crown: the skin leaves the top of the head to the hair; close it at the back half so it reads as a hood, open over the brow
for (let y = 4; y < 8; y++) for (let x = 8; x < 16; x++) cowl.set(x, y, rgb(y === 4 ? '22263c' : '191c2c'));
for (let x = 8; x < 16; x++) cowl.set(x, 3, rgb('22263c'));

// ---------------------------------------------------------------- the wide suit
const wide = new Img(64, 64, Buffer.from(skin.d));
wide.clear(0, 0, 64, 16); // the whole head: the wearer's own face and hair show, the cowl is a 3D shell
// bare skin anywhere else (the knuckles)
for (let y = 16; y < 64; y++) for (let x = 0; x < 64; x++) { const k = wide.key(x, y); if (k && SKIN.has(k)) wide.set(x, y, [0, 0, 0, 0]); }
// the thighs: the painted coat skirt becomes trousers (each brown texel takes the first non-brown texel below it in its column)
const LEG_BASE = [[0, 16], [16, 48]], LEG_OVER = [[0, 32], [0, 48]];
for (const [ox, oy] of LEG_BASE) {
	for (let x = ox; x < ox + 16; x++) {
		let fill = null;
		for (let y = oy + 15; y >= oy + 4; y--) {
			const k = wide.key(x, y);
			if (k && !BROWN.has(k)) fill = k;
			else if (k && BROWN.has(k)) wide.set(x, y, rgb(fill || '7393a1'));
		}
	}
	for (let y = oy; y < oy + 4; y++) for (let x = ox + 4; x < ox + 12; x++) { const k = wide.key(x, y); if (k && BROWN.has(k)) wide.set(x, y, rgb(y >= oy && x < ox + 8 ? '22263c' : '7393a1')); }
}
for (const [ox, oy] of LEG_OVER) for (let y = oy; y < oy + 16; y++) for (let x = ox; x < ox + 16; x++) { const k = wide.key(x, y); if (k && BROWN.has(k)) wide.set(x, y, [0, 0, 0, 0]); }
wide.save(path.join(OUT, 'suit_wide.png'));

// ---------------------------------------------------------------- the slim suit: 3-pixel arms
const slim = new Img(64, 64, Buffer.from(wide.d));
const ARMS = [[40, 16], [40, 32], [32, 48], [48, 48]];
for (const [ox, oy] of ARMS) {
	const from = new Img(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) from.set(x, y, wide.get(ox + x, oy + y));
	slim.clear(ox, oy, 16, 16);
	const keep = [0, 1, 3]; // the 4 wide columns of the top, bottom, front and back -> 3 (drop an inner one)
	for (let y = 0; y < 4; y++) for (let i = 0; i < 3; i++) {
		slim.set(ox + 4 + i, oy + y, from.get(4 + keep[i], y)); // top
		slim.set(ox + 7 + i, oy + y, from.get(8 + keep[i], y)); // bottom
	}
	for (let y = 4; y < 16; y++) {
		for (let i = 0; i < 4; i++) slim.set(ox + i, oy + y, from.get(i, y)); // right side
		for (let i = 0; i < 3; i++) slim.set(ox + 4 + i, oy + y, from.get(4 + keep[i], y)); // front
		for (let i = 0; i < 4; i++) slim.set(ox + 7 + i, oy + y, from.get(8 + i, y)); // left side
		for (let i = 0; i < 3; i++) slim.set(ox + 11 + i, oy + y, from.get(12 + keep[i], y)); // back
	}
}
slim.save(path.join(OUT, 'suit_slim.png'));

// ---------------------------------------------------------------- coat.png: 64 units, two texels each
const S = 2, coat = new Img(64 * S, 64 * S);
const C = { dark: rgb('3a1719'), edge: rgb('4c1e1e'), mid: rgb('70312c'), base: rgb('93493a'), light: rgb('ad5741') };
const put = (u, v, c) => coat.set(u, v, c); // file texels
const fillU = (u0, v0, w, h, f) => { for (let v = v0 * S; v < (v0 + h) * S; v++) for (let u = u0 * S; u < (u0 + w) * S; u++) put(u, v, f(u - u0 * S, v - v0 * S, w * S, h * S)); };
// a leather noise that stays the same run to run
const noise = (u, v) => { const s = Math.sin(u * 12.9898 + v * 78.233) * 43758.5453; return s - Math.floor(s); };
const leather = (u, v, w, h) => {
	const n = noise(u, v);
	if (v < 1) return C.edge;
	return n < 0.12 ? C.mid : n > 0.93 ? C.light : C.base;
};
// the skirt panels (u along the hem from the open front edge to the back split, v down): 13 x 11 units each
const panel = (u0) => fillU(u0, 0, 13, 11, (u, v, w, h) => {
	if (v >= h - 2) return v === h - 1 ? C.dark : C.edge;          // the hem
	if (u < 2) return u === 0 ? C.dark : C.edge;                    // the open front edge (facing)
	if (u >= w - 1) return C.edge;                                  // the back split
	if (u === Math.round(w * 0.47)) return C.mid;                   // the side seam
	const fold = Math.sin(u * 0.9) * 0.5 + 0.5;                     // soft pleats down the skirt
	if (fold > 0.86 && v > 3) return C.mid;
	if (fold < 0.1 && v > 4) return C.light;
	return leather(u, v + 2, w, h);
});
panel(0);
panel(14);
// a box's unwrap at (u, v) units, size w x h x d, painted by f(face, x, y, fw, fh) in file texels
const box = (u, v, w, h, d, f) => {
	const faces = [['top', u + d, v, w, d], ['bottom', u + d + w, v, w, d], ['right', u, v + d, d, h], ['front', u + d, v + d, w, h],
		['left', u + d + w, v + d, d, h], ['back', u + d + w + d, v + d, w, h]];
	for (const [n, fu, fv, fw, fh] of faces) fillU(fu, fv, fw, fh, (x, y, W, H) => f(n, x, y, W, H));
};
// the cowl shell (8x8x8 at 0,16): the skin's own cowl, two texels per pixel
for (let y = 0; y < 16; y++) for (let x = 0; x < 32; x++) {
	const c = cowl.get(x, y);
	for (let dy = 0; dy < S; dy++) for (let dx = 0; dx < S; dx++) put(x * S + dx, (16 + y) * S + dy, c);
}
// the collar: back 10x4x1 at (32,16), sides 1x4x4 at (32,22) / (44,22) -- turned leather, darker inside
const collar = (n, x, y, W, H) => n === 'front' || n === 'right' ? (y < 1 ? C.dark : C.mid) : y < 1 || y >= H - 1 ? C.edge : leather(x, y, W, H);
box(32, 16, 10, 4, 1, collar);
box(32, 22, 1, 4, 4, collar);
box(44, 22, 1, 4, 4, collar);
// the lapels 2x6x1 at (0,32) / (8,32): wide notched lapels
const lapel = (n, x, y, W, H) => (n === 'front' && (x < 1 || x >= W - 1 || y >= H - 1)) ? C.edge : n === 'front' && y < 3 && x >= W - 2 ? C.dark : n === 'front' ? leather(x, y, W, H) : C.mid;
box(0, 32, 2, 6, 1, lapel);
box(8, 32, 2, 6, 1, lapel);
// the cuffs: wide 4x2x4 at (16,32) / (36,32), slim 3x2x4 at (16,40) / (36,40)
const cuff = (n, x, y, W, H) => y < 1 ? C.dark : y >= H - 1 ? C.edge : n === 'top' || n === 'bottom' ? [0, 0, 0, 0] : leather(x, y, W, H);
box(16, 32, 4, 2, 4, cuff);
box(36, 32, 4, 2, 4, cuff);
box(16, 40, 3, 2, 4, cuff);
box(36, 40, 3, 2, 4, cuff);
coat.save(path.join(OUT, 'coat.png'));

wide.preview(path.join(__dirname, 'suit_v2_wide_x8.png'), 8);
slim.preview(path.join(__dirname, 'suit_v2_slim_x8.png'), 8);
coat.preview(path.join(__dirname, 'coat_v2_x4.png'), 4);
console.log('wrote suit_wide.png, suit_slim.png, coat.png');

// ---------------------------------------------------------------- the item icons, recoloured to the new suit (once, from the v0.18.2 icons)
// head piece: the face and hair go (a navy cowl with the face open); coat: the pink chest becomes the purple shirt and the coat the
// skin's browns; trousers: the black and pink become the skin's grey-blues. The boots were already grey.
const ITEM = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/item');
const MAPS = {
	helmet: { '262233': '191c2c', '453e5c': '22263c', '08060a': '10121c', '39200e': '10121c', '5e3418': '191c2c', '8c5528': '22263c', e6b08c: null, ff2a2a: null, c08562: null },
	chestplate: { a06a3e: 'ad5741', '7a4a2a': '93493a', '4a2a17': '4c1e1e', '1b1a26': '191c2c', ff5aa8: '7a5bce', d8267f: '6d4cc3', '8c1256': '433e88' },
	leggings: { a06a3e: '93493a', '4a2a17': '4c1e1e', '1b1a26': '7393a1', ff5aa8: 'b3c1cb', d8267f: '93abb4', '34334a': '5a7380' },
};
if (process.argv.includes('--icons')) {
	for (const [n, map] of Object.entries(MAPS)) {
		const f = path.join(ITEM, 'gambit_suit_' + n + '.png'), r = PNG.read(f), im = new Img(r.W, r.H, Buffer.from(r.px));
		for (let y = 0; y < im.h; y++) for (let x = 0; x < im.w; x++) {
			const k = im.key(x, y);
			if (k && k in map) im.set(x, y, map[k] ? rgb(map[k]) : [0, 0, 0, 0]);
		}
		if (n === 'helmet') for (const x of [4, 6, 8, 10]) im.set(x, 8, [0, 0, 0, 0]); // the old eyes and nose, left in the open face
		im.save(f);
	}
	console.log('recoloured the item icons');
}
