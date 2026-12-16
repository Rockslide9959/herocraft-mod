// v0.18.7 Mephisto, Lord of the Hell Gate (Hell Gate boss): GeckoLib model, two textures (mephisto / mephisto_true) with their
// glow masks, and every animation clip. Authored at full size in model pixels (16 px = 1 block): ~54 px = 3.4 blocks.
//   - geo/mephisto.geo.json: crimson skin, a widow's-peak of black hair, great swept-back horns, pointed ears, a black goatee,
//     burning eyes; a bare chest carved with contract runes under a leather harness; a high black collar with a crimson lining
//     and bone spikes; a long black cloak lined in crimson; spiked black pauldrons, black bracers with gold bands, clawed hands;
//     a hellfire orb in his left hand; a belt with a gold buckle over crimson tassets, black trousers, plate greaves, cloven
//     hooves; a long barbed tail (tail / tail2 / tail3).
//   - textures at 2 texels per model pixel, one atlas rect per face.
//   - animations: idle / walk + brand, chains, drain, summon, claw, rise, stagger, death -- contact frames match MephistoBoss's
//     tick constants (checked at the end).
// Usage (repo root): node scratchpad/v0187/gen_mephisto_v0187.js
const fs = require('fs');
const path = require('path');
const { encode } = require('../pngkit');

const ROOT = path.resolve(__dirname, '..', '..');
const A = path.join(ROOT, 'src/main/resources/assets/projecthero');
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 1) + '\n'); };

let seed = 66613;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));

// ================================================================ the model
const bones = [];
const bone = (name, parent, pivot) => { const b = { name, parent, pivot, cubes: [] }; bones.push(b); return b; };
const cube = (b, from, size, mat, opts = {}) => { b.cubes.push({ from, size, mat, ...opts }); };
const M = side => (a, w) => side > 0 ? a : -a - w;

