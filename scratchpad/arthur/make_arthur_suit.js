// v0.18.2 Arthur Pendragon (the Prototype Saber): paints every texture of the power from scratch (no borrowed art).
// Run from the repo root:   node scratchpad/arthur/make_arthur_suit.js
//
// Writes:
//   textures/entity/arthur/suit.png, suit_slim.png   the knight's armour as a second skin (head included: blond hair, his face)
//   textures/entity/arthur/cape.png                  the cape cloth (64x48, FlowingCapeLayer layout: outside left half, lining right)
//   textures/item/excalibur.png                      32x32: gold cross-guard, blue grip, silver blade with a blue fuller
//   textures/item/excalibur_air.png (+ .mcmeta)      32x(32*8) animated: Invisible Air -- the hilt, the blade only as moving wind
//   textures/block/sword_in_the_stone.png            16x16 atlas for the block model (stone, moss, blade, guard, grip)
// and an x8 preview into scratchpad/arthur/preview_x8.png.
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('../pnglib.js');

const ROOT = path.join(__dirname, '..', '..');
const TEX = path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projecthero', 'textures');

class Img {
	constructor(w, h) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	save(file) { fs.mkdirSync(path.dirname(file), { recursive: true }); PNG.write(file, this.w, this.h, this.d); }
}

// deterministic noise
let seed = 1234567;
function rnd() { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; }
function hash(x, y, k) { let h = (x * 374761393 + y * 668265263 + k * 2147483647) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; }
function hex(h) { return [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255]; }
function shade(c, k) { return [Math.max(0, Math.min(255, Math.round(c[0] * k))), Math.max(0, Math.min(255, Math.round(c[1] * k))), Math.max(0, Math.min(255, Math.round(c[2] * k))), c[3]]; }
function mix(a, b, t) { return [0, 1, 2].map(i => Math.round(a[i] + (b[i] - a[i]) * t)).concat([255]); }
function jitter(c, x, y, amt, k = 0) { return shade(c, 1 + (hash(x, y, k) - 0.5) * amt); }

// ---- palette
const STEEL = hex(0xC9CED6), STEEL_HI = hex(0xEEF2F7), STEEL_LO = hex(0x8A929E), STEEL_DK = hex(0x5A616C);
const BLUE = hex(0x2B4FA8), BLUE_HI = hex(0x4A73D0), BLUE_DK = hex(0x1A2F6A), NAVY = hex(0x142450);
const GOLD = hex(0xE1B84A), GOLD_HI = hex(0xFFE08A), GOLD_DK = hex(0x9C7424);
const SKIN = hex(0xF2C9A6), SKIN_LO = hex(0xD9A988), SKIN_DK = hex(0xB88566);
const HAIR = hex(0xF0CF6A), HAIR_HI = hex(0xFFE9A0), HAIR_LO = hex(0xC9A043), HAIR_DK = hex(0x9C7A2C);
const EYE = hex(0x2E8A8C), WHITE = hex(0xF4F4F4), BROW = hex(0xB8902F), MOUTH = hex(0xB97A66);
const LEATHER = hex(0x4A3424), LEATHER_LO = hex(0x33231A);

// ---- skin layout helpers. face(x0,y0,w,h,fn(u,v,w,h)) paints a rectangle with local coords
function face(img, x0, y0, w, h, fn) { for (let v = 0; v < h; v++) for (let u = 0; u < w; u++) { const c = fn(u, v, w, h); if (c) img.set(x0 + u, y0 + v, c); } }

// cuboid UV origins (base layer); the overlay layers are at their own origins
function cuboid(img, ox, oy, W, H, D, fns) {
	// fns: {top, bottom, right, front, left, back}
	face(img, ox + D, oy, W, D, fns.top);
	face(img, ox + D + W, oy, W, D, fns.bottom);
	face(img, ox, oy + D, D, H, fns.right);
	face(img, ox + D, oy + D, W, H, fns.front);
	face(img, ox + D + W, oy + D, D, H, fns.left);
	face(img, ox + D + W + D, oy + D, W, H, fns.back);
}

