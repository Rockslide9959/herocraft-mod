// v0.18.7 Ghost Galleon Wreck assets: the Ghost Pirate (2 looks) and Captain Vane PLAYER SKINS (64x64, opaque base layer, outer
// layers only fully opaque or fully clear -- no translucency) plus their full-bright glow layers (eyes, the captain's trim), the block
// textures (Rotted Deck, False Hull, Barnacled Portcullis, Captain's Lock fronts 0-3) and the item icons (log page, Cursed Doubloon).
//
// Usage (repo root): node scratchpad/gen_ghost_galleon_assets_v0187.js <vanilla-textures-dir>
//   <vanilla-textures-dir> = an extracted assets/minecraft/textures folder from the 1.21.1 client jar (block/dark_oak_planks.png,
//   block/iron_bars.png ... are read from it; the generated textures are our own edits of them).
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng, decodePng } = require('./lib_png.js');

const VAN = process.argv[2];
if (!VAN) {
	console.error('usage: node gen_ghost_galleon_assets_v0187.js <vanilla textures dir>');
	process.exit(1);
}
const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'textures');
const ENT = path.join(ROOT, 'entity', 'ghost_galleon');
fs.mkdirSync(ENT, { recursive: true });

// ---------------------------------------------------------------- helpers
const hash = (a, b, c) => { let h = (a * 374761393 + b * 668265263 + c * 2147483647) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const hex = s => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16)];
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const mul = (a, k) => a.map(v => v * k);
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));

function img(w, h) { return { w, h, px: Buffer.alloc(w * h * 4) }; }
function put(im, x, y, c, a = 255) { const o = (y * im.w + x) * 4; im.px[o] = clamp(c[0]); im.px[o + 1] = clamp(c[1]); im.px[o + 2] = clamp(c[2]); im.px[o + 3] = a; }
function get(im, x, y) { const o = (y * im.w + x) * 4; return [im.px[o], im.px[o + 1], im.px[o + 2], im.px[o + 3]]; }
function save(im, file) { fs.writeFileSync(file, encodePng(im.w, im.h, im.px)); console.log('wrote', path.relative(path.join(__dirname, '..'), file)); }
function load(rel) { return decodePng(fs.readFileSync(path.join(VAN, rel))); }

// ---------------------------------------------------------------- the player rig
const PARTS = {
	head: { uv: [0, 0], outer: [32, 0], dims: [8, 8, 8] },
	body: { uv: [16, 16], outer: [16, 32], dims: [8, 12, 4] },
	arm_r: { uv: [40, 16], outer: [40, 32], dims: [4, 12, 4] },
	arm_l: { uv: [32, 48], outer: [48, 48], dims: [4, 12, 4] },
	leg_r: { uv: [0, 16], outer: [0, 32], dims: [4, 12, 4] },
	leg_l: { uv: [16, 48], outer: [0, 48], dims: [4, 12, 4] },
};
function faces(u, v, w, h, d) {
	return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h],
		back: [u + 2 * d + w, v + d, w, h] };
}
const SHADE = { top: 1.08, bottom: 0.7, right: 0.9, front: 1.0, left: 0.9, back: 0.84 };

/**
 * Paints a skin. paint(part, layer, face, x, y, W, H) -> [r,g,b] (opaque), null (clear; base layer falls back to the skin colour)
 * or {glow:[r,g,b], c:[r,g,b]} (painted and also glowing).
 */
