// v0.18.7 Adam Warlock rework textures. node scratchpad/adam_warlock/make_adam_warlock_rework.js
//  - suit_legs*.png / suit_boots*.png: the suit's legs split at the boot line (rows v+10.. of each leg box), so the Leggings and the
//    Boots each draw their own part (AdamWarlockSuitLayer).
//  - cocoon_petal.png (64x64): one petal of the new cocoon, painted smooth (no noise): a warm gold gradient top to bottom, shaded
//    toward the edges, a soft centre vein, gentle growth bands and a pale rim. cocoon_glow.png: the rim and the vein only (additive).
//  - item/adam_warlock_suit_*.png: the four armour icons.
'use strict';
const P = require('../pnglib.js');
const path = require('path');
const ROOT = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures');
const ENT = path.join(ROOT, 'entity/adam_warlock');

class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.px = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.px[i], this.px[i + 1], this.px[i + 2], this.px[i + 3]]; }
	set(x, y, c) { const i = (y * this.w + x) * 4; for (let k = 0; k < 4; k++) this.px[i + k] = Math.max(0, Math.min(255, Math.round(c[k]))); }
	clear(x0, y0, w, h) { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) this.set(x, y, [0, 0, 0, 0]); }
	save(f) { P.write(f, this.w, this.h, this.px); }
}

// ---------------------------------------------------------------- the legs / boots split
// leg boxes (4x12x4) at these UV origins: right leg, right trousers, left leg, left trousers
const LEGS = [[0, 16], [0, 32], [16, 48], [0, 48]];
const BOOT_ROW = 10; // rows v+4..v+9 are trousers, v+10..v+15 the boots (the red starts there)
for (const suffix of ['', '_slim']) {
	const src = P.read(path.join(ENT, 'suit' + suffix + '.png'));
	const suit = new Img(64, 64, src.px);
	const legs = new Img(64, 64), boots = new Img(64, 64);
	for (const [u, v] of LEGS) {
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) {
			const c = suit.get(x, y);
			const top = y < v + 4;
			const isTopFace = top && x >= u + 4 && x < u + 8, isBottomFace = top && x >= u + 8 && x < u + 12;
			if (isTopFace || (!top && y < v + BOOT_ROW)) legs.set(x, y, c);
			if (isBottomFace || (!top && y >= v + BOOT_ROW)) boots.set(x, y, c);
		}
	}
	legs.save(path.join(ENT, 'suit_legs' + suffix + '.png'));
	boots.save(path.join(ENT, 'suit_boots' + suffix + '.png'));
}

// ---------------------------------------------------------------- the cocoon petal
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const sstep = (a, b, x) => { const t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); };
const TOP = [255, 236, 168], MID = [244, 184, 62], LOW = [196, 122, 30], DEEP = [140, 78, 18];
const petal = new Img(64, 64), glow = new Img(64, 64);
for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
	const u = (x + 0.5) / 64, v = (y + 0.5) / 64;
	let c = v < 0.45 ? mix(TOP, MID, v / 0.45) : v < 0.85 ? mix(MID, LOW, (v - 0.45) / 0.4) : mix(LOW, DEEP, (v - 0.85) / 0.15);
	const across = Math.abs(u - 0.5) * 2; // 0 centre, 1 edge
	const shade = 1 - 0.28 * Math.pow(across, 2.2); // rounded: darker toward the edges
	const band = 1 - 0.05 * sstep(0.35, 0.5, Math.abs(((v * 4) % 1) - 0.5) * 2); // soft growth bands
	const stria = 1 + 0.035 * Math.cos(u * Math.PI * 10); // gentle ribbing, regular
	c = c.map((k) => k * shade * band * stria);
	const vein = Math.exp(-Math.pow((u - 0.5) / 0.028, 2)) * (0.35 + 0.4 * (1 - v));
	const rim = sstep(0.86, 0.98, across);
	c = mix(c, [255, 246, 214], Math.min(1, vein * 0.8 + rim * 0.7));
	petal.set(x, y, [c[0], c[1], c[2], 255]);
	const g = Math.min(1, vein * 1.2 + rim * 0.9) * (0.55 + 0.45 * (1 - v));
	glow.set(x, y, [255 * g, 210 * g, 90 * g, 255]);
}
petal.save(path.join(ENT, 'cocoon_petal.png'));
glow.save(path.join(ENT, 'cocoon_glow.png'));

// ---------------------------------------------------------------- item icons (16x16)
const PAL = {
	'.': null, K: [28, 26, 34, 255], k: [56, 52, 64, 255], R: [176, 30, 46, 255], r: [214, 58, 66, 255], d: [110, 18, 30, 255],
	G: [232, 176, 48, 255], g: [255, 226, 130, 255], o: [160, 104, 24, 255], E: [60, 227, 106, 255], e: [170, 255, 190, 255],
	O: [20, 18, 24, 255],
};
const ICONS = {
	helmet: [
		'................',
		'................',
		'................',
		'.....OOOOOO.....',
		'...OOgggggGOO...',
		'..OgGGGOOGGGoO..',
		'..OGGOOeEOOGGO..',
		'.OGoO.OEEO.OoGO.',
		'.OGO...OO...OGO.',
		'.OGO........OGO.',
		'.OoO........OoO.',
		'..O..........O..',
		'................',
		'................',
		'................',
		'................'],
	chestplate: [
		'................',
		'..OOOO....OOOO..',
		'.OrRRRO..ORRRrO.',
		'.ORRRdOOOOdRRRO.',
		'.ORddKkGGkKddRO.',
		'.OOOOKkgGkKOOOO.',
		'....OKKGGKKO....',
		'....OKKOOKKO....',
		'....OkKKKKkO....',
		'....OGgGGGGO....',
		'....OoGEEGoO....',
		'....OKKKKKKO....',
		'....OkKKKKkO....',
		'....OOOOOOOO....',
		'................',
		'................'],
	leggings: [
		'................',
		'...OOOOOOOOOO...',
		'...OGgGGGGGoO...',
		'...OKkKKKKkKO...',
		'...OKkKOOKkKO...',
		'...OKkKOOKkKO...',
		'...OKkKOOKkKO...',
		'...OKkKOOKkKO...',
		'...OKkKOOKkKO...',
		'...OKkKOOKkKO...',
		'...OKKKOOKKKO...',
		'...OOOOOOOOOO...',
		'................',
		'................',
		'................',
		'................'],
	boots: [
		'................',
		'................',
		'................',
		'................',
		'..OOOO....OOOO..',
		'..OGgO....OgGO..',
		'..ORrO....OrRO..',
		'..ORRO....ORRO..',
		'..ORRO....ORRO..',
		'.ORRdO....OdRRO.',
		'.ORRdO....OdRRO.',
		'.OGGoO....OoGGO.',
		'.OOOOO....OOOOO.',
		'................',
		'................',
		'................'],
};
for (const [name, rows] of Object.entries(ICONS)) {
	const img = new Img(16, 16);
	rows.forEach((row, y) => [...row].forEach((ch, x) => { const c = PAL[ch]; if (c) img.set(x, y, c); }));
	img.save(path.join(ROOT, 'item/adam_warlock_suit_' + name + '.png'));
}
console.log('done');
