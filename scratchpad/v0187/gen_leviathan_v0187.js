// v0.18.7 Leviathan's Graveyard (underwater Tier 4 dungeon): every asset and data file.
//   - skins (64x64, base + overlay): drowned cultist, bone-mask cultist, tide priest -> textures/entity/leviathan/
//   - the Bone Leviathan: geo model (authored at full size, ~10.5 blocks), two textures (teal heart / red heart) with glow
//     masks, every animation clip (timings checked against BoneLeviathanBoss at the end)
//   - blocks: glow_node (lit / unlit), bone_seal, riptide_vent, reliquary_seal (+ item models); the relic's item texture
//   - loot tables, worldgen structure / structure_set / biome tag, the Locator tier4 tag and underwater_dungeons tag
// Usage (repo root): node scratchpad/v0187/gen_leviathan_v0187.js
const fs = require('fs');
const path = require('path');
const { encode } = require('../pngkit');

const ROOT = path.resolve(__dirname, '..', '..');
const A = path.join(ROOT, 'src/main/resources/assets/projecthero');
const D = path.join(ROOT, 'src/main/resources/data/projecthero');
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };
const png = (p, w, h, buf) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, encode(w, h, buf)); };

let seed = 90210;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const jit = (c, n) => { const d = (rnd() - 0.5) * n; return c.map(v => clamp(v + d)); };

// ---- palette
const BONE = [222, 212, 186], BONE_D = [160, 146, 116], BONE_DD = [96, 84, 66], IVORY = [240, 234, 214];
const SKIN = [128, 150, 138], SKIN_D = [86, 106, 98], BARN = [182, 176, 160];
const KELP = [46, 92, 52], KELP_D = [24, 56, 34], KELP_L = [92, 140, 70];
const TEAL = [63, 224, 200], TEAL_HOT = [190, 255, 244], TEAL_D = [20, 96, 100];
const NAVY = [24, 36, 70], NAVY_D = [12, 18, 40], CORAL = [226, 86, 96], CORAL_L = [250, 150, 150];
const HEART = [210, 40, 60], HEART_HOT = [255, 170, 150], PEARL = [236, 236, 244], ROPE = [130, 104, 70];