function skin(paint, ghostTint) {
	const im = img(64, 64), glow = img(64, 64);
	for (const [name, p] of Object.entries(PARTS)) {
		for (const layer of ['base', 'outer']) {
			const [u, v] = layer === 'base' ? p.uv : p.outer;
			const fr = faces(u, v, ...p.dims);
			for (const [face, [fx, fy, fw, fh]] of Object.entries(fr)) {
				for (let y = 0; y < fh; y++) {
					for (let x = 0; x < fw; x++) {
						let c = paint(name, layer, face, x, y, fw, fh);
						let g = null;
						if (c && c.glow) { g = c.glow; c = c.c; }
						if (!c) {
							if (layer === 'outer') continue;
							c = [150, 190, 182];
						}
						const n = 0.92 + hash(fx + x, fy + y, name.length) * 0.16;
						const edge = (x === 0 || y === 0 || x === fw - 1 || y === fh - 1) ? 0.93 : 1.0;
						const grad = face === 'top' || face === 'bottom' ? 1 : 1.04 - 0.1 * (y / Math.max(1, fh - 1));
						let col = mul(c, SHADE[face] * n * edge * grad);
						col = mix(col, [120, 205, 190], ghostTint);
						put(im, fx + x, fy + y, col);
						if (g) put(glow, fx + x, fy + y, g);
					}
				}
			}
		}
	}
	return { im, glow };
}

// palettes
const SKIN = hex('#a9cfc6'), SKIN_D = hex('#7fa59d'), SOCKET = hex('#13201f'), EYE = hex('#7ffcf0'), EYE_G = hex('#7ff0ff');
const BONE = hex('#d8e4dc');

function face8(x, y, opt) {
	// shared ghost face on the 8x8 front of the head
	if (y <= 1) return opt.hair;
	if ((y === 3 || y === 4) && (x === 1 || x === 2 || x === 5 || x === 6)) {
		if (opt.patch && (x === 5 || x === 6)) return hex('#141414');
		if (y === 4 && (x === 2 || x === 5)) return { c: opt.eye, glow: opt.eyeGlow };
		return SOCKET;
	}
	if (opt.patch && y === 2) return hex('#141414');
	if (y === 5 && (x === 3 || x === 4)) return SKIN_D;
	if (y === 6 && x >= 2 && x <= 5) return x % 2 === 0 ? BONE : SOCKET;
	if (opt.beard && y >= 6) return x >= 1 && x <= 6 ? opt.beard : SKIN_D;
	return SKIN;
}

// ---------------------------------------------------------------- Ghost Pirate A: striped shirt, red bandana
function pirateA(part, layer, face, x, y, W, H) {
	const hair = hex('#2a3634');
	const stripeA = hex('#d7e3df'), stripeB = hex('#2b3f5e');
	const trousers = hex('#3b4552'), boot = hex('#2a211c'), belt = hex('#5a3b22');
	const red = hex('#8e2a2a');
	if (part === 'head') {
		if (layer === 'outer') {
			if (face === 'top') return red;
			if (face === 'bottom') return null;
			if (y <= 1) return red;
			if (face === 'back' && y <= 4 && (x === 3 || x === 4)) return mul(red, 0.85); // the knot
			return null;
		}
		if (face === 'front') return face8(x, y, { hair, eye: EYE, eyeGlow: EYE_G });
		if (face === 'top') return hair;
		return y <= 2 || face === 'back' ? hair : SKIN;
	}
	if (part === 'body') {
		if (layer === 'outer') return null;
		if (face === 'top') return y < 2 ? stripeA : SKIN;
		if (y === 8) return x === 3 || x === 4 ? hex('#c9a640') : belt;
		if (y > 8) return trousers;
		if (face === 'front' && ((x === 5 && y >= 3 && y <= 6) || (x === 6 && y === 5))) return SOCKET; // torn, ribs showing
		if (face === 'front' && x === 6 && y === 4) return BONE;
		return Math.floor(y / 2) % 2 === 0 ? stripeA : stripeB;
	}
	if (part === 'arm_r' || part === 'arm_l') {
		if (layer === 'outer') return null;
		if (face === 'top') return stripeA;
		if (y < 5) return Math.floor(y / 2) % 2 === 0 ? stripeA : stripeB;
		return y >= 10 ? SKIN_D : SKIN;
	}
	// legs
	if (layer === 'outer') return null;
	if (y >= 8 || face === 'bottom') return boot;
	return (part === 'leg_l' && face === 'front' && y === 4 && x === 1) ? SOCKET : trousers;
}

