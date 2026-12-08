// v0.18.2 Wolverine revamp art: bone claw strip, open wounds, the adamantium running over the skin, the Adamantium Chamber (textures + model).
//   node scratchpad/wolverine_v0182/gen_assets.js
const fs = require('fs'), path = require('path'), png = require('../pnglib.js');
const A = 'src/main/resources/assets/projecthero/', T = A + 'textures/';
let seed = 11; const rnd = () => (seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296;
const c8 = v => Math.max(0, Math.min(255, Math.round(v)));
const img = (w, h, f) => { const d = Buffer.alloc(w * h * 4); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const p = f(x, y) || [0, 0, 0, 0]; for (let i = 0; i < 4; i++) d[(y * w + x) * 4 + i] = c8(p[i] === undefined ? 255 : p[i]); } return d; };
const save = (f, w, h, d) => { fs.mkdirSync(path.dirname(f), { recursive: true }); png.write(f, w, h, d); };
const json = (f, o) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(o) + '\n'); };
// smooth value noise
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const noise = (x, y, s) => { const X = Math.floor(x), Y = Math.floor(y), f = t => t * t * (3 - 2 * t), u = f(x - X), v = f(y - Y); const a = hash(X, Y, s), b = hash(X + 1, Y, s), c = hash(X, Y + 1, s), d = hash(X + 1, Y + 1, s); return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v; };

// ---- bone claws: ivory with long grain, stained at the root, a worn pale tip
save(T + 'entity/wolverine_bone_claws.png', 32, 128, img(32, 128, (x, y) => {
	const v = y / 127, col = x >> 3; let g = 206 + 26 * noise(x * 0.9, y * 0.07, 3) - 34 * noise(x * 1.3, y * 0.05, 9) + (col === 0 || col === 3 ? 10 : -12);
	if (noise(x * 0.8, y * 0.22, 5) > 0.8) g -= 34; // pores
	g += 18 * Math.max(0, v - 0.75) * 4;
	const root = Math.max(0, 1 - v / 0.16);
	return [g * (1 - 0.15 * root), g * 0.925 * (1 - 0.55 * root), g * 0.78 * (1 - 0.6 * root)];
}));

// ---- player skin regions [u, v, w, h, part, face]: every box face of the 64 x 64 skin, with a body height for each texel
const PARTS = { head: [0, 0, 8, 8, 8, 24], hat: [32, 0, 8, 8, 8, 24], body: [16, 16, 8, 12, 4, 12], jacket: [16, 32, 8, 12, 4, 12], rarm: [40, 16, 4, 12, 4, 12], rsleeve: [40, 32, 4, 12, 4, 12],
	larm: [32, 48, 4, 12, 4, 12], lsleeve: [48, 48, 4, 12, 4, 12], rleg: [0, 16, 4, 12, 4, 0], rpants: [0, 32, 4, 12, 4, 0], lleg: [16, 48, 4, 12, 4, 0], lpants: [0, 48, 4, 12, 4, 0] };
const texels = []; // {x, y, part, face, down (0 top .. 1 bottom of the part), across}
for (const [part, [u, v, w, h, d]] of Object.entries(PARTS)) {
	const face = (name, x0, y0, fw, fh, down) => { for (let j = 0; j < fh; j++) for (let i = 0; i < fw; i++) texels.push({ x: x0 + i, y: y0 + j, part, face: name, down: down === undefined ? (j + 0.5) / fh : down, i, j, fw }); };
	face('top', u + d, v, w, d, 0); face('bottom', u + d + w, v, w, d, 1);
	face('right', u, v + d, d, h); face('front', u + d, v + d, w, h); face('left', u + d + w, v + d, d, h); face('back', u + 2 * d + w, v + d, w, h);
}
// ---- open wounds: ragged windows onto the flesh texture, each spot a torso gash and one on a limb
const flesh = png.read(T + 'entity/wolverine_flesh.png'); const FW = flesh.W || flesh.w || 64, fp = flesh.px || flesh.data, fs2 = FW / 64;
const SPOTS = [
	[['body', 'front', 1, 2, 6, 7], ['rarm', 'front', 0, 4, 3, 7], ['rarm', 'right', 0, 3, 3, 6]],
	[['body', 'front', 2, 6, 7, 10], ['body', 'left', 0, 5, 3, 9], ['larm', 'left', 0, 2, 3, 7]],
	[['body', 'back', 1, 2, 5, 8], ['body', 'front', 4, 1, 7, 5], ['larm', 'front', 0, 5, 3, 9]],
	[['body', 'front', 0, 1, 7, 4], ['body', 'right', 0, 2, 3, 7], ['rleg', 'front', 0, 2, 3, 7], ['rarm', 'front', 0, 1, 3, 4]]];
