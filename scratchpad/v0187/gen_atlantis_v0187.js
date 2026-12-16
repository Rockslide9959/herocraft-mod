// v0.18.7 Sunken Atlantean City: every resource --
//   * three player-model skins (two Atlantean soldiers, the Tide Captain) painted on the 64x64 layout with an overlay layer;
//   * Charybdis, the Maelstrom: GeckoLib model (a finned abyssal serpent-beast with a ringed maw, four maw tentacles,
//     a four-segment tail), normal + enraged textures with glow masks, and every clip (timings checked vs CharybdisBoss);
//   * block textures / models / blockstates / item models for the nine city blocks, the Crown of the Deep (3D head model);
//   * loot tables (soldier, Charybdis, the secret treasury), the structure + structure set + biome tag, the tier 4 locator.
// Usage (repo root): node scratchpad/v0187/gen_atlantis_v0187.js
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

// palette
const GOLD = [222, 182, 64], GOLD_D = [146, 108, 32], GOLD_L = [255, 234, 150];
const TEAL = [38, 150, 140], TEAL_D = [18, 84, 82], TEAL_L = [110, 222, 204];
const DEEP = [16, 40, 66], DEEP_D = [8, 20, 36];
const PRIS = [92, 160, 150], PRIS_D = [52, 104, 100];
const CORAL = [236, 98, 112], CORAL_D = [160, 52, 70];
const PEARL = [236, 240, 232];
const SKIN = [128, 170, 150], SKIN_D = [84, 122, 106];    // the Atlanteans' faintly sea-green skin
const BLACK = [16, 18, 22];
const GLOW = [120, 255, 236];

// ================================================================ player skins
function partFaces(u, v, w, h, d) {
	return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] };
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
	for (const [part, layers] of Object.entries(PARTS)) for (const layer of ['base', 'over']) for (const [face, [u, v, w, h]] of Object.entries(layers[layer])) {
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const col = paint(part, layer, face, x, y, w, h);
			if (col && (col[3] === undefined || col[3] > 0)) c.set(u + x, v + y, col, col[3] === undefined ? 255 : col[3]);
		}
	}
	write(path.join(A, 'textures/entity/atlantis', name + '.png'), c.png());
}
const isSide = f => f === 'front' || f === 'back' || f === 'left' || f === 'right';
// fish-scale armour: offset rows of little arcs, a light top edge on each scale
function scale(x, y, base, dark, light) {
	const row = Math.floor(y / 2), off = row % 2 ? 1 : 0;
	const top = y % 2 === 0, edge = (x + off) % 2 === 0;
	let c = top ? (edge ? dark : light) : base;
	return jit(c, 10);
}

// variant: a = teal scale + gold, b = deep-blue scale + coral, captain = gold scale + crimson sash and a crown crest
function atlantean(v) {
	const ARM = v === 'captain' ? [GOLD, GOLD_D, GOLD_L] : v === 'b' ? [[40, 70, 120], DEEP, [90, 130, 190]] : [TEAL, TEAL_D, TEAL_L];
	const TRIM = v === 'b' ? CORAL : GOLD;
	const SASH = [150, 26, 40];
	return (part, layer, face, x, y, w, h) => {
		if (part === 'head') {
			if (layer === 'base') {
				if (face === 'front') {
					let c = jit(SKIN, 8);
					if (y <= 1) c = jit(v === 'b' ? [20, 30, 40] : [40, 34, 26], 10);              // hair under the helm
					if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) c = x === 2 || x === 5 ? [30, 200, 190] : PEARL; // pale eyes, bright iris
					if (y === 2 && x >= 1 && x <= 6 && x !== 3 && x !== 4) c = SKIN_D;                // brows
					if (y === 5 && (x === 3 || x === 4)) c = SKIN_D;
					if (y === 6 && x >= 2 && x <= 5) c = [96, 70, 70];
					if ((x === 0 || x === 7) && y >= 4) c = jit(SKIN_D, 6);                             // gill slits on the cheeks
					if ((x === 0 || x === 7) && (y === 4 || y === 6)) c = [60, 90, 80];
					if (v !== 'b' && y === 7 && x >= 2 && x <= 5) c = [56, 44, 34];                    // a short beard (a / captain)
					return c;
				}
				if (face === 'top' || face === 'back') return jit(v === 'b' ? [20, 30, 40] : [40, 34, 26], 10);
				let c = jit(SKIN, 8);
				if (y < 3) c = jit(v === 'b' ? [20, 30, 40] : [40, 34, 26], 10);
				if (y === 5 && (x === 2 || x === 4)) c = [60, 90, 80];
				return c;
			}
			// the helm: a scaled cap with a cheek guard, a tall fin crest along the top (the captain's crest is a gold crown)
			if (face === 'front') {
				if (y === 0) return jit(TRIM, 8);
				if (y === 1 && (x === 0 || x === 7 || x === 3 || x === 4)) return TRIM;
				if ((x === 0 || x === 7) && y <= 6) return scale(x, y, ...ARM);
				return null;
			}
			if (face === 'top') {
				if (v === 'captain') return (x === 0 || x === 7 || y === 0 || y === 7) ? ((x + y) % 2 ? GOLD_L : GOLD) : scale(x, y, ...ARM);
				return (x === 3 || x === 4) ? jit(TRIM, 10) : scale(x, y, ...ARM);
			}
			if (face === 'left' || face === 'right') {
				if (y <= 4) return scale(x, y, ...ARM);
				if (y <= 6 && x <= 4) return scale(x, y, ...ARM);                              // cheek guard
				if (y === 2 && x >= 5) return TRIM;
				return null;
			}
			if (face === 'back') return y <= 6 ? scale(x, y, ...ARM) : null;
			return null;
		}
		if (part === 'body') {
			if (layer === 'base') {
				if (y >= 10) return jit(y === 10 ? TRIM : [60, 52, 44], 8);                     // belt + leather
				return jit(mix(SKIN, SKIN_D, 0.2), 8);
			}
			// cuirass of scales, a gold (or coral) gorget, a shell clasp; the captain wears a crimson sash
			if (face === 'top' || face === 'bottom') return scale(x, y, ...ARM);
			if (y === 0) return jit(TRIM, 8);
			if (face === 'front') {
				if (v === 'captain' && Math.abs(x - y * 0.6 - 1) < 1.1 && y < 11) return jit(SASH, 12);
				if (y === 1 && (x === 3 || x === 4)) return PEARL;
				if (y === 4 && (x === 3 || x === 4)) return jit(TRIM, 6);                        // the shell clasp
				if (y === 9) return jit(TRIM, 8);
				if (y >= 10) return (x % 2) ? jit(ARM[1], 10) : jit(TRIM, 10);                  // pteruges
			}
			if (face === 'back' && v === 'captain' && y >= 1) return jit(mix(SASH, [90, 10, 24], y / 14), 10); // a short cape
			if (y >= 10) return (x % 2) ? jit(ARM[1], 10) : jit(TRIM, 10);
			return scale(x, y, ...ARM);
		}
		if (part === 'rarm' || part === 'larm') {
			if (layer === 'base') {
				if (y >= 9) return jit(y === 9 ? TRIM : ARM[1], 8);                             // bracer
				return jit(SKIN, 8);
			}
			if (y <= 3) return (y === 3) ? jit(TRIM, 8) : scale(x, y, ...ARM);                   // pauldron
			if (y >= 8 && y <= 10 && face !== 'top' && face !== 'bottom') return (y === 9 && (x % 2)) ? PEARL : jit(TRIM, 8);
			if (face === 'top') return scale(x, y, ...ARM);
			if (v === 'b' && y === 4 && face === 'right') return CORAL;
			return null;
		}
		// legs: scaled greaves over dark leather, fin-like flares at the calf
		if (layer === 'base') {
			if (y >= 10) return jit(ARM[1], 10);
			return jit(y < 4 ? [60, 52, 44] : mix(SKIN, SKIN_D, 0.3), 8);
		}
		if (face === 'top') return null;
		if (y >= 5 && y <= 10) return y === 5 ? jit(TRIM, 8) : scale(x, y, ...ARM);
		if (y === 11) return jit(TRIM, 8);
		if ((face === 'left' || face === 'right') && y === 4 && x === 3) return TEAL_L;
		return null;
	};
}
skin('soldier_a', atlantean('a'));
seed = 2; skin('soldier_b', atlantean('b'));
seed = 3; skin('tide_captain', atlantean('captain'));

