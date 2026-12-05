// SUPERSEDED for suit*.png, suit_glow*.png and cape.png by make_adam_warlock_pmc.js (the user's PlanetMinecraft skin): run this one
// only for cocoon.png and the pod icon, then re-run make_adam_warlock_pmc.js.
// v0.18.2 Adam Warlock: paints every texture of the power procedurally (no borrowed skin). Run from the repo root:
//   node scratchpad/adam_warlock/make_adam_warlock_textures.js
// Writes into src/main/resources/assets/projecthero/textures/:
//   entity/adam_warlock/suit.png, suit_slim.png        the suit (64x64 skin layout, base layer only; wide / slim arms)
//   entity/adam_warlock/suit_glow.png, suit_glow_slim.png   the Soul Gem and the eyes, drawn full bright
//   entity/adam_warlock/cape.png                     64x48 FlowingCapeLayer cloth: crimson outside (left half), gold lining (right)
//   entity/adam_warlock/cocoon.png                   128x128 golden cocoon skin (AdamWarlockCocoonLayer)
//   item/sovereign_birthing_pod.png                  16x16 item icon
// and an x8 preview into scratchpad/adam_warlock/preview_x8.png.
//
// The look (MCU Vol. 3 meets the comics): gold skin and slicked gold hair, the green Soul Gem on the brow, a crimson suit with gold
// piping, a gold starburst on the chest, a gold belt, gold gauntlets and boots.
'use strict';
const path = require('path');
const PNG = require('../pnglib.js');

const ROOT = path.join(__dirname, '..', '..');
const TEX = path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projecthero', 'textures');
const ENT = path.join(TEX, 'entity', 'adam_warlock');
require('fs').mkdirSync(ENT, { recursive: true });

class Img {
	constructor(w, h) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	save(file) { PNG.write(file, this.w, this.h, this.d); }
}

function hash(x, y, s = 0) { let h = (x * 374761393 + y * 668265263 + s * 2246822519) >>> 0; h = ((h ^ (h >>> 13)) * 1274126177) >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
const hex = (s) => [parseInt(s.slice(0, 2), 16), parseInt(s.slice(2, 4), 16), parseInt(s.slice(4, 6), 16)];
function shade(c, k) { return c.slice(0, 3).map((v) => Math.max(0, Math.min(255, Math.round(v * k)))); }
function mix(a, b, t) { return a.map((v, i) => Math.round(v + (b[i] - v) * t)); }

const SKIN = hex('d9a23a'), SKIN_HI = hex('f0c15a'), SKIN_LO = hex('a8761f');
const HAIR = hex('f2cf63'), HAIR_LO = hex('c99a2e');
const CRIMSON = hex('a3162a'), CRIMSON_LO = hex('6e0d1b'), CRIMSON_HI = hex('c8283c');
const GOLD = hex('e8b23a'), GOLD_HI = hex('ffe08a'), GOLD_LO = hex('9c6d16');
const GEM = hex('2fe06a'), GEM_HI = hex('b8ffcc'), GEM_LO = hex('138a3a');
const EYE = hex('fff2c8'), PUPIL = hex('5a3a08'), BROW = hex('9c6d16'), MOUTH = hex('8a4a20');

/** Fabric: a little noise and darker toward a face's side edges. */
function cloth(c, x, y, fw, s) {
	const n = 0.94 + hash(x, y, s) * 0.12;
	const edge = fw > 2 && (x === 0 || x === fw - 1) ? 0.86 : 1;
	return shade(c, n * edge);
}

/** Paints one box (Minecraft's cuboid UV layout) at (u, v), w x h x d, with paint(face, fx, fy, fw, fh). */
function box(img, u, v, w, h, d, paint) {
	const faces = {
		top: [u + d, v, w, d], bottom: [u + d + w, v, w, d],
		right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h],
	};
	for (const [face, [x0, y0, fw, fh]] of Object.entries(faces)) {
		for (let fy = 0; fy < fh; fy++) for (let fx = 0; fx < fw; fx++) {
			const c = paint(face, fx, fy, fw, fh);
			if (c) img.set(x0 + fx, y0 + fy, c);
		}
	}
}