bone('root', null, [0, 0, 0]);
// ---- legs: black trousers, plate greaves, cloven hooves
for (const side of [1, -1]) {
	const n = side > 0 ? 'right' : 'left';
	const lo = M(side);
	const leg = bone(`${n}_leg`, 'root', [side * 2.8, 21, 0]);
	cube(leg, [lo(0.6, 4.4), 12, -2.2], [4.4, 9.5, 4.4], 'trouser');
	cube(leg, [lo(0.8, 4), 3.5, -1.8], [4, 9, 4], 'trouser');
	cube(leg, [lo(0.6, 4.4), 5, -2.5], [4.4, 7, 0.8], 'plate');            // greave
	cube(leg, [lo(0.5, 4.6), 11.5, -2.6], [4.6, 2, 0.9], 'plate');         // knee cop
	cube(leg, [lo(0.5, 4.6), 0, -3.2], [4.6, 3.6, 5.4], 'hoof');
}
// ---- hips: belt, buckle, tassets, the tail
const hips = bone('hips', 'root', [0, 21, 0]);
cube(hips, [-5.4, 20, -3], [10.8, 2.4, 6], 'belt');
cube(hips, [-1.5, 20.1, -3.5], [3, 2.2, 0.6], 'gold');
cube(hips, [-4.8, 12.5, -3.3], [4.3, 7.5, 0.6], 'cloth_red');
cube(hips, [0.5, 12.5, -3.3], [4.3, 7.5, 0.6], 'cloth_red');
cube(hips, [-4.8, 11.5, 2.7], [9.6, 8.5, 0.6], 'cloth');
const tail = bone('tail', 'hips', [0, 16, 3]);
cube(tail, [-1, 15, 3], [2, 2, 6.5], 'skin');
const tail2 = bone('tail2', 'tail', [0, 16, 9.5]);
cube(tail2, [-0.75, 15.25, 9.5], [1.5, 1.5, 6], 'skin');
const tail3 = bone('tail3', 'tail2', [0, 16, 15.5]);
cube(tail3, [-0.5, 15.5, 15.5], [1, 1, 5], 'skin');
cube(tail3, [-1.3, 15.1, 20.2], [2.6, 1.8, 2.2], 'horn_tip');           // the barb
// ---- torso: rune-carved chest, harness, collar, cloak
const torso = bone('torso', 'hips', [0, 22, 0]);
cube(torso, [-5, 22, -2.8], [10, 12.5, 5.6], 'chest');
cube(torso, [-5.15, 26.5, -2.95], [10.3, 1.2, 5.9], 'leather');        // harness band
cube(torso, [-0.6, 26.4, -3.2], [1.2, 1.4, 0.4], 'gold');               // its ring
const collar = bone('collar', 'torso', [0, 34, 0]);
cube(collar, [-6.2, 33.5, 2], [12.4, 8.5, 1.2], 'collar');
cube(collar, [-6.8, 33.5, -2.4], [1.2, 7, 4.6], 'collar');
cube(collar, [5.6, 33.5, -2.4], [1.2, 7, 4.6], 'collar');
for (const x of [-5.4, -0.6, 4.2]) cube(collar, [x, 42, 2.1], [1.2, 2.8, 1], 'horn');
const cloak = bone('cloak', 'torso', [0, 34, 3.2]);
cube(cloak, [-6.6, 3, 3.2], [13.2, 31, 0.8], 'cloak');
cube(cloak, [-7, 32.6, 2.9], [14, 1.4, 1.2], 'gold');                   // the clasp chain
// ---- head: face, hair, ears, goatee, horns
const head = bone('head', 'torso', [0, 34.5, 0]);
cube(head, [-1.6, 34, -1.6], [3.2, 2.2, 3.2], 'skin');
cube(head, [-3.6, 36, -3.6], [7.2, 8.4, 7.2], 'face');
cube(head, [-3.8, 43.2, -3.8], [7.6, 1.6, 7.6], 'hair');
cube(head, [-3.8, 37.5, 3.2], [7.6, 6.5, 1], 'hair');
cube(head, [-1, 34.6, -4.3], [2, 2.6, 1.1], 'beard');
cube(head, [-4.6, 39.2, -0.6], [1, 2.6, 1.4], 'skin');
cube(head, [3.6, 39.2, -0.6], [1, 2.6, 1.4], 'skin');
const horns = bone('horns', 'head', [0, 43, 0]);
for (const side of [1, -1]) {
	const lo = M(side);
	cube(horns, [lo(2.6, 1.8), 43.6, -1.6], [1.8, 2.4, 1.8], 'horn');
	cube(horns, [lo(3.4, 1.6), 45.6, -0.6], [1.6, 2.6, 1.6], 'horn');
	cube(horns, [lo(4.0, 1.4), 47.8, 0.8], [1.4, 2.4, 1.4], 'horn');
	cube(horns, [lo(4.3, 1.2), 49.8, 2.6], [1.2, 2.0, 1.2], 'horn');
	cube(horns, [lo(4.3, 1.0), 51.4, 4.2], [1.0, 1.6, 1.0], 'horn_tip');
}
// ---- arms: pauldrons, skin, bracers, claws; the hellfire orb in the left hand
for (const side of [1, -1]) {
	const n = side > 0 ? 'right' : 'left';
	const lo = M(side);
	const arm = bone(`${n}_arm`, 'torso', [side * 6.4, 32.5, 0]);
	cube(arm, [lo(4.6, 5.2), 30.2, -3.1], [5.2, 4.2, 6.2], 'plate');
	cube(arm, [lo(6.6, 1.2), 34.4, -0.6], [1.2, 2.6, 1.2], 'horn');
	cube(arm, [lo(5.2, 3.8), 24.5, -1.9], [3.8, 6.5, 3.8], 'skin');
	const fore = bone(`${n}_forearm`, `${n}_arm`, [side * 7.1, 24.5, 0]);
	cube(fore, [lo(5.3, 3.6), 18.5, -1.8], [3.6, 6, 3.6], 'skin');
	cube(fore, [lo(5.1, 4), 19, -2], [4, 3.8, 4], 'bracer');
	cube(fore, [lo(5.4, 3.4), 15.8, -1.7], [3.4, 2.8, 3.4], 'hand');
	for (let k = 0; k < 3; k++) cube(fore, [lo(5.6 + k * 1.1, 0.6), 14.2, -1.6], [0.6, 1.8, 0.6], 'claw');
}
const orb = bone('hellfire', 'left_forearm', [-7.1, 13, -0.2]);
cube(orb, [-8.7, 11.4, -1.8], [3.2, 3.2, 3.2], 'orb');
cube(orb, [-8.2, 14.4, -1.3], [2.2, 1.6, 2.2], 'orb');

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
		c.uv[f] = r;
		rects.push(r);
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

