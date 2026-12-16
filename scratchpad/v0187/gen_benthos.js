// v0.18.7 Abyssal Research Rig boss: Doctor Benthos's GeckoLib assets.
//   - geo/doctor_benthos.geo.json  (a heavy brass-and-steel dive-mech: domed helmet with his mutated face behind murky
//                                    water, barrel chest with a reactor-blue core, ballast tanks and a sonar dish on the back,
//                                    torpedo racks on the shoulders, a harpoon launcher right arm, a crusher-claw left arm,
//                                    stubby armoured legs with weighted boots)
//   - animations/doctor_benthos.animation.json (idle, walk, harpoon, sonar, torpedo, summon, claw, overpressure, death)
//   - textures/entity/doctor_benthos.png + _glowmask.png
// Usage (repo root): node scratchpad/v0187/gen_benthos.js
//
// Model space is Blockbench/Bedrock: y up, 16 units = 1 block, he faces -Z, +X is his left. +rx pitches the front (-Z)
// down, +rz lowers the +X end; an arm hanging down is raised forward with -rx.
const fs = require('fs');
const path = require('path');
const { encode } = require('../pngkit');

const A = path.join(__dirname, '..', '..', 'src/main/resources/assets/projecthero');
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 1) + '\n'); };

// ------------------------------------------------------------------ geometry
const bones = [];
const byName = {};
function bone(name, parent, pivot) {
	const b = { name, pivot, cubes: [] };
	if (parent) b.parent = parent;
	bones.push(b);
	byName[name] = b;
	return b;
}
function cube(b, origin, size, mat, deco = {}) {
	byName[b].cubes.push({ origin, size, mat, deco });
}

bone('root', null, [0, 0, 0]);
bone('hips', 'root', [0, 17, 0]);
cube('hips', [-7, 14, -5], [14, 6, 10], 'brass_d', { skirt: true });
for (const [side, s] of [['right', -1], ['left', 1]]) {
	const x = s * 5;
	bone(`${side}_leg`, 'hips', [x, 15, 0]);
	cube(`${side}_leg`, [x - 3.5, 8, -3.5], [7, 8, 7], 'steel', { hose: true });
	bone(`${side}_shin`, `${side}_leg`, [x, 8, 0]);
	cube(`${side}_shin`, [x - 4, 0, -5], [8, 8, 10], 'brass', { boot: true });
	cube(`${side}_shin`, [x - 2, 5, -6], [4, 3, 1], 'steel_hi');
}
bone('torso', 'hips', [0, 20, 0]);
cube('torso', [-9, 20, -6], [18, 14, 12], 'brass', { chest: true });
cube('torso', [-3, 24, -7], [6, 6, 1], 'core');
cube('torso', [-8, 21, 6], [6, 12, 5], 'tank');
cube('torso', [2, 21, 6], [6, 12, 5], 'tank');
bone('sonar', 'torso', [0, 35, 9]);
cube('sonar', [-1, 33, 7], [2, 3, 2], 'steel_d');
cube('sonar', [-4, 34, 10], [8, 8, 1], 'dish');
for (const [side, s] of [['right', -1], ['left', 1]]) {
	bone(`${side}_rack`, 'torso', [s * 7, 34, 0]);
	cube(`${side}_rack`, [s > 0 ? 5 : -11, 34, -4], [6, 4, 8], 'steel', { tubes: true });
	cube(`${side}_rack`, [s > 0 ? 6 : -10, 35, -5], [4, 2, 1], 'tip');
}
bone('head', 'torso', [0, 34, 0]);
cube('head', [-6, 34, -6], [12, 2, 12], 'brass_d', { bolts: true });
cube('head', [-5, 36, -5], [10, 9, 10], 'dome');
cube('head', [-1, 45, -1], [2, 2, 2], 'brass');
cube('head', [-6, 39, -1], [1, 2, 2], 'lamp');
cube('head', [5, 39, -1], [1, 2, 2], 'lamp');
// right arm: the harpoon launcher
bone('right_arm', 'torso', [-10, 31, 0]);
cube('right_arm', [-15, 28, -4.5], [7, 6, 9], 'brass', { pauldron: true });
cube('right_arm', [-13.5, 21, -3], [5, 8, 6], 'steel_d', { hose: true });
bone('right_forearm', 'right_arm', [-11, 21, 0]);
cube('right_forearm', [-15, 12, -4], [8, 9, 8], 'steel', { rivets: true });
cube('right_forearm', [-12.5, 14.5, -12], [3, 3, 9], 'barrel');
cube('right_forearm', [-12, 15, -14], [2, 2, 2], 'harpoon');
// left arm: the crusher claw
bone('left_arm', 'torso', [10, 31, 0]);
cube('left_arm', [8, 28, -4.5], [7, 6, 9], 'brass', { pauldron: true });
cube('left_arm', [8.5, 21, -3], [5, 8, 6], 'steel_d', { hose: true });
bone('left_forearm', 'left_arm', [11, 21, 0]);
cube('left_forearm', [7, 13, -4], [8, 8, 8], 'brass', { rivets: true });
cube('left_forearm', [8, 11, -3], [6, 2, 6], 'steel_d');
bone('claw_upper', 'left_forearm', [11, 11, -2]);
cube('claw_upper', [8, 5, -4], [2, 6, 2], 'steel_hi', { claw: true });
cube('claw_upper', [12, 5, -4], [2, 6, 2], 'steel_hi', { claw: true });
bone('claw_thumb', 'left_forearm', [11, 11, 2]);
cube('claw_thumb', [10, 5, 1], [2, 6, 2], 'steel_hi', { claw: true });