// ------------------------------------------------------------------ the head (gold skin, hair, Soul Gem)
function head(face, x, y, fw, fh) {
	const s = 1;
	if (face === 'top') return cloth(mix(HAIR, HAIR_LO, (y / fh) * 0.4), x, y, 99, s);
	if (face === 'bottom') return shade(SKIN_LO, 0.9);
	if (face === 'back') {
		if (y < 6) return cloth(mix(HAIR, HAIR_LO, y / 7), x, y, 99, s);
		return cloth(SKIN_LO, x, y, fw, s);
	}
	if (face === 'right' || face === 'left') {
		// hair over the top and swept back; an ear
		const back = face === 'right' ? x < 4 : x >= 4;
		if (y < 2 || (back && y < 6)) return cloth(mix(HAIR, HAIR_LO, y / 7), x, y, 99, s);
		if (y === 4 && ((face === 'right' && x === 4) || (face === 'left' && x === 3))) return SKIN_LO;
		return cloth(SKIN, x, y, 99, s);
	}
	// front: hairline, brows, eyes, nose, mouth; the Soul Gem on the brow
	if (y === 0) return cloth(HAIR, x, y, 99, s);
	if (y === 1 && (x < 2 || x > 5)) return cloth(HAIR_LO, x, y, 99, s);
	if ((y === 1 || y === 2) && (x === 3 || x === 4)) return y === 1 ? (x === 3 ? GEM_HI : GEM) : (x === 3 ? GEM : GEM_LO);
	if (y === 2 && (x === 1 || x === 2 || x === 5 || x === 6)) return BROW;
	if (y === 3) {
		if (x === 1 || x === 6) return EYE;
		if (x === 2 || x === 5) return PUPIL;
	}
	if (y === 4 && (x === 3 || x === 4)) return SKIN_LO;
	if (y === 6 && x >= 2 && x <= 5) return x === 2 || x === 5 ? shade(MOUTH, 1.15) : MOUTH;
	const c = mix(SKIN, SKIN_HI, x >= 2 && x <= 5 && y >= 2 && y <= 5 ? 0.35 : 0);
	return cloth(c, x, y, fw, s);
}

function headGlow(face, x, y) {
	if (face !== 'front') return null;
	if ((y === 1 || y === 2) && (x === 3 || x === 4)) return [...(y === 1 && x === 3 ? GEM_HI : GEM), 255];
	if (y === 3 && (x === 1 || x === 6)) return [...EYE, 120];
	return null;
}

// ------------------------------------------------------------------ the body (crimson, gold piping, starburst, belt)
function body(face, x, y, fw, fh) {
	const s = 2;
	if (face === 'top') return cloth(GOLD, x, y, 99, s); // gold shoulder yoke
	if (face === 'bottom') return CRIMSON_LO;
	if (y >= 9 && y <= 10) { // the belt
		if (face === 'front' && (x === 3 || x === 4)) return y === 9 ? GOLD_HI : GOLD;
		return cloth(y === 9 ? GOLD : GOLD_LO, x, y, 99, s);
	}
	if (face === 'front') {
		// collar: a gold V
		if (y === 0 && (x <= 1 || x >= 6)) return GOLD;
		if (y === 0 && x >= 2 && x <= 5) return SKIN_LO;
		if (y === 1 && (x === 2 || x === 5)) return GOLD;
		if (y === 1 && (x === 3 || x === 4)) return SKIN;
		if (y === 2 && (x === 3 || x === 4)) return GOLD_LO;
		// the starburst
		const cx = 3.5, cy = 5;
		const dx = x - cx, dy = y - cy;
		const r = Math.hypot(dx, dy);
		if (r < 0.8) return GOLD_HI;
		if (r < 1.7) return GOLD;
		if (r < 2.7 && (Math.abs(dx) < 0.6 || Math.abs(dy) < 0.6)) return GOLD_LO;
		// piping down the sides
		if (x === 0 || x === 7) return cloth(GOLD_LO, x, y, 99, s);
		return cloth(mix(CRIMSON, CRIMSON_HI, y < 5 ? 0.25 : 0), x, y, fw, s);
	}
	if (face === 'back') {
		if (y === 0) return GOLD;
		if (x === 3 || x === 4) return cloth(CRIMSON_LO, x, y, 99, s); // spine seam
		return cloth(CRIMSON, x, y, fw, s);
	}
	// sides: crimson with a gold stripe
	if (x === 1 || x === 2) return y === 0 ? GOLD : cloth(mix(CRIMSON, CRIMSON_LO, 0.3), x, y, 99, s);
	return cloth(CRIMSON, x, y, fw, s);
}

