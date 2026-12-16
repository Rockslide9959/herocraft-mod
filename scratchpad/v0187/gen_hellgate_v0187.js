// v0.18.7 Mephisto's Hell Gate: every resource except the boss model (see gen_mephisto_v0187.js) --
//   * five player-model skins (demon a/b, demon brute, damned a/b), painted on the 64x64 layout with a full overlay layer;
//   * block textures, models, blockstates and item models for the 7 Hell Gate blocks;
//   * item textures + models (Chain of Damnation, Torn Contract);
//   * loot tables (Mephisto, the demons, the damned, the secret room), the structure + structure set + biome tag.
// (The tier 4 locator tag and en_us.json are edited by hand / lang_add, key by key, since other branches touch them.)
// Usage (repo root): node scratchpad/v0187/gen_hellgate_v0187.js
const fs = require('fs');
const path = require('path');
const { encode } = require('../pngkit');

const ROOT = path.resolve(__dirname, '..', '..');
const A = path.join(ROOT, 'src/main/resources/assets/projecthero');
const D = path.join(ROOT, 'src/main/resources/data/projecthero');
const write = (p, data) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, data); };
const json = (p, o) => write(p, JSON.stringify(o, null, 2) + '\n');

let seed = 18707;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const shade = (c, f) => c.map(v => clamp(v * f));
const jit = (c, n) => { const d = (rnd() - 0.5) * n; return c.map(v => clamp(v + d)); };

function canvas(w, h) {
	const px = Buffer.alloc(w * h * 4);
	const c = {
		w, h, px,
		set(x, y, col, a = 255) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= w || y >= h) return; const i = (y * w + x) * 4; px[i] = clamp(col[0]); px[i + 1] = clamp(col[1]); px[i + 2] = clamp(col[2]); px[i + 3] = a; },
		rect(x0, y0, x1, y1, f) { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const col = typeof f === 'function' ? f(x, y) : f; if (col) c.set(x, y, col, col[3] === undefined ? 255 : col[3]); } },
		png() { return encode(w, h, px); },
	};
	return c;
}

// ================================================================ palette
const RED = [168, 28, 24], RED_D = [104, 14, 14], RED_L = [214, 64, 40];
const BLACK = [22, 18, 22], IRON = [52, 48, 54], IRON_L = [96, 90, 98];
const GOLD = [220, 170, 50], GOLD_D = [140, 96, 24];
const FIRE = [255, 150, 40], FIRE_HOT = [255, 236, 150], EMBER = [200, 60, 16];
const SOUL = [80, 220, 255], SOUL_HOT = [210, 250, 255];
const ASH = [112, 108, 112], ASH_D = [70, 66, 72], ASH_L = [150, 146, 150];
const BONE = [222, 210, 182], BONE_D = [150, 136, 110];
const RAG = [74, 62, 54], RAG_D = [44, 36, 32];
const PARCH = [222, 200, 150], PARCH_D = [170, 140, 90];
const BSTONE = [42, 36, 44], BSTONE_D = [26, 22, 28], BSTONE_L = [66, 58, 68];
const isSide = f => f === 'front' || f === 'back' || f === 'left' || f === 'right';

// ================================================================ player skins
function partFaces(u, v, w, h, d) {
	return {
		top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h],
		left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h],
	};
}
const PARTS = {
	head: { base: partFaces(0, 0, 8, 8, 8), over: partFaces(32, 0, 8, 8, 8) },
	body: { base: partFaces(16, 16, 8, 12, 4), over: partFaces(16, 32, 8, 12, 4) },
	rarm: { base: partFaces(40, 16, 4, 12, 4), over: partFaces(40, 32, 4, 12, 4) },
	larm: { base: partFaces(32, 48, 4, 12, 4), over: partFaces(48, 48, 4, 12, 4) },
	rleg: { base: partFaces(0, 16, 4, 12, 4), over: partFaces(0, 32, 4, 12, 4) },
	lleg: { base: partFaces(16, 48, 4, 12, 4), over: partFaces(0, 48, 4, 12, 4) },
};
function skin(name, paint) {
	const c = canvas(64, 64);
	for (const [part, layers] of Object.entries(PARTS)) {
		for (const layer of ['base', 'over']) {
			for (const [face, [u, v, w, h]] of Object.entries(layers[layer])) {
				for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
					const col = paint(part, layer, face, x, y, w, h);
					if (col && (col[3] === undefined || col[3] > 0)) c.set(u + x, v + y, col, col[3] === undefined ? 255 : col[3]);
				}
			}
		}
	}
	write(path.join(A, 'textures/entity/hellgate', name + '.png'), c.png());
}