// ---- box-UV packing
const TEX_W = 128;
const all = [];
for (const b of bones) for (const c of b.cubes) all.push(c);
const regions = new Map();
const order = [...all].sort((a, b) => (b.size[2] + b.size[1]) - (a.size[2] + a.size[1]) || (b.size[0] - a.size[0]));
let ux = 0, uy = 0, shelf = 0;
for (const c of order) {
	const key = c.size.join('x') + c.mat + JSON.stringify(c.deco);
	if (regions.has(key)) { c.uv = regions.get(key).uv; continue; }
	const [w, h, d] = c.size;
	const rw = 2 * (w + d), rh = d + h;
	if (ux + rw > TEX_W) { ux = 0; uy += shelf; shelf = 0; }
	const r = { uv: [ux, uy], w, h, d, mat: c.mat, deco: c.deco };
	regions.set(key, r);
	c.uv = r.uv;
	ux += rw;
	shelf = Math.max(shelf, rh);
}
const TEX_H = Math.max(64, Math.ceil((uy + shelf) / 16) * 16);
console.log(`benthos texture ${TEX_W}x${TEX_H}, ${regions.size} regions for ${all.length} cubes`);

json(path.join(A, 'geo/doctor_benthos.geo.json'), {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.doctor_benthos', texture_width: TEX_W, texture_height: TEX_H,
			visible_bounds_width: 5, visible_bounds_height: 4, visible_bounds_offset: [0, 1.5, 0] },
		bones: bones.map(b => {
			const o = { name: b.name };
			if (b.parent) o.parent = b.parent;
			o.pivot = b.pivot;
			if (b.cubes.length) o.cubes = b.cubes.map(c => ({ origin: c.origin, size: c.size, uv: c.uv }));
			return o;
		}),
	}],
});

// ------------------------------------------------------------------ texture
let seed = 1887;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const shade = (c, f) => c.map(v => clamp(v * f));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const tex = Buffer.alloc(TEX_W * TEX_H * 4);
const glow = Buffer.alloc(TEX_W * TEX_H * 4);
const put = (buf, x, y, c, a = 255) => { if (x < 0 || y < 0 || x >= TEX_W || y >= TEX_H) return; const i = (y * TEX_W + x) * 4; buf[i] = clamp(c[0]); buf[i + 1] = clamp(c[1]); buf[i + 2] = clamp(c[2]); buf[i + 3] = a; };

const BRASS = [192, 146, 62], BRASS_D = [128, 94, 40], VERDI = [70, 160, 140], STEEL = [110, 116, 126], STEEL_D = [66, 70, 80],
	STEEL_HI = [168, 174, 184], TANK = [52, 118, 104], CORE = [80, 230, 255], WATER = [40, 92, 84], RED = [255, 70, 50], LAMP = [255, 220, 120],
	BLACK = [20, 20, 22], HAZ = [236, 190, 40];
const LIGHT = { up: 1.18, down: 0.62, north: 1.0, south: 0.8, east: 0.88, west: 0.88 };