const outer = { body: 'jacket', rarm: 'rsleeve', larm: 'lsleeve', rleg: 'rpants', lleg: 'lpants' };
SPOTS.forEach((spot, n) => {
	const d = Buffer.alloc(64 * 64 * 4);
	for (const t of texels) for (const [part, face, x0, y0, x1, y1] of spot) {
		if ((t.part !== part && t.part !== outer[part]) || t.face !== face || t.i < x0 || t.i > x1 || t.j < y0 || t.j > y1) continue;
		const cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, r = Math.hypot((t.i - cx) / ((x1 - x0) / 2 + 0.6), (t.j - cy) / ((y1 - y0) / 2 + 0.6)) + (hash(t.i + x0, t.j + y0, 40 + n) - 0.5) * 0.45;
		if (r > 1) continue;
		const base = texels.find(q => q.part === part && q.face === face && q.i === t.i && q.j === t.j), o = (Math.floor(base.y * fs2) * FW + Math.floor(base.x * fs2)) * 4, rim = r > 0.72;
		const p = (t.y * 64 + t.x) * 4; d[p] = rim ? 92 : fp[o]; d[p + 1] = rim ? 10 : fp[o + 1]; d[p + 2] = rim ? 14 : fp[o + 2]; d[p + 3] = 255;
	}
	save(T + 'entity/wolverine_wound_' + n + '.png', 64, 64, d);
});
// ---- the metal: 12 frames, creeping hand -> shoulder (frames 0-3), chest -> legs (4-7), neck -> crown (8-11), veins first, then plate
const when = t => {
	const n = noise(t.x * 0.55, t.y * 0.55, 21) * 0.16, p = t.part;
	if (/arm|sleeve/.test(p)) return 0.02 + (1 - t.down) * 0.27 + n * 0.6;
	if (/body|jacket/.test(p)) return 0.33 + Math.abs(t.down - 0.15) * 0.2 + n;
	if (/leg|pants/.test(p)) return 0.42 + t.down * 0.2 + n * 0.5;
	return 0.67 + (1 - t.down) * 0.25 + n * 0.5;
};
for (let f = 0; f < 12; f++) {
	const at = (f + 1) / 12, d = Buffer.alloc(64 * 64 * 4);
	for (const t of texels) {
		if (/hat/.test(t.part)) continue;
		const gap = at - when(t), vein = Math.abs(noise(t.x * 0.8, t.y * 0.35, 33) - 0.5) < 0.09; if (gap < (vein ? -0.07 : 0)) continue;
		const edge = gap < 0.05, g = (edge ? 236 : 150 + 70 * noise(t.x * 0.9, t.y * 0.3, 8) - (t.face === 'left' || t.face === 'right' ? 14 : 0)), p = (t.y * 64 + t.x) * 4;
		d[p] = c8(g * 0.95); d[p + 1] = c8(g * 0.99); d[p + 2] = c8(g * 1.05); d[p + 3] = gap < 0 ? 190 : edge ? 255 : 225;
	}
	save(T + 'entity/wolverine_metal_' + f + '.png', 64, 64, d);
}