const skinRed = (x, y, tone = 0) => {
	let c = mix(RED, RED_D, rnd() * 0.3 + tone);
	if ((x * 7 + y * 3) % 11 === 0) c = mix(c, RED_L, 0.35);
	return c;
};
const plate = (x, y, w, h) => {
	let c = mix(IRON, BLACK, rnd() * 0.5);
	if (y % 4 === 0) c = mix(c, IRON_L, 0.35);   // plate edges
	if ((x === 0 || x === w - 1) && y % 2 === 0) c = mix(c, [120, 30, 20], 0.5); // rivets glowing faintly red
	return c;
};

// ---- demon: crimson skin, horns, black plate, a tabard of contract scraps, burning eyes
function demon(variant) {
	const skinTone = variant === 'b' ? 0.2 : 0;
	return (part, layer, face, x, y, w, h) => {
		if (part === 'head') {
			if (layer === 'base') {
				let c = skinRed(x, y, skinTone);
				if (face === 'top') return mix(BLACK, RED_D, rnd() * 0.3); // swept-back black hair
				if (face === 'back') return y < 5 ? jit(BLACK, 10) : c;
				if (face === 'front') {
					if (y <= 1) c = jit(BLACK, 10);                                           // hairline
					if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) c = shade(RED_D, 0.6); // heavy brows
					if (y === 4 && (x === 2 || x === 5)) c = FIRE_HOT;                        // burning eyes
					if (y === 4 && (x === 1 || x === 6)) c = FIRE;
					if (y === 5 && (x === 3 || x === 4)) c = RED_D;
					if (y === 6 && x >= 2 && x <= 5) c = x === 2 || x === 5 ? BONE : [40, 8, 8]; // a fanged grin
					if (y === 7 && x >= 2 && x <= 5) c = variant === 'b' ? jit(BLACK, 8) : RED_D; // b: a black beard
				}
				if ((face === 'left' || face === 'right') && y <= 2) c = jit(BLACK, 10);
				return c;
			}
			// overlay: horns curling up from the temples
			if (face === 'front' && y <= 1 && (x === 0 || x === 7)) return mix(BONE, BLACK, 0.4 + y * 0.3);
			if ((face === 'left' || face === 'right') && y <= 2 && (x >= 5)) return mix(BONE_D, BLACK, y / 3);
			if (face === 'top' && (x === 0 || x === 7) && y >= 2 && y <= 5) return mix(BONE, BONE_D, (y - 2) / 3);
			return null;
		}
		if (part === 'body') {
			if (layer === 'base') {
				let c = plate(x, y, w, h);
				if (face === 'front' && x >= 2 && x <= 5 && y >= 1 && y <= 5) c = skinRed(x, y, skinTone); // bare chest under the gorget
				if (face === 'front' && (x === 3 || x === 4) && y === 3) c = EMBER;                         // a burning brand
				if (y === 7) c = (x % 3 === 1) ? GOLD : jit([60, 30, 20], 10);                                // belt
				return c;
			}
			// overlay: tabard of stitched contract scraps over the front, pauldron edges
			if (face === 'front' && x >= 2 && x <= 5 && y >= 6) {
				let c = mix(PARCH, PARCH_D, rnd() * 0.5);
				if (rnd() < 0.18) c = [110, 20, 18];        // blood-ink signatures
				if (y === h - 1 && rnd() < 0.5) return null; // ragged hem
				return c;
			}
			if (isSide(face) && y === 0) return jit(BLACK, 10);
			return null;
		}
		if (part === 'rarm' || part === 'larm') {
			if (layer === 'base') {
				if (y <= 3) return plate(x, y, w, h);                          // pauldron
				if (y >= 7 && y <= 9) return mix(IRON, BLACK, rnd() * 0.4);    // bracer
				if (y >= 10) return face === 'bottom' ? RED_D : (x % 2 === 0 && y === 11 ? BONE : skinRed(x, y, skinTone)); // clawed hand
				return skinRed(x, y, skinTone);
			}
			if (y === 0 && isSide(face)) return mix(IRON_L, BLACK, 0.3);
			if (face === 'top' && (x === 1 || x === 2)) return mix(BONE, BLACK, 0.3); // a spike on the pauldron
			return null;
		}
		// legs: black plate greaves, cloven hoof boots
		if (layer === 'base') {
			if (y >= 10) return face === 'bottom' ? BLACK : mix(BLACK, [60, 50, 56], rnd() * 0.4);
			let c = plate(x, y, w, h);
			if (y === 5) c = mix(IRON_L, RED_D, 0.4);
			return c;
		}
		if (face === 'front' && y >= 10 && x === 1) return [10, 8, 10]; // the cleft of the hoof
		return null;
	};
}

