// v0.18.2 Adam Warlock suit from the user's PlanetMinecraft skin
// (https://www.planetminecraft.com/skin/adam-warlock-marvel-comics-6291996/, saved as scratchpad/adam_warlock/pmc_adam_warlock_skin.png).
// node scratchpad/adam_warlock/make_adam_warlock_pmc.js
//  - suit.png / suit_slim.png: the skin's body, arms and legs. The head is left empty (the wearer's own head shows, tinted gold)
//    except the Soul Gem on the brow (hat layer). The cape painted down the back is taken off: the body and leg backs become the
//    black suit (the front, mirrored), the body / leg sides continue the front's edge colours, the back overlays are cleared.
//  - suit_glow*.png: the Soul Gem only (2x1, user round 3).
//  - cape.png (64x48, FlowingCapeLayer: outside left half, lining right half): the painted cape (body back over the leg backs, 8x24)
//    scaled up, the lining a darker copy.
'use strict';
const P = require('../pnglib.js');
const path = require('path');
const ENT = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/adam_warlock');
const src = P.read(path.join(__dirname, 'pmc_adam_warlock_skin.png'));
if (src.W !== 64 || src.H !== 64) throw new Error('want a 64x64 skin');

class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.px = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.px[i], this.px[i + 1], this.px[i + 2], this.px[i + 3]]; }
	set(x, y, c) { const i = (y * this.w + x) * 4; for (let k = 0; k < 4; k++) this.px[i + k] = c[k]; }
	clear(x0, y0, w, h) { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) this.set(x, y, [0, 0, 0, 0]); }
	save(f) { P.write(f, this.w, this.h, this.px); }
}
const skin = new Img(64, 64, src.px);
const isGold = (c) => c[3] > 0 && c[0] > 150 && c[1] > 90 && c[2] < 90 && c[1] > c[0] * 0.45 && !(c[0] > 180 && c[1] < 60);

const GEM_HI = [150, 255, 170, 255], GEM = [60, 227, 106, 255];

function wide() {
	const img = new Img(64, 64, skin.px);
	// the head: the wearer's own (tinted gold in game); only the Soul Gem on the brow, on the hat layer (front face 40..47 x 8..15)
	img.clear(0, 0, 32, 16);
	img.clear(32, 0, 32, 16);
	img.set(43, 10, GEM_HI); img.set(44, 10, GEM); // user: a bit smaller, nothing beside it
	// the body back: the front mirrored, its gold neck pixels filled from the row below
	for (let y = 0; y < 12; y++) for (let x = 0; x < 8; x++) {
		let yy = y, c = skin.get(20 + (7 - x), 20 + yy);
		while (isGold(c) && yy < 11) c = skin.get(20 + (7 - x), 20 + ++yy);
		img.set(32 + x, 20 + y, c);
	}
	// the leg backs: the fronts mirrored (black legs, red boots)
	for (let y = 0; y < 12; y++) for (let x = 0; x < 4; x++) {
		img.set(12 + x, 20 + y, skin.get(4 + (3 - x), 20 + y)); // right leg
		img.set(28 + x, 52 + y, skin.get(20 + (3 - x), 52 + y)); // left leg
	}
	// the sides carry on the front's edge colours (the cape wrapped round them)
	for (let y = 0; y < 12; y++) for (let x = 0; x < 4; x++) {
		img.set(16 + x, 20 + y, skin.get(20, 20 + y)); // body, his right side
		img.set(28 + x, 20 + y, skin.get(27, 20 + y)); // body, his left side
		img.set(0 + x, 20 + y, skin.get(4, 20 + y)); // right leg outer
		img.set(8 + x, 20 + y, skin.get(7, 20 + y)); // right leg inner
		img.set(16 + x, 52 + y, skin.get(20, 52 + y)); // left leg inner
		img.set(24 + x, 52 + y, skin.get(23, 52 + y)); // left leg outer
	}
	// the skin leaves half of each arm's back and bottom empty (they were under the painted cape): fill the holes from the front
	for (const [ox, oy] of [[40, 16], [32, 48]]) {
		for (let y = 0; y < 12; y++) for (let x = 0; x < 4; x++) {
			if (!img.get(ox + 12 + x, oy + 4 + y)[3]) img.set(ox + 12 + x, oy + 4 + y, skin.get(ox + 4 + (3 - x), oy + 4 + y)); // back
		}
		for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) {
			if (!img.get(ox + 8 + x, oy + y)[3]) img.set(ox + 8 + x, oy + y, skin.get(ox + 4 + x, oy + 15)); // bottom: the glove's cuff colour
		}
	}
	// the cape's overlay pixels on the back and sides go too
	img.clear(16, 36, 4, 12); img.clear(28, 36, 12, 12); // body overlay sides + back
	img.clear(0, 36, 4, 12); img.clear(8, 36, 8, 12); // right leg overlay outer, inner, back
	img.clear(0, 52, 4, 12); img.clear(8, 52, 8, 12); // left leg overlay inner, outer, back
	return img;
}