// ------------------------------------------------------------------ arms (crimson sleeves, gold pauldron trim, gold gauntlets)
function arm(face, x, y, fw, fh) {
	const s = 3;
	if (face === 'top') return cloth(GOLD, x, y, 99, s);
	if (face === 'bottom') return SKIN;
	if (y === 0) return GOLD_HI;
	if (y === 1) return cloth(GOLD_LO, x, y, 99, s);
	if (y >= 7) { // the gauntlet
		if (y === 7) return GOLD_HI;
		if (y === 11) return shade(SKIN, 0.95); // the hand peeks out
		return cloth(y === 8 ? GOLD : mix(GOLD, GOLD_LO, (y - 8) / 4), x, y, fw, s);
	}
	return cloth(face === 'front' || face === 'right' || face === 'left' ? CRIMSON : CRIMSON_LO, x, y, fw, s);
}

// ------------------------------------------------------------------ legs (crimson, gold knee band, gold boots)
function leg(face, x, y, fw, fh) {
	const s = 4;
	if (face === 'top') return CRIMSON_LO;
	if (face === 'bottom') return GOLD_LO;
	if (y >= 8) { // the boot
		if (y === 8) return GOLD_HI;
		return cloth(mix(GOLD, GOLD_LO, (y - 9) / 3), x, y, fw, s);
	}
	if (face === 'front' && y === 5) return cloth(GOLD_LO, x, y, 99, s);
	return cloth(face === 'front' ? CRIMSON : mix(CRIMSON, CRIMSON_LO, 0.35), x, y, fw, s);
}

function suit(slim) {
	const img = new Img(64, 64);
	const aw = slim ? 3 : 4;
	box(img, 0, 0, 8, 8, 8, head);
	// a little hair volume on the hat layer: the swept-back top
	box(img, 32, 0, 8, 8, 8, (f, x, y) => (f === 'top' && y >= 2) || (f === 'back' && y < 3) ? cloth(mix(HAIR, HAIR_LO, 0.3), x, y, 99, 9) : null);
	box(img, 16, 16, 8, 12, 4, body);
	box(img, 40, 16, aw, 12, 4, arm);
	box(img, 32, 48, aw, 12, 4, arm);
	box(img, 0, 16, 4, 12, 4, leg);
	box(img, 16, 48, 4, 12, 4, leg);
	return img;
}

function glow(slim) {
	const img = new Img(64, 64);
	box(img, 0, 0, 8, 8, 8, headGlow);
	return img;
}

// ------------------------------------------------------------------ the cape (64x48: outside left, lining right)
function cape() {
	const img = new Img(64, 48);
	for (let y = 0; y < 48; y++) for (let x = 0; x < 64; x++) {
		const outside = x < 32;
		const lx = outside ? x : x - 32;
		let c;
		if (outside) {
			c = mix(CRIMSON_LO, CRIMSON, Math.min(1, y / 20));
			if (lx === 0 || lx === 31 || y >= 45) c = GOLD; // gold edge and hem
			else if (y >= 43) c = GOLD_LO;
			else if (lx === 15 || lx === 16) c = shade(c, 0.85); // the middle fold
		} else {
			c = mix(GOLD_LO, GOLD, Math.min(1, y / 30));
			if (lx === 0 || lx === 31) c = GOLD_HI;
		}
		img.set(x, y, [...shade(c, 0.95 + hash(x, y, 7) * 0.1), 255]);
	}
	return img;
}