// ================================================================ skins
function skin(name, paint) {
	const W = 64, buf = Buffer.alloc(W * W * 4);
	const put = (x, y, c, a = 255) => { const i = (y * W + x) * 4; buf[i] = c[0]; buf[i + 1] = c[1]; buf[i + 2] = c[2]; buf[i + 3] = a; };
	// a box net at (u, v) of w x h x d; f(part, face, x, y, fw, fh) -> [colour, alpha] or null
	const box = (part, u, v, w, h, d, overlay) => {
		const faces = { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] };
		for (const [face, [fx, fy, fw, fh]] of Object.entries(faces)) {
			for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
				const r = paint(part, face, x, y, fw, fh, overlay);
				if (r) put(fx + x, fy + y, r[0], r[1] === undefined ? 255 : r[1]);
			}
		}
	};
	seed = 777 + name.length * 31;
	box('head', 0, 0, 8, 8, 8, false); box('body', 16, 16, 8, 12, 4, false);
	box('rarm', 40, 16, 4, 12, 4, false); box('larm', 32, 48, 4, 12, 4, false);
	box('rleg', 0, 16, 4, 12, 4, false); box('lleg', 16, 48, 4, 12, 4, false);
	box('head', 32, 0, 8, 8, 8, true); box('body', 16, 32, 8, 12, 4, true);
	box('rarm', 40, 32, 4, 12, 4, true); box('larm', 48, 48, 4, 12, 4, true);
	box('rleg', 0, 32, 4, 12, 4, true); box('lleg', 0, 48, 4, 12, 4, true);
	png(path.join(A, 'textures/entity/leviathan', name + '.png'), W, W, buf);
}
const drownedSkin = () => { let c = mix(SKIN, SKIN_D, rnd() * 0.35); if (rnd() < 0.06) c = BARN; if (rnd() < 0.04) c = [70, 90, 80]; return c; };
// the drowned face: sunken cheeks, glowing teal eyes, a slack mouth
function face(x, y) {
	if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) return (x === 2 || x === 5) ? TEAL_HOT : TEAL;
	if (y === 2 && x >= 1 && x <= 6 && x !== 3 && x !== 4) return SKIN_D;
	if (y === 6 && x >= 2 && x <= 5) return [40, 50, 48];
	if (y === 5 && (x === 1 || x === 6)) return SKIN_D;
	return null;
}
skin('cultist_a', (part, f, x, y, w, h, ov) => {
	if (!ov) {
		if (part === 'head') { const fc = f === 'front' && face(x, y); return [fc || drownedSkin()]; }
		if (part === 'body') { let c = mix(KELP, KELP_D, rnd() * 0.5); if (y === 8) c = ROPE; if (rnd() < 0.05) c = KELP_L; return [c]; }
		if (part === 'rarm' || part === 'larm') { let c = drownedSkin(); if (y === 3 || y === 8) c = KELP_D; return [c]; }
		let c = mix(KELP_D, [16, 30, 22], rnd() * 0.5); if ((x + y) % 4 === 0) c = KELP; return [c];
	}
	if (part === 'head') { // the kelp hood, face open
		if (f === 'front') return (y < 2 || x === 0 || x === 7) ? [mix(KELP, KELP_D, rnd() * 0.5)] : null;
		if (f === 'bottom') return null;
		return [mix(KELP, KELP_D, rnd() * 0.6)];
	}
	if (part === 'body') { if (y >= h - 3 && rnd() < 0.5) return null; return (f === 'front' && x >= 3 && x <= 4) ? null : [mix(KELP_D, KELP, rnd() * 0.4)]; } // robe, ragged hem
	if (part === 'rleg' || part === 'lleg') return y < 6 ? [mix(KELP, KELP_D, rnd() * 0.5), y > 3 && rnd() < 0.4 ? 0 : 255] : null; // robe skirt
	return (y > 8 && rnd() < 0.5) ? [mix(KELP_L, KELP, rnd())] : null; // trailing kelp on the arms
});
skin('bonemask', (part, f, x, y, w, h, ov) => {
	if (!ov) {
		if (part === 'head') return [drownedSkin()];
		if (part === 'body' || part === 'rleg' || part === 'lleg') { let c = mix(NAVY_D, [8, 10, 20], rnd() * 0.5); if (part === 'body' && y === 10) c = ROPE; return [c]; }
		return [drownedSkin()];
	}
	if (part === 'head') { // a Leviathan-tooth mask
		if (f === 'front') {
			if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) return [x === 2 || x === 5 ? TEAL_HOT : [20, 20, 24]];
			if (y >= 6 && x % 2 === 0) return [IVORY];
			if (y === 6 || y === 7) return [[30, 28, 26]];
			return [mix(BONE, BONE_D, rnd() * 0.35 + (y === 0 ? 0.3 : 0))];
		}
		if (f === 'top') return [mix(BONE, BONE_D, rnd() * 0.4)];
		if (f === 'bottom') return null;
		return y < 5 ? [mix(BONE, BONE_D, rnd() * 0.4)] : (rnd() < 0.5 ? [KELP_D] : null);
	}
	if (part === 'body') { // rib-bone armour
		if ((f === 'front' || f === 'back') && y % 3 === 1 && y < 10) return [mix(IVORY, BONE_D, (Math.abs(x - 3.5) / 4) * 0.6)];
		if (f === 'front' && x >= 3 && x <= 4 && y < 11) return [BONE_D];
		return null;
	}
	if (part === 'rarm' || part === 'larm') return (y >= 6 && y <= 10) ? [y % 2 ? BONE : BONE_D] : (y < 3 ? [mix(BONE, BONE_D, rnd() * 0.4)] : null);
	return (y >= 4 && y <= 8 && f !== 'top' && f !== 'bottom') ? [y % 2 ? BONE : BONE_D] : null;
});
skin('tide_priest', (part, f, x, y, w, h, ov) => {
	if (!ov) {
		if (part === 'head') { const fc = f === 'front' && face(x, y); return [fc || drownedSkin()]; }
		if (part === 'body') { let c = mix(NAVY, NAVY_D, rnd() * 0.4); if (f === 'front' && (x === 3 || x === 4)) c = TEAL_D; if (f === 'front' && y === 1 && x % 2 === 0) c = PEARL; if (y === 7) c = CORAL; return [c]; }
		if (part === 'rarm' || part === 'larm') { let c = mix(NAVY, NAVY_D, rnd() * 0.4); if (y >= 10) c = drownedSkin(); if (y === 9) c = TEAL_D; return [c]; }
		let c = mix(NAVY, NAVY_D, rnd() * 0.4); if (x === 0 && f === 'front') c = TEAL_D; return [c];
	}
	if (part === 'head') { // a coral crown
		if (f === 'top') return (x + y) % 3 === 0 ? [CORAL_L] : [CORAL];
		if (f === 'bottom') return null;
		if (y <= 1) return (x % 2 === 0 || y === 1) ? [y === 0 ? CORAL_L : CORAL] : null;
		if (y === 2) return [PEARL];
		return null;
	}
	if (part === 'body') { if (y >= h - 2 && rnd() < 0.4) return null; if (f === 'front' && y >= 7 && y <= 8) return [CORAL]; return y > 8 ? [mix(NAVY, TEAL_D, rnd() * 0.3)] : null; }
	if (part === 'rleg' || part === 'lleg') return y < 9 ? [mix(NAVY, NAVY_D, rnd() * 0.4), y > 6 && rnd() < 0.4 ? 0 : 255] : null;
	return (y === 8) ? [TEAL] : null;
});

// ================================================================ the Bone Leviathan
const bones = [];
const bone = (name, parent, pivot) => { const b = { name, parent, pivot, cubes: [] }; bones.push(b); return b; };
const cube = (b, from, size, mat, opts = {}) => { b.cubes.push({ from, size, mat, ...opts }); };