// ================================================================ Charybdis (GeckoLib)
// ~44 px long head-to-tail-root, 26 px tall at the crest; it faces north (-Z). Pivots in model px.
const bones = [];
const bone = (name, parent, pivot) => { const b = { name, parent, pivot, cubes: [] }; bones.push(b); return b; };
const cube = (b, from, size, mat) => { b.cubes.push({ from, size, mat }); };
bone('root', null, [0, 0, 0]);
const body = bone('body', 'root', [0, 14, 4]);
cube(body, [-11, 5, -6], [22, 18, 20], 'hide');            // the barrel of the body
cube(body, [-9, 3, -4], [18, 3, 16], 'belly');             // pale belly plates
cube(body, [-12, 9, -2], [24, 10, 14], 'hide');            // flank swell
for (let k = 0; k < 4; k++) cube(body, [-1, 23, -4 + k * 4.5], [2, 4 + (k === 1 ? 2 : 0), 3], 'spine'); // dorsal spines
for (let k = 0; k < 3; k++) { cube(body, [-11.2, 10 + k * 3, 0], [0.4, 1, 10], 'light'); cube(body, [10.8, 10 + k * 3, 0], [0.4, 1, 10], 'light'); } // lateral lights
// the head: a blunt skull, a crest, the ringed maw split into upper and lower jaws; eyes in rows of three
const head = bone('head', 'body', [0, 14, -6]);
cube(head, [-9, 8, -18], [18, 13, 12], 'hide');            // skull
cube(head, [-7, 20, -16], [14, 3, 10], 'plate');           // brow plate
cube(head, [-1, 23, -15], [2, 5, 9], 'crest');             // crest fin
for (const sx of [-1, 1]) for (let k = 0; k < 3; k++) cube(head, [sx > 0 ? 8.6 : -9.4, 18 - k * 2.2, -16 + k * 2.4], [0.8, 1.4, 1.4], 'eye');
const jawU = bone('jaw_upper', 'head', [0, 15, -17]);
cube(jawU, [-8, 15, -25], [16, 6, 8], 'hide');
cube(jawU, [-7, 14, -25], [14, 1, 7], 'teeth');            // upper fangs
cube(jawU, [-7.5, 15.5, -25.4], [15, 4.5, 0.6], 'maw');    // the inner maw ring (glows)
const jawL = bone('jaw_lower', 'head', [0, 13, -17]);
cube(jawL, [-7.5, 8, -24], [15, 5, 7], 'hide');
cube(jawL, [-6.5, 13, -24], [13, 1, 6], 'teeth');          // lower fangs
cube(jawL, [-6, 8.6, -24.4], [12, 4, 0.6], 'belly');
// four maw tentacles, two at each corner of the mouth
const TENT = [['tent_ul', -1, 19], ['tent_ur', 1, 19], ['tent_ll', -1, 10], ['tent_lr', 1, 10]];
for (const [n, sx, y] of TENT) {
	const t = bone(n, 'head', [sx * 8, y, -20]);
	cube(t, [sx > 0 ? 8 : -10, y - 1, -21], [2, 2, 2], 'hide');
	cube(t, [sx > 0 ? 9.5 : -11, y - 0.75, -26], [1.5, 1.5, 5], 'tentacle');
	cube(t, [sx > 0 ? 10.5 : -11.6, y - 0.5, -31], [1.1, 1.1, 5], 'tentacle');
	cube(t, [sx > 0 ? 11.2 : -11.9, y - 0.3, -33], [0.7, 0.7, 2], 'light');
}
// pectoral fins
for (const [n, sx] of [['fin_left', -1], ['fin_right', 1]]) {
	const f = bone(n, 'body', [sx * 11, 10, -2]);
	cube(f, [sx > 0 ? 11 : -25, 9.5, -4], [14, 1, 9], 'fin');
	cube(f, [sx > 0 ? 22 : -26, 9.3, -4.5], [4, 1.4, 3], 'spine');
}
// the tail: four segments shrinking towards a forked fluke
let parent = 'body', z = 14, wdt = 16, hgt = 14, y0 = 7;
for (let k = 1; k <= 4; k++) {
	const t = bone('tail' + k, parent, [0, y0 + hgt / 2, z]);
	const len = 9 - k;
	cube(t, [-wdt / 2, y0, z], [wdt, hgt, len], 'hide');
	cube(t, [-wdt / 2 + 1, y0 - 1, z], [wdt - 2, 1, len], 'belly');
	cube(t, [-0.75, y0 + hgt, z + 1], [1.5, 3, Math.max(2, len - 3)], 'spine');
	cube(t, [-wdt / 2 - 0.2, y0 + hgt / 2, z + 1], [0.4, 1, len - 2], 'light');
	cube(t, [wdt / 2 - 0.2, y0 + hgt / 2, z + 1], [0.4, 1, len - 2], 'light');
	parent = 'tail' + k; z += len; wdt -= 3; hgt -= 2.5; y0 += 1.25;
}
const fluke = bone('fluke', 'tail4', [0, y0 + hgt / 2, z]);
cube(fluke, [-9, y0 + hgt / 2 - 0.5, z], [18, 1, 7], 'fin');
cube(fluke, [-1, y0 + hgt / 2 - 3, z], [2, 6, 4], 'hide');