// ----------------------------------------------------------------------------------------- materials
function steel(u, v, w, h, k) {
	// brushed plate with a lit top edge and darker lower edge
	let c = STEEL;
	if (v === 0) c = STEEL_HI; else if (v === h - 1) c = STEEL_LO;
	if (u === 0 || u === w - 1) c = shade(c, 0.86);
	return jitter(c, u + k * 7, v, 0.08, k);
}
function tunic(u, v, k) { return jitter((u + v) % 5 === 0 ? BLUE_DK : BLUE, u, v, 0.1, k + 3); }

// ----------------------------------------------------------------------------------------- the body
function paintBody(img, slim) {
	// HEAD (8x8x8) at 0,0: blond hair, his face
	cuboid(img, 0, 0, 8, 8, 8, {
		top: (u, v) => jitter((u + v * 2) % 4 === 0 ? HAIR_HI : HAIR, u, v, 0.12, 11),
		bottom: (u, v) => SKIN_LO,
		front: (u, v) => {
			if (v <= 1) return jitter(v === 0 ? HAIR : HAIR_LO, u, v, 0.1, 12); // fringe
			if (v === 2 && (u === 0 || u === 7 || u === 3)) return HAIR_LO; // strands over the brow
			if (v === 2) return SKIN;
			if (v === 3) { if (u === 1 || u === 2) return BROW; if (u === 5 || u === 6) return BROW; return u === 0 || u === 7 ? HAIR_LO : SKIN; }
			if (v === 4) { if (u === 1 || u === 6) return WHITE; if (u === 2 || u === 5) return EYE; return u === 0 || u === 7 ? HAIR_DK : SKIN; }
			if (v === 5) return u === 3 || u === 4 ? SKIN_LO : SKIN;
			if (v === 6) return u === 3 || u === 4 ? MOUTH : SKIN;
			return u === 0 || u === 7 ? SKIN_LO : SKIN; // the gorget hides the neck below
		},
		right: (u, v) => v <= 4 || u >= 5 ? jitter(v <= 1 ? HAIR : HAIR_LO, u, v, 0.12, 13) : (v === 5 && u === 3 ? SKIN_DK : SKIN),
		left: (u, v) => v <= 4 || u <= 2 ? jitter(v <= 1 ? HAIR : HAIR_LO, u, v, 0.12, 14) : (v === 5 && u === 4 ? SKIN_DK : SKIN),
		back: (u, v) => jitter(v === 7 ? HAIR_DK : (u + v) % 3 === 0 ? HAIR_LO : HAIR, u, v, 0.12, 15),
	});
	// HAT layer (32,0): a messy fringe and tufts standing off the head
	cuboid(img, 32, 0, 8, 8, 8, {
		top: (u, v) => hash(u, v, 21) > 0.55 ? jitter(HAIR_HI, u, v, 0.1, 21) : null,
		bottom: () => null,
		front: (u, v) => v === 0 ? HAIR_HI : (v === 1 && (u === 0 || u === 2 || u === 4 || u === 7) ? HAIR : (v === 2 && u === 4 ? HAIR_LO : null)),
		right: (u, v) => v <= 1 || (v <= 3 && u >= 6) ? jitter(HAIR, u, v, 0.1, 22) : null,
		left: (u, v) => v <= 1 || (v <= 3 && u <= 1) ? jitter(HAIR, u, v, 0.1, 23) : null,
		back: (u, v) => v <= 2 || (v === 3 && u % 2 === 0) ? jitter(HAIR_LO, u, v, 0.1, 24) : null,
	});

	// BODY (8x12x4) at 16,16: breastplate over the blue tunic, gold-trimmed, the Pendragon line down the middle, a belt, the fauld
	const bodyFront = (u, v, w, h) => {
		if (v === 0) return GOLD; // gorget rim
		if (v <= 7) { // breastplate
			if (u === 0 || u === w - 1) return GOLD_DK;
			if ((u === 3 || u === 4) && v >= 2 && v <= 6) return v === 2 ? GOLD_HI : BLUE; // the blue enamel line, gold cap
			if (v === 7) return GOLD;
			const c = steel(u, v, w, 8, 1);
			return u <= 2 && v <= 3 ? shade(c, 1.08) : c; // light from the upper left
		}
		if (v === 8) return u === 3 || u === 4 ? GOLD_HI : LEATHER; // belt and buckle
		// fauld: blue tunic with steel tassets at the sides
		if (u <= 1 || u >= w - 2) return steel(u, v - 9, 2, 3, 2);
		return tunic(u, v, 1);
	};
	const bodyBack = (u, v, w, h) => {
		if (v === 0) return GOLD;
		if (v <= 7) return u === 0 || u === w - 1 ? GOLD_DK : steel(u, v, w, 8, 4);
		if (v === 8) return LEATHER;
		return tunic(u, v, 2);
	};
	const bodySide = (u, v, w, h) => {
		if (v === 0) return GOLD;
		if (v <= 7) return steel(u, v, w, 8, 5);
		if (v === 8) return LEATHER;
		return tunic(u, v, 3);
	};
	cuboid(img, 16, 16, 8, 12, 4, {
		top: (u, v) => v === 0 || v === 3 ? GOLD : STEEL_HI, bottom: (u, v) => BLUE_DK,
		front: bodyFront, back: bodyBack, right: bodySide, left: bodySide,
	});
	// JACKET (16,32): only the raised plate edges and the gold collar stand out a hair
	cuboid(img, 16, 32, 8, 12, 4, {
		top: () => null, bottom: () => null,
		front: (u, v, w) => (v === 0 ? GOLD_HI : (v === 7 && u > 0 && u < w - 1 ? GOLD : null)),
		back: (u, v) => (v === 0 ? GOLD : null), right: (u, v) => (v === 0 ? GOLD : null), left: (u, v) => (v === 0 ? GOLD : null),
	});

	// ARMS (wide 4 / slim 3) x12x4: pauldron (rows 0-3), blue sleeve (4-5), gauntlet (6-11) with a gold cuff at 6
	function arm(ox, oy, k) {
		const AW = slim ? 3 : 4;
		const armFace = (u, v, w, h) => {
			if (v <= 3) { // pauldron: layered lames
				if (v === 3) return GOLD;
				if (v === 1) return STEEL_LO;
				return steel(u, v, w, 4, k);
			}
			if (v <= 5) return tunic(u, v, k + 10);
			if (v === 6) return GOLD;
			if (v === 11) return LEATHER_LO; // the gauntlet's palm edge
			return steel(u, v - 6, w, 5, k + 1);
		};
		cuboid(img, ox, oy, AW, 12, 4, {
			top: (u, v) => (v === 0 || v === 3 ? GOLD_DK : STEEL_HI), bottom: () => LEATHER,
			front: armFace, back: armFace, right: armFace, left: armFace,
		});
	}
	arm(40, 16, 30); // right arm
	arm(32, 48, 40); // left arm
	// sleeves (overlay): the pauldron flares out a hair
	function sleeve(ox, oy) {
		const AW = slim ? 3 : 4;
		const f = (u, v) => (v <= 2 ? jitter(v === 2 ? GOLD : STEEL, u, v, 0.08, 50) : null);
		cuboid(img, ox, oy, AW, 12, 4, { top: (u, v) => STEEL_HI, bottom: () => null, front: f, back: f, right: f, left: f });
	}
	sleeve(40, 32);
	sleeve(48, 48);

	// LEGS (4x12x4): blue hose (0-4), steel knee cop (5-6, gold rim), greave (7-10), sabaton (11)
	function leg(ox, oy, k) {
		const legFace = (u, v, w, h, front) => {
			if (v <= 4) return front && v <= 1 ? steel(u, v, w, 2, k) : tunic(u, v, k + 20); // tasset tips at the top front
			if (v === 5) return GOLD;
			if (v === 6) return front && (u === 1 || u === 2) ? STEEL_HI : steel(u, 0, w, 3, k);
			if (v === 11) return STEEL_DK;
			return steel(u, v - 7, w, 4, k + 2);
		};
		cuboid(img, ox, oy, 4, 12, 4, {
			top: () => BLUE_DK, bottom: () => STEEL_DK,
			front: (u, v, w, h) => legFace(u, v, w, h, true), back: (u, v, w, h) => legFace(u, v, w, h, false),
			right: (u, v, w, h) => legFace(u, v, w, h, false), left: (u, v, w, h) => legFace(u, v, w, h, false),
		});
	}
	leg(0, 16, 60);
	leg(16, 48, 70);
	// pants (overlay): the knee cops stand off
	function pants(ox, oy) {
		const f = (u, v) => (v === 5 ? GOLD_HI : null);
		cuboid(img, ox, oy, 4, 12, 4, { top: () => null, bottom: () => null, front: f, back: () => null, right: () => null, left: () => null });
	}
	pants(0, 32);
	pants(0, 48);
}