function faces(r) {
	const { w, h, d } = r;
	const [u, v] = r.uv;
	return [['up', u + d, v, w, d], ['down', u + d + w, v, w, d], ['east', u, v + d, d, h], ['north', u + d, v + d, w, h],
		['west', u + d + w, v + d, d, h], ['south', u + 2 * d + w, v + d, w, h]];
}
function metal(base, fu, fv, fw, fh, face, opts = {}) {
	const grad = face === 'up' || face === 'down' ? 1 : 1.1 - 0.2 * (fv / Math.max(1, fh - 1));
	let c = shade(base, LIGHT[face] * grad);
	c = c.map(x => x + (rnd() - 0.5) * (opts.grain ?? 8));
	if (fw > 2 && fh > 2) {
		if (fv === 0 || fu === 0) c = mix(c, [255, 255, 255], 0.15);
		if (fv === fh - 1 || fu === fw - 1) c = shade(c, 0.7);
	}
	if (rnd() < (opts.verdigris ?? 0)) c = mix(c, VERDI, 0.6);
	return c;
}
const side = f => f !== 'up' && f !== 'down';

for (const r of regions.values()) {
	for (const [face, u0, v0, fw, fh] of faces(r)) {
		for (let fv = 0; fv < fh; fv++) for (let fu = 0; fu < fw; fu++) {
			const x = u0 + fu, y = v0 + fv;
			let c, g = null;
			const d = r.deco;
			switch (r.mat) {
				case 'brass':
				case 'brass_d': {
					c = metal(r.mat === 'brass' ? BRASS : BRASS_D, fu, fv, fw, fh, face, { verdigris: 0.06 });
					const rivet = fw >= 5 && fh >= 5 && (fu === 1 || fu === fw - 2) && fv % 3 === 1;
					if (rivet && side(face)) c = mix(c, [255, 236, 170], 0.55);
					if (d.chest && face === 'north') {
						if (fv === 2 || fv === fh - 3) c = shade(BRASS_D, 0.9); // banding
						if (fu >= 6 && fu <= 11 && fv >= 9 && fv <= 12) c = (fu + fv) % 2 ? BLACK : STEEL_D; // the belly grille
						if ((fu === 2 || fu === fw - 3) && fv >= 4 && fv <= 7) { // portholes either side of the core
							const lit = fv === 5 || fv === 6;
							c = lit ? [120, 220, 230] : [60, 110, 120];
							if (lit) g = [90, 200, 220];
						}
					}
					if (d.chest && face === 'south' && fv >= 1 && fv <= 2) c = shade([90, 90, 96], 1);
					if (d.skirt && side(face) && fv === fh - 1) c = shade(HAZ, LIGHT[face]);
					if (d.skirt && side(face) && fv === fh - 1 && fu % 2) c = shade(BLACK, 1);
					if (d.boot && side(face) && fv >= fh - 2) c = shade([40, 40, 44], LIGHT[face]); // weighted soles
					if (d.boot && face === 'north' && fv === 1 && fu >= 2 && fu <= 5) c = shade(HAZ, 1);
					if (d.pauldron && face === 'up' && (fu === 0 || fu === fw - 1)) c = shade(VERDI, 1.1);
					if (d.pauldron && side(face) && fv === fh - 1) c = shade(BRASS_D, 0.8);
					if (d.bolts && side(face) && fu % 3 === 1) c = mix(c, [255, 236, 170], 0.5);
					if (d.rivets && side(face) && (fv === 1 || fv === fh - 2) && fu % 2 === 0) c = mix(c, [235, 230, 210], 0.5);
					break;
				}
				case 'steel':
				case 'steel_d':
				case 'steel_hi': {
					const base = r.mat === 'steel' ? STEEL : r.mat === 'steel_d' ? STEEL_D : STEEL_HI;
					c = metal(base, fu, fv, fw, fh, face);
					if (d.hose && side(face) && fv % 2 === 0) c = shade(c, 0.72); // ribbed hose
					if (d.tubes && face === 'north' && fu % 2 === 1 && fv >= 1 && fv <= 2) c = BLACK; // launch tubes
					if (d.rivets && side(face) && (fv === 1 || fv === fh - 2) && fu % 2 === 0) c = mix(c, [230, 234, 240], 0.5);
					if (d.rivets && face === 'north' && fv === Math.floor(fh / 2)) c = shade(HAZ, 0.95);
					if (d.claw && fv >= fh - 2) c = mix(c, [230, 236, 244], 0.4); // worn tips
					break;
				}
				case 'tank':
					c = metal(TANK, fu, fv, fw, fh, face, { grain: 6 });
					if (side(face) && (fv === 2 || fv === fh - 3)) c = shade(HAZ, LIGHT[face]);
					if (side(face) && fu === 0) c = mix(c, [255, 255, 255], 0.25); // a curved highlight
					if (face === 'up') c = shade(STEEL, 1.1);
					break;
				case 'core': {
					const cx = (fw - 1) / 2, cy = (fh - 1) / 2, rr = Math.hypot(fu - cx, fv - cy);
					c = rr < 1.2 ? [230, 255, 255] : rr < 2.2 ? CORE : [30, 90, 110];
					if (rr < 2.6) g = c;
					break;
				}
				case 'dome': {
					// murky water behind thick glass; on the front, his face: pale green, fish-round eyes, gill folds, a lipless mouth
					c = mix(WATER, [20, 50, 48], fv / Math.max(1, fh - 1) * 0.5);
					c = c.map(v => v + (rnd() - 0.5) * 8);
					if (rnd() < 0.04) c = mix(c, [140, 200, 190], 0.4); // floating motes
					if (face === 'north') {
						const fx = fu - 4.5, fy = fv - 4.5;
						const inFace = Math.abs(fx) <= 3.2 && fv >= 1 && fv <= 8;
						if (inFace) c = mix([150, 176, 140], WATER, 0.25 + Math.abs(fx) * 0.05);
						if (fv === 3 && (fu === 2 || fu === 3 || fu === 6 || fu === 7)) { c = [240, 236, 200]; g = [120, 200, 140]; }
						if (fv === 4 && (fu === 3 || fu === 6)) { c = BLACK; g = null; }
						if (fv === 6 && fu >= 3 && fu <= 6) c = [70, 40, 46];
						if (fv === 7 && (fu === 3 || fu === 6)) c = [240, 236, 220]; // needle teeth
						if ((fu === 1 || fu === 8) && fv >= 4 && fv <= 6) c = [110, 60, 70]; // gill folds
						if (fv <= 1 && fu >= 2 && fu <= 7) c = [120, 140, 110]; // the bald crown
					}
					if (side(face) && Math.abs(fu - fv + 1) < 0.6 && fv < fh - 2) c = mix(c, [235, 250, 255], 0.55); // a glint across the glass
					if (face === 'up') c = mix(c, [200, 230, 225], 0.2);
					break;
				}
				case 'dish': {
					const rr = Math.hypot(fu - (fw - 1) / 2, fv - (fh - 1) / 2);
					c = shade([200, 206, 212], LIGHT[face]);
					if (face === 'north' || face === 'south') c = Math.round(rr) % 2 ? shade([200, 206, 212], 0.85) : [220, 226, 232];
					if ((face === 'north' || face === 'south') && rr < 1) { c = [120, 240, 255]; g = c; }
					break;
				}
				case 'tip':
					c = face === 'north' ? RED : shade(STEEL, 0.9);
					if (face === 'north') g = RED;
					break;
				case 'lamp':
					c = LAMP;
					g = LAMP;
					break;
				case 'barrel':
					c = metal(STEEL_D, fu, fv, fw, fh, face);
					if (side(face) && fu % 3 === 0) c = shade(BRASS, LIGHT[face]);
					if (face === 'north') c = fu === 1 && fv === 1 ? BLACK : shade(STEEL_D, 0.8);
					break;
				case 'harpoon':
					c = metal([214, 220, 228], fu, fv, fw, fh, face);
					break;
				default:
					c = [255, 0, 255];
			}
			put(tex, x, y, c);
			if (g) put(glow, x, y, g);
		}
	}
}
fs.mkdirSync(path.join(A, 'textures/entity'), { recursive: true });
fs.writeFileSync(path.join(A, 'textures/entity/doctor_benthos.png'), encode(TEX_W, TEX_H, tex));
fs.writeFileSync(path.join(A, 'textures/entity/doctor_benthos_glowmask.png'), encode(TEX_W, TEX_H, glow));

