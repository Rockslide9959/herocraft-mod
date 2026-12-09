// v0.18.2 Shazam's hood (user: "Add hood for shazam, make it white with gold accents on the edge"): writes
// textures/entity/shazam/shazam_hood.png (64x32) for ShazamSuitLayer's hood box (8 wide, 9 tall, 8 deep, texOffs 0,0; open at the face
// and the bottom) and an x8 preview into scratchpad/shazam/preview_hood_x8.png. Colours follow the cape (shazam_cape.png): off-white with
// a lavender-grey shade, gold trim. Run from the repo root:   node scratchpad/shazam/make_shazam_hood.js
'use strict';
const path = require('path');
const PNG = require('../pnglib.js');
const W = 64, H = 32, px = Buffer.alloc(W * H * 4);
const hex = (h) => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16), 255];
const WHITE = ['f2eff5', 'ebe7f0', 'e6e1ea'].map(hex), SHADE = ['d9d3e2', 'cfc8da'].map(hex);
const GOLD = hex('faaf33'), GOLD_D = hex('e19e2e'), GOLD_L = hex('fed57b');
let seed = 7;
const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
const set = (x, y, c) => px.set(c, (y * W + x) * 4);
const cloth = (shade) => (shade > 0.55 ? SHADE[rnd() < 0.5 ? 0 : 1] : WHITE[(rnd() * 3) | 0]);
const D = 8, Wd = 8, Hh = 9; // box depth, width, height
// faces: top (D,0) WxD; right side (0,D) DxH; front (D,D) WxH; left side (D+W,D) DxH; back (2D+W,D) WxH
for (let y = 0; y < D; y++) for (let x = 0; x < Wd; x++) set(D + x, y, cloth(0)); // top
for (let y = 0; y < Hh; y++) {
	for (let x = 0; x < D; x++) {
		// sides: u runs back -> front on the right face, front -> back on the left
		const frontR = x === D - 1, frontL = x === 0, bottom = y === Hh - 1;
		const sh = y / Hh * 0.6 + rnd() * 0.3;
		set(x, D + y, frontR || bottom ? (y === 0 && frontR ? GOLD_L : (bottom ? GOLD_D : GOLD)) : cloth(sh));
		set(D + Wd + x, D + y, frontL || bottom ? (y === 0 && frontL ? GOLD_L : (bottom ? GOLD_D : GOLD)) : cloth(sh));
	}
	for (let x = 0; x < Wd; x++) {
		// back: cloth, shaded down the middle like the cape
		const mid = Math.abs(x - 3.5) < 1.6 ? 0.35 : 0;
		set(2 * D + Wd + x, D + y, cloth(y / Hh * 0.5 + mid + rnd() * 0.2));
		// front: the brow (rows 0-1 cloth), a gold rim (row 2 and the side columns); the face open
		let c = null;
		if (y < 2) c = cloth(0.2);
		else if (y === 2 || x === 0 || x === Wd - 1) c = y === 2 && (x === 0 || x === Wd - 1) ? GOLD_L : (y === 2 ? GOLD : GOLD_D);
		if (y === Hh - 1) c = null; // below the chin: open
		if (c) set(D + x, D + y, c);
	}
}
const OUT = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'textures', 'entity', 'shazam', 'shazam_hood.png');
PNG.write(OUT, W, H, px);
const S = 8, pv = Buffer.alloc(W * S * H * S * 4);
for (let y = 0; y < H * S; y++) for (let x = 0; x < W * S; x++) {
	const i = ((y / S | 0) * W + (x / S | 0)) * 4, a = px[i + 3];
	const bg = ((x >> 3) + (y >> 3)) & 1 ? 90 : 60;
	pv.set(a ? [px[i], px[i + 1], px[i + 2], 255] : [bg, bg, bg, 255], (y * W * S + x) * 4);
}
PNG.write(path.join(__dirname, 'preview_hood_x8.png'), W * S, H * S, pv);
console.log('wrote', OUT);