// ----------------------------------------------------------------------------------------- the cape
function paintCape() {
	const img = new Img(64, 48);
	// outside on the left half (32 wide), lining on the right
	for (let y = 0; y < 48; y++) {
		for (let x = 0; x < 64; x++) {
			const lining = x >= 32;
			const lx = x % 32;
			const t = y / 47;
			let c = mix(NAVY, BLUE, 0.35 + 0.5 * t);
			// folds: soft vertical bands
			const fold = Math.sin(lx * 0.6) * 0.07 + Math.sin(lx * 0.23 + 1) * 0.05;
			c = shade(c, 1 + fold);
			if (lining) c = shade(mix(c, hex(0xE8E2D2), 0.75), 0.92); // pale lining
			if (y >= 45) c = y === 45 ? GOLD_HI : GOLD; // the gold hem
			else if (!lining && (lx === 0 || lx === 31)) c = GOLD_DK; // gold edges
			else if (!lining && y >= 41 && y <= 42 && lx % 4 < 2) c = GOLD; // a band of gold above the hem
			img.set(x, y, jitter(c, x, y, 0.05, 80));
		}
	}
	return img;
}

// ----------------------------------------------------------------------------------------- Excalibur (32x32, diagonal: tip top-right)
// drawn along the diagonal from the pommel (bottom-left) to the tip (top-right)
function swordPixels(fn) {
	// t: 0 at the pommel, 1 at the tip; s: signed distance across the blade
	for (let y = 0; y < 32; y++) {
		for (let x = 0; x < 32; x++) {
			const px = x + 0.5, py = 31.5 - y; // math coords, origin bottom-left
			const t = (px + py) / 64; // along the diagonal
			const s = (px - py) / Math.SQRT2; // across
			fn(x, y, t, s);
		}
	}
}
function paintExcalibur(air, frame) {
	const img = new Img(32, 32);
	swordPixels((x, y, t, s) => {
		const a = Math.abs(s);
		let c = null;
		if (t < 0.08) { if (a < 1.6) c = t < 0.045 ? GOLD_HI : GOLD; } // pommel
		else if (t < 0.24) { if (a < 0.9) c = ((Math.floor(t * 64)) % 2 === 0) ? BLUE : BLUE_DK; } // grip, wrapped
		else if (t < 0.29) { // the cross-guard
			if (a < 5.2) c = a > 4.4 ? GOLD_DK : (t < 0.265 ? GOLD_HI : GOLD);
			if (a < 1.2 && t >= 0.255 && t < 0.285) c = BLUE_HI; // the gem
		} else if (t < 0.97) { // the blade, narrowing to the tip
			const half = 1.9 * (1 - Math.max(0, (t - 0.82) / 0.15));
			if (a < half) {
				if (air) {
					c = null; // drawn below as wind
				} else if (a < 0.45 && t < 0.8) c = BLUE_HI; // the fuller
				else c = s > 0 ? STEEL_HI : STEEL_LO;
				if (!air && t < 0.36 && a < half && a >= 0.45) c = shade(c, 0.95);
			}
		}
		if (c) img.set(x, y, c);
	});
	if (air) {
		// Invisible Air: the blade's outline drawn only as streaks of moving wind, pale and translucent
		swordPixels((x, y, t, s) => {
			if (t < 0.29 || t >= 0.99) return;
			const half = 2.6 * (1 - Math.max(0, (t - 0.84) / 0.15));
			const a = Math.abs(s);
			if (a > half + 0.6) return;
			const phase = (t * 26 - frame * 0.8 + s * 0.9);
			const streak = Math.sin(phase * Math.PI) * 0.5 + 0.5;
			const swirl = Math.sin((t * 40 + frame * 1.3) - s * 2.2) * 0.5 + 0.5;
			let alpha = (streak * 0.6 + swirl * 0.4);
			const edge = a > half - 0.8 ? 1.0 : 0.45; // the outline brighter than the middle
			alpha = Math.round(255 * Math.min(0.62, alpha * 0.5 * edge + (edge === 1 ? 0.12 : 0)));
			if (alpha < 18) return;
			img.set(x, y, [220, 238, 255, alpha]);
		});
	}
	return img;
}

