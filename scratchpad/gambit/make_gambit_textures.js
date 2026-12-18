// v0.18.2 Gambit: paints every texture by hand-written code (no downloads).
//   textures/entity/gambit/suit_{wide,slim}.png  128x128 costume skin (a 64 skin at twice the detail), drawn by QuirkCostume
//   textures/entity/gambit/coat.png              256x256 (128 units x2): the 3D parts of GambitSuitLayer; BOXES must match its texOffs
//   textures/entity/gambit/cards.png             312x170: 13 ranks x 4 suits of 24x34, then back and blanks
//   textures/entity/gambit/{glow,charge,staff}.png
//   textures/item/gambit_suit_*.png              16x16 icons
const fs = require('fs'), path = require('path');
const PNG = require('../pnglib.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures');
const OUT = path.join(A, 'entity/gambit');
fs.mkdirSync(OUT, { recursive: true });

let seed = 7;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255];
const cl = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const mul = (c, k) => c.map(v => v * k);

class Img {
	constructor(w, h) { this.w = w; this.h = h; this.b = Buffer.alloc(w * h * 4); }
	set(x, y, c, a = 255) {
		x |= 0; y |= 0;
		if (x < 0 || y < 0 || x >= this.w || y >= this.h) return;
		const i = (y * this.w + x) * 4;
		this.b[i] = cl(c[0]); this.b[i + 1] = cl(c[1]); this.b[i + 2] = cl(c[2]); this.b[i + 3] = cl(a);
	}
	rect(x, y, w, h, c, a) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.set(x + i, y + j, c, a); }
	save(f) { PNG.write(f, this.w, this.h, this.b); }
}

// ------------------------------------------------------------------ palette
const COAT = hex(0x7a4a2a), COAT_D = hex(0x4a2a17), COAT_L = hex(0xa06a3e);
const PINK = hex(0xd8267f), PINK_L = hex(0xff5aa8), PINK_D = hex(0x8c1256);
const BLACK = hex(0x1b1a26), BLACK_L = hex(0x34334a), BLACK_D = hex(0x0e0d15);
const SKIN = hex(0xe6b08c), SKIN_D = hex(0xc08562), SKIN_L = hex(0xf4c8a6);
const HAIR = hex(0x5e3418), HAIR_D = hex(0x39200e), HAIR_L = hex(0x8c5528);
const STEEL = hex(0x9aa3b4), STEEL_D = hex(0x555d70), STEEL_L = hex(0xdfe6f0);
const COWL = hex(0x262233), COWL_L = hex(0x453e5c);