// ---------------------------------------------------------------- Ghost Pirate B: vest, eyepatch, peg leg, beard
function pirateB(part, layer, face, x, y, W, H) {
	const hair = hex('#4b3a2a'), beard = hex('#5b4a38');
	const shirt = hex('#c9d4c4'), vest = hex('#5e3d26'), sash = hex('#7a2335'), trousers = hex('#5c4a34'), boot = hex('#271d16');
	const peg = hex('#8a6a45');
	if (part === 'head') {
		if (layer === 'outer') {
			if (face === 'front' && y >= 6 && x >= 1 && x <= 6) return beard; // a shaggy beard on the outer layer
			if ((face === 'right' || face === 'left') && y >= 6 && (face === 'right' ? x >= 5 : x <= 2)) return beard;
			return null;
		}
		if (face === 'front') return face8(x, y, { hair, eye: EYE, eyeGlow: EYE_G, patch: true, beard });
		if (face === 'top') return hair;
		if (face === 'right' && y === 2) return hex('#141414'); // patch strap
		if (face === 'left' && y === 2) return hex('#141414');
		if (face === 'back' && y === 2) return hex('#141414');
		return y <= 3 || face === 'back' ? hair : SKIN;
	}
	if (part === 'body') {
		if (layer === 'outer') {
			if (face === 'front' && (x <= 1 || x >= 6) && y <= 8) return vest;
			if ((face === 'right' || face === 'left' || face === 'back') && y <= 8) return vest;
			return null;
		}
		if (y === 8 || y === 9) return sash;
		if (y > 9) return trousers;
		if (face === 'front' && y <= 2 && x >= 3 && x <= 4) return SKIN;
		return shirt;
	}
	if (part === 'arm_r' || part === 'arm_l') {
		if (layer === 'outer') return null;
		if (face === 'top') return shirt;
		if (y < 8) return y === 7 ? mul(shirt, 0.8) : shirt;
		return SKIN;
	}
	if (layer === 'outer') return null;
	if (part === 'leg_l' && y >= 6) return (x === 0 || x === W - 1) && face !== 'bottom' ? mul(peg, 0.6) : peg; // the peg leg
	if (y >= 9 || face === 'bottom') return boot;
	return trousers;
}

// ---------------------------------------------------------------- Captain Mordecai Vane: tricorne, navy coat, gold trim
function captain(part, layer, face, x, y, W, H) {
	const coat = hex('#1d2a45'), coatD = hex('#141d31'), gold = hex('#d4b04a'), white = hex('#e6ece6');
	const hat = hex('#1a1a1e'), hair = hex('#c8d6d2'), beard = hex('#b7c6c1'), trousers = hex('#2e3138'), boot = hex('#17110d');
	const trim = hex('#5ff2c2');
	if (part === 'head') {
		if (layer === 'outer') {
			if (face === 'top') return (x === 0 || x === 7 || y === 0 || y === 7) ? mul(hat, 1.2) : hat;
			if (face === 'bottom') return null;
			if (y <= 2) return y === 2 ? gold : hat; // the tricorne and its band
			if (face === 'front' && y >= 6 && x >= 1 && x <= 6) return beard;
			return null;
		}
		if (face === 'front') {
			const f = face8(x, y, { hair: hat, eye: hex('#9effd8'), eyeGlow: hex('#6fffc8'), beard });
			return f;
		}
		if (face === 'top') return hat;
		if (face === 'back') return y <= 2 ? hat : hair; // white hair tied back
		return y <= 2 ? hat : y <= 5 ? hair : SKIN;
	}
	if (part === 'body') {
		if (layer === 'outer') {
			if (face === 'front' && y >= 9 && (x <= 2 || x >= 5)) return coatD; // coat skirt
			if ((face === 'right' || face === 'left' || face === 'back') && y >= 9) return coatD;
			return null;
		}
		if (face === 'top') return coat;
		if (face === 'front') {
			if (y <= 1 && x >= 3 && x <= 4) return white; // cravat
			if (y === 2 && x >= 3 && x <= 4) return white;
			if (x === 3 || x === 4) return y >= 9 ? trousers : (y === 8 ? hex('#3a2a1a') : coatD);
			if ((x === 2 || x === 5) && y % 2 === 1 && y < 8) return { c: gold, glow: mul(trim, 0.35) };
			if (y === 8) return hex('#3a2a1a');
			if (x === 0 || x === 7) return gold;
		}
		return coat;
	}
	if (part === 'arm_r' || part === 'arm_l') {
		if (layer === 'outer') {
			if (face === 'top') return gold; // epaulettes
			if (y === 0) return gold;
			if (y === 1 && x % 2 === 0) return gold;
			return null;
		}
		if (face === 'top') return coat;
		if (y === 8 || y === 9) return { c: gold, glow: mul(trim, 0.35) }; // cuffs
		if (y >= 10) return SKIN;
		return coat;
	}
	if (layer === 'outer') {
		if (face !== 'top' && face !== 'bottom' && y <= 4) return coatD; // the coat tails over the thighs
		return null;
	}
	if (y >= 7 || face === 'bottom') return y === 7 ? hex('#3a2a1a') : boot;
	return trousers;
}