// ---- demon brute: grey-black skin, great curling horns, heavy plate, a chain across the chest
function brute() {
	const SK = [86, 34, 36], SK_D = [52, 18, 22];
	const sk = (x, y) => { let c = mix(SK, SK_D, rnd() * 0.4); if ((x + y * 3) % 7 === 0) c = mix(c, [130, 60, 50], 0.4); return c; };
	return (part, layer, face, x, y, w, h) => {
		if (part === 'head') {
			if (layer === 'base') {
				let c = sk(x, y);
				if (face === 'top') return jit(BLACK, 8);
				if (face === 'front') {
					if (y === 2) c = shade(SK_D, 0.6);
					if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) c = FIRE;
					if (y === 3 && (x === 2 || x === 5)) c = FIRE_HOT;
					if (y >= 5 && x >= 1 && x <= 6) c = mix(IRON, BLACK, 0.5);           // iron jaw-guard
					if (y === 6 && (x === 2 || x === 4 || x === 6)) c = [150, 40, 20];    // breathing slits, glowing
				}
				return c;
			}
			if (face === 'front' && y <= 2 && (x <= 1 || x >= 6)) return mix(BONE, BLACK, y / 3); // great horns
			if ((face === 'left' || face === 'right') && y <= 3) return mix(BONE_D, BLACK, 0.2 + y * 0.2);
			if (face === 'top' && (x <= 1 || x >= 6)) return mix(BONE, BONE_D, y / 8);
			if (face === 'back' && y <= 2 && (x <= 1 || x >= 6)) return BONE_D;
			return null;
		}
		if (part === 'body') {
			if (layer === 'base') {
				let c = plate(x, y, w, h);
				if (face === 'front' && Math.abs(x - y * 0.6 - 0.5) < 0.8) c = IRON_L; // a chain across the chest
				if (y === 8) c = (x % 2) ? GOLD_D : jit(BLACK, 8);
				return c;
			}
			if (isSide(face) && y <= 1) return mix(IRON_L, BLACK, 0.2);
			if (face === 'front' && y >= 9) return (x + y) % 2 ? mix(RAG, RAG_D, rnd()) : null; // tattered loin cloth
			return null;
		}
		if (part === 'rarm' || part === 'larm') {
			if (layer === 'base') {
				if (y <= 4) return plate(x, y, w, h);
				if (y >= 10) return x % 2 === 0 && y === 11 ? BONE : sk(x, y);
				return y >= 7 ? mix(IRON, BLACK, rnd() * 0.4) : sk(x, y);
			}
			if (y <= 1 && isSide(face)) return mix(IRON_L, BLACK, 0.2);
			if (face === 'top') return (x + y) % 2 ? BONE_D : null;
			return null;
		}
		if (layer === 'base') return y >= 10 ? jit(BLACK, 10) : plate(x, y, w, h);
		return null;
	};
}