// ------------------------------------------------------------------ the skin
const S = 2;
function skin(slim) {
	const im = new Img(64 * S, 64 * S);
	const aw = slim ? 3 : 4;
	const box = (u, v, w, h, d) => ({ top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] });
	const P = {
		head: box(0, 0, 8, 8, 8), hat: box(32, 0, 8, 8, 8), body: box(16, 16, 8, 12, 4), jacket: box(16, 32, 8, 12, 4),
		rarm: box(40, 16, aw, 12, 4), rsleeve: box(40, 32, aw, 12, 4), larm: box(32, 48, aw, 12, 4), lsleeve: box(48, 48, aw, 12, 4),
		rleg: box(0, 16, 4, 12, 4), rpants: box(0, 32, 4, 12, 4), lleg: box(16, 48, 4, 12, 4), lpants: box(0, 48, 4, 12, 4),
	};
	// fn(x, y, w, h, face) -> colour or null, in texels
	const paint = (part, faces, fn) => {
		for (const f of faces) {
			const [u, v, w, h] = P[part][f];
			const W = w * S, H = h * S;
			for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
				const c = fn(x, y, W, H, f);
				if (c) im.set(u * S + x, v * S + y, c);
			}
		}
	};
	const SIDES = ['right', 'front', 'left', 'back'], ALL = [...SIDES, 'top', 'bottom'];
	const grain = (c, n = 0.05) => mul(c, 1 - n + rnd() * n * 2);
	const round = (x, W, k = 0.22) => 1 - k * Math.pow(Math.abs((x + 0.5) / W - 0.5) * 2, 2.2); // darker toward the edges
	const hair = (x, y, dark = 0) => {
		const s = Math.sin(x * 1.9 + Math.sin(y * 0.5) * 1.2) + rnd() * 0.5;
		return mul(s > 0.75 ? HAIR_L : s < -0.45 ? HAIR_D : HAIR, 1 - dark);
	};

	// ---- head: skin, red-on-black eyes, the cowl round the face, hair on top and down the back
	paint('head', ALL, (x, y, W, H, f) => {
		if (f === 'bottom') return grain(SKIN_D, 0.03);
		if (f === 'top') return hair(x, y, 0.05);
		if (f === 'back') return y < 12 ? hair(x, y, y * 0.012) : grain(COWL, 0.1);
		if (f !== 'front') {
			const toFace = f === 'right' ? W - 1 - x : x; // 0 at the face's edge
			return y < 4 ? hair(x, y) : toFace < 11 ? mul(grain(toFace === 10 || y === 4 ? COWL_L : COWL, 0.08), 1 - y * 0.012) : hair(x, y, 0.15);
		}
		// the face
		let c = mix(SKIN, SKIN_D, Math.max(0, Math.abs(x - 7.5) - 4) * 0.16 + (y > 12 ? 0.18 : 0));
		if (y < 3) return hair(x, y);
		if (y === 3 && ((x * 7) % 5 < 3)) return hair(x, y, 0.1);
		if (x < 2 || x > 13) return mul(grain(x === 1 || x === 14 ? COWL_L : COWL, 0.08), 1 - y * 0.012);
		if (y === 15 && (x < 4 || x > 11)) return COWL;
		const brow = y === 6 && ((x >= 3 && x <= 6) || (x >= 9 && x <= 12)), browIn = y === 7 && (x === 6 || x === 9);
		if (brow || browIn) return HAIR_D;
		const eye = (y === 7 || y === 8) && ((x >= 3 && x <= 5) || (x >= 10 && x <= 12)) || y === 8 && (x === 6 || x === 9);
		if (eye) {
			if (x === 5 || x === 10) return y === 8 ? hex(0xff2a2a) : hex(0xd01018);
			return hex(0x08060a);
		}
		if (y === 9 && ((x >= 3 && x <= 6) || (x >= 9 && x <= 12))) return mul(SKIN_D, 0.92);
		if (x === 7 && y >= 8 && y <= 10) return SKIN_L;
		if (x === 8 && y >= 8 && y <= 10) return mul(SKIN_D, 1.03);
		if (y === 11 && (x === 6 || x === 9)) return mul(SKIN_D, 0.85);
		if (y === 12 && x >= 5 && x <= 10) return x === 10 ? mul(SKIN_D, 0.7) : mul(hex(0xa8584a), 0.9); // a half smile
		if (y === 11 && x === 11) return mul(SKIN_D, 0.75);
		if (y === 13 && x >= 6 && x <= 9) return mul(SKIN_D, 0.95);
		if (y >= 11 && (x + y * 3) % 4 === 0) c = mix(c, HAIR_D, 0.2); // stubble
		return grain(c, 0.02);
	});

	// ---- body: pink breastplate over black, its ribbed lines, belt
	paint('body', ALL, (x, y, W, H, f) => {
		if (f === 'top') return grain(BLACK, 0.08);
		if (f === 'bottom') return grain(BLACK_D, 0.08);
		const k = round(x, W);
		if (y >= 20 && y <= 22) { // belt
			if (f === 'front' && x >= 6 && x <= 9) return y === 21 && (x === 7 || x === 8) ? STEEL_D : y === 20 ? STEEL_L : STEEL;
			return mul(grain(y === 20 ? COAT_L : COAT_D, 0.08), k);
		}
		if (f === 'front' || f === 'back') {
			const d = Math.abs(x - 7.5);
			if (y < 1 && d < 3) return mul(BLACK_L, k);
			// the plate tapers to a point at the belt, split down the middle by a black V
			const half = y < 12 ? 6.6 : 6.6 - (y - 12) * 0.62;
			if (d < half) {
				if (f === 'front' && d < 2.2 - y * 0.16 + 0.4 && y < 11) return mul(grain(BLACK, 0.08), k);
				if (d > half - 1.1) return mul(PINK_D, k);
				if (y === 7 || y === 12 || y === 16) return mul(PINK_D, k * 1.05);
				if (y === 8 || y === 13 || y === 17 || y === 1) return mul(PINK_L, k);
				return mul(grain(PINK, 0.05), k * (1.06 - y * 0.012));
			}
		}
		return mul(grain((x + y) % 7 === 0 ? BLACK_L : BLACK, 0.1), k);
	});

	// ---- arms: black sleeves under the coat, fingerless pink-cuffed gloves (bare fingertips on the card hand, two fingers on the left)
	for (const arm of ['rarm', 'larm']) {
		paint(arm, ALL, (x, y, W, H, f) => {
			if (f === 'top') return grain(BLACK, 0.08);
			if (f === 'bottom') return grain(arm === 'rarm' ? SKIN_D : x < W / 2 ? SKIN_D : BLACK, 0.04);
			const k = round(x, W, 0.18);
			if (y >= 22) return (arm === 'rarm' || x < W / 2) ? mul(grain(SKIN, 0.04), k * (x % 2 ? 0.86 : 1)) : mul(grain(BLACK, 0.08), k * (x % 2 ? 0.8 : 1));
			if (y === 15 || y === 16) return mul(y === 15 ? PINK_L : PINK, k);
			if (y > 16) return mul(grain(y === 19 ? BLACK_L : BLACK, 0.08), k);
			return mul(grain((y % 6 === 5) ? BLACK_D : BLACK, 0.1), k);
		});
	}

	// ---- legs: black trousers with a pink outer stripe, steel-plated boots from the knee down
	for (const leg of ['rleg', 'lleg']) {
		const outer = leg === 'rleg' ? 'right' : 'left';
		paint(leg, ALL, (x, y, W, H, f) => {
			if (f === 'top') return grain(BLACK, 0.08);
			if (f === 'bottom') return grain(hex(0x2b2422), 0.1);
			const k = round(x, W, 0.2);
			if (y >= 14) {
				if (y === 14) return mul(STEEL_L, k);
				if (y === 15 || y === 19) return mul(STEEL_D, k);
				if (y >= 22) return mul(grain(BLACK_L, 0.1), k);
				return mul(grain(x === 2 ? STEEL_L : STEEL, 0.06), k * (f === 'back' ? 0.7 : 0.95));
			}
			if (f === outer && x >= 3 && x <= 4) return mul(x === 3 ? PINK_L : PINK, k);
			if (leg === 'rleg' && (y === 6 || y === 7)) return mul(y === 6 ? COAT_L : COAT_D, k); // thigh strap
			const fold = (x * 3 + y * 2) % 11 === 0 ? 0.82 : 1;
			return mul(grain(BLACK, 0.12), k * fold * 1.1);
		});
	}
	// v0.18.7: the suit comes from make_gambit_suit_v2.js now (the PlanetMinecraft skin); not overwritten here
}
skin(false);
skin(true);