/** The slim suit: each arm box (base and sleeve) rebuilt 3 wide by dropping one column of the 4-wide faces. */
function slim(w) {
	const img = new Img(64, 64, w.px);
	const arms = [[40, 16], [40, 32], [32, 48], [48, 48]];
	for (const [ox, oy] of arms) {
		const old = new Img(16, 16);
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) old.set(x, y, w.get(ox + x, oy + y));
		img.clear(ox, oy, 16, 16);
		const pick = (x) => (x < 2 ? x : x + 1); // 3 of the 4 columns: drop the third
		for (let y = 0; y < 4; y++) for (let x = 0; x < 3; x++) {
			img.set(ox + 4 + x, oy + y, old.get(4 + pick(x), y)); // top
			img.set(ox + 7 + x, oy + y, old.get(8 + pick(x), y)); // bottom
		}
		for (let y = 4; y < 16; y++) {
			for (let x = 0; x < 4; x++) img.set(ox + x, oy + y, old.get(x, y)); // right side
			for (let x = 0; x < 3; x++) img.set(ox + 4 + x, oy + y, old.get(4 + pick(x), y)); // front
			for (let x = 0; x < 4; x++) img.set(ox + 7 + x, oy + y, old.get(8 + x, y)); // left side
			for (let x = 0; x < 3; x++) img.set(ox + 11 + x, oy + y, old.get(12 + pick(x), y)); // back
		}
	}
	return img;
}

function glow() {
	const img = new Img(64, 64);
	img.set(43, 10, GEM_HI); img.set(44, 10, GEM);
	return img;
}

/** The painted cape (body back over the leg backs, base + overlay, as seen from behind) on the 64x48 cloth. */
function cape() {
	const flat = new Img(8, 24);
	const over = (a, b) => (b[3] ? b : a);
	for (let y = 0; y < 12; y++) for (let x = 0; x < 8; x++) flat.set(x, y, over(skin.get(32 + x, 20 + y), skin.get(32 + x, 36 + y)));
	for (let y = 0; y < 12; y++) for (let x = 0; x < 4; x++) {
		flat.set(x, 12 + y, over(skin.get(28 + x, 52 + y), skin.get(12 + x, 52 + y))); // his left leg (screen left from behind)
		flat.set(4 + x, 12 + y, over(skin.get(12 + x, 20 + y), skin.get(12 + x, 36 + y))); // his right leg
	}
	// any hole (an unpainted pixel) takes the pixel above
	for (let y = 0; y < 24; y++) for (let x = 0; x < 8; x++) if (!flat.get(x, y)[3]) flat.set(x, y, y > 0 ? flat.get(x, y - 1) : [180, 0, 0, 255]);
	// user: "remove those 2 dark spots from the cape": the darker blotches down the middle (above the hem) become the cape's mid red
	let mid = null;
	for (let y = 0; y < 23 && !mid; y++) for (let x = 2; x <= 5; x++) { const c = flat.get(x, y); if (c[0] > 215 && c[0] < 245) { mid = c; break; } }
	for (let y = 0; y < 23; y++) for (let x = 2; x <= 5; x++) if (mid && flat.get(x, y)[0] < 200) flat.set(x, y, mid);
	const img = new Img(64, 48);
	for (let y = 0; y < 48; y++) for (let x = 0; x < 32; x++) {
		const c = flat.get(x >> 2, y >> 1);
		img.set(x, y, [c[0], c[1], c[2], 255]);
		const l = flat.get(7 - (x >> 2), y >> 1); // the lining: the same cloth, mirrored and in shadow
		img.set(32 + x, y, [Math.round(l[0] * 0.62), Math.round(l[1] * 0.62), Math.round(l[2] * 0.62), 255]);
	}
	return img;
}

const w = wide();
w.save(path.join(ENT, 'suit.png'));
slim(w).save(path.join(ENT, 'suit_slim.png'));
glow().save(path.join(ENT, 'suit_glow.png'));
glow().save(path.join(ENT, 'suit_glow_slim.png'));
cape().save(path.join(ENT, 'cape.png'));
console.log('Adam Warlock suit, glow and cape written from the PlanetMinecraft skin');