// ---- the damned: ash-grey cracked skin with soul fire in the cracks, rags, a shackle, empty blue eyes
function damned(variant) {
	const crack = (x, y, k) => ((x * 5 + y * 3 + k) % 13 === 0) || ((x * 3 + y * 7 + k) % 17 === 0);
	const sk = (x, y, k) => { if (crack(x, y, k)) return mix(SOUL, [30, 90, 130], 0.4); return mix(ASH, ASH_D, rnd() * 0.45); };
	return (part, layer, face, x, y, w, h) => {
		const k = part.length * 3;
		if (part === 'head') {
			if (layer === 'base') {
				let c = sk(x, y, k);
				if (face === 'top' || (face === 'back' && y < 4)) return variant === 'a' ? mix(ASH_D, BLACK, rnd() * 0.5) : sk(x, y, k + 1);
				if (face === 'front') {
					if (variant === 'a' && y <= 1) c = mix(ASH_D, BLACK, rnd() * 0.5);
					if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) c = [20, 30, 40];   // hollow sockets
					if (y === 4 && (x === 1 || x === 2 || x === 5 || x === 6)) c = (x === 2 || x === 5) ? SOUL_HOT : SOUL; // blue fire
					if (y === 6 && x >= 2 && x <= 5) c = [30, 30, 36];                              // a mouth open in a moan
					if (y === 7 && x >= 3 && x <= 4) c = [30, 30, 36];
				}
				return c;
			}
			// b: a burlap hood
			if (variant === 'b' && face !== 'bottom') {
				if (face === 'front' && y >= 2) return null;
				return mix(RAG, RAG_D, rnd() * 0.5);
			}
			return null;
		}
		if (part === 'body') {
			if (layer === 'base') {
				if (y >= 7) return mix(RAG, RAG_D, rnd() * 0.5);
				if (face === 'front' && variant === 'a' && x >= 1 && x <= 6) return sk(x, y, k); // bare ribs
				if (face === 'front' && variant === 'a' && x >= 2 && x <= 5 && y % 2 === 1) return ASH_L;
				return mix(RAG, RAG_D, rnd() * 0.5);
			}
			if (face === 'front' && y >= 10 && rnd() < 0.5) return mix(RAG_D, BLACK, 0.3); // tatters
			if (face === 'front' && y === 6 && variant === 'b') return [120, 24, 20];     // the rope-belt is a bloody sash
			return null;
		}
		if (part === 'rarm' || part === 'larm') {
			if (layer === 'base') {
				if (y <= 2) return mix(RAG, RAG_D, rnd() * 0.5);
				if (part === 'larm' && y >= 8 && y <= 9) return mix(IRON, IRON_L, rnd() * 0.5); // the shackle
				return sk(x, y, k);
			}
			if (part === 'larm' && y >= 10 && face === 'front' && x === 1) return IRON_L; // the chain's first links
			return null;
		}
		if (layer === 'base') {
			if (y <= 6) return mix(RAG, RAG_D, rnd() * 0.5);
			return y >= 10 && face === 'bottom' ? ASH_D : sk(x, y, k);
		}
		if (y === 6 && isSide(face) && rnd() < 0.6) return mix(RAG_D, BLACK, 0.3);
		return null;
	};
}

skin('demon_a', demon('a'));
skin('demon_b', demon('b'));
skin('demon_brute', brute());
skin('damned_a', damned('a'));
skin('damned_b', damned('b'));