// ------------------------------------------------------------------ the 3D parts (units on a 128 sheet; must match GambitSuitLayer)
const BOXES = {
	back: [0, 0, 10, 12, 1, 'leather'], frontR: [24, 0, 2, 12, 1, 'front'], frontL: [34, 0, 2, 12, 1, 'front'], sideR: [44, 0, 1, 12, 5, 'leather'], sideL: [58, 0, 1, 12, 5, 'leather'],
	collarB: [0, 16, 10, 5, 1, 'collar'], collarR: [24, 18, 1, 5, 5, 'collar'], collarL: [38, 18, 1, 5, 5, 'collar'], lapelR: [52, 18, 2, 7, 1, 'collar'], lapelL: [62, 18, 2, 7, 1, 'collar'],
	tailUR: [72, 0, 5, 6, 1, 'tail'], tailUL: [86, 0, 5, 6, 1, 'tail'], tailLR: [72, 8, 5, 6, 1, 'hem'], tailLL: [86, 8, 5, 6, 1, 'hem'],
	skirtFR: [100, 0, 3, 11, 1, 'hem'], skirtFL: [110, 0, 3, 11, 1, 'hem'], skirtSR: [0, 30, 1, 11, 5, 'hem'], skirtSL: [14, 30, 1, 11, 5, 'hem'],
	sleeveR: [30, 30, 4, 9, 4, 'sleeve'], sleeveL: [48, 30, 4, 9, 4, 'sleeve'], cuffR: [66, 30, 4, 2, 4, 'cuff'], cuffL: [84, 30, 4, 2, 4, 'cuff'],
	padR: [66, 38, 5, 2, 5, 'cuff'], padL: [88, 38, 5, 2, 5, 'cuff'],
	kneeR: [0, 48, 4, 4, 1, 'steel'], kneeL: [12, 48, 4, 4, 1, 'steel'], shinR: [24, 48, 3, 5, 1, 'steel'], shinL: [34, 48, 3, 5, 1, 'steel'],
	cowlR: [44, 48, 1, 7, 6, 'cowl'], cowlL: [60, 48, 1, 7, 6, 'cowl'], cowlB: [76, 48, 8, 3, 1, 'cowl'], jaw: [96, 48, 8, 1, 1, 'cowl'],
	hairTop: [0, 62, 8, 2, 8, 'hair'], hairBack: [34, 62, 7, 7, 2, 'hair'], fringe1: [54, 62, 3, 3, 1, 'hair'], fringe2: [64, 62, 2, 3, 1, 'hair'], fringe3: [72, 62, 3, 2, 1, 'hair'], tuft: [82, 62, 4, 2, 4, 'hair'],
};
{
	const im = new Img(256, 256);
	const leather = (x, y, W, H) => {
		const wear = Math.sin(x * 0.7 + y * 0.31) + Math.sin(y * 0.53 - x * 0.2) * 0.7 + rnd() * 0.5;
		return mul(wear > 1.15 ? mix(COAT, COAT_L, 0.55) : wear < -0.9 ? mix(COAT, COAT_D, 0.45) : COAT, 0.95 + rnd() * 0.1);
	};
	const mats = {
		leather: (x, y, W, H) => Math.abs(x - W / 2 + 0.5) < 1 && W > 12 ? mul(COAT_D, x < W / 2 ? 1 : 1.25) : leather(x, y, W, H),
		front: (x, y, W, H) => (x === 0 || x === W - 1) ? mul(COAT_L, 0.95) : (y === 15 || y === 16) && W > 4 ? mul(COAT_D, y === 15 ? 0.9 : 1.2) : y % 8 === 5 && x === 2 ? STEEL_L : leather(x, y, W, H),
		collar: (x, y, W, H) => (y === 0 || x === 0 || x === W - 1) ? COAT_L : y === 1 ? mul(COAT, 1.08) : mul(leather(x, y, W, H), 0.9),
		tail: (x, y, W, H) => mul(leather(x, y, W, H), x === 0 || x === W - 1 ? 0.75 : 1),
		hem: (x, y, W, H) => y === H - 1 ? COAT_D : y === H - 3 ? mul(COAT_L, 0.9) : mul(leather(x, y, W, H), (x === 0 || x === W - 1 ? 0.75 : 1) * (1 - y / H * 0.12)),
		sleeve: (x, y, W, H) => mul(y % 6 === 4 ? mix(COAT, COAT_D, 0.5) : leather(x, y, W, H), 1 - 0.2 * Math.pow(Math.abs((x + 0.5) / W - 0.5) * 2, 2)),
		cuff: (x, y, W, H) => y === 0 ? COAT_L : y === H - 1 ? COAT_D : mul(leather(x, y, W, H), 1.08),
		steel: (x, y, W, H) => y === 0 || x === 0 ? STEEL_L : y === H - 1 || x === W - 1 ? STEEL_D : mul(STEEL, 0.94 + rnd() * 0.1 + (x === 2 ? 0.2 : 0)),
		cowl: (x, y, W, H) => x === 0 || x === W - 1 || y === 0 ? COWL_L : mul(COWL, 0.92 + rnd() * 0.16),
		hair: (x, y, W, H) => { const s = Math.sin(x * 1.7 + Math.sin(y * 0.4)) + rnd() * 0.5; return mul(s > 0.75 ? HAIR_L : s < -0.45 ? HAIR_D : HAIR, 1 - 0.15 * y / H); },
	};
	for (const [u, v, w, h, d, m] of Object.values(BOXES)) {
		for (const [fx, fy, fw, fh, k] of [[u + d, v, w, d, 1.08], [u + d + w, v, w, d, 0.7], [u, v + d, d, h, 0.9], [u + d, v + d, w, h, 1], [u + d + w, v + d, d, h, 0.9], [u + 2 * d + w, v + d, w, h, 1]]) {
			for (let y = 0; y < fh * 2; y++) for (let x = 0; x < fw * 2; x++) im.set(fx * 2 + x, fy * 2 + y, mul(mats[m](x, y, fw * 2, fh * 2), k));
		}
	}
	// v0.18.7: coat.png comes from make_gambit_suit_v2.js now (the new flowing coat); not overwritten here
}