// ---- atlas
const DENS = 2;
const FACES = ['north', 'south', 'east', 'west', 'up', 'down'];
const faceDims = (s, f) => (f === 'north' || f === 'south') ? [s[0], s[1]] : (f === 'east' || f === 'west') ? [s[2], s[1]] : [s[0], s[2]];
const rects = [];
for (const b of bones) for (const c of b.cubes) {
	c.uv = {};
	for (const f of FACES) {
		const [w, h] = faceDims(c.size, f).map(v => Math.max(1, Math.round(v * DENS)));
		const r = { c, f, w, h, bone: b.name };
		c.uv[f] = r; rects.push(r);
	}
}
const TW = 256;
let TH;
{
	const order = [...rects].sort((a, b) => b.h - a.h || b.w - a.w);
	let x = 0, y = 0, rowH = 0;
	for (const r of order) {
		if (x + r.w > TW) { x = 0; y += rowH; rowH = 0; }
		r.u = x; r.v = y; x += r.w; rowH = Math.max(rowH, r.h);
	}
	TH = Math.ceil((y + rowH) / 16) * 16;
}
function painter(enraged) {
	const tex = Buffer.alloc(TW * TH * 4), glow = Buffer.alloc(TW * TH * 4);
	const put = (buf, x, y, c, a = 255) => { const i = (y * TW + x) * 4; buf[i] = c[0]; buf[i + 1] = c[1]; buf[i + 2] = c[2]; buf[i + 3] = a; };
	const LIT = enraged ? [255, 90, 70] : GLOW;
	seed = 4242;
	for (const r of rects) {
		const { c, f, w, h, u, v } = r;
		const side = f !== 'up' && f !== 'down';
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const edge = x === 0 || y === 0 || x === w - 1 || y === h - 1;
			let col = [255, 0, 255], a = 255, g = null;
			switch (c.mat) {
				case 'hide': {
					// overlapping dark scales, lighter on the back, darker underneath; bioluminescent freckles
					const row = Math.floor(y / 3), off = row % 2 ? 1.5 : 0;
					const top = y % 3 === 0, rim = Math.floor(x + off) % 3 === 0;
					col = mix(DEEP, TEAL_D, f === 'up' ? 0.7 : f === 'down' ? 0.0 : 0.35 + (1 - y / h) * 0.3);
					if (top) col = mix(col, TEAL, 0.35); else if (rim) col = mix(col, DEEP_D, 0.4);
					col = jit(col, 12);
					if (side && rnd() < 0.012) { col = LIT; g = LIT; }
					if (enraged && side && rnd() < 0.02) col = [70, 20, 24];                     // scars and torn scales
					break;
				}
				case 'belly': col = jit(mix([170, 196, 178], [120, 150, 140], (y % 3 === 0 ? 0.6 : 0.1) + rnd() * 0.15), 8); break;
				case 'plate': col = jit(mix(TEAL_D, DEEP_D, rnd() * 0.3 + (edge ? 0.4 : 0)), 8); if (side && y === 1) col = TEAL; break;
				case 'crest': col = mix(TEAL, CORAL_D, y / h * 0.6); if (side && x % 3 === 0) col = mix(col, DEEP_D, 0.5); if (side && y < 2 && rnd() < 0.5) { col = LIT; g = LIT; } break;
				case 'spine': col = mix(PEARL, [150, 150, 130], rnd() * 0.4 + (y / h) * 0.3); break;
				case 'teeth': col = (x % 2 === 0) ? mix(PEARL, [200, 196, 170], rnd() * 0.3) : [40, 10, 16]; break;
				case 'maw': { const d = Math.hypot(x - (w - 1) / 2, (y - (h - 1) / 2) * 2) / (w / 2); col = d < 0.35 ? [30, 0, 10] : d < 0.7 ? mix([120, 10, 30], LIT, 0.25) : [90, 16, 30]; if (d >= 0.35 && d < 0.7) g = mix([200, 30, 60], LIT, 0.4); break; }
				case 'eye': col = enraged ? [255, 60, 40] : [255, 236, 120]; g = col; break;
				case 'light': col = LIT; g = LIT; break;
				case 'tentacle': col = mix(TEAL_D, CORAL_D, 0.25 + rnd() * 0.2); if (f === 'down' && x % 2 === 0) col = [210, 170, 170]; if (y % 4 === 0 && side) col = mix(col, DEEP_D, 0.4); break;
				case 'fin': {
					col = mix(TEAL, TEAL_D, rnd() * 0.3);
					if ((f === 'up' || f === 'down') && x % 3 === 0) col = mix(col, PEARL, 0.4);  // fin rays
					if ((f === 'up' || f === 'down') && (y >= h - 2 || x <= 1)) { col = mix(col, LIT, 0.5); g = col; }
					if (enraged && rnd() < 0.06) a = 0;                                           // torn fins
					break;
				}
			}
			put(tex, u + x, v + y, col, a);
			if (g && a) put(glow, u + x, v + y, g);
		}
	}
	return { tex, glow };
}
for (const [name, enraged] of [['charybdis', false], ['charybdis_enraged', true]]) {
	const { tex, glow } = painter(enraged);
	write(path.join(A, 'textures/entity', name + '.png'), encode(TW, TH, tex));
	write(path.join(A, 'textures/entity', name + '_glowmask.png'), encode(TW, TH, glow));
}
const round = n => Math.round(n * 1000) / 1000;
json(path.join(A, 'geo/charybdis.geo.json'), {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.charybdis', texture_width: TW, texture_height: TH, visible_bounds_width: 5, visible_bounds_height: 3, visible_bounds_offset: [0, 1, 0] },
		bones: bones.map(b => {
			const out = { name: b.name };
			if (b.parent) out.parent = b.parent;
			out.pivot = b.pivot.map(round);
			if (b.cubes.length) out.cubes = b.cubes.map(c => {
				const uv = {};
				for (const f of FACES) { const r = c.uv[f]; uv[f] = { uv: [r.u, r.v], uv_size: [r.w, r.h] }; }
				return { origin: c.from.map(round), size: c.size.map(round), uv };
			});
			return out;
		}),
	}],
});
console.log(`charybdis geo: ${bones.length} bones, ${bones.reduce((n, b) => n + b.cubes.length, 0)} cubes, ${TW}x${TH}`);