// ================================================================ block textures
const tex = (name, c) => write(path.join(A, 'textures/block/hellgate', name + '.png'), c.png());
const blackstone = (c, tone = 0) => c.rect(0, 0, 15, 15, (x, y) => {
	let col = mix(BSTONE, BSTONE_D, rnd() * 0.5 + tone);
	if (y % 8 === 0 || (x + (Math.floor(y / 8) % 2) * 8) % 16 === 0) col = mix(col, BSTONE_D, 0.6); // brick joints
	if (rnd() < 0.04) col = BSTONE_L;
	return col;
});
{ // hellfire vent: a magma grate with glowing seams (top), blackstone with a heat-scorched rim (side)
	const top = canvas(16, 16);
	top.rect(0, 0, 15, 15, (x, y) => {
		const bar = x % 4 === 0 || y % 4 === 0;
		if (x === 0 || y === 0 || x === 15 || y === 15) return mix(BSTONE, BSTONE_D, rnd() * 0.5);
		if (bar) return mix(IRON, BLACK, rnd() * 0.4);
		const t = rnd();
		return t < 0.25 ? FIRE_HOT : t < 0.7 ? FIRE : EMBER;
	});
	tex('hellfire_vent_top', top);
	const side = canvas(16, 16); blackstone(side);
	side.rect(0, 0, 15, 2, (x, y) => mix(EMBER, BSTONE, y * 0.35 + rnd() * 0.2));
	tex('hellfire_vent_side', side);
}
{ // soul chain anchor: a blackstone ring with soul fire behind it and chain links
	const f = canvas(16, 16); blackstone(f, 0.1);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - 7.5, y - 7.5);
		if (d < 3.2) f.set(x, y, d < 1.8 ? SOUL_HOT : SOUL);
		else if (d < 5.2) f.set(x, y, mix(IRON_L, IRON, (d - 3.2) / 2 + rnd() * 0.2));
	}
	f.rect(7, 12, 8, 15, (x, y) => (y % 2) ? IRON_L : IRON);
	tex('soul_chain_anchor_front', f);
	const s = canvas(16, 16); blackstone(s); tex('soul_chain_anchor_side', s);
}
{ // brittle basalt: basalt with glowing seams; shaking: wider, brighter cracks
	for (const stage of [0, 1]) {
		const c = canvas(16, 16);
		c.rect(0, 0, 15, 15, (x, y) => mix([70, 68, 74], [40, 38, 44], rnd() * 0.6));
		const seams = [[1, 3, 14, 5], [3, 9, 12, 12], [8, 1, 6, 15], [12, 2, 15, 8]];
		for (const [x0, y0, x1, y1] of seams) {
			const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
			for (let i = 0; i <= n; i++) {
				const x = Math.round(x0 + (x1 - x0) * i / n + (rnd() - 0.5)), y = Math.round(y0 + (y1 - y0) * i / n);
				c.set(x, y, stage ? FIRE_HOT : EMBER);
				if (stage) c.set(x + 1, y, FIRE);
			}
		}
		tex('brittle_basalt' + (stage ? '_shaking' : ''), c);
	}
}
{ // the contract: a parchment scroll (unsigned: black ink; signed: a red seal + blood signature; burned: ash and embers)
	for (const st of ['unsigned', 'signed', 'burned']) {
		const c = canvas(16, 16);
		c.rect(0, 0, 15, 15, (x, y) => {
			if (st === 'burned') {
				const t = rnd();
				if ((x + y) % 7 === 0 && t < 0.4) return EMBER;
				return mix(ASH_D, BLACK, t * 0.7);
			}
			let col = mix(PARCH, PARCH_D, rnd() * 0.35 + (x === 0 || x === 15 ? 0.4 : 0));
			if (y === 0 || y === 15) col = mix(PARCH_D, [110, 70, 30], 0.5); // the rolled ends
			if (y >= 3 && y <= 11 && y % 2 === 1 && x >= 2 && x <= 13 && rnd() < 0.7) col = [40, 26, 20]; // lines of ink
			return col;
		});
		if (st === 'signed') {
			for (let x = 3; x <= 10; x++) c.set(x, 13 - (x % 3 === 0 ? 1 : 0), [150, 10, 10]);   // the blood signature
			for (let y = 10; y <= 14; y++) for (let x = 10; x <= 14; x++) if (Math.hypot(x - 12, y - 12) < 2.3) c.set(x, y, Math.hypot(x - 12, y - 12) < 1 ? [255, 90, 60] : [190, 20, 20]); // wax seal
		}
		tex('contract_' + st, c);
	}
	const ped = canvas(16, 16); blackstone(ped, 0.15); ped.rect(0, 0, 15, 1, () => GOLD_D); tex('contract_pedestal', ped);
}
{ // infernal gate: throne -- blackstone carved with burning runes; vault -- blackstone behind gold bars
	const t = canvas(16, 16); blackstone(t, 0.1);
	const runes = [[3, 3], [11, 4], [7, 8], [4, 12], [11, 12]];
	for (const [cx, cy] of runes) {
		const shape = Math.floor(rnd() * 3);
		for (let i = -2; i <= 2; i++) {
			if (shape === 0) { t.set(cx + i, cy, FIRE); t.set(cx, cy + i, FIRE); }
			if (shape === 1) { t.set(cx + i, cy + i, FIRE); t.set(cx - i, cy + 2, FIRE); }
			if (shape === 2) { t.set(cx - 2, cy + i, FIRE); t.set(cx + i, cy - 2, FIRE); t.set(cx + 2, cy + i, EMBER); }
		}
		t.set(cx, cy, FIRE_HOT);
	}
	tex('infernal_gate_throne', t);
	const v = canvas(16, 16); blackstone(v, 0.25);
	v.rect(0, 0, 15, 15, (x, y) => (x % 5 === 2 || x % 5 === 3) ? mix(GOLD, GOLD_D, (x % 5 === 3 ? 0.4 : 0) + rnd() * 0.2) : null);
	v.rect(0, 7, 15, 8, (x, y) => mix(GOLD_D, GOLD, y === 7 ? 0.5 : 0));
	tex('infernal_gate_vault', v);
}
{ // sealed infernal hoard: a blackstone coffer bound in gold and burning chains
	const f = canvas(16, 16);
	f.rect(0, 0, 15, 15, (x, y) => {
		let col = mix(BSTONE, BSTONE_D, rnd() * 0.4);
		if (x <= 1 || x >= 14 || y <= 1 || y >= 14) col = mix(GOLD, GOLD_D, rnd() * 0.4);
		if (Math.abs(x - y) <= 0 || Math.abs(x + y - 15) <= 0) col = (x % 2) ? mix(IRON_L, FIRE, 0.4) : IRON; // crossed chains
		return col;
	});
	for (let y = 6; y <= 9; y++) for (let x = 6; x <= 9; x++) f.set(x, y, (x === 6 || x === 9 || y === 6 || y === 9) ? GOLD : FIRE); // the lock
	tex('infernal_vault_seal_front', f);
	const s = canvas(16, 16);
	s.rect(0, 0, 15, 15, (x, y) => (x <= 1 || x >= 14 || y <= 1 || y >= 14) ? mix(GOLD, GOLD_D, rnd() * 0.4) : mix(BSTONE, BSTONE_D, rnd() * 0.4));
	s.rect(0, 7, 15, 8, (x, y) => x % 2 ? IRON_L : IRON);
	tex('infernal_vault_seal_side', s);
}