for (const [name, painter] of [['ghost_pirate_a', pirateA], ['ghost_pirate_b', pirateB], ['ghost_captain', captain]]) {
	const { im, glow } = skin(painter, 0.16);
	save(im, path.join(ENT, name + '.png'));
	save(glow, path.join(ENT, name + '_glow.png'));
}

// ---------------------------------------------------------------- block textures
const BLOCK = path.join(ROOT, 'block');
const ITEM = path.join(ROOT, 'item');
fs.mkdirSync(BLOCK, { recursive: true });
fs.mkdirSync(ITEM, { recursive: true });

{ // Rotted Deck: dark oak planks, waterlogged black, split seams and green rot
	const src = load('block/dark_oak_planks.png');
	const out = img(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let c = get(src, x, y).slice(0, 3);
		c = mul(c, 0.72);
		c = mix(c, [40, 70, 50], 0.18 + hash(x, y, 9) * 0.12);
		const crack = (x === 5 && y >= 2 && y <= 9) || (x === 6 && y >= 9 && y <= 12) || (x === 11 && y >= 6 && y <= 15) || (y === 4 && x >= 9 && x <= 13);
		if (crack) c = [18, 22, 18];
		if (hash(x, y, 3) < 0.07) c = mix(c, [70, 120, 70], 0.5);
		put(out, x, y, c);
	}
	save(out, path.join(BLOCK, 'rotted_deck.png'));
}
{ // False Hull: dark oak planks a touch paler with a faint hollow seam round the edge
	const src = load('block/dark_oak_planks.png');
	const out = img(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let c = get(src, x, y).slice(0, 3);
		c = mul(c, 1.08);
		if (x === 0 || x === 15) c = mul(c, 0.6);
		if ((x === 7 || x === 8) && y >= 6 && y <= 8) c = mul(c, 0.75); // a knot-hole
		put(out, x, y, c);
	}
	save(out, path.join(BLOCK, 'false_hull.png'));
}
{ // Barnacled Portcullis: thick iron grid crusted with barnacles and weed
	const out = img(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const bar = (x % 5 === 1 || x % 5 === 2) || (y % 5 === 1 || y % 5 === 2);
		if (!bar) continue;
		let c = mix(hex('#5c6466'), hex('#3a4446'), hash(x, y, 1));
		if (hash(x, y, 2) < 0.18) c = mix(hex('#d9d2c0'), hex('#a9a290'), hash(x, y, 4)); // barnacles
		else if (hash(x, y, 5) < 0.14) c = hex('#3f7a4c'); // weed
		else if ((x + y) % 7 === 0) c = hex('#7a4a2a'); // rust
		put(out, x, y, c);
	}
	save(out, path.join(BLOCK, 'barnacled_gate.png'));
}
{ // Captain's Lock fronts: a dark panel with the open log; 0-3 pages back in (glowing green writing)
	const src = load('block/stripped_dark_oak_log.png');
	for (let n = 0; n <= 3; n++) {
		const out = img(16, 16);
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
			let c = get(src, x, y).slice(0, 3);
			c = mul(c, 0.6);
			if (x === 0 || x === 15 || y === 0 || y === 15) c = hex('#8a6d2c'); // brass frame
			// the open book: two pages, 3 slots
			if (y >= 3 && y <= 12 && x >= 2 && x <= 13) {
				c = hex('#3b2a1b');
				const slot = x <= 5 ? 0 : x <= 9 ? 1 : 2;
				const inSlot = (x >= 3 && x <= 4) || (x >= 7 && x <= 8) || (x >= 11 && x <= 12);
				if (inSlot && y >= 4 && y <= 11) {
					if (slot < n) {
						c = hex('#e4dcc0');
						if (y % 2 === 0 && hash(x, y, 7) < 0.8) c = hex('#3fae8a');
					} else {
						c = hex('#1a120c'); // a torn-out stub
					}
				}
			}
			if (n === 3 && (x === 0 || x === 15 || y === 0 || y === 15)) c = hex('#5ff2c2');
			put(out, x, y, c);
		}
		save(out, path.join(BLOCK, 'captains_lock_front_' + n + '.png'));
	}
}