// ---- animations (positive X pitches a bone's front DOWN for this north-facing body; tail bones yaw on Y)
const TRACKS = ['root', 'body', 'head', 'jaw_upper', 'jaw_lower', 'tent_ul', 'tent_ur', 'tent_ll', 'tent_lr', 'fin_left', 'fin_right', 'tail1', 'tail2', 'tail3', 'tail4', 'fluke'];
const ZERO = [0, 0, 0];
const pose = (o = {}) => { const p = {}; for (const k of TRACKS) p[k] = o[k] !== undefined ? (typeof o[k] === 'number' ? [o[k], 0, 0] : o[k]) : ZERO; return p; };
// tail wave helper: yaw amplitude a at phase ph (radians) travelling down the tail
const wave = (a, ph, pitch = 0) => ({ tail1: [pitch, a * Math.sin(ph), 0], tail2: [pitch, a * 1.2 * Math.sin(ph - 0.9), 0], tail3: [pitch, a * 1.4 * Math.sin(ph - 1.8), 0], tail4: [pitch, a * 1.6 * Math.sin(ph - 2.7), 0], fluke: [0, a * 1.4 * Math.sin(ph - 3.6), 0] });
const tents = (a, ph) => ({ tent_ul: [-a * Math.sin(ph), a * 0.6, 0], tent_ur: [-a * Math.sin(ph + 1), -a * 0.6, 0], tent_ll: [a * Math.sin(ph + 2), a * 0.5, 0], tent_lr: [a * Math.sin(ph + 3), -a * 0.5, 0] });
const fins = (a, ph) => ({ fin_left: [0, 0, -a * Math.sin(ph)], fin_right: [0, 0, a * Math.sin(ph)] });
const animations = {};
const kf = entries => { const out = {}; for (const [t, v, e] of entries) { const r = v.map(n => Math.round(n * 1000) / 1000); out[t.toFixed(2)] = e ? { vector: r, easing: e } : r; } return out; };
function clip(name, length, loop, frames) {
	const bonesOut = {};
	for (const track of TRACKS) {
		const entries = frames.map(([t, p, e]) => [t, p[track], e]);
		if (entries.every(([, v]) => v.every(n => n === 0))) continue;
		const channel = track === 'root' ? 'position' : 'rotation';
		bonesOut[track] = { [channel]: kf(entries) };
	}
	const a = { animation_length: length, bones: bonesOut };
	if (loop === true) a.loop = true; else if (loop === 'hold') a.loop = 'hold_on_last_frame';
	animations['animation.charybdis.' + name] = a;
}
const sec = t => t / 20;
const loopFrames = (length, n, f) => { const out = []; for (let i = 0; i <= n; i++) { const t = length * i / n; out.push([t, pose(f(2 * Math.PI * i / n)), i ? 'linear' : undefined]); } return out; };
clip('idle', 4.0, true, loopFrames(4.0, 8, ph => ({ root: [0, Math.sin(ph) * 1.2, 0], head: Math.sin(ph) * 3, jaw_lower: 6 + Math.sin(ph) * 4, ...wave(8, ph), ...tents(12, ph), ...fins(14, ph) })));
clip('swim', 1.6, true, loopFrames(1.6, 8, ph => ({ body: Math.sin(ph) * 2, head: -Math.sin(ph) * 2, jaw_lower: 4, ...wave(20, ph), ...tents(22, ph), ...fins(30, ph) })));

