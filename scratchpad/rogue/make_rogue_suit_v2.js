// v0.18.7 Rogue's suit v2: the costume skin, drawn over the wearer's own skin (QuirkCostume), from a borrowed PlanetMinecraft skin.
// Run from the repo root:   node scratchpad/rogue/make_rogue_suit_v2.js <downloaded skin png>
//
// The skin is "Anna Marie - Rogue" from PlanetMinecraft (borrowed, ships publicly; picked by the user):
//   https://www.planetminecraft.com/skin/anna-marie-rogue/  (download/file/12680623, an Alex / slim-arm 64x64 skin)
// User: "remove the normal skin from the skin and the hair so the player can see their skin with the suit".
//   - the head (face + hair + white streak, base and hat layers) is cleared: the wearer's own head shows, and the head piece draws nothing
//   - every other hair-coloured texel (her hair falling over the shoulders, down the chest edges and the back, on both layers) and the
//     skin at the neck are cleared; where that left a hole in the base layer of the jacket (chest top, shoulders, the whole back) it is
//     filled from the jacket's own side face, row by row, so the back is the brown jacket, not a hole
//   - the gloves (each arm from row 6 down, the hand's bottom face, the sleeve's yellow cuff) are kept; the _bare textures drop them so
//     her own forearms and hands show with the gloves off (V)
// Writes textures/entity/rogue/suit_{slim,wide}{,_bare}.png and x8 previews into scratchpad/rogue/.
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('../pnglib.js');

const ROOT = path.join(__dirname, '..', '..');
const OUT = path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projecthero', 'textures', 'entity', 'rogue');

class Img {
	constructor(w, h, d) { this.w = w; this.h = h; this.d = d || Buffer.alloc(w * h * 4); }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	copy() { return new Img(this.w, this.h, Buffer.from(this.d)); }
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
const NONE = [0, 0, 0, 0];

const src = process.argv[2];
if (!src) throw new Error('usage: node scratchpad/rogue/make_rogue_suit_v2.js <downloaded skin png>');
const r = PNG.read(src);
if (r.W !== 64 || r.H !== 64) throw new Error('want a 64x64 skin, got ' + r.W + 'x' + r.H);
const skin = new Img(64, 64, Buffer.from(r.px));

// her hair (browns + the white streak) and her skin, exactly as the skin paints them
const HAIR = ['121,67,55', '104,57,49', '93,49,45', '77,41,40', '134,75,60', '155,86,66', '120,67,55', '166,93,69',
	'255,255,255', '246,245,247', '232,231,235', '222,220,226', '201,199,206', '211,210,215', '221,224,225'];
const SKIN = ['216,159,135', '220,169,145', '225,185,159', '234,202,176', '242,214,183', '216,159,136', '220,169,144', '5,1,0'];
const key = c => c.slice(0, 3).join(',');
const isHair = c => c[3] && HAIR.includes(key(c)), isSkin = c => c[3] && SKIN.includes(key(c));

const slim = skin.copy();
// 1. the head, both layers
for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) slim.set(x, y, NONE);
// 2. the body's base layer (16,16): top 20..27 x 16..19, front 20..27, back 32..39, sides 16..19 / 28..31, rows 20..31.
//    Hair / skin texels are refilled from the right side face (x 16..19) on the same row (rows 16..19: from row 20, the shoulder line).
for (let y = 16; y < 32; y++) for (let x = 16; x < 40; x++) {
	const c = slim.get(x, y);
	if (!isHair(c) && !isSkin(c)) continue;
	const fromRow = y < 20 ? 20 : y;
	let fill = slim.get(16 + (x % 4), fromRow);
	if (isHair(fill) || isSkin(fill)) fill = slim.get(16, fromRow);
	slim.set(x, y, y < 20 && isSkin(c) ? NONE : fill); // the neck opening on the top face stays open
}
// 3. everything else off the head (arms, legs, every outer layer): hair / skin texels just go
for (let y = 16; y < 64; y++) for (let x = 0; x < 64; x++) {
	if (y < 32 && x >= 16 && x < 40) continue;
	const c = slim.get(x, y);
	if (isHair(c) || isSkin(c)) slim.set(x, y, NONE);
}

// 3 -> 4 arm columns for wide (Steve) players, as make_arthur_form.js does
function widen(s) {
	const wide = s.copy();
	const MAP = [0, 1, 1, 2];
	for (const [ox, oy] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
		for (let y = oy; y < oy + 16; y++) for (let x = ox; x < ox + 16; x++) wide.set(x, y, NONE);
		const copy = (sx, sy, sw, dx, dy, h) => {
			for (let y = 0; y < h; y++) for (let x = 0; x < 4; x++) wide.set(dx + x, dy + y, s.get(sx + (sw === 3 ? MAP[x] : x), sy + y));
		};
		copy(ox + 4, oy, 3, ox + 4, oy, 4);          // top
		copy(ox + 7, oy, 3, ox + 8, oy, 4);          // bottom (the hand)
		copy(ox, oy + 4, 4, ox, oy + 4, 12);         // outer side
		copy(ox + 4, oy + 4, 3, ox + 4, oy + 4, 12); // front
		copy(ox + 7, oy + 4, 4, ox + 8, oy + 4, 12); // inner side
		copy(ox + 11, oy + 4, 3, ox + 12, oy + 4, 12); // back
	}
	return wide;
}

/** Gloves off: each arm box from row 6 down (the jacket sleeve ends at row 5) and the hand's bottom face, both layers. */
const GLOVE_ROW = 6;
function bare(img, aw) {
	const o = img.copy();
	for (const [ox, oy] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
		for (let y = oy + 4 + GLOVE_ROW; y < oy + 16; y++) for (let x = ox; x < ox + 16; x++) o.set(x, y, NONE);
		for (let y = oy; y < oy + 4; y++) for (let x = ox + 4 + aw; x < ox + 4 + 2 * aw; x++) o.set(x, y, NONE);
	}
	return o;
}

const wide = widen(slim);
const outs = { suit_slim: slim, suit_wide: wide, suit_slim_bare: bare(slim, 3), suit_wide_bare: bare(wide, 4) };
for (const [n, img] of Object.entries(outs)) {
	img.save(path.join(OUT, n + '.png'));
	img.preview(path.join(__dirname, n + '_x8.png'), 8);
}
console.log('wrote', Object.keys(outs).join(', '));