// ---- painting
const SKIN = [176, 26, 22], SKIN_D = [110, 12, 12], SKIN_L = [222, 70, 46];
const BLACK = [20, 16, 20], BLACK_L = [52, 44, 52];
const CRIM = [140, 16, 26], CRIM_D = [80, 8, 16];
const GOLD = [224, 172, 52], GOLD_D = [140, 96, 24], GOLD_L = [255, 230, 140];
const IRON = [46, 42, 50], IRON_L = [96, 88, 100];
const BONE = [226, 214, 186], BONE_D = [140, 126, 100];
const LEATHER = [70, 40, 30], LEATHER_D = [40, 22, 18];
const FIRE = [255, 150, 40], FIRE_HOT = [255, 238, 160], EMBER = [210, 60, 14];
function painter(trueForm) {
	const tex = Buffer.alloc(TW * TH * 4);
	const glow = Buffer.alloc(TW * TH * 4);
	const put = (buf, x, y, c, a = 255) => { const i = (y * TW + x) * 4; buf[i] = c[0]; buf[i + 1] = c[1]; buf[i + 2] = c[2]; buf[i + 3] = a; };
	seed = 66613;
	for (const r of rects) {
		const { c, f, w, h, u, v } = r;
		const side = f !== 'up' && f !== 'down';
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const edge = x === 0 || y === 0 || x === w - 1 || y === h - 1;
			let col = [255, 0, 255], a = 255, g = null;
			const skin = () => {
				let s = mix(SKIN, SKIN_D, rnd() * 0.3 + (y / h) * 0.15);
				if ((x * 7 + y * 5) % 23 === 0) s = mix(s, SKIN_L, 0.4);
				if (trueForm && ((x * 3 + y * 7) % 19 === 0 || (x * 5 + y * 2) % 29 === 0)) { s = FIRE; g = mix(FIRE, FIRE_HOT, rnd()); } // cracks of hellfire
				return s;
			};
			switch (c.mat) {
				case 'skin': case 'hand': col = skin(); if (c.mat === 'hand' && f === 'down') col = SKIN_D; break;
				case 'chest': {
					col = skin();
					if (f === 'north') {
						// pectorals and abdominal ridges, and the contract runes burned across them
						const cx = (w - 1) / 2;
						if (Math.abs(x - cx) < 0.6 && y > h * 0.35) col = mix(col, SKIN_D, 0.5);
						if (y > h * 0.4 && y % 4 === 0 && Math.abs(x - cx) < w * 0.3) col = mix(col, SKIN_D, 0.4);
						if (y < h * 0.35 && y === Math.round(h * 0.33)) col = mix(col, SKIN_D, 0.5);
						const rune = ((x + y * 2) % 7 === 0 && y > 2 && y < h - 3 && Math.abs(x - cx) > 2) || (y === Math.round(h * 0.2) && x % 3 === 0);
						if (rune) { col = trueForm ? FIRE_HOT : EMBER; g = trueForm ? FIRE_HOT : FIRE; }
					}
					break;
				}
				case 'face': {
					col = skin();
					if (f === 'north') {
						const cx = (w - 1) / 2;
						const eyeRow = Math.round(h * 0.42);
						if (y <= 1 || (y <= 3 && Math.abs(x - cx) > 3 - y * 0.6)) col = mix(BLACK, BLACK_L, rnd() * 0.3); // widow's peak
						for (const ex of [cx - 3, cx + 3]) {
							const dx = x - ex, dy = y - eyeRow;
							if (dy === -1 && Math.abs(dx) <= 2) col = mix(SKIN_D, BLACK, 0.5);           // swept brows
							if (dy === -2 && Math.abs(dx - Math.sign(ex - cx) * 1) <= 1) col = mix(SKIN_D, BLACK, 0.6);
							if (dy === 0 && Math.abs(dx) <= 1.5) { col = trueForm ? FIRE_HOT : FIRE; g = trueForm ? [255, 255, 220] : FIRE_HOT; } // burning eyes
						}
						if (Math.abs(x - cx) <= 0.5 && y > eyeRow && y < eyeRow + 4) col = mix(SKIN_D, SKIN, 0.3); // nose
						if (y === eyeRow + 5 && Math.abs(x - cx) <= 3) col = Math.abs(x - cx) === 3 ? SKIN_D : [40, 6, 8]; // a thin cruel smile
						if (y === eyeRow + 4 && Math.abs(x - cx) === 3) col = SKIN_D;
						if (y >= eyeRow + 6 && Math.abs(x - cx) <= 1.5) col = mix(BLACK, BLACK_L, rnd() * 0.3); // chin beard
						if (y >= eyeRow + 4 && y <= eyeRow + 5 && Math.abs(x - cx) >= 1.5 && Math.abs(x - cx) <= 3.5 && y === eyeRow + 4 && Math.abs(x - cx) < 3) col = mix(BLACK, SKIN_D, 0.3); // moustache
					} else if (f === 'up') {
						col = mix(BLACK, BLACK_L, rnd() * 0.3);
					} else if (f === 'south') {
						col = y < h * 0.8 ? mix(BLACK, BLACK_L, rnd() * 0.3) : skin();
					} else if (side && y < h * 0.3) {
						col = mix(BLACK, BLACK_L, rnd() * 0.3);
					}
					break;
				}
				case 'hair': case 'beard': col = mix(BLACK, BLACK_L, rnd() * 0.4); if ((x + y) % 7 === 0) col = mix(col, CRIM_D, 0.5); break;
				case 'horn': {
					const t = c.from[1] > 42 ? Math.min(1, (c.from[1] - 43) / 8) : 0.3;
					col = mix(BONE, mix(BONE_D, BLACK, 0.5), t * 0.8 + rnd() * 0.2);
					if (side && y % 3 === 0) col = mix(col, BONE_D, 0.35);   // the ridged growth rings
					break;
				}
				case 'horn_tip': col = mix(BLACK, BLACK_L, rnd() * 0.4); if (trueForm && rnd() < 0.3) { col = EMBER; g = FIRE; } break;
				case 'trouser': col = mix(BLACK, BLACK_L, rnd() * 0.35); if (x % 4 === 0 && side) col = mix(col, BLACK, 0.4); break;
				case 'plate': col = mix(IRON, BLACK, rnd() * 0.4 + (edge ? 0 : 0.1)); if (edge) col = mix(CRIM, IRON_L, 0.3); if (side && y % 4 === 1 && x % 3 === 0) col = IRON_L; break;
				case 'hoof': col = mix(BLACK, BLACK_L, rnd() * 0.3); if (f === 'north' && Math.abs(x - (w - 1) / 2) < 0.6) col = [6, 4, 6]; if (side && y === 0) col = IRON_L; break;
				case 'belt': col = mix(LEATHER, LEATHER_D, rnd() * 0.4); if (y === 0 || y === h - 1) col = GOLD_D; break;
				case 'leather': col = mix(LEATHER, LEATHER_D, rnd() * 0.4); break;
				case 'gold': col = mix(GOLD, GOLD_D, rnd() * 0.3 + (edge ? 0.3 : 0)); if (rnd() < 0.05) col = GOLD_L; break;
				case 'cloth_red': col = mix(CRIM, CRIM_D, rnd() * 0.35); if (x === 0 || x === w - 1) col = GOLD_D; if (y === 0 && side) col = GOLD_D; if (y >= h - 2 && rnd() < 0.4) a = 0; break;
				case 'cloth': col = mix(BLACK, BLACK_L, rnd() * 0.3); if (y >= h - 2 && rnd() < 0.4) a = 0; break;
				case 'collar': {
					const inner = (f === 'north' && c.from[2] > 0) || (f === 'east' && c.from[0] < 0) || (f === 'west' && c.from[0] > 0);
					col = inner ? mix(CRIM, CRIM_D, rnd() * 0.3) : mix(BLACK, BLACK_L, rnd() * 0.3);
					if (y === 0 && side) col = GOLD;
					break;
				}
				case 'cloak': {
					if (f === 'north') col = mix(CRIM, CRIM_D, rnd() * 0.35);                                  // the lining
					else col = mix(BLACK, BLACK_L, rnd() * 0.3);
					if (side && (x <= 1 || x >= w - 2)) col = mix(CRIM, CRIM_D, 0.3);                             // crimson trim
					if (f === 'south' && (x * 5 + y * 3) % 47 === 0) col = mix(CRIM_D, BLACK, 0.3);              // faint sigils
					if (side) {
						const ragged = 6;
						if (y >= h - ragged && rnd() < (y - (h - ragged) + 1) / (ragged + 1)) a = 0;               // tattered hem
						if (trueForm && a && y >= h - ragged - 3 && y < h - ragged + 3 && rnd() < 0.35) { col = FIRE; g = FIRE; } // the hem burns
					}
					break;
				}
				case 'bracer': col = mix(BLACK, BLACK_L, rnd() * 0.3); if (y === 1 || y === h - 2) col = mix(GOLD, GOLD_D, rnd() * 0.3); break;
				case 'claw': col = mix(BONE, BLACK, 0.2 + y / h * 0.6); break;
				case 'orb': col = mix(FIRE_HOT, FIRE, rnd()); if (rnd() < 0.2) col = EMBER; g = trueForm ? mix(FIRE_HOT, [255, 255, 255], 0.3) : col; if (c.size[1] < 2 && rnd() < 0.4) a = 0; break;
			}
			put(tex, u + x, v + y, col, a);
			if (g && a) put(glow, u + x, v + y, g);
		}
	}
	return { tex, glow };
}
fs.mkdirSync(path.join(A, 'textures/entity'), { recursive: true });
for (const [name, trueForm] of [['mephisto', false], ['mephisto_true', true]]) {
	const { tex, glow } = painter(trueForm);
	fs.writeFileSync(path.join(A, 'textures/entity', name + '.png'), encode(TW, TH, tex));
	fs.writeFileSync(path.join(A, 'textures/entity', name + '_glowmask.png'), encode(TW, TH, glow));
}