// ------------------------------------------------------------------ cards
const CW = 24, CH = 34;
{
	const im = new Img(13 * CW, 5 * CH);
	const G = { // 5x7 ranks
		A: ['01110', '10001', '10001', '11111', '10001', '10001', '10001'], 2: ['01110', '10001', '00001', '00110', '01000', '10000', '11111'],
		3: ['11110', '00001', '00001', '01110', '00001', '00001', '11110'], 4: ['00010', '00110', '01010', '10010', '11111', '00010', '00010'],
		5: ['11111', '10000', '11110', '00001', '00001', '10001', '01110'], 6: ['01110', '10000', '11110', '10001', '10001', '10001', '01110'],
		7: ['11111', '00001', '00010', '00100', '00100', '01000', '01000'], 8: ['01110', '10001', '10001', '01110', '10001', '10001', '01110'],
		9: ['01110', '10001', '10001', '01111', '00001', '00001', '01110'], 10: ['10010', '10101', '10101', '10101', '10101', '10101', '10010'],
		J: ['00111', '00010', '00010', '00010', '00010', '10010', '01100'], Q: ['01110', '10001', '10001', '10001', '10101', '10010', '01101'],
		K: ['10001', '10010', '10100', '11000', '10100', '10010', '10001'],
	};
	const SMALL = [['01010', '11111', '11111', '01110', '00100'], ['00100', '01110', '11111', '01110', '00100'], ['01110', '01110', '11111', '11111', '00100'], ['00100', '01110', '11111', '11011', '00100']];
	const BIG = [
		['001101100', '011111110', '111111111', '111111111', '111111111', '011111110', '001111100', '000111000', '000010000'],
		['000010000', '000111000', '001111100', '011111110', '111111111', '011111110', '001111100', '000111000', '000010000'],
		['000111000', '001111100', '001111100', '011111110', '111111111', '111111111', '011010110', '000010000', '000111000'],
		['000010000', '000111000', '001111100', '011111110', '111111111', '111111111', '011010110', '000010000', '000111000']];
	const RED = hex(0xd2142c), INK = hex(0x17151f), PAPER = hex(0xfbf7ee), GOLD = hex(0xe0a92c), BLUE = hex(0x2d4fb0);
	const stamp = (g, x, y, c, flip) => g.forEach((r, j) => [...r].forEach((b, i) => { if (b === '1') im.set(x + i, flip ? y + g.length - 1 - j : y + j, c); }));
	const blank = (ox, oy) => {
		for (let y = 0; y < CH; y++) for (let x = 0; x < CW; x++) {
			const corner = (x < 1 || x > CW - 2) && (y < 1 || y > CH - 2);
			const edge = x === 0 || y === 0 || x === CW - 1 || y === CH - 1;
			if (!corner) im.set(ox + x, oy + y, edge ? hex(0xc9bfae) : PAPER);
		}
	};
	const ranks = ['A', 2, 3, 4, 5, 6, 7, 8, 9, 10, 'J', 'Q', 'K'];
	const pips = { // x (0..2), y (0..6) on a 3x7 grid
		2: [[1, 0], [1, 6]], 3: [[1, 0], [1, 3], [1, 6]], 4: [[0, 0], [2, 0], [0, 6], [2, 6]], 5: [[0, 0], [2, 0], [1, 3], [0, 6], [2, 6]],
		6: [[0, 0], [2, 0], [0, 3], [2, 3], [0, 6], [2, 6]], 7: [[0, 0], [2, 0], [1, 1.5], [0, 3], [2, 3], [0, 6], [2, 6]],
		8: [[0, 0], [2, 0], [1, 1.5], [0, 3], [2, 3], [1, 4.5], [0, 6], [2, 6]], 9: [[0, 0], [2, 0], [0, 2], [2, 2], [1, 3], [0, 4], [2, 4], [0, 6], [2, 6]],
		10: [[0, 0], [2, 0], [1, 1], [0, 2], [2, 2], [0, 4], [2, 4], [1, 5], [0, 6], [2, 6]],
	};
	const TINY = [['101', '111', '010'], ['010', '111', '010'], ['010', '111', '010'], ['010', '111', '101']];
	for (let s = 0; s < 4; s++) for (let r = 0; r < 13; r++) {
		const ox = r * CW, oy = s * CH, c = s < 2 ? RED : INK;
		blank(ox, oy);
		stamp(G[ranks[r]], ox + 2, oy + 2, c);
		stamp(G[ranks[r]].map(l => [...l].reverse().join('')), ox + CW - 7, oy + CH - 9, c, true);
		if (r === 0) {
			stamp(BIG[s], ox + 8, oy + 12, c);
			stamp(TINY[s], ox + 3, oy + 10, c);
			stamp(TINY[s], ox + CW - 6, oy + CH - 13, c, true);
		} else if (r < 10) {
			for (const [px, py] of pips[ranks[r]]) stamp(py > 3 && r > 2 ? TINY[s] : SMALL[s].length && r < 3 ? SMALL[s] : TINY[s], ox + 8 + Math.round(px * 3.6) + (r < 3 ? -1 : 0), oy + 8 + Math.round(py * 2.7), c, py > 3);
		} else {
			// a court: a framed two-headed figure
			const X = ox + 8, Y = oy + 5, W = 10, H = 24;
			for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
				const top = y < H / 2, yy = top ? y : H - 1 - y, xx = top ? x : W - 1 - x;
				const d = Math.abs(xx - 4.5);
				let k = mix(PAPER, GOLD, 0.15);
				if (x === 0 || x === W - 1 || y === 0 || y === H - 1) k = c;
				else if (yy === 1 && (r === 12 ? xx % 2 === 1 : r === 11 ? d < 3 && xx % 2 === 0 : xx > 4)) k = GOLD;
				else if (yy === 2 && d < 3.5) k = r === 10 ? RED : GOLD;
				else if (yy >= 3 && yy <= 6 && d < 2) k = yy === 4 && d > 0.9 ? INK : yy === 6 && r === 12 ? hex(0x8a5a2a) : hex(0xf2c8a0);
				else if (yy >= 3 && yy <= 7 && d < 3 && r !== 10) k = r === 11 ? hex(0xb8742a) : hex(0x8a5a2a);
				else if (yy >= 7) k = (xx + yy) % 4 === 0 ? GOLD : d < 1 ? PAPER : (xx < 5) === (s < 2) ? RED : r === 11 ? BLUE : s < 2 ? BLUE : INK;
				im.set(X + x - 1, Y + y, k);
			}
			stamp(TINY[s], ox + 3, oy + 10, c);
			stamp(TINY[s], ox + CW - 6, oy + CH - 13, c, true);
		}
	}
	// row 5: the back (pink diamonds), then a plain white cell for trails
	blank(0, 4 * CH);
	for (let y = 2; y < CH - 2; y++) for (let x = 2; x < CW - 2; x++) {
		const a = (x + y) % 6, b = (x - y + 60) % 6;
		im.set(x, 4 * CH + y, x === 2 || y === 2 || x === CW - 3 || y === CH - 3 ? PINK_D : a === 0 || b === 0 ? PINK_L : (a === 3 && b === 3) ? PAPER : mul(PINK_D, 0.8));
	}
	im.rect(CW, 4 * CH, CW, CH, [255, 255, 255]);
	im.save(path.join(OUT, 'cards.png'));
}