// ================================================================ models + blockstates
const bs = (name, o) => json(path.join(A, 'blockstates', name + '.json'), o);
const model = (name, o) => json(path.join(A, 'models/block/hellgate', name + '.json'), o);
const itemModel = (name, parent) => json(path.join(A, 'models/item', name + '.json'), { parent });
const T = n => 'projecthero:block/hellgate/' + n;
const M = n => 'projecthero:block/hellgate/' + n;

model('hellfire_vent', { parent: 'minecraft:block/cube_bottom_top', textures: { top: T('hellfire_vent_top'), bottom: 'minecraft:block/polished_blackstone', side: T('hellfire_vent_side') } });
bs('hellfire_vent', { variants: { '': { model: M('hellfire_vent') } } });
itemModel('hellfire_vent', M('hellfire_vent'));

model('soul_chain_anchor', { parent: 'minecraft:block/orientable', textures: { front: T('soul_chain_anchor_front'), side: T('soul_chain_anchor_side'), top: 'minecraft:block/polished_blackstone' } });
{
	const v = {};
	for (const [f, y] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) v['facing=' + f] = y ? { model: M('soul_chain_anchor'), y } : { model: M('soul_chain_anchor') };
	bs('soul_chain_anchor', { variants: v });
}
itemModel('soul_chain_anchor', M('soul_chain_anchor'));

model('brittle_basalt', { parent: 'minecraft:block/cube_column', textures: { end: T('brittle_basalt'), side: 'minecraft:block/basalt_side' } });
model('brittle_basalt_shaking', { parent: 'minecraft:block/cube_column', textures: { end: T('brittle_basalt_shaking'), side: 'minecraft:block/basalt_side' } });
bs('brittle_basalt', { variants: { 'stage=0': { model: M('brittle_basalt') }, 'stage=1': { model: M('brittle_basalt_shaking') }, 'stage=2': { model: M('brittle_basalt') } } });
itemModel('brittle_basalt', M('brittle_basalt'));

// the contract: a pedestal (12 px) with the scroll lying on it, its rolled ends standing proud
for (const st of ['unsigned', 'signed', 'burned']) {
	model('infernal_contract_' + st, {
		parent: 'minecraft:block/block',
		textures: { particle: T('contract_pedestal'), ped: T('contract_pedestal'), scroll: T('contract_' + st) },
		elements: [
			{ from: [2, 0, 2], to: [14, 10, 14], faces: { north: { texture: '#ped' }, south: { texture: '#ped' }, east: { texture: '#ped' }, west: { texture: '#ped' }, up: { texture: '#ped' }, down: { texture: '#ped' } } },
			{ from: [1, 10, 1], to: [15, 11, 15], faces: { north: { texture: '#ped' }, south: { texture: '#ped' }, east: { texture: '#ped' }, west: { texture: '#ped' }, up: { texture: '#ped' }, down: { texture: '#ped' } } },
			{ from: [3, 11, 4], to: [13, 11.5, 12], faces: { up: { texture: '#scroll' }, north: { texture: '#scroll' }, south: { texture: '#scroll' }, east: { texture: '#scroll' }, west: { texture: '#scroll' } } },
			{ from: [2.5, 11, 3], to: [13.5, 12.5, 4.5], faces: { up: { texture: '#scroll', uv: [0, 0, 16, 2] }, north: { texture: '#scroll', uv: [0, 0, 16, 2] }, south: { texture: '#scroll', uv: [0, 0, 16, 2] }, east: { texture: '#scroll', uv: [0, 0, 2, 2] }, west: { texture: '#scroll', uv: [0, 0, 2, 2] } } },
			{ from: [2.5, 11, 11.5], to: [13.5, 12.5, 13], faces: { up: { texture: '#scroll', uv: [0, 14, 16, 16] }, north: { texture: '#scroll', uv: [0, 14, 16, 16] }, south: { texture: '#scroll', uv: [0, 14, 16, 16] }, east: { texture: '#scroll', uv: [0, 14, 2, 16] }, west: { texture: '#scroll', uv: [0, 14, 2, 16] } } },
		],
	});
}
{
	const v = {};
	for (const exp of ['false', 'true']) {
		v[`expired=${exp},stage=0`] = { model: M('infernal_contract_unsigned') };
		v[`expired=${exp},stage=1`] = { model: M('infernal_contract_signed') };
		v[`expired=${exp},stage=2`] = { model: M('infernal_contract_burned') };
	}
	bs('infernal_contract', { variants: v });
}
itemModel('infernal_contract', M('infernal_contract_unsigned'));