// ------------------------------------------------------------------ animations
const r3 = v => Math.round(v * 1000) / 1000;
function clip(length, loop, tracks) {
	const out = { animation_length: r3(length) };
	if (loop) out.loop = loop;
	out.bones = {};
	for (const [b, chans] of Object.entries(tracks)) {
		if (!byName[b]) throw new Error('animation names a missing bone: ' + b);
		out.bones[b] = {};
		for (const [ch, frames] of Object.entries(chans)) {
			const o = {};
			for (const [t, v] of frames) o[r3(t).toFixed(2)] = v.map(r3);
			out.bones[b][ch] = o;
		}
	}
	return out;
}
const Z = [0, 0, 0];
const add = (t, b, ch, frames) => { t[b] = t[b] || {}; t[b][ch] = frames; };
const hold = v => [[0, v]];
const FORE = [-15, 0, 0];
function rest(t, len) {
	add(t, 'right_forearm', 'rotation', [[0, FORE], [len, FORE]]);
	add(t, 'left_forearm', 'rotation', [[0, FORE], [len, FORE]]);
}
const anims = {};
{
	const t = {};
	rest(t, 3);
	add(t, 'torso', 'rotation', [[0, Z], [1.5, [-1.5, 0, 0]], [3, Z]]);
	add(t, 'head', 'rotation', [[0, Z], [1, [0, -8, 0]], [2, [0, 6, 0]], [3, Z]]);
	add(t, 'sonar', 'rotation', [[0, Z], [1.5, [0, 180, 0]], [3, [0, 360, 0]]]);
	add(t, 'right_arm', 'rotation', [[0, [0, 0, -4]], [1.5, [-3, 0, -6]], [3, [0, 0, -4]]]);
	add(t, 'left_arm', 'rotation', [[0, [0, 0, 4]], [1.5, [-3, 0, 6]], [3, [0, 0, 4]]]);
	add(t, 'claw_upper', 'rotation', [[0, Z], [1.5, [-8, 0, 0]], [3, Z]]);
	anims.idle = clip(3, true, t);
}
{
	const t = {}, L = 1.4;
	rest(t, L);
	add(t, 'right_leg', 'rotation', [[0, [-22, 0, 0]], [L / 2, [22, 0, 0]], [L, [-22, 0, 0]]]);
	add(t, 'left_leg', 'rotation', [[0, [22, 0, 0]], [L / 2, [-22, 0, 0]], [L, [22, 0, 0]]]);
	add(t, 'right_shin', 'rotation', [[0, [8, 0, 0]], [L / 4, [30, 0, 0]], [L / 2, [4, 0, 0]], [L, [8, 0, 0]]]);
	add(t, 'left_shin', 'rotation', [[0, [4, 0, 0]], [L / 2, [8, 0, 0]], [3 * L / 4, [30, 0, 0]], [L, [4, 0, 0]]]);
	add(t, 'right_arm', 'rotation', [[0, [12, 0, -4]], [L / 2, [-12, 0, -4]], [L, [12, 0, -4]]]);
	add(t, 'left_arm', 'rotation', [[0, [-12, 0, 4]], [L / 2, [12, 0, 4]], [L, [-12, 0, 4]]]);
	add(t, 'torso', 'rotation', [[0, [3, 0, 3]], [L / 2, [3, 0, -3]], [L, [3, 0, 3]]]);
	add(t, 'hips', 'position', [[0, [0, -0.8, 0]], [L / 4, Z], [L / 2, [0, -0.8, 0]], [3 * L / 4, Z], [L, [0, -0.8, 0]]]);
	add(t, 'sonar', 'rotation', [[0, Z], [L, [0, 120, 0]]]);
	anims.walk = clip(L, true, t);
}
{
	// harpoon: 16 ticks of aim (0.8 s), the shot, the reel (0.6 s)
	const t = {};
	add(t, 'right_arm', 'rotation', [[0, [0, 0, -4]], [0.4, [-80, 6, 0]], [0.8, [-85, 4, 0]], [0.85, [-68, 4, 0]], [0.95, [-82, 4, 0]], [1.3, [-80, 0, 0]], [1.5, [0, 0, -4]]]);
	add(t, 'right_forearm', 'rotation', [[0, FORE], [0.4, [0, 0, 0]], [1.3, [0, 0, 0]], [1.5, FORE]]);
	add(t, 'left_forearm', 'rotation', hold(FORE));
	add(t, 'torso', 'rotation', [[0, Z], [0.4, [0, -12, 0]], [0.85, [-4, -12, 0]], [1.3, [3, -10, 0]], [1.5, Z]]);
	add(t, 'left_arm', 'rotation', [[0, [0, 0, 4]], [0.4, [-10, 0, 14]], [1.5, [0, 0, 4]]]);
	add(t, 'head', 'rotation', [[0, Z], [0.4, [0, 10, 0]], [1.5, Z]]);
	anims.harpoon = clip(1.5, false, t);
}
{
	// sonar: 20-tick charge (dish spinning up, arms out), the pulse at 1.0 s, a second at 1.4 s in phase 2
	const t = {};
	rest(t, 2.0);
	add(t, 'sonar', 'rotation', [[0, Z], [1.0, [0, 900, 0]], [2.0, [0, 1260, 0]]]);
	add(t, 'torso', 'rotation', [[0, Z], [0.9, [-9, 0, 0]], [1.0, [6, 0, 0]], [1.3, [-4, 0, 0]], [1.45, [5, 0, 0]], [2.0, Z]]);
	add(t, 'right_arm', 'rotation', [[0, [0, 0, -4]], [0.9, [-10, 0, -40]], [1.0, [-10, 0, -62]], [1.6, [-10, 0, -50]], [2.0, [0, 0, -4]]]);
	add(t, 'left_arm', 'rotation', [[0, [0, 0, 4]], [0.9, [-10, 0, 40]], [1.0, [-10, 0, 62]], [1.6, [-10, 0, 50]], [2.0, [0, 0, 4]]]);
	add(t, 'head', 'rotation', [[0, Z], [0.9, [-10, 0, 0]], [1.0, [4, 0, 0]], [2.0, Z]]);
	anims.sonar = clip(2.0, false, t);
}
{
	// torpedo: racks tilt up through the lock (0.8 s), then a recoil every 0.2 s
	const t = {};
	rest(t, 2.0);
	const rk = [[0, Z], [0.5, [-28, 0, 0]], [0.8, [-28, 0, 0]]];
	for (let i = 0; i < 6; i++) { const at = 0.8 + i * 0.2; rk.push([at + 0.05, [-20, 0, 0]], [at + 0.15, [-28, 0, 0]]); }
	rk.push([2.0, Z]);
	add(t, 'left_rack', 'rotation', rk);
	add(t, 'right_rack', 'rotation', rk);
	add(t, 'torso', 'rotation', [[0, Z], [0.5, [-5, 0, 0]], [1.9, [-5, 0, 0]], [2.0, Z]]);
	add(t, 'head', 'rotation', [[0, Z], [0.5, [-6, 0, 0]], [2.0, Z]]);
	anims.torpedo = clip(2.0, false, t);
}
{
	// summon: the claw hammers the release switch on his chest panel, the dish pings
	const t = {};
	add(t, 'right_forearm', 'rotation', hold(FORE));
	add(t, 'left_arm', 'rotation', [[0, [0, 0, 4]], [0.6, [-125, -20, -10]], [1.0, [-50, -30, -20]], [1.2, [-55, -30, -20]], [1.5, [0, 0, 4]]]);
	add(t, 'left_forearm', 'rotation', [[0, FORE], [0.6, [-40, 0, 0]], [1.0, [-70, 0, 0]], [1.5, FORE]]);
	add(t, 'head', 'rotation', [[0, Z], [0.5, [0, -20, 0]], [1.0, [0, 20, 0]], [1.5, Z]]);
	add(t, 'torso', 'rotation', [[0, Z], [1.0, [6, 0, 0]], [1.5, Z]]);
	add(t, 'sonar', 'rotation', [[0, Z], [1.0, [0, 360, 0]], [1.5, [0, 360, 0]]]);
	anims.summon = clip(1.5, false, t);
}
{
	// claw: raise and open for 0.6 s, slam and close at 0.6-0.8
	const t = {};
	add(t, 'right_forearm', 'rotation', hold(FORE));
	add(t, 'left_arm', 'rotation', [[0, [0, 0, 4]], [0.55, [-110, 0, 10]], [0.7, [-25, 0, 6]], [0.85, [-25, 0, 6]], [1.0, [0, 0, 4]]]);
	add(t, 'left_forearm', 'rotation', [[0, FORE], [0.55, [-30, 0, 0]], [0.7, [-5, 0, 0]], [1.0, FORE]]);
	add(t, 'claw_upper', 'rotation', [[0, Z], [0.55, [-35, 0, 0]], [0.65, [5, 0, 0]], [1.0, Z]]);
	add(t, 'claw_thumb', 'rotation', [[0, Z], [0.55, [35, 0, 0]], [0.65, [-5, 0, 0]], [1.0, Z]]);
	add(t, 'torso', 'rotation', [[0, Z], [0.55, [-8, 10, 0]], [0.7, [14, -6, 0]], [1.0, Z]]);
	add(t, 'hips', 'position', [[0, Z], [0.7, [0, -1.2, 0]], [1.0, Z]]);
	anims.claw = clip(1.0, false, t);
}
{
	// overpressure: the whole mech shudders, arms flung wide, then braces at 1.2 s
	const t = {};
	rest(t, 2.0);
	const shake = [];
	for (let i = 0; i <= 20; i++) shake.push([i * 0.1, [i % 2 ? -3 : 3, 0, i % 2 ? 4 : -4]]);
	shake[20] = [2.0, Z];
	add(t, 'torso', 'rotation', shake);
	add(t, 'right_arm', 'rotation', [[0, [0, 0, -4]], [0.5, [-20, 0, -55]], [1.2, [-20, 0, -60]], [1.4, [10, 0, -10]], [2.0, [0, 0, -4]]]);
	add(t, 'left_arm', 'rotation', [[0, [0, 0, 4]], [0.5, [-20, 0, 55]], [1.2, [-20, 0, 60]], [1.4, [10, 0, 10]], [2.0, [0, 0, 4]]]);
	add(t, 'head', 'rotation', [[0, Z], [0.5, [-14, 0, 0]], [1.4, [6, 0, 0]], [2.0, Z]]);
	add(t, 'sonar', 'rotation', [[0, Z], [2.0, [0, 1440, 0]]]);
	add(t, 'hips', 'position', [[0, Z], [1.4, [0, -1.5, 0]], [2.0, Z]]);
	anims.overpressure = clip(2.0, false, t);
}
{
	// death: the mech sags onto its knees and slumps forward; holds the last frame
	const t = {};
	add(t, 'hips', 'position', [[0, Z], [1.2, [0, -6, 0]], [3.0, [0, -6.5, 0]]]);
	add(t, 'right_leg', 'rotation', [[0, Z], [1.2, [-70, 0, 6]], [3.0, [-72, 0, 6]]]);
	add(t, 'left_leg', 'rotation', [[0, Z], [1.2, [-70, 0, -6]], [3.0, [-72, 0, -6]]]);
	add(t, 'right_shin', 'rotation', [[0, Z], [1.2, [75, 0, 0]], [3.0, [78, 0, 0]]]);
	add(t, 'left_shin', 'rotation', [[0, Z], [1.2, [75, 0, 0]], [3.0, [78, 0, 0]]]);
	add(t, 'torso', 'rotation', [[0, Z], [1.2, [18, 0, 0]], [3.0, [34, 0, 4]]]);
	add(t, 'head', 'rotation', [[0, Z], [1.6, [20, 0, 0]], [3.0, [26, 0, -8]]]);
	add(t, 'right_arm', 'rotation', [[0, Z], [1.6, [20, 0, -10]], [3.0, [28, 0, -6]]]);
	add(t, 'left_arm', 'rotation', [[0, Z], [1.6, [20, 0, 10]], [3.0, [28, 0, 6]]]);
	add(t, 'right_forearm', 'rotation', [[0, FORE], [3.0, [-5, 0, 0]]]);
	add(t, 'left_forearm', 'rotation', [[0, FORE], [3.0, [-5, 0, 0]]]);
	add(t, 'sonar', 'rotation', [[0, Z], [2.0, [0, 90, 0]], [3.0, [0, 100, 0]]]);
	anims.death = clip(3.0, 'hold_on_last_frame', t);
}
const out = { format_version: '1.8.0', animations: {} };
for (const [k, v] of Object.entries(anims)) out.animations['animation.doctor_benthos.' + k] = v;
json(path.join(A, 'animations/doctor_benthos.animation.json'), out);
console.log('benthos clips:', Object.keys(anims).join(', '));