// ------------------------------------------------------------------ glow, charge crackle, staff
{
	const n = 32, g = new Img(n, n);
	for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
		const d = Math.hypot(x - 15.5, y - 15.5) / 15.5;
		g.set(x, y, [255, 255, 255], 255 * Math.pow(Math.max(0, 1 - d), 1.8));
	}
	g.save(path.join(OUT, 'glow.png'));
	const c = new Img(32, 32);
	const pts = Array.from({ length: 11 }, () => [rnd() * 32, rnd() * 32]);
	for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
		const ds = pts.map(([a, b]) => Math.hypot(Math.min(Math.abs(a - x), 32 - Math.abs(a - x)), Math.min(Math.abs(b - y), 32 - Math.abs(b - y)))).sort((a, b) => a - b);
		const e = ds[1] - ds[0];
		const border = x < 2 || y < 2 || x > 29 || y > 29;
		c.set(x, y, e < 1.2 || border ? [255, 235, 252] : [255, 120, 225], e < 1.2 || border ? 235 : e < 3 ? 120 : 50);
	}
	c.save(path.join(OUT, 'charge.png'));
	const s = new Img(16, 64); // 4 sides of 4, along the staff
	for (let y = 0; y < 64; y++) for (let x = 0; x < 16; x++) {
		const band = y % 16 < 2 || y < 5 || y > 58;
		s.set(x, y, mul(band ? STEEL_L : y > 24 && y < 40 ? mul(BLACK_L, (y + x) % 3 ? 1.1 : 0.7) : STEEL, (x % 4 === 0 ? 1.15 : x % 4 === 3 ? 0.65 : 0.92) * (0.95 + rnd() * 0.1)));
	}
	s.save(path.join(OUT, 'staff.png'));
}