bone('root', null, [0, 0, 0]);
// the submerged chest cage: a spine column at the back, ribs curving round, the heart inside
const cage = bone('cage', 'root', [0, 8, 0]);
cube(cage, [-5, 0, 6], [10, 76, 10], 'bone');                                  // the spine column
for (let k = 0; k < 6; k++) {
	const y = 10 + k * 11;
	cube(cage, [-5, y + 3, 4], [10, 4, 3], 'bonedark');                         // vertebra lip
	for (const s of [1, -1]) {
		const lo = (a, w) => s > 0 ? a : -a - w;
		cube(cage, [lo(5, 13), y, 6], [13, 4, 4], 'bone');                       // the rib's back run
		cube(cage, [lo(16, 5), y - 1, -8], [5, 4, 16], 'bone');                  // round the side
		cube(cage, [lo(8, 9), y - 2, -13], [9, 4, 5], 'bone');                   // toward the front (open in the middle)
		if (k % 2 === 0) cube(cage, [lo(14, 2), y - 12, -10], [2, 12, 2], 'kelp'); // kelp hanging off the ribs
	}
	cube(cage, [-2, y - 1, -14], [4, 3, 3], 'bonedark');                         // the sternum pieces
}
cube(cage, [-4, 74, 4], [8, 8, 12], 'bone');                                   // the top of the cage
const heart = bone('heart', 'cage', [0, 46, 0]);
cube(heart, [-7, 38, -7], [14, 16, 13], 'heart');
cube(heart, [-3, 53, -3], [6, 6, 5], 'heart');                                 // the aorta
cube(heart, [-10, 44, -2], [3, 3, 3], 'heart');                                // arteries into the ribs
cube(heart, [7, 42, -3], [3, 3, 3], 'heart');
for (const s of [1, -1]) {
	const n = s > 0 ? 'r' : 'l';
	const fl = bone(`flipper_${n}`, 'cage', [s * 20, 66, -2]);
	const lo = (a, w) => s > 0 ? a : -a - w;
	cube(fl, [lo(20, 22), 63, -5], [22, 6, 7], 'bone');                          // the arm
	for (let f = 0; f < 4; f++) cube(fl, [lo(40, 14), 52 + f * 4, -10 + f * 5], [14, 3, 3], f % 2 ? 'bonedark' : 'bone'); // the fingers
	cube(fl, [lo(38, 18), 54, -9], [18, 14, 1], 'fin');                          // the webbing
}
// eight neck vertebrae, each a pivot so the neck can arch
let parent = 'cage', y0 = 84;
for (let i = 1; i <= 8; i++) {
	const nb = bone(`neck${i}`, parent, [0, y0, 4]);
	const w = 13 - i * 0.6;
	cube(nb, [-w / 2, y0, -w / 2 + 3], [w, 9, w], 'bone');                      // the centrum
	cube(nb, [-w / 2 - 1, y0 + 8, -w / 2 + 2], [w + 2, 2, w + 2], 'bonedark');    // the joint
	cube(nb, [-1.5, y0 + 2, w / 2 + 3], [3, 6, 7 - i * 0.4], 'bone');           // the spinous process (back)
	cube(nb, [w / 2, y0 + 3, 1], [5, 3, 4], 'bone');                            // the side processes
	cube(nb, [-w / 2 - 5, y0 + 3, 1], [5, 3, 4], 'bone');
	cube(nb, [-0.5, y0 + 4, w / 2 + 2.6], [1, 2, 0.6], 'rune');                 // a glowing rune scar
	parent = `neck${i}`; y0 += 10;
}
// the head: a horned skull with a long snout and a hinged lower jaw
const head = bone('head', 'neck8', [0, y0, 2]);
cube(head, [-12, y0, -12], [24, 20, 26], 'skull');                            // the cranium
cube(head, [-9, y0 + 4, -38], [18, 11, 26], 'skull');                          // the snout (upper jaw)
cube(head, [-6, y0 + 13, -34], [12, 4, 20], 'skulldark');                       // the brow ridge running down the snout
for (const s of [1, -1]) {
	const lo = (a, w) => s > 0 ? a : -a - w;
	cube(head, [lo(7, 6), y0 + 11, -13], [6, 6, 2], 'eye');                    // the eye fires in their sockets
	cube(head, [lo(6, 8), y0 + 10, -13.5], [8, 1, 3], 'skulldark');            // the socket's brow
	for (let t = 0; t < 6; t++) cube(head, [lo(7.5, 1.5), y0 + 1, -36 + t * 4], [1.5, 4, 1.5], 'tooth'); // upper teeth
	const horn = bone(`horn_${s > 0 ? 'r' : 'l'}`, 'head', [s * 10, y0 + 18, 6]);
	cube(horn, [lo(8, 5), y0 + 18, 4], [5, 5, 10], 'horn');
	cube(horn, [lo(9, 4), y0 + 21, 13], [4, 4, 9], 'horn');
	cube(horn, [lo(10, 3), y0 + 24, 21], [3, 3, 8], 'horn');
}
cube(head, [-2, y0 + 15, -37], [4, 2, 4], 'skulldark');                         // the nostril ridge
const jaw = bone('jaw', 'head', [0, y0 + 4, 2]);
cube(jaw, [-9, y0 - 2, -36], [18, 6, 30], 'skull');                            // the lower jaw
for (const s of [1, -1]) {
	const lo = (a, w) => s > 0 ? a : -a - w;
	for (let t = 0; t < 6; t++) cube(jaw, [lo(7.5, 1.5), y0 + 4, -35 + t * 4], [1.5, 3.5, 1.5], 'tooth');
}
cube(jaw, [-4, y0 - 1, -37], [8, 4, 3], 'tooth');                              // the jutting front fangs