// ---- the chamber's textures (32 x 32, one texel a pixel)
const rivet = (x, y) => [[3, 3], [28, 3], [3, 28], [28, 28], [16, 3], [16, 28]].some(([a, b]) => Math.hypot(x - a, y - b) < 1.2);
const metal = (base, s, tint) => (x, y) => { let g = base + 20 * noise(x * 0.12, y * 1.4, s) - 10 + 8 * (hash(x, y, s) - 0.5); if (x === 0 || y === 0) g += 26; if (x === 31 || y === 31) g -= 30; if (rivet(x, y)) g += 34; else if (rivet(x - 1, y - 1)) g -= 30; if (y === 15) g -= 26; if (y === 16) g += 14; if (noise(x * 0.3, y * 0.3, s + 4) > 0.8) g -= 12; return [g * tint[0], g * tint[1], g * tint[2]]; };
save(T + 'block/adamantium_chamber_plate.png', 32, 32, img(32, 32, metal(136, 1, [0.96, 1, 1.05])));
save(T + 'block/adamantium_chamber_dark.png', 32, 32, img(32, 32, metal(66, 2, [0.95, 1, 1.08])));
save(T + 'block/adamantium_chamber_hazard.png', 32, 32, img(32, 32, (x, y) => { const on = ((x + y) >> 2) % 2, w = hash(x, y, 6) < 0.08; return w ? [96, 92, 84] : on ? [214, 168, 40] : [34, 34, 38]; }));
save(T + 'block/adamantium_chamber_grate.png', 32, 32, img(32, 32, (x, y) => { const g = x % 4 === 0 || y % 4 === 0 ? 118 : x % 4 === 1 || y % 4 === 1 ? 40 : 24; return [g, g * 1.02, g * 1.06]; }));
save(T + 'block/adamantium_chamber_hose.png', 32, 32, img(32, 32, (x, y) => { const g = y % 3 === 0 ? 92 : y % 3 === 1 ? 58 : 34; return [g * 1.02, g, g]; }));
save(T + 'block/adamantium_chamber_liquid.png', 32, 32, img(32, 32, (x, y) => { const g = 176 + 60 * noise(x * 0.25, y * 0.5, 14); return [g * 0.95, g, g * 1.04]; }));
save(T + 'entity/adamantium_chamber.png', 16, 16, img(16, 16, () => [255, 255, 255]));
save(T + 'entity/adamantium_chamber_glass.png', 32, 64, img(32, 64, (x, y) => { const e = x < 1 || x > 30 || y < 1 || y > 62, s = (x + y) % 32; return e ? [214, 234, 240, 190] : s > 7 && s < 11 || s === 13 ? [236, 250, 255, 74] : [176, 214, 224, 34]; }));