const T = { bite: [18, 8], slam: [40, 24], vortex: [80, 20], summon: [40, 30], roar: [40, 20] };
// Bite: rear back, maw wide, lunge and snap shut at the contact tick
clip('bite', sec(T.bite[0]), false, [
	[0, pose()],
	[sec(T.bite[1]) - 0.15, pose({ body: -12, head: -18, jaw_upper: -24, jaw_lower: 40, root: [0, 0, 4], ...tents(30, 1.5), ...fins(20, 1.5) }), 'easeoutquad'],
	[sec(T.bite[1]), pose({ body: 8, head: 10, jaw_upper: 2, jaw_lower: -2, root: [0, 0, -8], ...tents(-10, 1.5) }), 'easeinquad'],
	[sec(T.bite[0]), pose(), 'easeinoutsine'],
]);
// Tidal Slam: rise high, coil the tail under, crash down at the contact tick (a shockwave)
clip('slam', sec(T.slam[0]), false, [
	[0, pose()],
	[0.6, pose({ root: [0, 8, 0], body: -26, head: -16, jaw_lower: 24, ...wave(0, 0, 30), ...fins(50, 1.5) }), 'easeoutquad'],
	[sec(T.slam[1]) - 0.1, pose({ root: [0, 12, 0], body: -34, head: -20, jaw_lower: 30, ...wave(0, 0, 40), ...fins(60, 1.5) })],
	[sec(T.slam[1]), pose({ root: [0, -2, 0], body: 18, head: 14, jaw_lower: 6, ...wave(0, 0, -20), ...fins(-30, 1.5) }), 'easeinquad'],
	[sec(T.slam[1]) + 0.4, pose({ root: [0, -1, 0], body: 12, head: 8, ...wave(0, 0, -10) })],
	[sec(T.slam[0]), pose(), 'easeinoutsine'],
]);
// Maelstrom Vortex: coils up during the wind-up, then spins (root yaw) with the maw open, drinking the sea
{
	const frames = [[0, pose()], [sec(T.vortex[1]), pose({ body: -10, head: -8, jaw_upper: -16, jaw_lower: 34, ...wave(30, 1.57), ...tents(40, 0), ...fins(40, 1.5) }), 'easeoutquad']];
	const spinStart = sec(T.vortex[1]), spinEnd = sec(T.vortex[0]) - 0.4, turns = 3;
	for (let i = 1; i <= 12; i++) {
		const t = spinStart + (spinEnd - spinStart) * i / 12;
		frames.push([t, pose({ body: [-10, -360 * turns * i / 12, 0], head: -8, jaw_upper: -16, jaw_lower: 34 + Math.sin(i) * 6, ...wave(30, 1.57 + i), ...tents(40, i), ...fins(40, 1.5) }), 'linear']);
	}
	frames.push([sec(T.vortex[0]), pose({ body: [0, -360 * turns, 0] }), 'easeinoutsine']);
	clip('vortex', sec(T.vortex[0]), false, frames);
}
// Call of the Deep: rears up, tentacles spread, a long call through the open maw
clip('summon', sec(T.summon[0]), false, [
	[0, pose()],
	[0.8, pose({ root: [0, 4, 0], body: -30, head: -30, jaw_upper: -20, jaw_lower: 46, tent_ul: [-40, 40, 0], tent_ur: [-40, -40, 0], tent_ll: [40, 40, 0], tent_lr: [40, -40, 0], ...fins(50, 1.5) }), 'easeoutquad'],
	[sec(T.summon[1]), pose({ root: [0, 5, 0], body: -34, head: -34, jaw_upper: -24, jaw_lower: 50, tent_ul: [-50, 50, 0], tent_ur: [-50, -50, 0], tent_ll: [50, 50, 0], tent_lr: [50, -50, 0], ...fins(60, 1.5), ...wave(16, 2) })],
	[sec(T.summon[0]), pose(), 'easeinoutsine'],
]);
// Enrage roar (phase two at the flip tick): thrashes, then a roar with the whole body shaking
clip('roar', sec(T.roar[0]), false, [
	[0, pose()],
	[sec(T.roar[1]) - 0.3, pose({ body: 14, head: 20, jaw_lower: 10, ...wave(30, 0) }), 'easeoutquad'],
	[sec(T.roar[1]), pose({ root: [0, 3, 0], body: -24, head: -30, jaw_upper: -26, jaw_lower: 52, ...tents(50, 0), ...fins(60, 1.5), ...wave(30, 3) }), 'easeinquad'],
	[sec(T.roar[1]) + 0.25, pose({ root: [0.6, 3, 0], body: [-22, 4, 0], head: [-28, -4, 0], jaw_upper: -26, jaw_lower: 52, ...tents(50, 2), ...fins(60, 1.5), ...wave(30, 5) })],
	[sec(T.roar[1]) + 0.5, pose({ root: [-0.6, 3, 0], body: [-22, -4, 0], head: [-28, 4, 0], jaw_upper: -26, jaw_lower: 52, ...tents(50, 4), ...fins(60, 1.5), ...wave(30, 7) })],
	[sec(T.roar[0]), pose(), 'easeinoutsine'],
]);
// Death: rolls belly-up and sinks (3 s = DEATH_TICKS)
clip('death', 3.0, 'hold', [
	[0, pose()],
	[0.6, pose({ body: [10, 0, 40], head: 20, jaw_lower: 40, ...wave(30, 1), ...tents(30, 1) }), 'easeoutquad'],
	[1.8, pose({ root: [0, -4, 0], body: [16, 0, 150], head: 24, jaw_lower: 46, ...wave(10, 2), ...tents(10, 2) })],
	[3.0, pose({ root: [0, -10, 0], body: [20, 0, 180], head: 30, jaw_lower: 50, ...wave(4, 3) }), 'easeinoutsine'],
]);
json(path.join(A, 'animations/charybdis.animation.json'), { format_version: '1.8.0', animations });
{
	const BOSS = fs.readFileSync(path.join(ROOT, 'src/main/java/com/projecthero/mod/atlantis/entity/CharybdisBoss.java'), 'utf8');
	const constant = n => +(BOSS.match(new RegExp(`int ${n} = (\\d+);`)) || [])[1];
	const checks = [['BITE_TICKS', T.bite[0]], ['BITE_WINDUP', T.bite[1]], ['SLAM_TICKS', T.slam[0]], ['SLAM_WINDUP', T.slam[1]],
		['VORTEX_WINDUP', T.vortex[1]], ['SUMMON_TICKS', T.summon[0]], ['SUMMON_WINDUP', T.summon[1]], ['ROAR_TICKS', T.roar[0]], ['ROAR_FLIP', T.roar[1]], ['DEATH_TICKS', 60]];
	for (const [n, v] of checks) if (constant(n) !== v) throw new Error(`${n} = ${constant(n)} in CharybdisBoss but the clip uses ${v}`);
	if (constant('VORTEX_WINDUP') + constant('VORTEX_RUN') !== T.vortex[0]) throw new Error('vortex length');
	console.log(`charybdis animations: ${Object.keys(animations).length} clips, timings match CharybdisBoss`);
}