// ------------------------------------------------------------------ item icons
function icon(name, rows, pal) {
	const im = new Img(16, 16);
	rows.forEach((r, y) => [...r].forEach((ch, x) => { if (pal[ch]) im.set(x, y, pal[ch]); }));
	im.save(path.join(A, 'item', name + '.png'));
}
const pal = { b: COAT, d: COAT_D, l: COAT_L, p: PINK, P: PINK_L, q: PINK_D, k: BLACK, K: BLACK_L, s: STEEL, S: STEEL_L, D: STEEL_D, h: HAIR, H: HAIR_L, i: HAIR_D, c: COWL, C: COWL_L, f: SKIN, F: SKIN_D, r: hex(0xff2a2a), o: hex(0x08060a) };
icon('gambit_suit_helmet', ['................', '................', '.....iHhHi......', '...iHhHhhHhi....', '..ihHhHhHhhHi...', '..hHhhHhhHhhh...', '..CchhfhhfhcC...', '..CcfffffffcC...', '..CcoroforocC...', '..CcfffffffcC...', '..CccfFFFfccC...', '..cccfffffccc...', '...CccccccC.....', '....cc..cc......', '................', '................'], pal);
icon('gambit_suit_chestplate', ['...ll......ll...', '..lbbl....lbbl..', '.lbbdblkklbdbbl.', 'lbbbdblPPlbdbbbl', 'lbbbdbkpPkbdbbbl', 'lbb.dbPpppbd.bbl', 'dbd.dbqqqqbd.dbd', 'lll.dbPpppbd.lll', '....dbqpqqbd....', '....dbkpPkbd....', '....dbkqqkbd....', '....lbdSSdbl....', '....bbdkkdbb....', '...lbbd..dbbl...', '...bbbd..dbbb...', '...ddd....ddd...'], pal);
icon('gambit_suit_leggings', ['................', '...ldddSSdddl...', '...kkkkkkkkkk...', '...PkkkkkkkkP...', '...pkkKkkKkkp...', '...pkkk..kkkp...', '...lddk..kkkp...', '...pkkk..kkkp...', '...pkKk..kKkp...', '...pkkk..kkkp...', '...pkkk..kkkp...', '...pkKk..kKkp...', '...pkkk..kkkp...', '...kkkk..kkkk...', '................', '................'], pal);
icon('gambit_suit_boots', ['................', '................', '................', '...SSSS..SSSS...', '...SssD..SssD...', '...DDDD..DDDD...', '...SssD..SssD...', '...SssD..SssD...', '...SssD..SssD...', '..DDDDD..DDDDD..', '..SsssD..SsssD..', '..KKKKK..KKKKK..', '..kkkkk..kkkkk..', '................', '................', '................'], pal);

// previews for checking (scratch only)
if (process.argv[2]) {
	const { read, write } = PNG;
	for (const f of ['suit_wide', 'coat', 'cards']) {
		const i = read(path.join(OUT, f + '.png')), k = 4, b = Buffer.alloc(i.W * k * i.H * k * 4);
		for (let y = 0; y < i.H * k; y++) for (let x = 0; x < i.W * k; x++) i.px.copy(b, (y * i.W * k + x) * 4, ((y / k | 0) * i.W + (x / k | 0)) * 4, ((y / k | 0) * i.W + (x / k | 0)) * 4 + 4);
		write(path.join(process.argv[2], f + '_x4.png'), i.W * k, i.H * k, b);
	}
}