model('infernal_gate_throne', { parent: 'minecraft:block/cube_all', textures: { all: T('infernal_gate_throne') } });
model('infernal_gate_vault', { parent: 'minecraft:block/cube_all', textures: { all: T('infernal_gate_vault') } });
model('infernal_gate_secret', { parent: 'minecraft:block/cube_all', textures: { all: 'minecraft:block/polished_blackstone_bricks' } });
bs('infernal_gate', { variants: { 'group=throne': { model: M('infernal_gate_throne') }, 'group=vault': { model: M('infernal_gate_vault') }, 'group=secret': { model: M('infernal_gate_secret') } } });
itemModel('infernal_gate', M('infernal_gate_throne'));

model('hidden_latch', { parent: 'minecraft:block/cube_all', textures: { all: 'minecraft:block/chiseled_polished_blackstone' } });
bs('hidden_latch', { variants: { '': { model: M('hidden_latch') } } });
itemModel('hidden_latch', M('hidden_latch'));

model('infernal_vault_seal', { parent: 'minecraft:block/orientable', textures: { front: T('infernal_vault_seal_front'), side: T('infernal_vault_seal_side'), top: T('infernal_vault_seal_side') } });
{
	const v = {};
	for (const [f, y] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) v['facing=' + f] = y ? { model: M('infernal_vault_seal'), y } : { model: M('infernal_vault_seal') };
	bs('infernal_vault_seal', { variants: v });
}
itemModel('infernal_vault_seal', M('infernal_vault_seal'));

// ================================================================ items
const itex = (name, c) => write(path.join(A, 'textures/item/hellgate', name + '.png'), c.png());
const itemFlat = (name, parent = 'minecraft:item/generated') => json(path.join(A, 'models/item', name + '.json'), { parent, textures: { layer0: 'projecthero:item/hellgate/' + name } });
{ // the Chain of Damnation: a blackened hilt (bottom-left) and a barbed soul-fire chain whipping up to the top-right
	const c = canvas(16, 16);
	for (let i = 0; i < 4; i++) { c.set(1 + i, 14 - i, i === 0 ? GOLD : [40, 30, 34]); c.set(2 + i, 14 - i, [70, 54, 60]); } // hilt
	c.set(4, 10, GOLD); c.set(5, 11, GOLD); c.set(3, 9, GOLD_D); c.set(6, 12, GOLD_D);                                  // guard
	const pts = [];
	for (let t = 0; t <= 1.0001; t += 0.04) {
		const x = 6 + t * 8 + Math.sin(t * Math.PI * 2) * 1.5, y = 9 - t * 8 + Math.cos(t * Math.PI * 1.5) * 0.8;
		pts.push([Math.round(x), Math.round(y)]);
	}
	pts.forEach(([x, y], i) => {
		c.set(x, y, i % 3 === 0 ? IRON_L : IRON);
		if (i % 3 === 1) { c.set(x + 1, y, SOUL); c.set(x, y - 1, [40, 140, 190]); }
	});
	c.set(15, 0, IRON_L); c.set(14, 0, BONE); c.set(15, 1, BONE); // the barb
	itex('chain_of_damnation', c);
	json(path.join(A, 'models/item', 'chain_of_damnation.json'), { parent: 'minecraft:item/handheld', textures: { layer0: 'projecthero:item/hellgate/chain_of_damnation' } });
}
{ // the Torn Contract: a scorched parchment torn in two, a blue soul-fire seal
	const c = canvas(16, 16);
	for (let y = 1; y <= 14; y++) for (let x = 2; x <= 13; x++) {
		const tear = Math.abs(x - 7.5 - Math.sin(y * 1.3) * 1.2) < 0.7;
		if (tear) continue;
		let col = mix(PARCH, PARCH_D, rnd() * 0.35);
		if (x === 2 || x === 13 || y === 1 || y === 14) col = mix(PARCH_D, [60, 30, 14], 0.5 + rnd() * 0.3); // scorched edges
		if (y >= 3 && y <= 9 && y % 2 === 1 && rnd() < 0.6) col = [50, 30, 22];
		c.set(x + (x > 8 ? 1 : 0), y, col);
	}
	for (let y = 10; y <= 13; y++) for (let x = 9; x <= 12; x++) if (Math.hypot(x - 10.5, y - 11.5) < 1.9) c.set(x, y, Math.hypot(x - 10.5, y - 11.5) < 0.9 ? SOUL_HOT : SOUL);
	itex('torn_contract', c);
	itemFlat('torn_contract');
}

