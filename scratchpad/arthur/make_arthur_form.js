// v0.18.5 Arthur Pendragon's form: the skin and the waist cloth.
// Run from the repo root:   node scratchpad/arthur/make_arthur_form.js <downloaded skin png>
//
// The skin is "[Kari] F/GO - Arthur Pendragon" from PlanetMinecraft (borrowed, ships publicly; picked by the user):
//   https://www.planetminecraft.com/skin/kari-f-go-arthur-pendragon/  (download/file/12789176, an Alex / slim-arm 64x64 skin)
// Writes:
//   textures/entity/arthur/form_slim.png   the skin as downloaded (3-pixel arms)
//   textures/entity/arthur/form.png        the same remapped to 4-pixel arms (the middle arm column doubled) for wide players
//   textures/entity/arthur/waist_cloth.png 64x32, two texels per model pixel: the front panel (u 0..8) and the left and right
//                                          side panels (u 10..26, 28..44), blue with gold edges, white piping and silver faulds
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
// v0.18.7 (user: "it should be on both sides ... make it look like the reference image"): a long royal-blue tabard skirt split at the
// front, like the figure the user sent: a narrow front panel down the middle with the white sigil near its hem, and two long panels,
// one per side, from the hip round the side to the middle of the back, all with gold edges and a white piping line inside them, and
// silver armoured faulds (hip plates) along the top. The legs show through the two front splits. The blues, gold and silver are the
// uniform's own (form.png). Layout (64x32, two texels per model pixel):
//   front panel  u 0..10,  v 0..27  (5 x 13.5 px)
//   left panel   u 12..28, v 0..28  (8 x 14 px of arc, from his left front hip round to the back; u runs front -> back)
//   right panel  u 30..46, v 0..28  (the mirror image; u runs back -> front, as the strip is laid out)
function hex(h) { return [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255]; }
function shade(c, k) { return [0, 1, 2].map(i => Math.max(0, Math.min(255, Math.round(c[i] * k)))).concat([255]); }
function hash(x, y) { let h = (x * 374761393 + y * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; }
const BLUE = hex(0x383D86), BLUE_DK = hex(0x2B2F6E), BLUE_HI = hex(0x464F96);
const GOLD = hex(0xE7CB88), GOLD_DK = hex(0xC9A86A), GOLD_HI = hex(0xF0DA93);
const SILVER = hex(0xF1F0F5), SILVER_MID = hex(0xE4E4EF), SILVER_DK = hex(0xB9B8CC), WHITE = hex(0xFFFFFF);

const cloth = new Img(64, 32);
/** Fauld rows: the top FAULD texels are two overlapping silver plates (a dark lower lip on each), then a gold band. */
const FAULD = 6;
/**
 * One panel: w x h texels at (u0, v0); bottom(x) = the hem row for column x (exclusive); trimL / trimR = gold edges on that side.
 */
function panel(u0, v0, w, bottom, folds, trimL, trimR, pipe) {
	for (let x = 0; x < w; x++) {
		const b = bottom(x);
		for (let y = 0; y < b; y++) {
			let c;
			if (y < FAULD) {
				// the faulds: rows 0..2 the upper plate, 3..5 the lower one; lit from above, a dark lip, a rivet near each end
				const r = y % 3;
				c = r === 0 ? SILVER : r === 1 ? SILVER_MID : SILVER_DK;
				if (r === 1 && (x === 1 || x === w - 2)) c = GOLD_DK;
			} else if (y === FAULD) {
				c = GOLD;
			} else {
				// soft vertical folds, a little darker just under the plates
				const f = 0.9 + 0.12 * Math.cos((x / w) * Math.PI * 2 * folds + 0.6) + (hash(x + u0, y) - 0.5) * 0.05 - (y < FAULD + 3 ? 0.07 : 0);
				c = shade(f > 0.98 ? BLUE_HI : f < 0.83 ? BLUE_DK : BLUE, f > 0.98 ? f * 0.96 : f < 0.83 ? f * 1.12 : f);
				const hem = y >= b - 2 || (x > 0 && y >= bottom(x - 1) - 2) || (x < w - 1 && y >= bottom(x + 1) - 2);
				const lip = y >= b - 1 || (x > 0 && y >= bottom(x - 1) - 1) || (x < w - 1 && y >= bottom(x + 1) - 1);
				const edgeL = trimL && x === 0, edgeR = trimR && x === w - 1;
				const pipeL = pipe && x === 2, pipeR = pipe && x === w - 3;
				if (edgeL || edgeR || lip) {
					c = (x + y) % 4 === 0 ? GOLD_HI : (y > b - 2 ? GOLD_DK : GOLD);
				} else if (hem && y >= b - 2) {
					c = BLUE_DK;
				} else if ((pipeL || pipeR) && y < b - 3) {
					c = WHITE;
				} else if (y === b - 4 && pipe && x > 2 && x < w - 3) {
					c = WHITE; // the piping runs along above the hem too
				}
			}
			cloth.set(u0 + x, v0 + y, c);
		}
	}
}
// the front panel: 5 x 13.5 px, the hem cut to a shallow point (gold edges only: the sigil needs the width)
panel(0, 0, 10, x => 27 - Math.round(Math.abs(x - 4.5) * 0.4), 2, true, true, false);
// the sigil near the bottom: the figure's white brush-stroke mark, a blade rising from a sweep
const EM = [
	'...W....',
	'...W....',
	'..WW....',
	'..W.W...',
	'.W..W.W.',
	'W..WWW..',
	'.WW.....',
];
EM.forEach((row, j) => [...row].forEach((ch, i) => {
	if (ch === '.') return;
	cloth.set(1 + i, 16 + j, WHITE);
}));
// the side panels: 8 x 14 px of arc each, long at the front corner, a little shorter toward the back split
panel(12, 0, 16, x => 28 - Math.round(Math.max(0, x - 10) * 0.25), 3, true, true, true);
panel(30, 0, 16, x => 28 - Math.round(Math.max(0, 5 - x) * 0.25), 3, true, true, true);
cloth.save(path.join(OUT, 'waist_cloth.png'));

slim.preview(path.join(__dirname, 'form_preview_x8.png'), 8);
cloth.preview(path.join(__dirname, 'waist_cloth_x8.png'), 8);
console.log('wrote form.png, form_slim.png, waist_cloth.png');