// ---- geo json
const round = n => Math.round(n * 1000) / 1000;
{
	const seen = new Set();
	for (const b of bones) {
		if (b.parent && !seen.has(b.parent)) throw new Error(`bone ${b.name}: parent ${b.parent} not declared first`);
		seen.add(b.name);
	}
}
json(path.join(A, 'geo/mephisto.geo.json'), {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.mephisto', texture_width: TW, texture_height: TH, visible_bounds_width: 4, visible_bounds_height: 5, visible_bounds_offset: [0, 2, 0] },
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
console.log(`geo: ${bones.length} bones, ${bones.reduce((n, b) => n + b.cubes.length, 0)} cubes, texture ${TW}x${TH}`);

// ================================================================ animations
// Convention: a NEGATIVE X angle swings an arm's / leg's free end forward. The tail hangs back (+z) from the hips.
const REST = {
	root: [0, 0, 0], hips: [0, 0, 0], torso: [0, 0, 0], head: [0, 0, 0], cloak: [5, 0, 0],
	right_arm: [-8, 0, 6], right_forearm: [-22, 0, 0], left_arm: [-14, 0, -6], left_forearm: [-48, 0, 0],
	right_leg: [0, 0, 0], left_leg: [0, 0, 0], tail: [-18, 0, 0], tail2: [12, 0, 0], tail3: [14, 0, 0], orb_s: [1, 1, 1],
};
const TRACKS = Object.keys(REST);
const pose = (o = {}) => {
	const p = {};
	for (const k of TRACKS) p[k] = o[k] !== undefined ? (typeof o[k] === 'number' ? [o[k], 0, 0] : o[k]) : REST[k];
	if (typeof o.orb_s === 'number') p.orb_s = [o.orb_s, o.orb_s, o.orb_s];
	return p;
};
const R = pose();
const animations = {};
const kf = entries => { const out = {}; for (const [t, v, e] of entries) { const r = v.map(n => Math.round(n * 1000) / 1000); out[t.toFixed(2)] = e ? { vector: r, easing: e } : r; } return out; };
function clip(name, length, loop, frames) {
	const bonesOut = {};
	for (const track of TRACKS) {
		const entries = frames.map(([t, p, e]) => [t, p[track], e]);
		const def = track.endsWith('_s') ? 1 : 0;
		if (entries.every(([, v]) => v.every((n, i) => n === entries[0][1][i])) && entries[0][1].every(n => n === def) && !REST[track].some(n => n !== def)) continue;
		const boneName = track === 'orb_s' ? 'hellfire' : track;
		const channel = track === 'root' ? 'position' : track.endsWith('_s') ? 'scale' : 'rotation';
		bonesOut[boneName] = bonesOut[boneName] || {};
		bonesOut[boneName][channel] = kf(entries);
	}
	const a = { animation_length: length, bones: bonesOut };
	if (loop === true) a.loop = true; else if (loop === 'hold') a.loop = 'hold_on_last_frame';
	animations['animation.mephisto.' + name] = a;
}
const sec = ticks => ticks / 20;
const TAIL = (y, x = 0) => ({ tail: [-18 + x, y, 0], tail2: [12, y * 0.8, 0], tail3: [14, y * 0.6, 0] });

clip('idle', 3.0, true, [
	[0, pose({ ...TAIL(-14) })],
	[1.5, pose({ torso: -2, head: 3, cloak: 8, left_forearm: -54, root: [0, 0.4, 0], orb_s: 1.25, ...TAIL(14, -4) }), 'easeinoutsine'],
	[3.0, pose({ ...TAIL(-14) }), 'easeinoutsine'],
]);
clip('walk', 1.4, true, [
	[0, pose({ right_leg: -24, left_leg: 24, right_arm: [16, 0, 6], cloak: 14, ...TAIL(-10) })],
	[0.35, pose({ root: [0, 0.8, 0], cloak: 18, ...TAIL(0) })],
	[0.7, pose({ right_leg: 24, left_leg: -24, right_arm: [-26, 0, 6], cloak: 14, ...TAIL(10) })],
	[1.05, pose({ root: [0, 0.8, 0], cloak: 18, ...TAIL(0) })],
	[1.4, pose({ right_leg: -24, left_leg: 24, right_arm: [16, 0, 6], cloak: 14, ...TAIL(-10) })],
]);

const T = { brand: [34, 24], chains: [30, 16], drain: [60, 10], summon: [40, 30], claw: [18, 10], rise: [50, 30] };
// Hellfire Brand: the right hand raised, palm up, gathering fire; at 1.2 s it is clenched and driven down
clip('brand', sec(T.brand[0]), false, [
	[0, R],
	[0.5, pose({ torso: -8, head: -10, right_arm: [-165, 0, 14], right_forearm: -16, left_arm: [-40, 0, -24], left_forearm: -70, orb_s: 1.6, cloak: 14, ...TAIL(20, -10) }), 'easeoutquad'],
	[sec(T.brand[1]) - 0.1, pose({ torso: -12, head: -14, right_arm: [-176, 0, 10], right_forearm: -6, left_arm: [-46, 0, -26], left_forearm: -76, orb_s: 2.0, cloak: 18, root: [0, 1.0, 0], ...TAIL(28, -14) })],
	[sec(T.brand[1]), pose({ torso: 22, head: 12, right_arm: [-30, 0, 10], right_forearm: -30, left_arm: [-20, 0, -14], orb_s: 1.2, root: [0, -1.6, 0], ...TAIL(-20, 10) }), 'easeinquad'],
	[sec(T.brand[0]), R, 'easeinoutsine'],
]);
// Chains of Damnation: both hands drawn back, then flung forward at 0.8 s
clip('chains', sec(T.chains[0]), false, [
	[0, R],
	[sec(T.chains[1]) - 0.2, pose({ torso: -10, right_arm: [30, 20, 30], right_forearm: -50, left_arm: [30, -20, -30], left_forearm: -50, cloak: 12, ...TAIL(10) }), 'easeoutquad'],
	[sec(T.chains[1]), pose({ torso: 16, head: 6, right_arm: [-95, -14, 10], right_forearm: -4, left_arm: [-95, 14, -10], left_forearm: -4, cloak: 2, ...TAIL(-12, 8) }), 'easeinquad'],
	[sec(T.chains[1]) + 0.4, pose({ torso: 12, right_arm: [-80, -10, 10], right_forearm: -10, left_arm: [-80, 10, -10], left_forearm: -10 })],
	[sec(T.chains[0]), R, 'easeinoutsine'],
]);
// Soul Drain: arms spread wide, palms out, head thrown back, held for the channel, the orb throbbing
clip('drain', sec(T.drain[0]), false, [
	[0, R],
	[sec(T.drain[1]), pose({ torso: -10, head: -22, right_arm: [-70, 0, 70], right_forearm: -10, left_arm: [-70, 0, -70], left_forearm: -10, cloak: 20, orb_s: 1.5, root: [0, 1.2, 0], ...TAIL(0, -12) }), 'easeoutquad'],
	[1.5, pose({ torso: -12, head: -24, right_arm: [-74, 0, 74], right_forearm: -6, left_arm: [-74, 0, -74], left_forearm: -6, cloak: 24, orb_s: 2.1, root: [0, 1.6, 0], ...TAIL(14, -14) }), 'easeinoutsine'],
	[sec(T.drain[0]) - 0.4, pose({ torso: -10, head: -22, right_arm: [-70, 0, 70], right_forearm: -10, left_arm: [-70, 0, -70], left_forearm: -10, cloak: 20, orb_s: 1.5, root: [0, 1.2, 0], ...TAIL(-14, -12) }), 'easeinoutsine'],
	[sec(T.drain[0]), R, 'easeinoutsine'],
]);
// Summon the Damned: both arms up, claws spread, then swept down at 1.5 s as they claw out of the floor
clip('summon', sec(T.summon[0]), false, [
	[0, R],
	[0.6, pose({ torso: -12, head: -16, right_arm: [-150, 0, 32], right_forearm: -14, left_arm: [-150, 0, -32], left_forearm: -14, cloak: 20, orb_s: 1.8, ...TAIL(20, -10) }), 'easeoutquad'],
	[sec(T.summon[1]) - 0.1, pose({ torso: -16, head: -20, right_arm: [-165, 0, 38], right_forearm: -8, left_arm: [-165, 0, -38], left_forearm: -8, cloak: 24, root: [0, 0.8, 0], orb_s: 2.2 })],
	[sec(T.summon[1]), pose({ torso: 18, head: 8, right_arm: [-30, 0, 40], right_forearm: -20, left_arm: [-30, 0, -40], left_forearm: -20, cloak: 4, root: [0, -1.2, 0], ...TAIL(-20, 10) }), 'easeinquad'],
	[sec(T.summon[0]), R, 'easeinoutsine'],
]);
// Claw: a backhand rake with the right hand at 0.5 s
clip('claw', sec(T.claw[0]), false, [
	[0, R],
	[sec(T.claw[1]) - 0.15, pose({ torso: -8, right_arm: [-120, 40, 50], right_forearm: -30, ...TAIL(20) }), 'easeoutquad'],
	[sec(T.claw[1]), pose({ torso: 16, right_arm: [-60, -45, -10], right_forearm: -6, ...TAIL(-20) }), 'easeinquad'],
	[sec(T.claw[0]), R, 'easeinoutsine'],
]);
// True Form: hunched, gathering, then thrown upright arms wide at 1.5 s in a burst of hellfire
clip('rise', sec(T.rise[0]), false, [
	[0, R],
	[0.6, pose({ torso: 28, head: 18, right_arm: [10, 0, 24], left_arm: [10, 0, -24], right_forearm: -70, left_forearm: -70, root: [0, -2.0, 0], cloak: 0, orb_s: 0.6, ...TAIL(0, 20) }), 'easeoutquad'],
	[sec(T.rise[1]) - 0.05, pose({ torso: 34, head: 22, right_arm: [16, 0, 26], left_arm: [16, 0, -26], right_forearm: -80, left_forearm: -80, root: [0, -2.6, 0], orb_s: 0.4, ...TAIL(0, 24) })],
	[sec(T.rise[1]) + 0.1, pose({ torso: -24, head: -28, right_arm: [-70, 0, 95], left_arm: [-70, 0, -95], right_forearm: -6, left_forearm: -6, cloak: 34, root: [0, 1.4, 0], orb_s: 2.6, ...TAIL(30, -20) }), 'easeoutquad'],
	[sec(T.rise[0]) - 0.3, pose({ torso: -18, head: -22, right_arm: [-60, 0, 85], left_arm: [-60, 0, -85], right_forearm: -10, left_forearm: -10, cloak: 26, orb_s: 2.0 })],
	[sec(T.rise[0]), R, 'easeinoutsine'],
]);
// Stagger: reeling, down on one knee, a hand to the floor
clip('stagger', 2.5, false, [
	[0, R],
	[0.4, pose({ torso: 32, head: 22, right_leg: -80, left_leg: 10, right_arm: [-20, 0, 10], left_arm: [-50, 0, -20], left_forearm: -10, root: [0, -5, 0], orb_s: 0.6, ...TAIL(0, 10) }), 'easeoutbounce'],
	[2.0, pose({ torso: 28, head: 18, right_leg: -80, left_leg: 10, right_arm: [-20, 0, 10], left_arm: [-50, 0, -20], left_forearm: -10, root: [0, -5, 0], orb_s: 0.6 })],
	[2.5, R, 'easeinoutsine'],
]);
// Death: sinks to his knees, the orb gutters out, he slumps forward into the floor's fire
clip('death', 3.0, 'hold', [
	[0, R],
	[0.8, pose({ torso: 20, head: 24, right_leg: -90, left_leg: -90, right_arm: [10, 0, 20], left_arm: [10, 0, -20], root: [0, -8, 0], orb_s: 0.5, ...TAIL(0, 20) }), 'easeoutquad'],
	[2.2, pose({ torso: 50, head: 40, right_leg: -90, left_leg: -90, right_arm: [30, 0, 30], left_arm: [30, 0, -30], cloak: 40, root: [0, -10, 0], orb_s: 0.2 })],
	[3.0, pose({ torso: 80, head: 50, right_leg: -90, left_leg: -90, right_arm: [40, 0, 40], left_arm: [40, 0, -40], cloak: 60, root: [0, -14, 0], orb_s: 0.01 })],
]);
json(path.join(A, 'animations/mephisto.animation.json'), { format_version: '1.8.0', animations });
const BOSS = fs.readFileSync(path.join(ROOT, 'src/main/java/com/projecthero/mod/hellgate/entity/MephistoBoss.java'), 'utf8');
const constant = n => +(BOSS.match(new RegExp(`int ${n} = (\\d+);`)) || [])[1];
const checks = [['BRAND_WINDUP', T.brand[1]], ['BRAND_TICKS', T.brand[0]], ['CHAINS_WINDUP', T.chains[1]], ['CHAINS_TICKS', T.chains[0]],
	['DRAIN_WINDUP', T.drain[1]], ['DRAIN_TICKS', T.drain[0]], ['SUMMON_WINDUP', T.summon[1]], ['SUMMON_TICKS', T.summon[0]],
	['CLAW_WINDUP', T.claw[1]], ['CLAW_TICKS', T.claw[0]], ['RISE_SNAP', T.rise[1]], ['RISE_TICKS', T.rise[0]]];
for (const [n, v] of checks) if (constant(n) !== v) throw new Error(`${n} = ${constant(n)} in MephistoBoss but the clip uses ${v}`);
console.log(`animations: ${Object.keys(animations).length} clips, timings match MephistoBoss`);