// ----------------------------------------------------------------------------------------- the block atlas (16x16)
// rows: 0-7 mossy stone (top-left 8x8), 8-15 stone side; x 8-9 blade, 10-11 guard, 12-13 grip, 14-15 pommel/gem
function paintStone() {
	const img = new Img(16, 16);
	const STONE = hex(0x8A8A86), STONE_LO = hex(0x6A6A66), MOSS = hex(0x5E7A34), MOSS_LO = hex(0x45602A);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 8; x++) {
		const n = hash(x, y, 91);
		let c = n > 0.75 ? STONE_LO : STONE;
		if (y < 8 && hash(x, y, 92) > 0.55) c = n > 0.5 ? MOSS : MOSS_LO;
		if (y >= 8 && y <= 9 && hash(x, y, 93) > 0.4) c = MOSS_LO; // moss creeping over the top edge
		img.set(x, y, jitter(c, x, y, 0.12, 94));
	}
	for (let y = 0; y < 16; y++) {
		img.set(8, y, STEEL_HI); img.set(9, y, y % 4 === 0 ? BLUE_HI : STEEL_LO);
		img.set(10, y, y < 8 ? GOLD_HI : GOLD); img.set(11, y, GOLD_DK);
		img.set(12, y, y % 2 ? BLUE : BLUE_DK); img.set(13, y, BLUE_DK);
		img.set(14, y, GOLD); img.set(15, y, y < 8 ? BLUE_HI : GOLD_HI);
	}
	for (let y = 8; y < 16; y++) for (let x = 0; x < 8; x++) if (hash(x, y, 95) > 0.85) img.set(x, y, hex(0x55554F)); // cracks
	return img;
}