// ---- atlas
const DENS = 1;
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
function paintBoss(rage) {
	const tex = Buffer.alloc(TW * TH * 4), glow = Buffer.alloc(TW * TH * 4);
	const put = (buf, x, y, c, a = 255) => { const i = (y * TW + x) * 4; buf[i] = c[0]; buf[i + 1] = c[1]; buf[i + 2] = c[2]; buf[i + 3] = a; };
	const HOT = rage ? HEART_HOT : TEAL_HOT, GL = rage ? HEART : TEAL;
	seed = 4242;
	for (const r of rects) {
		const { c, f, w, h, u, v } = r;
		const side = f !== 'up' && f !== 'down';
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const edge = x === 0 || y === 0 || x === w - 1 || y === h - 1;
			let col = [255, 0, 255], a = 255, g = null;
			switch (c.mat) {
				case 'bone': case 'skull': {
					col = mix(BONE, BONE_D, rnd() * 0.3 + (edge ? 0.2 : 0));
					if (side && (x * 3 + y * 7) % 23 === 0) col = BONE_DD;                     // cracks
					if (rnd() < 0.03) col = BARN;                                               // barnacles
					if (rnd() < 0.02) col = mix(KELP, KELP_D, 0.5);                             // weed
					if (c.mat === 'skull' && side && y > h * 0.7 && rnd() < 0.3) col = mix(col, BONE_D, 0.5); // grime low on the skull
					if (rage && side && rnd() < 0.015) { col = HEART; g = HEART; }              // red veins once the heart wakes
					break;
				}
				case 'bonedark': case 'skulldark': col = mix(BONE_D, BONE_DD, rnd() * 0.5); break;
				case 'horn': col = mix(BONE_D, [60, 52, 44], (y / h) * 0.6 + rnd() * 0.2); if (y % 3 === 0) col = mix(col, BONE_DD, 0.4); break;
				case 'tooth': col = mix(IVORY, BONE, rnd() * 0.3); if (y === h - 1 && side) col = BONE_D; break;
				case 'kelp': col = mix(KELP, KELP_L, rnd() * 0.5); if (rnd() < 0.3) a = 0; break;
				case 'fin': col = mix([120, 140, 130], [70, 90, 84], rnd() * 0.5); if (rnd() < 0.18) a = 0; if (x % 4 === 0) col = BONE_D; break;
				case 'heart': {
					const vein = (x + Math.floor(y * 0.7)) % 5 === 0 || (x * 2 - y) % 7 === 0;
					col = rage ? (vein ? HEART_HOT : mix(HEART, [120, 20, 30], rnd() * 0.5)) : (vein ? TEAL_HOT : mix(TEAL_D, [10, 50, 60], rnd() * 0.5));
					if (vein || rnd() < 0.15) g = vein ? HOT : GL;
					break;
				}
				case 'eye': col = mix(HOT, GL, rnd() * 0.5); g = col; break;
				case 'rune': col = GL; g = HOT; break;
			}
			put(tex, u + x, v + y, col, a);
			if (g && a) put(glow, u + x, v + y, g);
		}
	}
	return { tex, glow };
}
for (const [name, rage] of [['bone_leviathan', false], ['bone_leviathan_heart', true]]) {
	const { tex, glow } = paintBoss(rage);
	png(path.join(A, 'textures/entity', name + '.png'), TW, TH, tex);
	png(path.join(A, 'textures/entity', name + '_glowmask.png'), TW, TH, glow);
}
const round = n => Math.round(n * 1000) / 1000;
json(path.join(A, 'geo/bone_leviathan.geo.json'), {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.bone_leviathan', texture_width: TW, texture_height: TH, visible_bounds_width: 10, visible_bounds_height: 13, visible_bounds_offset: [0, 6, 0] },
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

// ---- animations. Convention: positive X tips a bone's top forward (toward the face, -z).
const NECK = [1, 2, 3, 4, 5, 6, 7, 8].map(i => `neck${i}`);
const TRACKS = ['root', 'root_pos', 'cage', 'heart_s', 'head', 'jaw', 'flipper_r', 'flipper_l', ...NECK];
const ZERO = [0, 0, 0];
const pose = (o = {}) => {
	const p = {};
	for (const t of TRACKS) p[t] = t === 'heart_s' ? [1, 1, 1] : ZERO;
	for (const [k, v] of Object.entries(o)) {
		if (k === 'neck') { for (const n of NECK) p[n] = typeof v === 'number' ? [v, 0, 0] : v; continue; }
		if (k === 'heart_s') { p.heart_s = [v, v, v]; continue; }
		p[k] = typeof v === 'number' ? [v, 0, 0] : v;
	}
	return p;
};
const REST = { neck: 2, head: -14, jaw: 4, flipper_r: [0, 0, 8], flipper_l: [0, 0, -8] };
const R = pose(REST);
const animations = {};
const kf = entries => { const out = {}; for (const [t, v, e] of entries) { const r = v.map(round); out[t.toFixed(2)] = e ? { vector: r, easing: e } : r; } return out; };
function clip(name, length, loop, frames) {
	const bonesOut = {};
	for (const track of TRACKS) {
		const entries = frames.map(([t, p, e]) => [t, p[track], e]);
		const def = track === 'heart_s' ? 1 : 0;
		if (entries.every(([, v]) => v.every(n => n === def))) continue;
		const boneName = track === 'root_pos' ? 'root' : track === 'heart_s' ? 'heart' : track;
		const channel = track === 'root_pos' ? 'position' : track === 'heart_s' ? 'scale' : 'rotation';
		bonesOut[boneName] = bonesOut[boneName] || {};
		bonesOut[boneName][channel] = kf(entries);
	}
	const a = { animation_length: length, bones: bonesOut };
	if (loop === true) a.loop = true; else if (loop === 'hold') a.loop = 'hold_on_last_frame';
	animations['animation.bone_leviathan.' + name] = a;
}
const sec = t => t / 20;
const P = o => pose({ ...REST, ...o });
// idle: a slow serpent sway, the heart beating
clip('idle', 4.0, true, [
	[0, P({ neck: [2, 0, 2], heart_s: 1.0 })],
	[0.5, P({ neck: [2, 0, 1], heart_s: 1.12 }), 'easeoutquad'],
	[1.0, P({ neck: [3, 0, 0], jaw: 8, heart_s: 1.0, flipper_r: [0, 0, 14], flipper_l: [0, 0, -14] }), 'easeinoutsine'],
	[2.0, P({ neck: [2, 0, -2], heart_s: 1.12, head: -10 }), 'easeinoutsine'],
	[3.0, P({ neck: [1, 0, 0], jaw: 6, heart_s: 1.0, flipper_r: [0, 0, 4], flipper_l: [0, 0, -4] }), 'easeinoutsine'],
	[4.0, P({ neck: [2, 0, 2], heart_s: 1.0 }), 'easeinoutsine'],
]);
clip('idle_rage', 2.0, true, [
	[0, P({ neck: [1, 0, 3], jaw: 14, heart_s: 1.0 })],
	[0.25, P({ neck: [2, 0, 1], jaw: 18, heart_s: 1.25 }), 'easeoutquad'],
	[0.5, P({ neck: [3, 0, -1], jaw: 12, heart_s: 1.0, flipper_r: [0, 0, 18], flipper_l: [0, 0, -18] }), 'easeinoutsine'],
	[1.0, P({ neck: [1, 0, -3], jaw: 16, heart_s: 1.25, head: -8 }), 'easeinoutsine'],
	[1.5, P({ neck: [3, 0, 0], jaw: 10, heart_s: 1.0 }), 'easeinoutsine'],
	[2.0, P({ neck: [1, 0, 3], jaw: 14, heart_s: 1.0 }), 'easeinoutsine'],
]);
// constants -> clip timings (checked against BoneLeviathanBoss)
const T = { whirl: [30, 80], volley: [20, 40], lunge: [12, 22, 44], summon: [30, 40], bite: [10, 20], rage: [30, 50] };
// Whirlpool: flippers up, then it spins round in its pool twice while the maelstrom runs
{
	const w = sec(T.whirl[0]), end = sec(T.whirl[0] + T.whirl[1]);
	const spin = (t, deg) => [t, P({ root: [0, deg, 0], neck: [-3, 0, 6], head: -4, jaw: 22, flipper_r: [0, 0, 60], flipper_l: [0, 0, -60], heart_s: 1.2 })];
	clip('whirlpool', end, false, [
		[0, R],
		[w * 0.8, P({ neck: [-4, 0, 0], head: -2, jaw: 20, flipper_r: [0, 0, 70], flipper_l: [0, 0, -70], heart_s: 1.2 }), 'easeoutquad'],
		spin(w, 0), spin(w + (end - w) * 0.25, 180), spin(w + (end - w) * 0.5, 360), spin(w + (end - w) * 0.75, 540), spin(end - 0.3, 700),
		[end, P({ root: [0, 720, 0] }), 'easeinoutsine'],
	]);
}
// Bone-Spear Volley: rears back, ribs flare, jaws gape as the spears fly
clip('volley', sec(T.volley[1]), false, [
	[0, R],
	[sec(T.volley[0]) - 0.1, P({ neck: -5, head: -24, jaw: 10, cage: -6, heart_s: 1.3 }), 'easeoutquad'],
	[sec(T.volley[0]) + 0.1, P({ neck: 4, head: -6, jaw: 38, cage: 6, heart_s: 0.9 }), 'easeinquad'],
	[sec(T.volley[0]) + 0.6, P({ neck: 4, head: -6, jaw: 36, cage: 5 })],
	[sec(T.volley[1]), R, 'easeinoutsine'],
]);
// Crushing Jaw Lunge: rears high (tracking), holds, then the skull slams forward along the floor
clip('lunge', sec(T.lunge[2]), false, [
	[0, R],
	[sec(T.lunge[0]), P({ neck: -6, head: -30, jaw: 30 }), 'easeoutquad'],
	[sec(T.lunge[1]) - 0.05, P({ neck: -8, head: -34, jaw: 40, root_pos: [0, 4, 0] })],
	[sec(T.lunge[1]) + 0.1, P({ neck: 11, head: -12, jaw: 2, root_pos: [0, -2, -44] }), 'easeinquad'],
	[sec(T.lunge[1]) + 0.6, P({ neck: 10, head: -14, jaw: 6, root_pos: [0, -2, -40] })],
	[sec(T.lunge[2]), R, 'easeinoutsine'],
]);
// Call the Cult: head thrown back, a long roar, flippers beating
clip('summon', sec(T.summon[1]), false, [
	[0, R],
	[0.6, P({ neck: -4, head: -40, jaw: 44, flipper_r: [0, 0, 40], flipper_l: [0, 0, -40], heart_s: 1.3 }), 'easeoutquad'],
	[sec(T.summon[0]), P({ neck: -5, head: -44, jaw: 46, flipper_r: [0, 0, 20], flipper_l: [0, 0, -20], heart_s: 1.4 })],
	[sec(T.summon[1]), R, 'easeinoutsine'],
]);
// Bite: a quick dip and snap at its base
clip('bite', sec(T.bite[1]), false, [
	[0, R],
	[sec(T.bite[0]) - 0.15, P({ neck: 6, head: -2, jaw: 40 }), 'easeoutquad'],
	[sec(T.bite[0]), P({ neck: 8, head: 4, jaw: 0 }), 'easeinquad'],
	[sec(T.bite[1]), R, 'easeinoutsine'],
]);
// The heart wakes: convulsions, the heart swelling, a roar at the snap
clip('rage', sec(T.rage[1]), false, [
	[0, R],
	[0.3, P({ neck: [4, 0, 8], head: 6, jaw: 10, cage: [0, 0, 6], heart_s: 1.5 })],
	[0.6, P({ neck: [3, 0, -8], head: -4, jaw: 20, cage: [0, 0, -6], heart_s: 1.1 })],
	[0.9, P({ neck: [4, 0, 8], head: 6, jaw: 10, cage: [0, 0, 6], heart_s: 1.6 })],
	[sec(T.rage[0]) - 0.05, P({ neck: [2, 0, -6], head: -6, jaw: 16, cage: [0, 0, -4], heart_s: 1.2 })],
	[sec(T.rage[0]) + 0.1, P({ neck: -6, head: -46, jaw: 48, flipper_r: [0, 0, 70], flipper_l: [0, 0, -70], heart_s: 1.8 }), 'easeoutquad'],
	[sec(T.rage[1]), R, 'easeinoutsine'],
]);
clip('roar', 2.0, false, [
	[0, R],
	[0.5, P({ neck: -4, head: -40, jaw: 46, heart_s: 1.3 }), 'easeoutquad'],
	[1.5, P({ neck: -4, head: -42, jaw: 44, heart_s: 1.3 })],
	[2.0, R, 'easeinoutsine'],
]);
// Death: the neck slumps sideways and the whole skeleton sinks into the heart pool
clip('death', 3.5, 'hold', [
	[0, R],
	[0.8, P({ neck: [4, 0, 10], head: 10, jaw: 30, heart_s: 0.8, flipper_r: [0, 0, -20], flipper_l: [0, 0, 20] }), 'easeoutquad'],
	[2.4, P({ neck: [6, 0, 14], head: 20, jaw: 34, heart_s: 0.5, root_pos: [0, -40, 0], flipper_r: [0, 0, -40], flipper_l: [0, 0, 40] })],
	[3.5, P({ neck: [6, 0, 16], head: 24, jaw: 34, heart_s: 0.2, root_pos: [0, -110, 0], flipper_r: [0, 0, -50], flipper_l: [0, 0, 50] })],
]);
json(path.join(A, 'animations/bone_leviathan.animation.json'), { format_version: '1.8.0', animations });
{
	const BOSS = fs.readFileSync(path.join(ROOT, 'src/main/java/com/projecthero/mod/leviathan/entity/BoneLeviathanBoss.java'), 'utf8');
	const k = n => +(BOSS.match(new RegExp(`int ${n} = (\\d+);`)) || [])[1];
	const checks = [['WHIRL_WINDUP', T.whirl[0]], ['WHIRL_RUN', T.whirl[1]], ['VOLLEY_WINDUP', T.volley[0]], ['VOLLEY_TICKS', T.volley[1]],
		['LUNGE_LOCK', T.lunge[0]], ['LUNGE_WINDUP', T.lunge[1]], ['LUNGE_TICKS', T.lunge[2]], ['SUMMON_WINDUP', T.summon[0]], ['SUMMON_TICKS', T.summon[1]],
		['BITE_WINDUP', T.bite[0]], ['BITE_TICKS', T.bite[1]], ['RAGE_SNAP', T.rage[0]], ['RAGE_TICKS', T.rage[1]]];
	for (const [n, v] of checks) if (k(n) !== v) throw new Error(`${n} = ${k(n)} in BoneLeviathanBoss but the clip uses ${v}`);
	console.log(`animations: ${Object.keys(animations).length} clips, timings match BoneLeviathanBoss`);
}

// ================================================================ blocks + items
function tex16(name, f) {
	const buf = Buffer.alloc(16 * 16 * 4);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const r = f(x, y); if (!r) continue;
		const i = (y * 16 + x) * 4; buf[i] = r[0][0]; buf[i + 1] = r[0][1]; buf[i + 2] = r[0][2]; buf[i + 3] = r[1] === undefined ? 255 : r[1];
	}
	png(path.join(A, 'textures', name + '.png'), 16, 16, buf);
}
seed = 99;
const boneTile = (x, y) => { let c = mix(BONE, BONE_D, rnd() * 0.3); if ((x * 5 + y * 3) % 17 === 0) c = BONE_DD; if (y % 8 === 0) c = mix(c, BONE_D, 0.5); return c; };
tex16('block/leviathan/glow_node', (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5); let c = mix(TEAL_D, [10, 40, 50], rnd() * 0.4 + d / 14); if ((x + y * 3) % 7 === 0) c = TEAL; return [c]; });
tex16('block/leviathan/glow_node_lit', (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5); let c = mix(TEAL_HOT, TEAL, d / 10 + rnd() * 0.2); if ((x + y * 3) % 7 === 0) c = [255, 255, 255]; return [c]; });
tex16('block/leviathan/glow_node_stalk', (x, y) => [mix(KELP_D, [14, 30, 26], rnd() * 0.5 + (y % 4 === 0 ? 0.3 : 0))]);
tex16('block/leviathan/bone_seal', (x, y) => { let c = boneTile(x, y); if (Math.abs(x - 7.5) < 1 || Math.abs(y - 7.5) < 1) c = BONE_DD; if (Math.hypot(x - 7.5, y - 7.5) < 2.2) c = TEAL; return [c]; });
tex16('block/leviathan/riptide_vent_side', (x, y) => [boneTile(x, y)]);
tex16('block/leviathan/riptide_vent_front', (x, y) => { const d = Math.hypot(x - 7.5, y - 7.5); let c = boneTile(x, y); if (d < 4.5) c = TEAL_D; if (d < 3.2) c = [8, 20, 26]; if (d >= 4.5 && d < 5.5) c = BONE_DD; return [c]; });
tex16('block/leviathan/reliquary_seal_front', (x, y) => { let c = mix(BONE, BONE_D, rnd() * 0.4); if (x === 0 || y === 0 || x === 15 || y === 15) c = [40, 70, 72]; if (rnd() < 0.08) c = BARN; if (Math.abs(x - 7.5) < 2 && Math.abs(y - 7.5) < 2) c = (x + y) % 2 ? TEAL : TEAL_HOT; if (y === 7 && (x < 5 || x > 10)) c = BONE_DD; return [c]; });
tex16('block/leviathan/reliquary_seal_side', (x, y) => { let c = mix([40, 70, 72], [20, 40, 44], rnd() * 0.5); if (y % 5 === 0) c = BONE_D; return [c]; });
// the relic: a coral-wrapped heart with a teal core in a bone cage
tex16('item/leviathan_heart', (x, y) => {
	const dx = (x - 7.5) / 6, dy = (y - 8) / 6.5;
	const inHeart = (Math.pow(dx * dx + dy * dy - 0.5, 3) - dx * dx * Math.pow(-dy, 3) * 1.6) < 0 || Math.hypot(x - 7.5, y - 8.5) < 4.5;
	if (!inHeart) return null;
	let c = mix(HEART, [120, 20, 30], rnd() * 0.4);
	if (Math.hypot(x - 7.5, y - 8.5) < 2.2) c = TEAL_HOT;
	else if (Math.hypot(x - 7.5, y - 8.5) < 3.2) c = TEAL;
	if (x === 4 || x === 11 || y === 5) c = BONE;
	if ((x === 3 || x === 12) && y < 9) c = CORAL;
	return [c];
});
// models
json(path.join(A, 'models/block/leviathan/glow_node.json'), {
	parent: 'minecraft:block/block', ambientocclusion: false,
	textures: { bulb: 'projecthero:block/leviathan/glow_node', stalk: 'projecthero:block/leviathan/glow_node_stalk', particle: 'projecthero:block/leviathan/glow_node' },
	elements: [
		{ from: [5, 0, 5], to: [11, 3, 11], faces: Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => [f, { texture: '#stalk' }])) },
		{ from: [3, 3, 3], to: [13, 12, 13], faces: Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map(f => [f, { texture: '#bulb' }])) },
	],
});
json(path.join(A, 'models/block/leviathan/glow_node_lit.json'), { parent: 'projecthero:block/leviathan/glow_node', textures: { bulb: 'projecthero:block/leviathan/glow_node_lit', particle: 'projecthero:block/leviathan/glow_node_lit' } });
json(path.join(A, 'models/block/leviathan/bone_seal.json'), { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/leviathan/bone_seal' } });
json(path.join(A, 'models/block/leviathan/riptide_vent.json'), { parent: 'minecraft:block/orientable', textures: { front: 'projecthero:block/leviathan/riptide_vent_front', side: 'projecthero:block/leviathan/riptide_vent_side', top: 'projecthero:block/leviathan/riptide_vent_side' } });
json(path.join(A, 'models/block/leviathan/reliquary_seal.json'), { parent: 'minecraft:block/orientable', textures: { front: 'projecthero:block/leviathan/reliquary_seal_front', side: 'projecthero:block/leviathan/reliquary_seal_side', top: 'projecthero:block/leviathan/reliquary_seal_side' } });
json(path.join(A, 'blockstates/glow_node.json'), { variants: { 'lit=false': { model: 'projecthero:block/leviathan/glow_node' }, 'lit=true': { model: 'projecthero:block/leviathan/glow_node_lit' } } });
json(path.join(A, 'blockstates/bone_seal.json'), { variants: { '': { model: 'projecthero:block/leviathan/bone_seal' } } });
for (const b of ['riptide_vent', 'reliquary_seal']) {
	json(path.join(A, 'blockstates', b + '.json'), { variants: Object.fromEntries([['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([f, y]) => [`facing=${f}`, { model: `projecthero:block/leviathan/${b}`, y }])) });
}
for (const b of ['glow_node', 'bone_seal', 'riptide_vent', 'reliquary_seal']) json(path.join(A, 'models/item', b + '.json'), { parent: `projecthero:block/leviathan/${b}` });
json(path.join(A, 'models/item/leviathan_heart.json'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/leviathan_heart' } });

// ================================================================ data
const item = (name, min, max, extra = {}) => ({ type: 'minecraft:item', name, ...(min ? { functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] } : {}), ...extra });
const pool = (entries, conditions) => ({ rolls: 1, entries, ...(conditions ? { conditions } : {}) });
const chance = c => [{ condition: 'minecraft:random_chance', chance: c }];
json(path.join(D, 'loot_table/entities/drowned_cultist.json'), {
	type: 'minecraft:entity', pools: [
		pool([item('minecraft:prismarine_shard', 1, 3)], [{ condition: 'minecraft:killed_by_player' }]),
		pool([item('minecraft:prismarine_crystals', 1, 2)], chance(0.4)),
		pool([item('minecraft:nautilus_shell', 0, 0)], chance(0.06)),
		pool([item('projecthero:salvaged_tech', 1, 2)], chance(0.25)),
	],
});
json(path.join(D, 'loot_table/entities/bone_leviathan.json'), {
	type: 'minecraft:entity', pools: [
		pool([item('projecthero:celestial_core', 2, 4)]),
		pool([item('projecthero:vibranium_shard', 4, 7)]),
		pool([item('minecraft:experience_bottle', 8, 14)]),
		pool([item('minecraft:heart_of_the_sea', 0, 0)]),
		pool([item('minecraft:nautilus_shell', 2, 4)]),
		pool([item('minecraft:diamond', 3, 6)]),
		pool([item('minecraft:enchanted_golden_apple', 0, 0)], chance(0.35)),
		pool([item('projecthero:leviathan_heart', 0, 0)], chance(0.4)),
	],
});
json(path.join(D, 'loot_table/chests/leviathan_secret.json'), {
	type: 'minecraft:chest', pools: [
		{ rolls: { type: 'minecraft:uniform', min: 4, max: 6 }, entries: [
			item('minecraft:diamond', 2, 4, { weight: 10 }), item('minecraft:emerald', 4, 9, { weight: 10 }), item('minecraft:gold_ingot', 4, 10, { weight: 12 }),
			item('minecraft:prismarine_crystals', 4, 10, { weight: 10 }), item('minecraft:nautilus_shell', 1, 3, { weight: 8 }),
			item('minecraft:golden_apple', 1, 2, { weight: 6 }), item('minecraft:experience_bottle', 4, 10, { weight: 10 }),
			item('projecthero:vibranium_shard', 1, 3, { weight: 6 }), item('minecraft:trident', 0, 0, { weight: 2 }),
		] },
		pool([{ type: 'minecraft:loot_table', value: 'projecthero:chests/vault_tier4_artifacts' }], chance(0.5)),
		pool([item('projecthero:leviathan_heart', 0, 0)], chance(0.25)),
	],
});
// worldgen
json(path.join(D, 'worldgen/structure/leviathan_graveyard.json'), {
	type: 'projecthero:leviathan_graveyard', biomes: '#projecthero:leviathan_graveyard_biomes', step: 'top_layer_modification', terrain_adaptation: 'none', spawn_overrides: {},
});
json(path.join(D, 'worldgen/structure_set/leviathan_graveyard.json'), {
	structures: [{ structure: 'projecthero:leviathan_graveyard', weight: 1 }],
	placement: { type: 'minecraft:random_spread', salt: 1807401, spacing: 140, separation: 50 },
});
json(path.join(D, 'tags/worldgen/biome/leviathan_graveyard_biomes.json'), {
	replace: false, values: ['minecraft:deep_ocean', 'minecraft:deep_cold_ocean', 'minecraft:deep_lukewarm_ocean', 'minecraft:deep_frozen_ocean'],
});
const addTag = (p, id) => {
	const full = path.join(D, p);
	const t = fs.existsSync(full) ? JSON.parse(fs.readFileSync(full, 'utf8')) : { replace: false, values: [] };
	if (!t.values.includes(id)) t.values.push(id);
	json(full, t);
};
addTag('tags/worldgen/structure/locator/tier4.json', 'projecthero:leviathan_graveyard');
addTag('tags/worldgen/structure/underwater_dungeons.json', 'projecthero:leviathan_graveyard');
console.log('blocks, items, loot, worldgen and tags written');