// ================================================================ block textures
const BT = path.join(A, 'textures/block/atlantis');
const tex = (name, c) => write(path.join(BT, name + '.png'), c.png());
function prismarine(c, base = PRIS, dark = PRIS_D) {
	c.rect(0, 0, 15, 15, (x, y) => jit(mix(base, dark, ((x * 7 + y * 3) % 11) / 11 * 0.5 + rnd() * 0.15), 10));
	c.rect(0, 0, 15, 15, (x, y) => (x === 0 || y === 0 || x === 15 || y === 15) ? shade(dark, 0.85) : null);
}
function goldFrame(c) { c.rect(0, 0, 15, 15, (x, y) => (x <= 1 || y <= 1 || x >= 14 || y >= 14) ? jit((x + y) % 5 ? GOLD : GOLD_L, 8) : null); }
// arrows on a 16 px face: 0 = up (north), 1 = right (east), 2 = down (south), 3 = left (west)
const ARROW = ['.......##.......', '......####......', '.....######.....', '....###..###....', '...###....###...', '.......##.......', '.......##.......', '.......##.......', '.......##.......', '.......##.......'];
function arrowAt(c, dir, col, ox = 0, oy = 3) {
	ARROW.forEach((row, ry) => [...row].forEach((ch, rx) => {
		if (ch !== '#') return;
		let x = rx, y = ry + oy;
		for (let k = 0; k < dir; k++) { const nx = 15 - y; y = x; x = nx; } // rotate 90 deg clockwise per step
		c.set(x + ox, y, col);
	}));
}
function pips(c, n, col) { for (let i = 0; i <= n; i++) { const x = 8 - n * 2 + i * 4 - 1; c.rect(x, 14, x + 1, 14, col); } }
// the floodgates: barred gold-and-prismarine (tides: teal glass slits, vault: gold), the secret one is plain dark prismarine
for (const [g, bar] of [['tides', TEAL_L], ['vault', GOLD_L]]) {
	const c = canvas(16, 16); prismarine(c, g === 'vault' ? [70, 90, 100] : PRIS, g === 'vault' ? [40, 50, 60] : PRIS_D);
	for (let x = 2; x < 16; x += 4) c.rect(x, 1, x + 1, 14, (xx, yy) => jit(yy % 5 === 0 ? bar : (g === 'vault' ? GOLD : GOLD_D), 10));
	c.rect(0, 7, 15, 8, (x, y) => jit(g === 'vault' ? GOLD_D : TEAL_D, 6));
	tex('floodgate_' + g, c);
}
// tide valve: a bronze wheel round a pointer; the pips at the bottom number the valve
for (let i = 0; i < 3; i++) for (let s = 0; s < 4; s++) {
	const c = canvas(16, 16); prismarine(c);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d > 5.6 && d < 7.2) c.set(x, y, jit((Math.floor(Math.atan2(y - 7.5, x - 7.5) * 4) % 2) ? GOLD : GOLD_D, 8)); }
	arrowAt(c, s, TEAL_L, 0, 3);
	pips(c, i, GOLD_L);
	tex(`tide_valve_${i}_${s}`, c);
}
{ const c = canvas(16, 16); prismarine(c); goldFrame(c); tex('tide_valve_side', c); }
// tide carving: an arrow cut into dark prismarine, filled with glowing teal; pips = which valve it speaks of
for (let i = 0; i < 3; i++) for (let s = 0; s < 4; s++) {
	const c = canvas(16, 16); prismarine(c, [52, 92, 86], [30, 60, 58]);
	arrowAt(c, s, GLOW, 0, 3);
	pips(c, i, GLOW);
	tex(`tide_carving_${i}_${s}`, c);
}
{ // flood sluice: a heavy grate over dark water
	const c = canvas(16, 16); c.rect(0, 0, 15, 15, (x, y) => jit([14, 40, 60], 10));
	c.rect(0, 0, 15, 15, (x, y) => (x % 4 === 0 || y % 4 === 0) ? jit(x % 4 === 0 && y % 4 === 0 ? GOLD : [90, 110, 110], 10) : null);
	tex('flood_sluice', c);
	const s = canvas(16, 16); prismarine(s); s.rect(0, 0, 15, 2, (x) => jit(GOLD_D, 8)); s.rect(5, 6, 10, 9, [14, 40, 60]); tex('flood_sluice_side', s);
}
{ // flood trigger: a cracked prismarine tile with a faint wave mark (a careful eye spots it)
	const c = canvas(16, 16); prismarine(c);
	for (let x = 3; x < 13; x++) c.set(x, 8 + Math.round(Math.sin(x * 0.9) * 1.2), shade(PRIS_D, 0.9));
	tex('flood_trigger', c);
}
for (const lit of [false, true]) { // sentry eye: a staring eye in a gold socket
	const c = canvas(16, 16); prismarine(c, [50, 80, 90], [26, 46, 56]);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const dx = (x - 7.5) / 6.5, dy = (y - 7.5) / 3.8, d = dx * dx + dy * dy;
		if (d < 1.2 && d >= 1) c.set(x, y, GOLD);
		else if (d < 1) { const r = Math.hypot(x - 7.5, y - 7.5); c.set(x, y, r < 1.2 ? BLACK : r < 3 ? (lit ? [255, 70, 60] : [60, 200, 190]) : PEARL); }
	}
	tex('sentry_eye' + (lit ? '_lit' : ''), c);
}
{ // breath coral: a glowing blue coral knot with bubbles
	const c = canvas(16, 16); c.rect(0, 0, 15, 15, (x, y) => jit(mix([40, 120, 200], [20, 60, 140], ((x * 5 + y * 3) % 7) / 7), 14));
	for (let k = 0; k < 9; k++) { const x = Math.floor(rnd() * 14) + 1, y = Math.floor(rnd() * 14) + 1; c.set(x, y, [210, 250, 255]); c.set(x + 1, y, [150, 220, 255]); }
	tex('breath_coral', c);
}
for (const sounded of [false, true]) { // the Sounding Conch: a pale spiral shell on pink coral
	const c = canvas(16, 16); c.rect(0, 0, 15, 15, (x, y) => jit(mix(CORAL, CORAL_D, ((x + y * 2) % 5) / 5), 12));
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const dx = x - 7.5, dy = y - 7.5, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
		if (r < 6) { const sp = (r - (a + Math.PI) * 0.9) % 2.4; c.set(x, y, sp < 0.8 && sp > -0.8 ? [200, 160, 140] : (sounded ? [190, 180, 170] : PEARL)); }
	}
	c.rect(6, 6, 9, 9, sounded ? [120, 110, 100] : [255, 210, 190]);
	tex('conch_switch' + (sounded ? '_sounded' : ''), c);
}
{ // vault seal: a gold door with a trident
	const c = canvas(16, 16); c.rect(0, 0, 15, 15, (x, y) => (x <= 1 || x >= 14 || y <= 1 || y >= 14) ? jit((x + y) % 4 ? GOLD : GOLD_L, 8) : jit(DEEP, 8));
	c.rect(7, 4, 8, 13, GOLD_L); c.rect(4, 4, 11, 5, GOLD_L); c.rect(4, 2, 4, 4, GOLD_L); c.rect(11, 2, 11, 4, GOLD_L); c.rect(7, 2, 8, 3, GOLD_L);
	tex('vault_seal_front', c);
	const s = canvas(16, 16); s.rect(0, 0, 15, 15, (x, y) => jit(y % 4 === 0 ? GOLD_D : GOLD, 8)); tex('vault_seal_side', s);
}