// ================================================================ loot
const lt = (p, o) => json(path.join(D, 'loot_table', p + '.json'), o);
const pool = (name, min, max, extra = {}) => ({ rolls: 1, entries: [{ type: 'minecraft:item', name, functions: [{ function: 'minecraft:set_count', count: min === max ? min : { type: 'minecraft:uniform', min, max } }] }], ...extra });
const chance = p => ({ conditions: [{ condition: 'minecraft:random_chance', chance: p }] });
lt('entities/mephisto', { type: 'minecraft:entity', pools: [
	pool('projecthero:chain_of_damnation', 1, 1),
	pool('projecthero:celestial_core', 2, 3),
	pool('projecthero:vibranium_shard', 3, 5),
	pool('minecraft:experience_bottle', 6, 10),
	pool('minecraft:netherite_scrap', 2, 4),
	pool('minecraft:blaze_rod', 4, 8),
	pool('minecraft:ghast_tear', 2, 4),
	pool('minecraft:enchanted_golden_apple', 1, 1, chance(0.25)),
] });
lt('entities/hell_demon', { type: 'minecraft:entity', pools: [
	pool('minecraft:gold_nugget', 2, 6),
	pool('minecraft:blaze_powder', 0, 2),
	pool('minecraft:magma_cream', 1, 1, chance(0.3)),
	pool('minecraft:gold_ingot', 1, 2, chance(0.15)),
] });
lt('entities/damned_soul', { type: 'minecraft:entity', pools: [
	pool('minecraft:bone', 1, 3),
	pool('minecraft:soul_sand', 1, 2, chance(0.4)),
	pool('minecraft:paper', 1, 2, chance(0.35)),
] });
lt('chests/hellgate_secret', { type: 'minecraft:chest', pools: [
	{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'projecthero:mephisto_contract' }], ...chance(0.35) },
	pool('minecraft:gold_ingot', 4, 9),
	pool('minecraft:ghast_tear', 1, 3),
	pool('minecraft:blaze_rod', 2, 5),
	pool('minecraft:netherite_scrap', 1, 2, chance(0.5)),
	pool('minecraft:experience_bottle', 3, 6),
	pool('projecthero:vibranium_shard', 1, 3),
] });

// ================================================================ worldgen
json(path.join(D, 'worldgen/structure/hell_gate.json'), { type: 'projecthero:hell_gate', biomes: '#projecthero:has_structure/hell_gate', step: 'surface_structures', terrain_adaptation: 'none', spawn_overrides: {} });
json(path.join(D, 'worldgen/structure_set/hell_gate.json'), {
	structures: [{ structure: 'projecthero:hell_gate', weight: 1 }],
	placement: { type: 'minecraft:random_spread', salt: 1866603187, spacing: 64, separation: 26, exclusion_zone: { other_set: 'projecthero:grimoire_tower', chunk_count: 10 } },
});
json(path.join(D, 'tags/worldgen/biome/has_structure/hell_gate.json'), { replace: false, values: ['minecraft:nether_wastes', 'minecraft:soul_sand_valley', 'minecraft:crimson_forest', 'minecraft:warped_forest', 'minecraft:basalt_deltas'] });
console.log('hell gate resources written');
