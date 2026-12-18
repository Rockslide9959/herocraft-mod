// v0.18.5 Arthur Pendragon's form: the skin and the waist cloth.
// Run from the repo root:   node scratchpad/arthur/make_arthur_form.js <downloaded skin png>
//
// The skin is "[Kari] F/GO - Arthur Pendragon" from PlanetMinecraft (borrowed, ships publicly; picked by the user):
//   https://www.planetminecraft.com/skin/kari-f-go-arthur-pendragon/  (download/file/12789176, an Alex / slim-arm 64x64 skin)
// Writes:
//   textures/entity/arthur/form_slim.png   the skin as downloaded (3-pixel arms)
//   textures/entity/arthur/form.png        the same remapped to 4-pixel arms (the middle arm column doubled) for wide players
//   textures/entity/arthur/waist_cloth.png 64x32, two texels per model pixel: the front panel (u 0..10, v 0..26) and the side
//                                          panel that wraps round to the back (u 12..40, v 0..27); navy with a white border,
//                                          the small gold-and-white emblem near the bottom of the front panel
// and x8 previews into scratchpad/arthur/.
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('../pnglib.js');

const ROOT = path.join(__dirname, '..', '..');
const OUT = path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projecthero', 'textures', 'entity', 'arthur');

class Img {
	constructor(w, h, d) { this.w = w; this.h = h; this.d = d || Buffer.alloc(w * h * 4); }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	save(file) { fs.mkdirSync(path.dirname(file), { recursive: true }); PNG.write(file, this.w, this.h, this.d); }
	preview(file, k) {
		const o = new Img(this.w * k, this.h * k);
		for (let y = 0; y < o.h; y++) for (let x = 0; x < o.w; x++) {
			const c = this.get((x / k) | 0, (y / k) | 0), bg = (((x >> 3) + (y >> 3)) & 1) ? 200 : 150, a = c[3] / 255;
			o.set(x, y, [0, 1, 2].map(i => Math.round(c[i] * a + bg * (1 - a))));
		}
		o.save(file);
	}
}

// ---------------------------------------------------------------- the skin
const src = process.argv[2];
if (src) {
	const r = PNG.read(src);
	const slim = new Img(r.W, r.H, Buffer.from(r.px));
	slim.save(path.join(OUT, 'form_slim.png'));
}
const slim = (() => { const r = PNG.read(path.join(OUT, 'form_slim.png')); return new Img(r.W, r.H, Buffer.from(r.px)); })();
// v0.18.7 (user: "remove the normal skin parts of the model"): the form is a uniform drawn over the player's own skin, so the head
// (face and hair, base and hat layers: u 0..63, v 0..15) is cleared and the player's own head shows. Idempotent.
for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) slim.set(x, y, [0, 0, 0, 0]);
slim.save(path.join(OUT, 'form_slim.png'));
const wide = new Img(64, 64, Buffer.from(slim.d));
const MAP = [0, 1, 1, 2]; // 3 -> 4 columns
for (const [ox, oy] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
	for (let y = oy; y < oy + 16; y++) for (let x = ox; x < ox + 16; x++) wide.set(x, y, [0, 0, 0, 0]);
	const copy = (sx, sy, sw, dx, dy, h) => {
		for (let y = 0; y < h; y++) for (let x = 0; x < 4; x++) {
			const s = sw === 3 ? MAP[x] : x;
			wide.set(dx + x, dy + y, slim.get(sx + s, sy + y));
		}
	};
	copy(ox + 4, oy, 3, ox + 4, oy, 4);       // top
	copy(ox + 7, oy, 3, ox + 8, oy, 4);       // bottom
	copy(ox, oy + 4, 4, ox, oy + 4, 12);      // outer side
	copy(ox + 4, oy + 4, 3, ox + 4, oy + 4, 12); // front
	copy(ox + 7, oy + 4, 4, ox + 8, oy + 4, 12); // inner side
	copy(ox + 11, oy + 4, 3, ox + 12, oy + 4, 12); // back
}
wide.save(path.join(OUT, 'form.png'));

// ---------------------------------------------------------------- the waist cloth
function hex(h) { return [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255]; }
function shade(c, k) { return [0, 1, 2].map(i => Math.max(0, Math.min(255, Math.round(c[i] * k)))).concat([255]); }
function hash(x, y) { let h = (x * 374761393 + y * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; }
const NAVY = hex(0x1F2A5C), NAVY_DK = hex(0x151C42), NAVY_HI = hex(0x2D3C7A);
const TRIM = hex(0xEDEFF5), TRIM_LO = hex(0xC4C9D8);
const GOLD = hex(0xE6C25A), GOLD_HI = hex(0xFFE8A0), WHITE = hex(0xFFFFFF);

const cloth = new Img(64, 32);
/** One panel: w x h texels at (u0, v0); bottom(x) = the hem row for column x (exclusive). */
function panel(u0, v0, w, bottom, folds) {
	for (let x = 0; x < w; x++) {
		const b = bottom(x);
		for (let y = 0; y < b; y++) {
			// soft vertical folds, a little darker toward the waist
			const f = 0.86 + 0.14 * Math.cos((x / w) * Math.PI * 2 * folds + 0.6) + (hash(x, y) - 0.5) * 0.05 - (y < 3 ? 0.08 : 0);
			let c = shade(f > 0.97 ? NAVY_HI : f < 0.8 ? NAVY_DK : NAVY, f > 0.97 ? f * 0.95 : f < 0.8 ? f * 1.15 : f);
			const edge = x === 0 || x === w - 1 || y >= b - 1 || (x > 0 && y >= bottom(x - 1) - 1) || (x < w - 1 && y >= bottom(x + 1) - 1);
			if (edge && y > 0) {
				c = (x + y) % 5 === 0 ? TRIM_LO : TRIM;
			}
			cloth.set(u0 + x, v0 + y, c);
		}
	}
}
// the front panel: 5 x 13 px, the hem cut to a shallow point
panel(0, 0, 10, x => 26 - Math.abs(x - 4.5) * 0.45 | 0, 2);
// the emblem near the bottom: a gold blade standing in a white-and-gold fan (the art's sigil)
const EM = [
	'....G.....',
	'....G.....',
	'....G.....',
	'....G.....',
	'...WGW....',
	'..W.G.W...',
	'.G..H..G..',
	'..GGHGG...',
];
EM.forEach((row, j) => [...row].forEach((ch, i) => {
	if (ch === '.') return;
	cloth.set(0 + i, 14 + j, ch === 'G' ? GOLD : ch === 'H' ? GOLD_HI : WHITE);
}));
// the side panel that wraps to the back: 14 x 13.5 px, its trailing (back) end cut away on a slant
panel(12, 0, 28, x => Math.round(27 - Math.max(0, x - 17) * 0.7), 3);
cloth.save(path.join(OUT, 'waist_cloth.png'));

slim.preview(path.join(__dirname, 'form_preview_x8.png'), 8);
cloth.preview(path.join(__dirname, 'waist_cloth_x8.png'), 8);
console.log('wrote form.png, form_slim.png, waist_cloth.png');