// ---------------------------------------------------------------- item icons
{ // Captain's Log Page: a torn, water-stained page with green ink
	const out = img(16, 16);
	for (let y = 2; y <= 14; y++) for (let x = 3; x <= 12; x++) {
		const torn = (x === 12 && hash(x, y, 1) < 0.5) || (y === 2 && hash(x, y, 2) < 0.4) || (y === 14 && x > 9);
		if (torn) continue;
		let c = mix(hex('#e8dfc2'), hex('#c4b48a'), (y - 2) / 12 * 0.5 + hash(x, y, 3) * 0.2);
		if (x === 3 || y === 2 || (y === 13 && x <= 9)) c = mul(c, 0.8);
		if (y >= 4 && y <= 12 && y % 2 === 0 && x >= 5 && x <= 10 && hash(x, y, 4) < 0.75) c = hex('#2f8f74');
		if (hash(x, y, 5) < 0.06) c = mix(c, hex('#6a8f86'), 0.5);
		put(out, x, y, c);
	}
	save(out, path.join(ITEM, 'captains_log_page.png'));
}
{ // Cursed Doubloon: a gold coin with a skull stamped in, a sickly green sheen
	const out = img(16, 16);
	const cx = 7.5, cy = 7.5;
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - cx, y - cy);
		if (d > 6.6) continue;
		let c = mix(hex('#f2cf5a'), hex('#a57a20'), Math.min(1, (x + y) / 26));
		if (d > 5.6) c = hex('#8a6418'); // rim
		const sk = [[6, 5], [7, 5], [8, 5], [9, 5], [5, 6], [6, 6], [9, 6], [10, 6], [5, 7], [7, 7], [8, 7], [10, 7], [6, 8], [7, 8], [8, 8], [9, 8], [6, 9], [9, 9], [7, 10], [8, 10]];
		if (sk.some(([sx, sy]) => sx === x && sy === y)) c = hex('#6e4c12');
		if ((x === 6 && y === 7) || (x === 9 && y === 7)) c = hex('#5ff2c2'); // glowing eye holes
		if (hash(x, y, 8) < 0.12 && d < 5.6) c = mix(c, hex('#7fe0a0'), 0.35);
		put(out, x, y, c);
	}
	save(out, path.join(ITEM, 'cursed_doubloon.png'));
}