// ---- the chamber's model: pixels of the whole tank (32 x 48 x 32, front -z), shifted down a block into the master part
const el = [];
const box = (t, x0, y0, z0, x1, y1, z1, only, rot) => {
	const uv = (a, b) => [0, 0, Math.min(16, a / 2), Math.min(16, b / 2)], dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, faces = {};
	for (const [f, u] of Object.entries({ north: uv(dx, dy), south: uv(dx, dy), west: uv(dz, dy), east: uv(dz, dy), up: uv(dx, dz), down: uv(dx, dz) })) faces[f] = { uv: u, texture: '#' + (only && only[f] || t) };
	el.push({ from: [x0, y0 - 16, z0], to: [x1, y1 - 16, z1], ...(rot ? { rotation: { origin: [rot[0], rot[1] - 16, rot[2]], axis: rot[3], angle: rot[4] } } : {}), faces });
};
box('dark', 0, 0, 0, 32, 3, 32); box('plate', 1, 3, 1, 31, 5.4, 31); box('hazard', 2, 5.4, 2, 30, 6, 30, { up: 'grate' }); // the base
for (const x of [0.5, 28.5]) for (const z of [0.5, 28.5]) box('plate', x, 3, z, x + 3, 6.6, z + 3); // corner blocks
box('dark', 7, 3.4, 0.4, 25, 5, 1); box('hazard', 8, 3.8, 0.2, 24, 4.8, 0.4); // the step
box('plate', 0.6, 40, 0.6, 31.4, 43, 31.4); box('dark', 2, 43, 2, 30, 45.5, 30); box('plate', 6, 45.5, 6, 26, 47, 26); box('dark', 11, 47, 11, 21, 48, 21); // the cap
box('hazard', 3, 41, 0.3, 29, 42.2, 0.6); for (const x of [3.5, 24.5]) box('hose', x, 45.5, 12, x + 4, 47.6, 20);
for (const [x, z] of [[2.5, 1.2], [26.5, 1.2], [2.5, 27.8], [26.5, 27.8]]) { box('plate', x, 6, z, x + 3, 40, z + 3); box('dark', x - 0.4, 6, z - 0.4, x + 3.4, 8, z + 3.4); box('dark', x - 0.4, 38, z - 0.4, x + 3.4, 40, z + 3.4); } // posts
for (const y of [17, 29]) { box('dark', 1.2, y, 4, 2.6, y + 1.4, 28); box('dark', 29.4, y, 4, 30.8, y + 1.4, 28); box('dark', 5, y, 29.4, 27, y + 1.4, 30.8); } // bands
for (const x of [0, 29.2]) { box('dark', x, 9, 12, x + 2.8, 11, 20); box('liquid', x + 0.3, 11, 12.5, x + 2.5, 25, 19.5); box('dark', x, 25, 12, x + 2.8, 27, 20); box('hose', x + 0.9, 27, 15, x + 1.9, 40, 17); } // the adamantium canisters
for (const x of [9, 14.8, 20.6]) box('hose', x, 5, 30.4, x + 2.4, 41, 31.9); // hoses down the back
box('plate', 12, 20, 30, 20, 27, 32); box('hazard', 13, 21, 31.6, 19, 22, 32.05 > 32 ? 32 : 32.05);
for (const x of [8, 24]) box('plate', x - 1, 36.5, 15, x + 1, 40, 17); // the arms the skull needles hang from
const names = ['plate', 'dark', 'hazard', 'grate', 'hose', 'liquid'], tex = Object.fromEntries(names.map(n => [n, 'projecthero:block/adamantium_chamber_' + n]));
json(A + 'models/block/adamantium_chamber.json', { ambientocclusion: false, textures: { particle: tex.plate, ...tex }, elements: el, display: {
	gui: { rotation: [24, 215, 0], translation: [1.2, -0.9, 0], scale: [0.29, 0.29, 0.29] }, ground: { translation: [0, 3, 0], scale: [0.16, 0.16, 0.16] }, fixed: { rotation: [0, 180, 0], translation: [2.2, -1, 0], scale: [0.28, 0.28, 0.28] },
	thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 1.5, 0], scale: [0.18, 0.18, 0.18] }, thirdperson_lefthand: { rotation: [75, 45, 0], translation: [0, 1.5, 0], scale: [0.18, 0.18, 0.18] },
	firstperson_righthand: { rotation: [0, 45, 0], scale: [0.2, 0.2, 0.2] }, firstperson_lefthand: { rotation: [0, 225, 0], scale: [0.2, 0.2, 0.2] }, head: { translation: [0, 14, 0], scale: [0.4, 0.4, 0.4] } } });
json(A + 'models/block/adamantium_chamber_part.json', { textures: { particle: tex.plate } });
json(A + 'models/item/adamantium_chamber.json', { parent: 'projecthero:block/adamantium_chamber' });
json(A + 'models/item/bone_claw_serum.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/bone_claw_serum' } });
const variants = {}; const turn = { north: 0, east: 90, south: 180, west: 270 };
for (const [f, y] of Object.entries(turn)) for (let p = 0; p < 12; p++) variants['facing=' + f + ',part=' + p] = p === 4 ? { model: 'projecthero:block/adamantium_chamber', ...(y ? { y } : {}) } : { model: 'projecthero:block/adamantium_chamber_part' };
json(A + 'blockstates/adamantium_chamber.json', { variants });