// ------------------------------------------------------------------ the cocoon (organic gold, darker veins, bright motes)
function cocoon() {
	const img = new Img(128, 128);
	for (let y = 0; y < 128; y++) for (let x = 0; x < 128; x++) {
		const vein = Math.abs(Math.sin(x * 0.55 + Math.sin(y * 0.21) * 2.2)) < 0.12 || Math.abs(Math.sin(y * 0.47 + x * 0.13)) < 0.07;
		let c = mix(GOLD_LO, GOLD, 0.5 + 0.5 * Math.sin((x + y) * 0.3) * 0.5 + hash(x, y, 11) * 0.3);
		if (vein) c = shade(GOLD_LO, 0.8);
		if (hash(x, y, 12) > 0.97) c = GOLD_HI;
		img.set(x, y, [...c, 255]);
	}
	return img;
}

// ------------------------------------------------------------------ the pod icon (a golden egg, green gem, a gold glint)
function pod() {
	const img = new Img(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const dx = (x - 7.5) / 5.6, dy = (y - 8.3) / 7.2;
		const r = dx * dx + dy * dy * (y < 8 ? 1.15 : 0.95);
		if (r > 1) continue;
		let c = mix(GOLD_HI, GOLD_LO, Math.min(1, (x + y) / 22 + r * 0.3));
		if (r > 0.82) c = shade(GOLD_LO, 0.75);
		if (Math.abs(Math.sin(x * 0.9 + y * 0.35)) < 0.1 && r < 0.8) c = shade(c, 0.85);
		img.set(x, y, [...c, 255]);
	}
	// the Soul Gem set in the pod
	[[7, 7, GEM_HI], [8, 7, GEM], [7, 8, GEM], [8, 8, GEM_LO], [6, 8, GOLD_LO], [9, 8, GOLD_LO], [7, 9, GOLD_LO], [8, 9, GOLD_LO], [7, 6, GOLD_LO], [8, 6, GOLD_LO]]
		.forEach(([x, y, c]) => img.set(x, y, [...c, 255]));
	img.set(5, 4, [255, 250, 220, 255]);
	img.set(5, 5, [255, 240, 190, 255]);
	return img;
}

const wide = suit(false), slim = suit(true);
wide.save(path.join(ENT, 'suit.png'));
slim.save(path.join(ENT, 'suit_slim.png'));
glow(false).save(path.join(ENT, 'suit_glow.png'));
glow(true).save(path.join(ENT, 'suit_glow_slim.png'));
cape().save(path.join(ENT, 'cape.png'));
cocoon().save(path.join(ENT, 'cocoon.png'));
pod().save(path.join(TEX, 'item', 'sovereign_birthing_pod.png'));

// preview: the wide suit, the cape and the icon at x8
const P = 8;
const prev = new Img(64 * P + 64 * P + 16 * P + 40, 64 * P);
for (let y = 0; y < prev.h; y++) for (let x = 0; x < prev.w; x++) prev.set(x, y, [40, 40, 48, 255]);
function blit(src, ox) { for (let y = 0; y < src.h; y++) for (let x = 0; x < src.w; x++) { const c = src.get(x, y); if (!c[3]) continue; for (let j = 0; j < P; j++) for (let i = 0; i < P; i++) prev.set(ox + x * P + i, y * P + j, c); } }
blit(wide, 0);
blit(cape(), 64 * P + 20);
blit(pod(), 128 * P + 40);
prev.save(path.join(__dirname, 'preview_x8.png'));
console.log('textures written');