// ================================================================ models + blockstates
const BM = path.join(A, 'models/block/atlantis');
const model = (name, o) => json(path.join(BM, name + '.json'), o);
const t = n => 'projecthero:block/atlantis/' + n;
const ref = n => 'projecthero:block/atlantis/' + n;
const bs = (name, o) => json(path.join(A, 'blockstates', name + '.json'), o);
const itemModel = (name, parent) => json(path.join(A, 'models/item', name + '.json'), { parent });
const H = ['north', 'east', 'south', 'west'];
const YROT = { north: 0, east: 90, south: 180, west: 270 };
const cubeAll = (name, texName) => model(name, { parent: 'minecraft:block/cube_all', textures: { all: texName.includes(':') ? texName : t(texName) } });

cubeAll('floodgate_tides', 'floodgate_tides'); cubeAll('floodgate_vault', 'floodgate_vault'); cubeAll('floodgate_secret', 'minecraft:block/dark_prismarine');
bs('atlantean_floodgate', { variants: Object.fromEntries(['tides', 'vault', 'secret'].map(g => ['gate=' + g, { model: ref('floodgate_' + g) }])) });
itemModel('atlantean_floodgate', ref('floodgate_tides'));

const valveV = {}, carvingV = {};
for (let i = 0; i < 3; i++) for (let s = 0; s < 4; s++) {
	model(`tide_valve_${i}_${s}`, { parent: 'minecraft:block/orientable', textures: { front: t(`tide_valve_${i}_${s}`), side: t('tide_valve_side'), top: t('tide_valve_side') } });
	model(`tide_carving_${i}_${s}`, { parent: 'minecraft:block/orientable', textures: { front: t(`tide_carving_${i}_${s}`), side: 'minecraft:block/dark_prismarine', top: 'minecraft:block/dark_prismarine' } });
	for (const f of H) {
		carvingV[`facing=${f},index=${i},setting=${s}`] = { model: ref(`tide_carving_${i}_${s}`), y: YROT[f] };
		for (let g = 0; g < 4; g++) valveV[`facing=${f},index=${i},setting=${s},target=${g}`] = { model: ref(`tide_valve_${i}_${s}`), y: YROT[f] };
	}
}
bs('tide_valve', { variants: valveV }); itemModel('tide_valve', ref('tide_valve_0_0'));
bs('tide_carving', { variants: carvingV }); itemModel('tide_carving', ref('tide_carving_0_0'));

model('flood_sluice', { parent: 'minecraft:block/cube_bottom_top', textures: { top: t('flood_sluice'), bottom: t('flood_sluice'), side: t('flood_sluice_side') } });
bs('flood_sluice', { variants: { '': { model: ref('flood_sluice') } } }); itemModel('flood_sluice', ref('flood_sluice'));
cubeAll('flood_trigger', 'flood_trigger');
bs('flood_trigger', { variants: { '': { model: ref('flood_trigger') } } }); itemModel('flood_trigger', ref('flood_trigger'));
cubeAll('sentry_eye', 'sentry_eye'); cubeAll('sentry_eye_lit', 'sentry_eye_lit');
bs('sentry_eye', { variants: { 'lit=false': { model: ref('sentry_eye') }, 'lit=true': { model: ref('sentry_eye_lit') } } }); itemModel('sentry_eye', ref('sentry_eye'));
cubeAll('breath_coral', 'breath_coral');
bs('breath_coral', { variants: { '': { model: ref('breath_coral') } } }); itemModel('breath_coral', ref('breath_coral'));
cubeAll('conch_switch', 'conch_switch'); cubeAll('conch_switch_sounded', 'conch_switch_sounded');
bs('conch_switch', { variants: { 'sounded=false': { model: ref('conch_switch') }, 'sounded=true': { model: ref('conch_switch_sounded') } } }); itemModel('conch_switch', ref('conch_switch'));
model('atlantean_vault_seal', { parent: 'minecraft:block/orientable', textures: { front: t('vault_seal_front'), side: t('vault_seal_side'), top: t('vault_seal_side') } });
bs('atlantean_vault_seal', { variants: Object.fromEntries(H.map(f => [`facing=${f}`, { model: ref('atlantean_vault_seal'), y: YROT[f] }])) });
itemModel('atlantean_vault_seal', ref('atlantean_vault_seal'));

// ================================================================ the Crown of the Deep (a 3D crown worn on the head)
{
	const c = canvas(16, 16);
	c.rect(0, 0, 15, 15, (x, y) => jit((x + y) % 6 === 0 ? GOLD_L : mix(GOLD, GOLD_D, rnd() * 0.4), 8));
	tex('crown_gold', c);
	const g = canvas(16, 16); g.rect(0, 0, 15, 15, (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5); return d < 3 ? [230, 255, 250] : d < 6 ? jit(GLOW, 20) : jit(TEAL, 10); }); tex('crown_gem', g);
	const p = canvas(16, 16); p.rect(0, 0, 15, 15, (x, y) => jit(PEARL, 8)); tex('crown_pearl', p);
	// item icon (inventory sprite) too, so the crown reads well in tooltips/JEI
	const icon = canvas(16, 16);
	const m = ['................', '..#....#....#...', '..#...###...#...', '.###..#G#..###..', '.#P#..###..#P#..', '.###########.#..', '.##GG##GG##GG#..', '.#############..', '..###########...', '................'];
	m.forEach((row, y) => [...row].forEach((ch, x) => { if (ch === '#') icon.set(x, y + 3, (x + y) % 4 ? GOLD : GOLD_L); if (ch === 'G') icon.set(x, y + 3, GLOW); if (ch === 'P') icon.set(x, y + 3, PEARL); }));
	write(path.join(A, 'textures/item/atlantis/crown_of_the_deep.png'), icon.png());
	const all = n => ({ north: { texture: n }, south: { texture: n }, east: { texture: n }, west: { texture: n }, up: { texture: n }, down: { texture: n } });
	const els = [
		{ from: [0.5, 13, 0.5], to: [15.5, 15.5, 1.5], faces: all('#gold') },     // the band, four sides
		{ from: [0.5, 13, 14.5], to: [15.5, 15.5, 15.5], faces: all('#gold') },
		{ from: [0.5, 13, 1.5], to: [1.5, 15.5, 14.5], faces: all('#gold') },
		{ from: [14.5, 13, 1.5], to: [15.5, 15.5, 14.5], faces: all('#gold') },
		{ from: [7, 15.5, 0.2], to: [9, 20, 1.2], faces: all('#gold') },         // the front trident tine (tall)
		{ from: [3, 15.5, 0.2], to: [4.5, 18, 1.2], faces: all('#gold') },
		{ from: [11.5, 15.5, 0.2], to: [13, 18, 1.2], faces: all('#gold') },
		{ from: [7.2, 13.6, 0], to: [8.8, 15.2, 0.5], faces: all('#gem') },      // the sea-glass gem
		{ from: [3, 15.5, 14.8], to: [4.5, 17.5, 15.8], faces: all('#gold') },  // back points
		{ from: [11.5, 15.5, 14.8], to: [13, 17.5, 15.8], faces: all('#gold') },
		{ from: [0.2, 15.5, 7], to: [1.2, 18, 9], faces: all('#gold') },        // side points
		{ from: [14.8, 15.5, 7], to: [15.8, 18, 9], faces: all('#gold') },
		{ from: [3.2, 18, 0.4], to: [4.3, 19, 1], faces: all('#pearl') },
		{ from: [11.7, 18, 0.4], to: [12.8, 19, 1], faces: all('#pearl') },
	];
	json(path.join(A, 'models/item/crown_of_the_deep.json'), {
		parent: 'minecraft:block/block',
		textures: { particle: t('crown_gold'), gold: t('crown_gold'), gem: t('crown_gem'), pearl: t('crown_pearl') },
		elements: els,
		display: {
			head: { rotation: [0, 180, 0], translation: [0, -2.5, 0], scale: [1.07, 1.07, 1.07] },
			gui: { rotation: [24, 225, 0], translation: [0, -5.5, 0], scale: [0.85, 0.85, 0.85] },
			ground: { rotation: [0, 0, 0], translation: [0, -2, 0], scale: [0.4, 0.4, 0.4] },
			fixed: { rotation: [0, 180, 0], translation: [0, -5, 0], scale: [0.8, 0.8, 0.8] },
			thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, -1, 0], scale: [0.375, 0.375, 0.375] },
			firstperson_righthand: { rotation: [0, 45, 0], translation: [0, -2, 0], scale: [0.4, 0.4, 0.4] },
			firstperson_lefthand: { rotation: [0, 225, 0], translation: [0, -2, 0], scale: [0.4, 0.4, 0.4] },
		},
	});
}