// ----------------------------------------------------------------------------------------- slim conversion check + write
function main() {
	const wide = new Img(64, 64); paintBody(wide, false);
	const slim = new Img(64, 64); paintBody(slim, true);
	wide.save(path.join(TEX, 'entity', 'arthur', 'suit.png'));
	slim.save(path.join(TEX, 'entity', 'arthur', 'suit_slim.png'));
	paintCape().save(path.join(TEX, 'entity', 'arthur', 'cape.png'));
	paintExcalibur(false, 0).save(path.join(TEX, 'item', 'excalibur.png'));
	const FR = 8;
	const anim = new Img(32, 32 * FR);
	for (let f = 0; f < FR; f++) {
		const fr = paintExcalibur(true, f);
		for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) anim.set(x, f * 32 + y, fr.get(x, y));
	}
	anim.save(path.join(TEX, 'item', 'excalibur_air.png'));
	fs.writeFileSync(path.join(TEX, 'item', 'excalibur_air.png.mcmeta'), JSON.stringify({ animation: { frametime: 2, interpolate: true } }, null, 2) + '\n');
	paintStone().save(path.join(TEX, 'block', 'sword_in_the_stone.png'));
	// preview: suit + cape + sword, x8
	const S = 8, pw = 64 + 4 + 64 + 4 + 32 + 4 + 32;
	const prev = new Img(pw * S, 64 * S);
	const blit = (src, ox) => { for (let y = 0; y < src.h && y < 64; y++) for (let x = 0; x < src.w; x++) { const c = src.get(x, y); if (c[3] === 0) continue; for (let a = 0; a < S; a++) for (let b = 0; b < S; b++) prev.set((ox + x) * S + b, y * S + a, c); } };
	for (let i = 0; i < prev.w * prev.h; i++) { prev.d[i * 4] = 40; prev.d[i * 4 + 1] = 40; prev.d[i * 4 + 2] = 48; prev.d[i * 4 + 3] = 255; }
	blit(wide, 0); blit(paintCape(), 68); blit(paintExcalibur(false, 0), 136); blit(paintExcalibur(true, 0), 172);
	prev.save(path.join(__dirname, 'preview_x8.png'));
	console.log('wrote suit, suit_slim, cape, excalibur, excalibur_air (' + FR + ' frames), sword_in_the_stone, preview');
}
main();