// ================================================================ data
const lootEntity = (name, pools) => json(path.join(D, 'loot_table/entities', name + '.json'), { type: 'minecraft:entity', pools });
const item = (name, min, max) => ({ type: 'minecraft:item', name, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] });
const one = name => ({ type: 'minecraft:item', name });
const pool = (entries, cond) => ({ rolls: 1, entries, ...(cond ? { conditions: cond } : {}) });
const chance = c => [{ condition: 'minecraft:random_chance', chance: c }];
const killed = [{ condition: 'minecraft:killed_by_player' }];
lootEntity('atlantean_soldier', [
	pool([item('minecraft:prismarine_shard', 1, 3), item('minecraft:prismarine_crystals', 1, 2)], killed),
	pool([item('minecraft:gold_nugget', 2, 5)], chance(0.5)),
	pool([one('minecraft:nautilus_shell')], chance(0.05)),
]);
lootEntity('charybdis', [
	pool([one('projecthero:crown_of_the_deep')]),                  // guaranteed: the city's crown, torn from the beast
	pool([item('projecthero:celestial_core', 2, 3)]), pool([item('projecthero:vibranium_shard', 3, 5)]),
	pool([item('minecraft:experience_bottle', 6, 10)]), pool([one('minecraft:heart_of_the_sea')]),
	pool([item('minecraft:nautilus_shell', 2, 4)]), pool([item('minecraft:prismarine_crystals', 6, 12)]),
	pool([one('minecraft:trident')], chance(0.5)),
	pool([one('minecraft:enchanted_golden_apple')], chance(0.25)),
]);
json(path.join(D, 'loot_table/chests/atlantis_treasury.json'), {
	type: 'minecraft:chest',
	pools: [
		{ rolls: { type: 'minecraft:uniform', min: 4, max: 7 }, entries: [
			{ ...item('minecraft:gold_ingot', 3, 8), weight: 20 }, { ...item('minecraft:diamond', 1, 3), weight: 10 }, { ...item('minecraft:emerald', 2, 6), weight: 12 },
			{ ...item('minecraft:prismarine_crystals', 4, 10), weight: 12 }, { ...one('minecraft:nautilus_shell'), weight: 8 }, { ...item('minecraft:golden_apple', 1, 2), weight: 6 },
			{ ...one('minecraft:heart_of_the_sea'), weight: 2 }, { ...item('projecthero:vibranium_shard', 1, 2), weight: 5 },
		] },
		{ rolls: 1, entries: [{ type: 'minecraft:item', name: 'minecraft:trident', functions: [{ function: 'minecraft:enchant_randomly' }] }] },
	],
});
json(path.join(D, 'worldgen/structure/sunken_city.json'), { type: 'projecthero:sunken_city', biomes: '#projecthero:sunken_city_biomes', step: 'top_layer_modification', terrain_adaptation: 'none', spawn_overrides: {} });
json(path.join(D, 'worldgen/structure_set/sunken_city.json'), {
	structures: [{ structure: 'projecthero:sunken_city', weight: 1 }],
	placement: { type: 'minecraft:random_spread', salt: 1807601, spacing: 200, separation: 80, exclusion_zone: { other_set: 'minecraft:ocean_monuments', chunk_count: 5 } },
});
json(path.join(D, 'tags/worldgen/biome/sunken_city_biomes.json'), { replace: false, values: ['minecraft:deep_ocean', 'minecraft:deep_cold_ocean', 'minecraft:deep_lukewarm_ocean', 'minecraft:deep_frozen_ocean'] });
{
	const p = path.join(D, 'tags/worldgen/structure/locator/tier4.json');
	const tag = JSON.parse(fs.readFileSync(p, 'utf8'));
	if (!tag.values.includes('projecthero:sunken_city')) tag.values.push('projecthero:sunken_city');
	json(p, tag);
}
{ // the underwater-dungeon tag: its vaults roll the deep-sea bonus (UnderwaterVaults)
	const p = path.join(D, 'tags/worldgen/structure/underwater_dungeons.json');
	const tag = JSON.parse(fs.readFileSync(p, 'utf8'));
	if (!tag.values.some(v => (v.id || v) === 'projecthero:sunken_city')) tag.values.push({ id: 'projecthero:sunken_city', required: false });
	json(p, tag);
}
console.log('atlantis assets written');
